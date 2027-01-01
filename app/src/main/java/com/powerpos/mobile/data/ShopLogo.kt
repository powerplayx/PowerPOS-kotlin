package com.powerpos.mobile.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Stores uploaded shop logos as app-private PNG files. The logo path is saved
 * on the `shops.image_path` column; no database schema change is required.
 */
object ShopLogo {
    const val MAX_UPLOAD_BYTES = 12 * 1024 * 1024
    const val DEMO_ASSET_NAME = "demo_shop_logo.png"
    private const val MAX_SIDE = 1200
    private const val MAX_STORED_BYTES = 5 * 1024 * 1024
    private const val DIRECTORY = "shop"
    private const val DATA_URI_PREFIX = "data:image/png;base64,"

    fun directory(context: Context): File {
        val dir = File(context.filesDir, DIRECTORY)
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("The shop logo folder could not be created.")
        }
        return dir
    }

    /** Returns the stored logo only when the path is inside our app-private shop folder. */
    fun file(context: Context, path: String?): File? {
        if (path.isNullOrBlank()) return null
        return runCatching {
            val root = File(context.filesDir, DIRECTORY).canonicalFile
            val candidate = File(path).canonicalFile
            if (candidate != root &&
                candidate.path.startsWith(root.path + File.separator) &&
                candidate.isFile
            ) {
                candidate
            } else {
                null
            }
        }.getOrNull()
    }

    fun save(context: Context, bytes: ByteArray): File {
        val encoded = normalize(bytes)
        val target = File(directory(context), "shop-logo-${UUID.randomUUID()}.png")
        target.outputStream().use { it.write(encoded) }
        return target
    }

    fun delete(context: Context, path: String?) {
        file(context, path)?.delete()
    }

    fun installDemo(context: Context): File {
        val target = File(directory(context), "demo-shop-logo.png")
        context.assets.open(DEMO_ASSET_NAME).use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target
    }

    fun dataUri(context: Context, path: String?): String? {
        val stored = file(context, path) ?: return null
        return runCatching {
            if (stored.length() > MAX_STORED_BYTES) return@runCatching null
            DATA_URI_PREFIX + Base64.encodeToString(stored.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    /**
     * Validates the picked image, downsamples it to a manageable banner and
     * re-encodes it as PNG so every stored logo has one predictable format.
     */
    fun normalize(bytes: ByteArray): ByteArray {
        require(bytes.isNotEmpty()) { "The selected image is empty." }
        require(bytes.size <= MAX_UPLOAD_BYTES) { "Choose an image smaller than 12 MB." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "That file is not an image PowerPOS can display."
        }

        var sample = 1
        while (bounds.outWidth / (sample * 2) > MAX_SIDE || bounds.outHeight / (sample * 2) > MAX_SIDE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw IllegalArgumentException("The selected image could not be read.")
        try {
            val ratio = min(1.0, MAX_SIDE.toDouble() / max(decoded.width, decoded.height))
            val scaled = if (ratio < 1.0) {
                Bitmap.createScaledBitmap(
                    decoded,
                    max(1, (decoded.width * ratio).roundToInt()),
                    max(1, (decoded.height * ratio).roundToInt()),
                    true,
                )
            } else {
                decoded
            }
            try {
                val output = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, output)
                val result = output.toByteArray()
                require(result.size <= MAX_STORED_BYTES) {
                    "The logo image is too detailed. Choose a simpler or smaller image."
                }
                return result
            } finally {
                if (scaled !== decoded) scaled.recycle()
            }
        } finally {
            decoded.recycle()
        }
    }
}
