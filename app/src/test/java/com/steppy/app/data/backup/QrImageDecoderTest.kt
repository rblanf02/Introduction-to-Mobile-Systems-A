package com.steppy.app.platform.backup

import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrImageDecoderTest {

    /** About the size of a real transfer code (SQ1, 13 fields). */
    private val payload: String =
        "SQ1|2026-12-14|Test user|SLOTH|MOVE_MORE|SOMEWHAT_ACTIVE|6000|4321|12|850|c1,c3|c2|" +
            "a1b2c3d4".repeat(6)

    private val black: Int = 0xFF000000.toInt()
    private val white: Int = 0xFFFFFFFF.toInt()

    private fun qrMatrix(text: String): BitMatrix =
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 400, 400)

    @Test
    fun picture_roundTrip_givesTheSameText() {
        val matrix: BitMatrix = qrMatrix(payload)
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix.get(i % matrix.width, i / matrix.width)) black else white
        }

        assertEquals(payload, QrImageDecoder.decodePixels(pixels, matrix.width, matrix.height))
    }

    @Test
    fun cameraFrame_withRowPadding_givesTheSameText() {
        // Camera rows are often longer than the image width (rowStride > width)
        val matrix: BitMatrix = qrMatrix(payload)
        val rowStride: Int = matrix.width + 64
        val luminance = ByteArray(rowStride * matrix.height) { 0 }
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                luminance[y * rowStride + x] = if (matrix.get(x, y)) 0 else 255.toByte()
            }
        }

        assertEquals(
            payload,
            QrImageDecoder.decodeLuminance(luminance, rowStride, matrix.width, matrix.height)
        )
    }

    @Test
    fun pictureWithoutQrCode_givesNull() {
        val pixels = IntArray(200 * 200) { white }

        assertNull(QrImageDecoder.decodePixels(pixels, 200, 200))
    }
}
