package com.powerpos.mobile.data

import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A working file and the entry name it is stored under inside the backup ZIP. */
data class BackupZipAsset(val entryName: String, val file: File)

/**
 * Result of a full local backup. [file] is the disposable cache copy used for
 * sharing; [savedToBackupFolder] tells whether the same bytes were also written
 * to `Download/PowerPOS`.
 */
data class BackupZipResult(
    val file: File,
    val fileName: String,
    val sizeBytes: Long,
    val savedToBackupFolder: Boolean,
    val productImages: Int,
    val logoIncluded: Boolean,
    val schemaVersion: Int,
)

/**
 * Builds the self-contained backup ZIP. The archive keeps the SQLite database,
 * the readable shop-settings JSON, the working product photos and the shop
 * logo under their own folders, plus a small machine-readable manifest. Nothing
 * is downloaded or uploaded; images and text entries are streamed directly
 * from app-private files and storage. Entry names, including product-photo
 * filenames, are written as UTF-8 with the ZIP UTF-8 flag so every language and
 * emoji in the product data survives. The archive is not encrypted.
 */
object BackupZip {
    const val FORMAT = "powerpos-backup"
    const val FORMAT_VERSION = 1
    const val FILE_PREFIX = "PowerPOS-backup-"
    const val MIME_TYPE = "application/zip"
    const val MANIFEST_NAME = "manifest.json"
    const val DATABASE_NAME = "powerpos.db"
    const val SETTINGS_NAME = "shopsetting.json"
    const val PRODUCTS_PREFIX = "products/"
    const val SHOP_PREFIX = "shop/"

    fun fileName(createdAt: Date = Date(), zone: TimeZone = TimeZone.getDefault()): String {
        val format = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
        format.timeZone = zone
        return "$FILE_PREFIX${format.format(createdAt)}.zip"
    }

    fun utcTimestamp(date: Date): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(date)
    }

    fun sizeLabel(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0)
        return when {
            safe < 1024 -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        }
    }

    fun manifestJson(
        createdAt: Date,
        appVersion: String,
        appVersionCode: Int,
        schemaVersion: Int,
        shopCode: String,
        shopName: String,
        products: Int,
        categories: Int,
        sales: Int,
        users: Int,
        productImages: Int,
        logoEntry: String?,
    ): String {
        val counts = JSONObject()
            .put("products", products)
            .put("categories", categories)
            .put("sales", sales)
            .put("users", users)
            .put("product_images", productImages)
        val files = JSONObject()
            .put("database", DATABASE_NAME)
            .put("settings", SETTINGS_NAME)
            .put("products", PRODUCTS_PREFIX)
            .put("logo", logoEntry ?: JSONObject.NULL)
        return JSONObject()
            .put("format", FORMAT)
            .put("format_version", FORMAT_VERSION)
            .put("created_at", utcTimestamp(createdAt))
            .put("app_version", appVersion)
            .put("app_version_code", appVersionCode)
            .put("schema_version", schemaVersion)
            .put("shop", JSONObject().put("code", shopCode).put("name", shopName))
            .put("counts", counts)
            .put("files", files)
            .toString(2) + "\n"
    }

    /**
     * Writes [output] from a consistent database snapshot. The caller owns the
     * snapshot's lifetime and should delete it afterwards. Any missing required
     * source file fails the backup instead of producing a silently incomplete
     * archive.
     */
    fun write(
        output: File,
        database: File,
        settingsJson: String,
        manifestJson: String,
        productImages: List<BackupZipAsset>,
        logo: BackupZipAsset?,
    ) {
        require(database.isFile) { "The database snapshot is missing." }
        output.parentFile?.let { parent ->
            if (!parent.isDirectory && !parent.mkdirs()) {
                throw IllegalStateException("The backup folder could not be created.")
            }
        }
        ZipOutputStream(BufferedOutputStream(output.outputStream()), Charsets.UTF_8).use { zip ->
            writeText(zip, MANIFEST_NAME, manifestJson)
            writeFile(zip, DATABASE_NAME, database)
            writeText(zip, SETTINGS_NAME, settingsJson)
            for (asset in productImages.sortedBy { it.entryName }) {
                require(isSafeEntry(asset.entryName)) { "A product photo has an unsafe backup name." }
                require(asset.file.isFile) { "A product photo is missing from the backup." }
                writeFile(zip, asset.entryName, asset.file)
            }
            if (logo != null) {
                require(isSafeEntry(logo.entryName)) { "The shop logo has an unsafe backup name." }
                require(logo.file.isFile) { "The shop logo is missing from the backup." }
                writeFile(zip, logo.entryName, logo.file)
            }
        }
    }

    private fun writeText(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun writeFile(zip: ZipOutputStream, name: String, file: File) {
        val entry = ZipEntry(name)
        val modified = file.lastModified()
        if (modified > 0L) entry.time = modified
        zip.putNextEntry(entry)
        file.inputStream().buffered().use { input -> input.copyTo(zip) }
        zip.closeEntry()
    }

    private fun isSafeEntry(name: String): Boolean =
        name.isNotBlank() &&
            !name.startsWith("/") &&
            !name.contains('\\') &&
            name.split('/').none { it.isBlank() || it == "." || it == ".." }
}
