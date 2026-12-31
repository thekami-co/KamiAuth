package com.auth.thekami.migration

import java.security.MessageDigest
import java.util.Base64

/** Ordered chunking of an ordinary transfer document. The digest detects corruption, not authenticity. */
internal object KamiQrTransfer {
    const val Prefix = "kamiauth-transfer:1:"
    private const val Chunk = 600
    private const val MaxFrames = 1_024

    data class Message(val text: String, val accounts: Int)
    data class Progress(val received: Int, val total: Int, val message: Message? = null)

    fun frames(text: String, accounts: Int): List<String> {
        require(accounts in 1..2_000)
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..Chunk * MaxFrames)
        val digest = digest(bytes)
        val count = (bytes.size + Chunk - 1) / Chunk
        return List(count) { index ->
            val offset = index * Chunk
            val payload = bytes.copyOfRange(offset, minOf(bytes.size, offset + Chunk))
            "$Prefix$digest:$count:$accounts:$index:${Base64.getUrlEncoder().withoutPadding().encodeToString(payload)}"
        }
    }

    class Collector {
        private data class Header(val digest: String, val frames: Int, val accounts: Int)
        private var active: Header? = null
        private val chunks = mutableMapOf<Int, ByteArray>()
        val inProgress get() = active != null

        fun snapshot() = Collector().also { copy ->
            copy.active = active
            chunks.forEach { (index, data) -> copy.chunks[index] = data.copyOf() }
        }

        fun alreadyReceived(raw: String): Boolean {
            val index = raw.removePrefix(Prefix).split(':', limit = 5).getOrNull(3)?.toIntOrNull() ?: return false
            return index in chunks
        }

        fun clear() { active = null; chunks.values.forEach { it.fill(0) }; chunks.clear() }

        fun accept(raw: String): Progress {
            require(raw.startsWith(Prefix) && raw.length <= 1_024)
            val fields = raw.removePrefix(Prefix).split(':', limit = 5)
            require(fields.size == 5 && fields[0].matches(Regex("[a-f0-9]{64}")))
            val header = Header(fields[0], fields[1].toInt(), fields[2].toInt())
            val index = fields[3].toInt()
            require(header.frames in 1..MaxFrames && header.accounts in 1..2_000 && index in 0 until header.frames)
            require(active == null || active == header) { "Different QR transfer; reset the scanner first" }
            val data = Base64.getUrlDecoder().decode(fields[4])
            require(data.size in 1..Chunk && (index == header.frames - 1 || data.size == Chunk))
            val previous = chunks[index]
            require(previous == null || previous.contentEquals(data))
            if (previous == null) chunks[index] = data
            active = header
            if (chunks.size != header.frames) return Progress(chunks.size, header.frames)
            val bytes = ByteArray(chunks.values.sumOf { it.size })
            var offset = 0
            repeat(header.frames) { i -> val part = chunks.getValue(i); part.copyInto(bytes, offset); offset += part.size }
            return try {
                require(digest(bytes) == header.digest)
                Progress(header.frames, header.frames, Message(bytes.decodeToString(throwOnInvalidSequence = true), header.accounts))
            } finally { bytes.fill(0); clear() }
        }
    }

    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
