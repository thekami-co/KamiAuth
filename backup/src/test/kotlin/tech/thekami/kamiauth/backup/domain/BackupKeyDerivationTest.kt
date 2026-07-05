package tech.thekami.kamiauth.backup.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupKeyDerivationTest {

    private val derivation = BackupKeyDerivation()

    @Test
    fun deriveKey_isDeterministicForSameInputs() {
        val salt = derivation.generateSalt()
        val keyOne = derivation.deriveKey("test recovery key", salt, iterations = 10_000)
        val keyTwo = derivation.deriveKey("test recovery key", salt, iterations = 10_000)

        assertArrayEquals(keyOne.encoded, keyTwo.encoded)
    }

    @Test
    fun deriveKey_differsForDifferentSalts() {
        val saltOne = derivation.generateSalt()
        val saltTwo = derivation.generateSalt()

        val keyOne = derivation.deriveKey("test recovery key", saltOne, iterations = 10_000)
        val keyTwo = derivation.deriveKey("test recovery key", saltTwo, iterations = 10_000)

        assertFalse(keyOne.encoded.contentEquals(keyTwo.encoded))
    }

    @Test
    fun deriveKey_differsForDifferentRecoveryKeys() {
        val salt = derivation.generateSalt()
        val keyOne = derivation.deriveKey("recovery key one", salt, iterations = 10_000)
        val keyTwo = derivation.deriveKey("recovery key two", salt, iterations = 10_000)

        assertFalse(keyOne.encoded.contentEquals(keyTwo.encoded))
    }
}
