package com.auth.thekami.fileio

import com.auth.thekami.security.PasswordKdf
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Version 1: magic/version, 16-byte salt, 12-byte nonce, GCM ciphertext and 16-byte tag. */
internal object KamiBackup {
    private val magic = byteArrayOf(75, 65, 77, 73, 1)
    private const val HeaderBytes = 5 + 16 + 12
    const val MinBytes = HeaderBytes + 16
    const val MaxBytes = 4 * 1024 * 1024

    fun recognizes(bytes: ByteArray): Boolean = bytes.size >= 4 && (0..3).all { bytes[it] == magic[it] }

    fun encrypt(data: ByteArray, password: CharArray): ByteArray {
        require(password.size in 8..256 && data.size <= MaxBytes - HeaderBytes - 16)
        val randomness = ByteArray(28).also(SecureRandom()::nextBytes)
        val header = magic + randomness
        return header + crypt(Cipher.ENCRYPT_MODE, header, data, password)
    }

    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        require(password.size in 1..256 && data.size in MinBytes..MaxBytes && recognizes(data))
        require(data[4] == magic[4]) { "Unsupported .kami backup version" }
        return crypt(Cipher.DECRYPT_MODE, data.copyOf(HeaderBytes), data.copyOfRange(HeaderBytes, data.size), password)
    }

    private fun crypt(mode: Int, header: ByteArray, payload: ByteArray, password: CharArray): ByteArray {
        val key = PasswordKdf.derive(password, header.copyOfRange(5, 21))
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, header.copyOfRange(21, HeaderBytes)))
                updateAAD(header)
                doFinal(payload)
            }
        } finally { key.fill(0) }
    }
}
