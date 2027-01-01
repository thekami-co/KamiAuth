package com.auth.thekami.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeGenerator {

    fun generate(content: String, sizePx: Int = 512): Bitmap? {
        return try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)

            val row = IntArray(sizePx)
            for (y in 0 until sizePx) {
                for (x in row.indices) {
                    row[x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
                }
                bitmap.setPixels(row, 0, sizePx, 0, y, sizePx, 1)
            }

            bitmap
        } catch (e: Exception) {
            null
        }
    }
}
