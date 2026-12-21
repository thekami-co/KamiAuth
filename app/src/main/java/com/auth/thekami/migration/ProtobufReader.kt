package com.auth.thekami.migration

/**
 * Minimal hand-rolled protobuf wire-format reader — just enough to parse
 * Google Authenticator's migration payload without pulling in the full
 * protobuf-gradle-plugin/.proto compilation toolchain. Supports only the
 * wire types actually used by that payload: varint, length-delimited.
 */
class ProtobufReader(private val bytes: ByteArray) {
    private var pos = 0

    fun hasNext(): Boolean = pos < bytes.size

    private fun readByte(): Int {
        require(pos < bytes.size)
        val b = bytes[pos].toInt() and 0xFF
        pos++
        return b
    }

    fun readVarint(): Long {
        var result = 0L
        var shift = 0
        while (shift < 64) {
            val b = readByte()
            require(shift < 63 || b <= 1)
            result = result or ((b.toLong() and 0x7F) shl shift)
            if (b and 0x80 == 0) return result
            shift += 7
        }
        throw IllegalArgumentException("Invalid varint")
    }

    /** Returns (fieldNumber, wireType) for the next tag. */
    fun readTag(): Pair<Int, Int> {
        val tag = readVarint()
        val fieldNumber = (tag shr 3).toInt()
        val wireType = (tag and 0x7).toInt()
        return fieldNumber to wireType
    }

    fun readLengthDelimited(): ByteArray {
        val size = readVarint()
        require(size in 0..(bytes.size - pos).toLong())
        val length = size.toInt()
        val slice = bytes.copyOfRange(pos, pos + length)
        pos += length
        return slice
    }

    fun skipField(wireType: Int) {
        when (wireType) {
            0 -> readVarint()
            2 -> readLengthDelimited()
            else -> throw IllegalArgumentException("Unsupported wire type: $wireType")
        }
    }
}
