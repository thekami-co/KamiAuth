package com.auth.thekami.fileio

import java.nio.CharBuffer
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.*
import org.bouncycastle.crypto.generators.SCrypt

/** Aegis vault v1: a password slot wraps a fresh, independent database key per file. */
internal object AegisBackup {
    private const val N = 32768
    private const val R = 8
    private const val P = 1
    private val random = SecureRandom()
    private fun randomBytes(size: Int) = ByteArray(size).also(random::nextBytes)
    private fun ByteArray.hex() = joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

    private fun seal(data: ByteArray, key: ByteArray): Pair<ByteArray, JsonObject> {
        val nonce = randomBytes(12)
        val sealed = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            doFinal(data)
        }
        val end = sealed.size - 16
        return sealed.copyOf(end) to buildJsonObject {
            put("nonce", nonce.hex())
            put("tag", sealed.copyOfRange(end, sealed.size).hex())
        }
    }

    fun encrypt(database: ByteArray, password: CharArray): ByteArray {
        require(password.size in 8..256 && database.size in 1..KamiBackup.MaxBytes)
        val salt = randomBytes(32)
        val buffer = Charsets.UTF_8.encode(CharBuffer.wrap(password))
        val pass = ByteArray(buffer.remaining()).also { buffer.get(it) }
        if (buffer.hasArray()) buffer.array().fill(0)
        val master = randomBytes(32)
        try {
            val wrapping = SCrypt.generate(pass, salt, N, R, P, 32)
            val (key, keyParams) = try { seal(master, wrapping) } finally { wrapping.fill(0) }
            val (db, params) = seal(database, master)
            val file = buildJsonObject {
                put("version", 1)
                putJsonObject("header") {
                    put("params", params)
                    putJsonArray("slots") {
                        addJsonObject {
                            put("type", 1); put("uuid", UUID.randomUUID().toString())
                            put("key", key.hex()); put("key_params", keyParams)
                            put("n", N); put("r", R); put("p", P)
                            put("salt", salt.hex()); put("repaired", true)
                        }
                    }
                }
                put("db", Base64.getEncoder().encodeToString(db))
            }.toString().encodeToByteArray()
            if (file.size > KamiBackup.MaxBytes) throw ImportFailure("Choose fewer accounts for this transfer.")
            return file
        } finally { master.fill(0); pass.fill(0) }
    }
}
