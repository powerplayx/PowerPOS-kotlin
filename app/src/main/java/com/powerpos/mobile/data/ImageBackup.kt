package com.powerpos.mobile.data

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File

/** Shared-storage operations used for the user-accessible image backup folder. */
interface ImageBackupStore {
    val available: Boolean
    fun names(): Set<String>
    fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean
    fun delete(displayName: String): Int
}

data class ImageBackupSyncResult(
    val copied: Int,
    val available: Boolean,
)

fun defaultImageBackupStore(context: Context): ImageBackupStore =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStoreImageBackupStore(context.applicationContext)
    } else {
        LegacyImageBackupStore(context.applicationContext)
    }

/**
 * Mirrors the working app-private images into Download/PowerPOS using
 * MediaStore on Android 10+. The private files remain the app's source of
 * truth; the shared copies are what a user can zip for backup.
 */
class ImageBackup(private val store: ImageBackupStore) {
    val available: Boolean get() = store.available

    @Synchronized
    fun backupProduct(file: File) {
        if (!file.isFile || !isImageName(file.name)) return
        upsert(file.name, mimeType(file.name), file)
    }

    @Synchronized
    fun removeProduct(fileName: String) {
        if (fileName.isNotBlank()) store.delete(fileName)
    }

    @Synchronized
    fun backupLogo(file: File?) {
        if (file != null && file.isFile) {
            upsert(LOGO_NAME, "image/png", file)
        } else {
            store.delete(LOGO_NAME)
        }
    }

    @Synchronized
    fun removeLogo() {
        store.delete(LOGO_NAME)
    }

    /**
     * Copies private images that are missing from the shared folder. Returns
     * how many new files were written, or zero when the folder is unavailable.
     */
    @Synchronized
    fun syncMissing(productDirectory: File, logoFile: File?): Int {
        if (!store.available) return 0
        val existing = store.names()
        var copied = 0
        if (productDirectory.isDirectory) {
            productDirectory.listFiles()?.forEach { file ->
                if (file.isFile && isImageName(file.name) && file.name !in existing) {
                    if (upsert(file.name, mimeType(file.name), file)) copied++
                }
            }
        }
        val logo = logoFile?.takeIf { it.isFile }
        if (logo != null) {
            val wasMissing = LOGO_NAME !in existing
            val saved = upsert(LOGO_NAME, "image/png", logo)
            if (saved && wasMissing) copied++
        } else {
            store.delete(LOGO_NAME)
        }
        return copied
    }

    private fun upsert(displayName: String, mimeType: String, file: File): Boolean {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return false
        return store.upsert(displayName, mimeType, bytes)
    }

    private fun isImageName(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS

    private fun mimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    companion object {
        const val FOLDER_NAME = "PowerPOS"
        const val LOGO_NAME = "shoplogo.png"
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    }
}

/**
 * MediaStore Downloads keeps the shared copies in Download/PowerPOS without
 * broad storage permissions on Android 10 and newer.
 */
class MediaStoreImageBackupStore(context: Context) : ImageBackupStore {
    private val resolver = context.applicationContext.contentResolver
    private val collection: Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Downloads.EXTERNAL_CONTENT_URI else null
    private val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/${ImageBackup.FOLDER_NAME}"

    override val available: Boolean get() = collection != null

    override fun names(): Set<String> {
        val collection = collection ?: return emptySet()
        val result = mutableSetOf<String>()
        runCatching {
            val projection = arrayOf(
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
            )
            resolver.query(
                collection,
                projection,
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                arrayOf("$relativePath%"),
                null,
            )?.use { cursor ->
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameColumn)
                    val path = cursor.getString(pathColumn).orEmpty().trimEnd('/')
                    if (!name.isNullOrBlank() && path.equals(relativePath, ignoreCase = true)) result += name
                }
            }
        }
        return result
    }

    override fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean {
        val collection = collection ?: return false
        return runCatching {
            val existing = matchingUris(displayName).firstOrNull()
            if (existing != null) {
                resolver.openOutputStream(existing, "wt")?.use { it.write(bytes) } ?: return@runCatching false
                true
            } else {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: return@runCatching false
                try {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("The shared image could not be opened.")
                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    true
                } catch (_: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    false
                }
            }
        }.getOrDefault(false)
    }

    override fun delete(displayName: String): Int {
        if (collection == null) return 0
        return runCatching {
            var deleted = 0
            for (uri in matchingUris(displayName)) {
                deleted += resolver.delete(uri, null, null)
            }
            deleted
        }.getOrDefault(0)
    }

    private fun matchingUris(displayName: String): List<Uri> {
        val collection = collection ?: return emptyList()
        val result = mutableListOf<Uri>()
        runCatching {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.RELATIVE_PATH,
            )
            resolver.query(
                collection,
                projection,
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                arrayOf(displayName),
                null,
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val path = cursor.getString(pathColumn).orEmpty().trimEnd('/')
                    if (path.equals(relativePath, ignoreCase = true)) {
                        result += ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                    }
                }
            }
        }
        return result
    }
}

/** Android 9 and older need WRITE_EXTERNAL_STORAGE for the public Downloads folder. */
@Suppress("DEPRECATION")
class LegacyImageBackupStore(context: Context) : ImageBackupStore {
    private val appContext = context.applicationContext
    private val directory = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        ImageBackup.FOLDER_NAME,
    )

    override val available: Boolean
        get() = Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    override fun names(): Set<String> {
        if (!available || !directory.isDirectory) return emptySet()
        return directory.listFiles()
            ?.filter { it.isFile }
            ?.map { it.name }
            ?.toSet()
            .orEmpty()
    }

    override fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean {
        if (!available) return false
        return runCatching {
            if (!directory.isDirectory && !directory.mkdirs()) return@runCatching false
            File(directory, displayName).writeBytes(bytes)
            true
        }.getOrDefault(false)
    }

    override fun delete(displayName: String): Int {
        if (!available) return 0
        return if (File(directory, displayName).delete()) 1 else 0
    }
}
