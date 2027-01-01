package com.powerpos.mobile.domain

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Generates an inline, print-safe SVG QR code with no external resources. */
object QrSvg {
    fun matrix(content: String, margin: Int = 4): BitMatrix = QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            0,
            0,
            mapOf(
                EncodeHintType.MARGIN to margin,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            ),
        )

    fun forContent(content: String, margin: Int = 4, ariaLabel: String = "PromptPay QR code"): String {
        val matrix = matrix(content, margin)
        val width = matrix.width
        val height = matrix.height
        val path = StringBuilder()
        for (y in 0 until height) {
            var x = 0
            while (x < width) {
                if (!matrix.get(x, y)) {
                    x++
                    continue
                }
                val start = x
                while (x < width && matrix.get(x, y)) x++
                path.append('M').append(start).append(' ').append(y)
                    .append('h').append(x - start)
                    .append("v1h").append(-(x - start)).append('z')
            }
        }
        return "<svg class=\"receipt-qr-code\" xmlns=\"http://www.w3.org/2000/svg\" " +
            "viewBox=\"0 0 $width $height\" role=\"img\" aria-label=\"${ariaLabel.replace("\"", "&quot;")}\" " +
            "shape-rendering=\"crispEdges\"><rect width=\"$width\" height=\"$height\" fill=\"#fff\"/>" +
            "<path d=\"$path\" fill=\"#000\"/></svg>"
    }
}
