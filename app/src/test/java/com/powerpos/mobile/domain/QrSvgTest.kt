package com.powerpos.mobile.domain

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrSvgTest {
    @Test
    fun generatesSelfContainedSvgWithoutScriptsOrExternalImages() {
        val svg = QrSvg.forContent("PowerPOS receipt QR")
        assertTrue(svg.startsWith("<svg "))
        assertTrue(svg.contains("class=\"receipt-qr-code\""))
        assertTrue(svg.contains("aria-label=\"PromptPay QR code\""))
        assertTrue(svg.contains("<rect width="))
        assertTrue(svg.contains("<path d="))
        assertFalse(svg.contains("<script"))
        assertFalse(svg.contains("<image"))
        assertFalse(svg.contains("href="))
    }

    @Test
    fun aCustomAriaLabelDescribesASelfOrderQr() {
        val svg = QrSvg.forContent("https://shop.example/order", ariaLabel = "Self-order QR code")
        assertTrue(svg.contains("aria-label=\"Self-order QR code\""))
        assertFalse(svg.contains("PromptPay QR code"))
        assertFalse(svg.contains("<script"))
        assertFalse(svg.contains("href="))
    }

    @Test
    fun theQrMatrixDecodesToTheOriginalContent() {
        val payload = "PowerPOS receipt QR test 0123456789"
        val decoded = QRCodeReader().decode(
            BinaryBitmap(GlobalHistogramBinarizer(MatrixLuminanceSource(QrSvg.matrix(payload)))),
            mapOf(DecodeHintType.PURE_BARCODE to true),
        )
        assertEquals(payload, decoded.text)
    }

    @Test
    fun aPromptPayPayloadSurvivesTheQrRoundTrip() {
        val payload = PromptPay.buildPayload("0812345678", 148.73)!!
        val decoded = QRCodeReader().decode(
            BinaryBitmap(GlobalHistogramBinarizer(MatrixLuminanceSource(QrSvg.matrix(payload)))),
            mapOf(DecodeHintType.PURE_BARCODE to true),
        )
        assertEquals(payload, decoded.text)
        assertTrue(decoded.text.contains("5406148.73"))
    }

    @Test
    fun aSelfOrderUrlSurvivesTheQrRoundTrip() {
        val payload = SelfOrderLink.normalize(
            "https://shop.example/PowerPOS/self-order.php?t=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
        )
        val decoded = QRCodeReader().decode(
            BinaryBitmap(GlobalHistogramBinarizer(MatrixLuminanceSource(QrSvg.matrix(payload)))),
            mapOf(DecodeHintType.PURE_BARCODE to true),
        )
        assertEquals(payload, decoded.text)
    }

    private class MatrixLuminanceSource(private val matrix: BitMatrix) : LuminanceSource(matrix.width, matrix.height) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val output = if (row != null && row.size >= width) row else ByteArray(width)
            for (x in 0 until width) output[x] = if (matrix.get(x, y)) 0 else 0xFF.toByte()
            return output
        }

        override fun getMatrix(): ByteArray {
            val output = ByteArray(width * height)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    output[y * width + x] = if (matrix.get(x, y)) 0 else 0xFF.toByte()
                }
            }
            return output
        }
    }
}
