package com.auth.thekami.fileio

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.auth.thekami.qr.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class EmbeddedQrReaderTest {
    @Test fun decodesAnEmbeddedPngAndRejectsMalformedInput() {
        val uri = "otpauth://totp/Example:Test?secret=MZXW6&digits=8&period=45"
        val bitmap = requireNotNull(QrCodeGenerator.generate(uri))
        val png = ByteArrayOutputStream()
        try {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)
        } finally {
            bitmap.recycle()
        }
        assertEquals(uri, EmbeddedQrReader.read(Base64.getEncoder().encodeToString(png.toByteArray())))
        assertNull(EmbeddedQrReader.read("not a valid image"))
    }
}
