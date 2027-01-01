package tech.thekami.kamiauth.storage

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import tech.thekami.kamiauth.core.crypto.AesGcmCipher
import tech.thekami.kamiauth.core.crypto.CryptoResult
import tech.thekami.kamiauth.core.crypto.KeystoreManager
import tech.thekami.kamiauth.otp.*
import tech.thekami.kamiauth.storage.data.OtpAccountRepositoryImpl
import tech.thekami.kamiauth.storage.data.local.KamiAuthDatabase
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.SelectionChange
import tech.thekami.kamiauth.storage.domain.StorageError
import tech.thekami.kamiauth.storage.domain.TrashRetentionMillis
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class VaultMigrationTest {
    @Test fun onlyHomeCanReceiveAnEarlyPageAndItRespectsPinnedOrder() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, KamiAuthDatabase::class.java).build()
        try {
            val vault = OtpAccountRepositoryImpl(db, db.otpAccountDao(), AesGcmCipher(KeystoreManager()), OtpAuthUriBuilder(), OtpAuthUriParser())
            val saved = List(9) { i ->
                val otp = OtpAuthUri(OtpType.TOTP, "fixture-$i", "Example", "MZXW6")
                (vault.addAccount(otp) as StorageResult.Success).value
            }
            vault.setPinned(saved.last().id, true)
            val pages = kotlinx.coroutines.withTimeout(10_000L) { vault.observeHome().take(2).toList() }
            val backup = vault.observeVault().first()
            assertEquals(saved.size, backup.accounts.size)
            assertTrue(pages.first().partial)
            assertEquals(saved.last().id, pages.first().vault.accounts.first().id)
            assertEquals(backup.accounts.take(6), pages.first().vault.accounts)
            assertFalse(pages.last().partial)
            assertEquals(backup, pages.last().vault)
        } finally { db.close() }
    }

    @Test fun metadataMergeDoesNotRollBackAnAdvancedCounter() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, KamiAuthDatabase::class.java).build()
        try {
            val vault = OtpAccountRepositoryImpl(db, db.otpAccountDao(), AesGcmCipher(KeystoreManager()), OtpAuthUriBuilder(), OtpAuthUriParser())
            val otp = OtpAuthUri(OtpType.HOTP, "demo", "Example", "MZXW6", counter = 9)
            val account = (vault.addAccount(otp, AccountDetails("old")) as StorageResult.Success).value
            assertTrue(vault.advanceCounter(account.id) is StorageResult.Success)
            val input = tech.thekami.kamiauth.storage.domain.ImportAccount(otp, AccountDetails("new"), account.id)
            assertTrue(vault.importAccounts(listOf(input)) is StorageResult.Success)
            val result = vault.observeAccounts().first().single()
            assertEquals(10L, result.otpAuthUri.counter)
            assertEquals("old\n\nnew", result.details.notes)
            assertTrue(vault.importAccounts(listOf(input.copy(entry = otp.copy(accountName = "different")))) is StorageResult.Failure)
        } finally { db.close() }
    }

    @Test fun bulkChangesAreAtomicAndPreserveProvisioningData() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, KamiAuthDatabase::class.java).build()
        try {
            val vault = OtpAccountRepositoryImpl(db, db.otpAccountDao(), AesGcmCipher(KeystoreManager()), OtpAuthUriBuilder(), OtpAuthUriParser())
            val entry = OtpAuthUri(OtpType.TOTP, "One", "Fixture", "MZXW6")
            val a = (vault.addAccount(entry, AccountDetails("example", logoDomain = "example.com")) as StorageResult.Success).value
            val b = (vault.addAccount(entry.copy(accountName = "Two"), AccountDetails(tags = List(20) { "tag$it" })) as StorageResult.Success).value
            val ids = setOf(a.id, b.id)
            assertTrue(vault.changeSelection(ids, SelectionChange.AddTag("new")) is StorageResult.Failure)
            assertEquals(emptyList<String>(), vault.observeAccounts().first().first().details.tags)
            assertTrue(vault.changeSelection(ids, SelectionChange.AddTag("tag1")) is StorageResult.Success)
            val after = vault.observeAccounts().first().first()
            assertEquals(AccountDetails("example", listOf("tag1"), "example.com"), after.details)
            assertEquals(entry, after.otpAuthUri)
            assertTrue(vault.changeSelection(ids, SelectionChange.Pin(true)) is StorageResult.Success)
            assertTrue(vault.observeAccounts().first().all { it.pinned })
            assertTrue(vault.changeSelection(ids + "missing", SelectionChange.Trash) is StorageResult.Failure)
            assertEquals(2, vault.accountCount())
            assertTrue(vault.changeSelection(ids, SelectionChange.Trash) is StorageResult.Success)
            assertEquals(ids, vault.observeTrash().first().map { it.id }.toSet())
        } finally { db.close() }
    }

    @Test fun customOrderOnlyChangesPositionsAndRejectsStaleOrInvalidLists() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, KamiAuthDatabase::class.java).build()
        try {
            val dao = db.otpAccountDao()
            val vault = OtpAccountRepositoryImpl(db, dao, AesGcmCipher(KeystoreManager()), OtpAuthUriBuilder(), OtpAuthUriParser())
            val ids = listOf("A", "B", "C").map { name ->
                val otp = OtpAuthUri(OtpType.TOTP, name, "Fixture", "MZXW6")
                (vault.addAccount(otp) as StorageResult.Success).value.id
            }
            val before = dao.all().associateBy { it.id }
            val reversed = ids.reversed()
            assertTrue(vault.saveOrder(ids, reversed) { throw java.io.IOException("fixture: preference write failed") } is StorageResult.Failure)
            assertEquals(ids, dao.all().map { it.id })
            assertTrue(vault.saveOrder(ids, reversed) is StorageResult.Success)
            assertTrue(vault.saveOrder(ids, ids) is StorageResult.Failure)
            assertTrue(vault.saveOrder(reversed, listOf(ids[0], ids[0], ids[1])) is StorageResult.Failure)
            assertEquals(reversed, dao.all().map { it.id })
            dao.all().forEach { assertArrayEquals(before.getValue(it.id).encryptedPayload, it.encryptedPayload) }
            assertTrue(vault.setPinned(reversed.first(), true) is StorageResult.Success)
            assertTrue(vault.saveOrder(reversed, ids) is StorageResult.Failure)
            assertEquals(reversed, dao.all().map { it.id })
        } finally { db.close() }
    }

    @Test fun upgradesEncryptedV1AndPreservesMetadataThroughTrash() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name).also { it.parentFile?.mkdirs() }
        val cipher = AesGcmCipher(KeystoreManager())
        val builder = OtpAuthUriBuilder()
        val entry = OtpAuthUri(OtpType.HOTP, "Fixture", "Example", "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
        val encrypted = (cipher.encrypt(builder.build(entry).toByteArray()) as CryptoResult.Success).value
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
                db.execSQL("CREATE TABLE otp_accounts (id TEXT NOT NULL PRIMARY KEY, encryptedPayload BLOB NOT NULL, displayOrder INTEGER NOT NULL, createdAt INTEGER NOT NULL, pinned INTEGER NOT NULL)")
                db.execSQL("INSERT INTO otp_accounts VALUES (?, ?, ?, ?, ?)", arrayOf("legacy", encrypted, 9, 123L, 1))
                db.version = 1
            }
            val db = Room.databaseBuilder(context, KamiAuthDatabase::class.java, name)
                .addMigrations(KamiAuthDatabase.Migration1To2).build()
            try {
                    val dao = db.otpAccountDao()
                    val vault = OtpAccountRepositoryImpl(db, dao, cipher, builder, OtpAuthUriParser())
                    val raw = dao.all().single()
                    assertArrayEquals(encrypted, raw.encryptedPayload)
                    assertEquals(9, raw.displayOrder)
                    assertEquals(123L, raw.createdAt)
                    assertTrue(raw.pinned)
                    assertEquals(0L, raw.usageCount)
                    assertNull(raw.deletedAt)
                    assertEquals(entry, vault.observeAccounts().first().single().otpAuthUri)
                    val details = AccountDetails("private note", listOf("work"))
                    assertTrue(vault.updateAccount("legacy", entry, details) is StorageResult.Success)
                    assertTrue(vault.recordCopy("legacy") is StorageResult.Success)
                    assertTrue(vault.advanceCounter("legacy") is StorageResult.Success)
                    assertTrue(vault.deleteAccount("legacy") is StorageResult.Success)
                    assertEquals(0, vault.accountCount())
                    assertEquals("Fixture", vault.observeTrash().first().single().name)
                    val duplicate = (vault.addAccount(entry) as StorageResult.Success).value
                    assertEquals(StorageError.DuplicateAccount, (vault.restoreAccount("legacy") as StorageResult.Failure).error)
                    assertTrue(vault.deleteAccount(duplicate.id) is StorageResult.Success)
                    assertTrue(vault.eraseAccount(duplicate.id) is StorageResult.Success)
                    assertTrue(vault.restoreAccount("legacy") is StorageResult.Success)
                    val restored = vault.observeAccounts().first().single()
                    assertEquals("legacy", restored.id)
                    assertEquals(details, restored.details)
                    assertEquals(1L, restored.usageCount)
                    assertEquals(1L, restored.otpAuthUri.counter)
                    assertEquals(0, dao.erase("legacy"))
                    dao.trash("legacy", System.currentTimeMillis() - TrashRetentionMillis - 1)
                    assertTrue(vault.purgeExpiredTrash() is StorageResult.Success)
                    assertTrue(vault.observeTrash().first().isEmpty())
                    assertEquals(0, dao.erase("legacy"))
            } finally { db.close() }
        } finally { context.deleteDatabase(name) }
    }
}
