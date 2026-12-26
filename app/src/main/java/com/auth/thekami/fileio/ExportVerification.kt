package com.auth.thekami.fileio

import java.io.InputStream

/** Bounded read-back; catches partial writes and providers which didn't truncate. */
internal fun InputStream.matchesExport(expected: ByteArray): Boolean {
    val buffer = ByteArray(8192)
    var offset = 0
    while (offset < expected.size) {
        val count = read(buffer, 0, minOf(buffer.size, expected.size - offset))
        if (count <= 0) return false
        for (i in 0 until count) if (buffer[i] != expected[offset + i]) return false
        offset += count
    }
    return read() == -1
}
