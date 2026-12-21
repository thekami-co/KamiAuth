package com.auth.thekami.fileio

import android.graphics.BitmapFactory
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.Base64

internal object EmbeddedQrReader {
    private const val MaxEncodedLength = 1_048_576
    private const val MaxDimension = 1024

    fun read(encoded: String): String? {
        if (encoded.length > MaxEncodedLength) return null
        val png = try { Base64.getDecoder().decode(encoded) } catch (_: IllegalArgumentException) { return null }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(png, 0, png.size, bounds)
        if (bounds.outMimeType != "image/png" || bounds.outWidth !in 1..MaxDimension || bounds.outHeight !in 1..MaxDimension) return null
        val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size) ?: return null
        return try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: ReaderException) { null }
        finally { bitmap.recycle(); png.fill(0) }
    }
}
