package tech.thekami.kamiauth.backup.domain

import tech.thekami.kamiauth.backup.domain.model.RecoveryKey
import java.security.SecureRandom
import javax.inject.Inject

private const val KEY_BYTES = 32 // 256 bits of entropy

class RecoveryKeyGenerator @Inject constructor() {

    fun generate(): RecoveryKey {
        val bytes = ByteArray(KEY_BYTES)
        SecureRandom().nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        val grouped = hex.chunked(4).joinToString(" ")
        return RecoveryKey(grouped)
    }
}
