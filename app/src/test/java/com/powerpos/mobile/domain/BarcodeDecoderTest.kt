package com.powerpos.mobile.domain

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeDecoderTest {
    private val decoder = BarcodeDecoder()

    @Test
    fun decodesQrAndTwoDimensionalProductCodes() {
        assertEquals(
            "8859828701284",
            decoder.decode(render("8859828701284", BarcodeFormat.QR_CODE, 360, 360), 360, 360),
        )
        assertEquals(
            "CNN-AUTO-720c8f344e",
            decoder.decode(render("CNN-AUTO-720c8f344e", BarcodeFormat.DATA_MATRIX, 420, 420), 420, 420),
        )
    }

    @Test
    fun decodesLinearProductBarcodes() {
        val samples = listOf(
            BarcodeFormat.CODE_128 to "CNN-AUTO-720c8f344e",
            BarcodeFormat.CODE_39 to "ABC-123",
            BarcodeFormat.CODE_93 to "ABC-123",
            BarcodeFormat.EAN_13 to "5901234123457",
            BarcodeFormat.EAN_8 to "96385074",
            BarcodeFormat.UPC_A to "036000291452",
            BarcodeFormat.UPC_E to "01234565",
            BarcodeFormat.ITF to "1234567890",
        )
        for ((format, content) in samples) {
            val width = maxOf(500, content.length * 14)
            val luminance = render(content, format, width, 180)
            assertEquals(
                "failed to decode $format",
                content,
                decoder.decode(luminance, width, 180),
            )
        }
    }

    @Test
    fun supportsTheOriginalScannerFormatList() {
        assertTrue(
            BarcodeDecoder.SUPPORTED_FORMATS.containsAll(
                listOf(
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
                ),
            ),
        )
    }

    @Test
    fun decodesAOneDimensionalCodeFromAQuarterTurnedCameraFrame() {
        val content = "CNN-AUTO-720c8f344e"
        val original = render(content, BarcodeFormat.CODE_128, 760, 180)
        for (clockwise in listOf(90, 180, 270)) {
            val rotated = rotateClockwise(original, 760, 180, clockwise)
            assertEquals(
                "failed at $clockwise degrees",
                content,
                decoder.decode(
                    luminance = rotated.data,
                    width = rotated.width,
                    height = rotated.height,
                    rotationDegrees = (360 - clockwise) % 360,
                ),
            )
        }
    }

    @Test
    fun returnsNullWhenNoCodeIsVisible() {
        assertNull(decoder.decode(ByteArray(240 * 240) { 0xFF.toByte() }, 240, 240))
        assertNull(decoder.decode(ByteArray(10), 240, 240))
    }

    private data class Rotated(val data: ByteArray, val width: Int, val height: Int)

    private fun render(
        content: String,
        format: BarcodeFormat,
        width: Int,
        height: Int,
    ): ByteArray {
        val matrix = MultiFormatWriter().encode(
            content,
            format,
            width,
            height,
            mapOf(EncodeHintType.MARGIN to 12),
        )
        val pixels = ByteArray(width * height) { 0xFF.toByte() }
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (matrix[x, y]) pixels[y * width + x] = 0
            }
        }
        return pixels
    }

    private fun rotateClockwise(source: ByteArray, width: Int, height: Int, degrees: Int): Rotated {
        var data = source
        var w = width
        var h = height
        repeat(degrees / 90) {
            val rotated = ByteArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    rotated[x * h + (h - 1 - y)] = data[y * w + x]
                }
            }
            data = rotated
            val previousWidth = w
            w = h
            h = previousWidth
        }
        return Rotated(data, w, h)
    }
}
