package tech.thekami.kamiauth.backup.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryKeyGeneratorTest {

    private val generator = RecoveryKeyGenerator()

    @Test
    fun generate_producesCorrectLengthAndFormat() {
        val key = generator.generate()
        val normalized = key.normalized()

        assertEquals(64, normalized.length)
        assertTrue(normalized.all { it.isDigit() || it in 'a'..'f' })
    }

    @Test
    fun generate_producesDifferentKeysEachTime() {
        val first = generator.generate()
        val second = generator.generate()
        assertNotEquals(first.normalized(), second.normalized())
    }
}
