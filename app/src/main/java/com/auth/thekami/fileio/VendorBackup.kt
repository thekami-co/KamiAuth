package com.auth.thekami.fileio

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLong
import kotlinx.serialization.json.*
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.generators.SCrypt
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.CharBuffer
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class BackupVendor(val label: String) { TWO_FAS("2FAS"), ENTE("Ente Auth"), AEGIS("Aegis"), PROTON("Proton Authenticator") }

/** Bind only the stable libsodium ABI needed for Ente v1. The stream state is opaque. */
internal interface SodiumApi : Library {
    fun sodium_init(): Int
    fun crypto_pwhash_alg_argon2id13(): Int
    fun crypto_pwhash(key: ByteArray, length: Long, password: ByteArray, passLength: Long,
                      salt: ByteArray, ops: Long, memory: NativeLong, algorithm: Int): Int
    fun crypto_secretstream_xchacha20poly1305_statebytes(): NativeLong
    fun crypto_secretstream_xchacha20poly1305_init_pull(state: ByteArray, header: ByteArray, key: ByteArray): Int
    fun crypto_secretstream_xchacha20poly1305_pull(state: ByteArray, plain: ByteArray, size: LongArray, tag: ByteArray,
        ciphertext: ByteArray, length: Long, aad: ByteArray?, aadLength: Long): Int
    fun crypto_secretstream_xchacha20poly1305_tag_message(): Byte
    fun crypto_secretstream_xchacha20poly1305_tag_final(): Byte
}

internal fun interface EnteKdf {
    fun derive(password: ByteArray, salt: ByteArray, memory: Long, operations: Long, key: ByteArray)
}

/** Vendor KDFs are bounded before allocating memory; no keys or source text are logged. */
internal object VendorBackup {
    private val sodium by lazy { Native.load("sodium", SodiumApi::class.java).also { check(it.sodium_init() >= 0) } }

    private data class EnteParameters(val memory: Long, val operations: Long)

    private fun enteParameters(root: JsonObject): EnteParameters {
        val params = root.obj("kdfParams")
        val memory = params.long("memLimit")
        val ops = params.long("opsLimit")
        EnteKdfLimits.validate(memory, ops)
        return EnteParameters(memory, ops)
    }

    fun validateEnteParameters(root: JsonObject) { enteParameters(root) }

    @Synchronized
    fun deriveEnteKey(pass: ByteArray, salt: ByteArray, memory: Long, ops: Long, key: ByteArray): Boolean {
        EnteKdfLimits.validate(memory, ops)
        require(salt.size == 16 && key.size == 32)
        val lib = sodium
        return lib.crypto_pwhash(key, key.size.toLong(), pass, pass.size.toLong(), salt, ops,
            NativeLong(memory), lib.crypto_pwhash_alg_argon2id13()) == 0
    }

    fun ente(root: JsonObject, password: CharArray, worker: EnteKdf?): ByteArray {
        val (memory, ops) = enteParameters(root)
        val salt = root.obj("kdfParams").base64("salt", 16..16)
        val header = root.base64("encryptionNonce", 24..24)
        val ciphertext = root.base64("encryptedData", 17..KamiBackup.MaxBytes)
        if (worker == null) EnteKdfLimits.requireBudget(memory, EnteKdfLimits.DefaultBudget)
        val key = ByteArray(32)
        val lib = try { sodium } catch (_: LinkageError) {
            throw ImportFailure("Encrypted Ente import is unavailable on this device. TXT import still works.")
        }
        val state = ByteArray(lib.crypto_secretstream_xchacha20poly1305_statebytes().toInt())
        val pass = passwordBytes(password)
        try {
            if (worker != null) {
                worker.derive(pass, salt, memory, ops, key)
            } else if (!deriveEnteKey(pass, salt, memory, ops, key)) {
                EnteKdfLimits.allocationFailure(memory)
            }
            val plain = ByteArray(ciphertext.size - 17)
            check(lib.crypto_secretstream_xchacha20poly1305_init_pull(state, header, key) == 0)
            val tag = ByteArray(1)
            val size = LongArray(1)
            if (lib.crypto_secretstream_xchacha20poly1305_pull(state, plain, size, tag, ciphertext,
                    ciphertext.size.toLong(), null, 0) != 0 || size[0] != plain.size.toLong() ||
                (tag[0] != lib.crypto_secretstream_xchacha20poly1305_tag_message() &&
                    tag[0] != lib.crypto_secretstream_xchacha20poly1305_tag_final())) {
                plain.fill(0)
                throw AEADBadTagException()
            }
            return plain
        } finally {
            key.fill(0); pass.fill(0)
            state.fill(0)
        }
    }

    fun aegis(root: JsonObject, password: CharArray): ByteArray {
        val header = root.obj("header")
        val slots = (header["slots"] as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?.filter { (it["type"] as? JsonPrimitive)?.intOrNull == 1 }.orEmpty()
        if (slots.isEmpty() || slots.size > 4) throw ImportFailure("No supported Aegis password slots")
        val encrypted = root.base64("db", 1..KamiBackup.MaxBytes)
        val pass = passwordBytes(password)
        try {
            for (slot in slots) {
                val n = slot.int("n"); val r = slot.int("r"); val p = slot.int("p")
                if (n !in 2..262144 || n and (n - 1) != 0 || r !in 1..32 || p !in 1..16 ||
                    128L * n * r > 64L * 1024 * 1024 || n.toLong() * r * p > 1024 * 1024) {
                    throw ImportFailure("This Aegis password slot exceeds the on-device KDF limit")
                }
                val salt = slot.hex("salt", 32)
                val key = SCrypt.generate(pass, salt, n, r, p, 32)
                val master = try { gcm(key, slot.hex("key", 32), slot.obj("key_params")) }
                catch (_: AEADBadTagException) { continue }
                finally { key.fill(0) }
                return try { gcm(master, encrypted, header.obj("params")) } finally { master.fill(0) }
            }
            throw AEADBadTagException()
        } finally { pass.fill(0) }
    }

    fun proton(root: JsonObject, password: CharArray): ByteArray {
        val salt = root.base64("salt", 16..64)
        val content = root.base64("content", 28..KamiBackup.MaxBytes)
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(2).withParallelism(1).withMemoryAsKB(19 * 1024).withSalt(salt).build()
        val key = ByteArray(32)
        val pass = passwordBytes(password)
        return try {
            Argon2BytesGenerator().apply { init(params) }.generateBytes(pass, key)
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, content.copyOf(12)))
                updateAAD("proton.authenticator.export.v1".toByteArray(Charsets.UTF_8))
                doFinal(content, 12, content.size - 12)
            }
        } finally { pass.fill(0); key.fill(0) }
    }

    private fun gcm(key: ByteArray, encrypted: ByteArray, params: JsonObject): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, params.hex("nonce", 12)))
        doFinal(encrypted + params.hex("tag", 16))
    }

    private fun passwordBytes(password: CharArray): ByteArray {
        val buffer = Charsets.UTF_8.encode(CharBuffer.wrap(password))
        return ByteArray(buffer.remaining()).also { buffer.get(it); if (buffer.hasArray()) buffer.array().fill(0) }
    }

    private fun JsonObject.obj(key: String) = this[key] as? JsonObject ?: throw ImportFailure("Missing or invalid $key")
    private fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        ?: throw ImportFailure("Missing or invalid $key")
    private fun JsonObject.long(key: String) = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
        ?: throw ImportFailure("Missing or invalid $key")
    private fun JsonObject.string(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: throw ImportFailure("Missing or invalid $key")
    private fun JsonObject.base64(key: String, sizes: IntRange): ByteArray = try {
        Base64.getDecoder().decode(string(key)).also { require(it.size in sizes) }
    } catch (_: IllegalArgumentException) { throw ImportFailure("Invalid $key") }
    private fun JsonObject.hex(key: String, size: Int): ByteArray {
        val text = string(key)
        if (text.length != size * 2 || text.any { it.digitToIntOrNull(16) == null }) throw ImportFailure("Invalid $key")
        return ByteArray(size) { index -> text.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
    }
}
