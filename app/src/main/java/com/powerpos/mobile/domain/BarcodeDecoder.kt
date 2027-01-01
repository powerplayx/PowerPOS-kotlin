package com.powerpos.mobile.domain

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Decodes the supported product barcode and QR formats from a luminance
 * (camera Y-plane) frame. The reader is reused and guarded because CameraX
 * runs [decode] on one analysis worker.
 */
class BarcodeDecoder {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_FORMATS,
                DecodeHintType.TRY_HARDER to true,
            ),
        )
    }

    /**
     * Returns the text encoded in [luminance], or null when no supported code
     * is found. [rotationDegrees] is the clockwise rotation CameraX reports
     * for the frame; other quarter-turns are tried as a fallback so the
     * scanner works in portrait and landscape.
     */
    @Synchronized
    fun decode(
        luminance: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int = 0,
    ): String? {
        if (width <= 0 || height <= 0 || luminance.size < width * height) return null
        val base = if (luminance.size == width * height) luminance else luminance.copyOf(width * height)
        val normalized = (((rotationDegrees % 360) + 360) % 360 / 90) * 90
        val rotations = (0 until 4).map { (normalized + it * 90) % 360 }
        for (degrees in rotations) {
            val frame = rotate(base, width, height, degrees)
            val source = PlanarYUVLuminanceSource(
                frame.data,
                frame.width,
                frame.height,
                0,
                0,
                frame.width,
                frame.height,
                false,
            )
            try {
                val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
                val text = result.text.trim()
                if (text.isNotEmpty()) return text
            } catch (_: Exception) {
                // No readable code in this orientation; try the next quarter-turn.
            } finally {
                reader.reset()
            }
        }
        return null
    }

    companion object {
        val SUPPORTED_FORMATS: List<BarcodeFormat> = listOf(
            BarcodeFormat.QR_CODE,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
            BarcodeFormat.CODE_93,
            BarcodeFormat.CODABAR,
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.ITF,
        )
    }
}

private data class LuminanceFrame(val data: ByteArray, val width: Int, val height: Int)

private fun rotate(source: ByteArray, width: Int, height: Int, degrees: Int): LuminanceFrame {
    if (degrees == 0) return LuminanceFrame(source, width, height)
    val output: ByteArray
    val outputWidth: Int
    val outputHeight: Int
    when (degrees) {
        90 -> {
            outputWidth = height
            outputHeight = width
        }
        180 -> {
            outputWidth = width
            outputHeight = height
        }
        270 -> {
            outputWidth = height
            outputHeight = width
        }
        else -> return LuminanceFrame(source, width, height)
    }
    output = ByteArray(width * height)
    for (y in 0 until height) {
        val row = y * width
        for (x in 0 until width) {
            when (degrees) {
                90 -> output[x * height + (height - 1 - y)] = source[row + x]
                180 -> output[(height - 1 - y) * width + (width - 1 - x)] = source[row + x]
                270 -> output[(width - 1 - x) * height + y] = source[row + x]
            }
        }
    }
    return LuminanceFrame(output, outputWidth, outputHeight)
}
