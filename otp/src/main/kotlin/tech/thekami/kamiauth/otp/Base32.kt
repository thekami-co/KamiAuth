package tech.thekami.kamiauth.otp

/**
 * RFC 4648 Base32 codec. This is a plain encoding, not cryptography — it
 * exists because otpauth secrets are always transported as Base32 text.
 */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun isValid(input: String): Boolean {
        val sanitized = sanitize(input)
        if (sanitized.isEmpty()) return false
        return sanitized.all { ALPHABET.indexOf(it) >= 0 }
    }

    /** Require a nonempty canonical byte encoding, while accepting unpadded display forms. */
    fun isValidSecret(input: String): Boolean {
        val normalized = input.trim().uppercase().replace(" ", "").replace("-", "")
        val unpadded = normalized.trimEnd('=')
        if (unpadded.isEmpty() || unpadded.any { it !in ALPHABET }) return false
        val bytes = decode(unpadded)
        return try {
            val canonical = encode(bytes)
            bytes.isNotEmpty() && (normalized == canonical || normalized == canonical.trimEnd('='))
        } finally { bytes.fill(0) }
    }

    fun decode(input: String): ByteArray {
        val sanitized = sanitize(input)
        if (sanitized.isEmpty()) return ByteArray(0)

        var buffer = 0L
        var bitsLeft = 0
        val output = ArrayList<Byte>(sanitized.length * 5 / 8 + 1)

        for (char in sanitized) {
            val value = ALPHABET.indexOf(char)
            require(value >= 0) { "Invalid Base32 character: $char" }
            buffer = (buffer shl 5) or value.toLong()
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                output.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return output.toByteArray()
    }

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""

        val output = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0L
        var bitsLeft = 0

        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toLong() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                bitsLeft -= 5
                output.append(ALPHABET[((buffer shr bitsLeft) and 0x1F).toInt()])
            }
        }

        if (bitsLeft > 0) {
            output.append(ALPHABET[((buffer shl (5 - bitsLeft)) and 0x1F).toInt()])
        }

        while (output.length % 8 != 0) {
            output.append('=')
        }

        return output.toString()
    }

    private fun sanitize(input: String): String =
        input.trim().uppercase().replace("=", "").replace(" ", "").replace("-", "")
}
