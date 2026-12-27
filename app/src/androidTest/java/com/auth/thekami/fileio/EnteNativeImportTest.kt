package com.auth.thekami.fileio

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpAuthUriParser
import tech.thekami.kamiauth.otp.OtpType

@RunWith(AndroidJUnit4::class)
class EnteNativeImportTest {
    @Test fun androidLibsodiumReadsKnownEnvelopeAndRejectsWrongPassword() {
        // Independently generated synthetic fixture; this exercises Android ABI loading.
        val envelope = """{"version":1,"kdfParams":{"memLimit":8388608,"opsLimit":2,"salt":"AAECAwQFBgcICQoLDA0ODw=="},
            "encryptionNonce":"9t+JrMqS7jQSIDtSTiqenKxbsi4hM/Ib",
            "encryptedData":"6M57NtVuRHX3v+zpQcqRfo9Nqc1rBFQykOWVjMx2zUXh/6oewHNhwSMe7BOGbBYpSR3SQ8zNETO6YyPnLqaCu6nMd0HCvE05naX6776xyDtv+/comILcTFAoqB01thtzVMt3j+Ix/wbXDPE6/w=="}"""
        val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
        runBlocking {
            withEnteWorker(InstrumentationRegistry.getInstrumentation().targetContext) { worker ->
                val decoded = codec.decryptVendor(BackupVendor.ENTE, envelope, "test".toCharArray(), worker)
                assertEquals(OtpAuthUri(OtpType.TOTP, "Demo", "Example", "MZXW6", OtpAlgorithm.SHA256, 8, 45), decoded.entries.single())
                assertThrows(AEADBadTagException::class.java) {
                    codec.decryptVendor(BackupVendor.ENTE, envelope, "wrong".toCharArray(), worker)
                }
            }
        }
    }
}
