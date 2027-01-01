package com.powerpos.mobile.data

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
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

/** One product photo to mirror; [displayName] is its current import-style name. */
data class ImageBackupProduct(
    val displayName: String,
    val file: File,
)

fun defaultImageBackupStore(context: Context): ImageBackupStore =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStoreImageBackupStore(context.applicationContext)
    } else {
        LegacyImageBackupStore(context.applicationContext)
    }

/**
 * Mirrors the working app-private images into Download/PowerPOS using
 * MediaStore on Android 10+. Product photos are stored as JPEG files named
 * `barcode_description_qty_unit_price1_price2_price3.jpg` from the product's
 * current details, so the folder uses the same shape as the folder importer.
 * Private files remain the source of truth. A small app-private manifest tracks
 * source file signatures so unchanged photos are not copied again, while
 * renamed/stale mirrors are updated or removed.
 */
class ImageBackup(
    private val store: ImageBackupStore,
    private val manifestFile: File? = null,
    private val imageBytes: (File) -> ByteArray? = { ImageBackupImages.jpegBytes(it) },
) {
    val available: Boolean get() = store.available

    @Synchronized
    fun backupLogo(file: File?) {
        if (!store.available) return
        if (file != null && file.isFile) {
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: return
            store.upsert(LOGO_NAME, "image/png", bytes)
        } else {
            store.delete(LOGO_NAME)
        }
    }

    @Synchronized
    fun removeLogo() {
        if (store.available) store.delete(LOGO_NAME)
    }

    /** Writes the current shop-settings snapshot as Download/PowerPOS/shopsetting.json. */
    @Synchronized
    fun backupSettings(json: String) {
        if (!store.available) return
        store.upsert(SETTINGS_NAME, "application/json", json.toByteArray(Charsets.UTF_8))
    }

    /**
     * Reconciles the shared product photos and logo with the current product
     * data. Returns how many new/changed files were written (the logo counts
     * only when it was missing). Stale managed product images are removed.
     */
    @Synchronized
    fun sync(products: List<ImageBackupProduct>, logoFile: File?): Int {
        if (!store.available) return 0
        val manifest = loadManifest()
        val existing = store.names()
        val nextManifest = linkedMapOf<String, String>()
        val desired = linkedSetOf<String>()
        var copied = 0

        for ((displayName, source) in uniqueProducts(products)) {
            if (displayName.isBlank() || displayName == LOGO_NAME) continue
            desired += displayName
            if (!source.isFile) continue
            val signature = signature(source)
            if (displayName in existing && manifest[displayName] == signature) {
                nextManifest[displayName] = signature
                continue
            }
            val bytes = imageBytes(source)
            if (bytes != null && store.upsert(displayName, "image/jpeg", bytes)) {
                copied++
                nextManifest[displayName] = signature
            }
        }

        val keep = desired + LOGO_NAME
        for (name in existing) {
            if (name in keep) continue
            if (isManagedProductImage(name)) store.delete(name)
        }

        val logo = logoFile?.takeIf { it.isFile }
        if (logo != null) {
            val wasMissing = LOGO_NAME !in existing
            val bytes = runCatching { logo.readBytes() }.getOrNull()
            if (bytes != null && store.upsert(LOGO_NAME, "image/png", bytes)) {
                if (wasMissing) copied++
            }
        } else {
            store.delete(LOGO_NAME)
        }

        saveManifest(nextManifest)
        return copied
    }

    private fun uniqueProducts(products: List<ImageBackupProduct>): Map<String, File> {
        val result = linkedMapOf<String, File>()
        for (product in products) {
            if (product.displayName !in result) result[product.displayName] = product.file
        }
        return result
    }

    private fun isManagedProductImage(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS

    private fun signature(file: File): String =
        "${file.absolutePath}\t${file.length()}\t${file.lastModified()}"

    private fun loadManifest(): Map<String, String> {
        val file = manifestFile ?: return emptyMap()
        if (!file.isFile) return emptyMap()
        val result = linkedMapOf<String, String>()
        runCatching {
            file.forEachLine { line ->
                val split = line.indexOf('\t')
                if (split <= 0) return@forEachLine
                val name = line.substring(0, split)
                val signature = line.substring(split + 1)
                if (name.isNotBlank() && signature.isNotBlank()) result[name] = signature
            }
        }
        return result
    }

    private fun saveManifest(manifest: Map<String, String>) {
        val file = manifestFile ?: return
        runCatching {
            val parent = file.parentFile ?: return@runCatching
            if (!parent.exists() && !parent.mkdirs()) return@runCatching
            val text = manifest.entries.joinToString("\n") { "${it.key}\t${it.value}" } +
                if (manifest.isEmpty()) "" else "\n"
            val temp = File(parent, file.name + ".tmp")
            temp.writeText(text)
            if (!temp.renameTo(file)) {
                file.writeText(text)
                temp.delete()
            }
        }
    }

    companion object {
        const val FOLDER_NAME = "PowerPOS"
        const val LOGO_NAME = "shoplogo.png"
        const val SETTINGS_NAME = "shopsetting.json"
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    }
}

/** Converts a working product image to JPEG bytes for the shared folder. */
internal object ImageBackupImages {
    private const val JPEG_QUALITY = 90

    fun jpegBytes(file: File): ByteArray? {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (isJpeg(bytes)) return bytes
        val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            ?: return null
        return runCatching {
            val flattened = if (decoded.hasAlpha()) {
                Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888).also { target ->
                    Canvas(target).apply {
                        drawColor(Color.WHITE)
                        drawBitmap(decoded, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                }
            } else {
                decoded
            }
            try {
                val output = ByteArrayOutputStream()
                if (flattened.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    output.toByteArray()
                } else {
                    null
                }
            } finally {
                if (flattened !== decoded) flattened.recycle()
            }
        }.getOrNull().also {
            decoded.recycle()
        }
    }

    private fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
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
