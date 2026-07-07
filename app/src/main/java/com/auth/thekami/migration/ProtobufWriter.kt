package com.auth.thekami.migration

import java.io.ByteArrayOutputStream

/**
 * Minimal hand-rolled protobuf wire-format writer, the encode-side
 * counterpart to [ProtobufReader]. Supports only what's needed to build a
 * Google Authenticator-compatible migration payload: varint and
 * length-delimited fields.
 */
class ProtobufWriter {
    private val buffer = ByteArrayOutputStream()

    fun writeTag(fieldNumber: Int, wireType: Int) {
        writeVarint(((fieldNumber shl 3) or wireType).toLong())
    }

    fun writeVarint(value: Long) {
        var v = value
        while (true) {
            if (v and 0x7F.inv().toLong() == 0L) {
                buffer.write(v.toInt())
                return
            } else {
                buffer.write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
        }
    }

    fun writeLengthDelimited(fieldNumber: Int, data: ByteArray) {
        writeTag(fieldNumber, 2)
        writeVarint(data.size.toLong())
        buffer.write(data)
    }

    fun writeVarintField(fieldNumber: Int, value: Long) {
        writeTag(fieldNumber, 0)
        writeVarint(value)
    }

    fun toByteArray(): ByteArray = buffer.toByteArray()
}
