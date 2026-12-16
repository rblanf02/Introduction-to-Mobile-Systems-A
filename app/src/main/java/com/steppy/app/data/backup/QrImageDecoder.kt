package com.steppy.app.platform.backup

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * Reads a QR code with ZXing, completely on the phone.
 * Replaces ML Kit, which added the INTERNET permission to send usage statistics to Google.
 * Pure Kotlin (no Android classes), so it is unit-tested on the JVM.
 */
object QrImageDecoder {

    private val CAMERA_HINTS: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)
    )

    /** A saved picture is read once, so it can take longer and look harder than a camera frame. */
    private val PICTURE_HINTS: Map<DecodeHintType, Any> = CAMERA_HINTS + (DecodeHintType.TRY_HARDER to true)

    /**
     * One camera frame (YUV_420_888): only the brightness plane (Y) is needed.
     *
     * @param luminance the bytes of the Y plane
     * @param rowStride bytes per row; can be larger than [width] because of padding
     * @return the QR code's text, or null when the frame has no readable QR code
     */
    fun decodeLuminance(luminance: ByteArray, rowStride: Int, width: Int, height: Int): String? {
        val source: LuminanceSource = PlanarYUVLuminanceSource(
            luminance, rowStride, height, 0, 0, width, height, false
        )
        return decode(source, CAMERA_HINTS)
    }

    /**
     * A picture, e.g. a screenshot of the transfer QR code.
     *
     * @param argbPixels one ARGB colour per pixel, row by row
     * @return the QR code's text, or null when the picture has no readable QR code
     */
    fun decodePixels(argbPixels: IntArray, width: Int, height: Int): String? {
        val source: LuminanceSource = RGBLuminanceSource(width, height, argbPixels)
        return decode(source, PICTURE_HINTS)
    }

    private fun decode(source: LuminanceSource, hints: Map<DecodeHintType, Any>): String? {
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        return try {
            QRCodeReader().decode(bitmap, hints).text
        } catch (e: ReaderException) {
            // Not found, or damaged beyond repair: the caller treats it as "no QR code"
            null
        }
    }
}
