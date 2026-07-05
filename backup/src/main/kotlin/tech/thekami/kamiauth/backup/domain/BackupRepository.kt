package tech.thekami.kamiauth.backup.domain

import tech.thekami.kamiauth.backup.domain.model.BackupEntry
import tech.thekami.kamiauth.backup.domain.model.RecoveryKey

interface BackupRepository {

    /**
     * First-time backup setup: generates a fresh salt, stores backup
     * metadata in Firestore, and returns the [RecoveryKey] the caller must
     * show the user exactly once. Fails with [BackupError.BackupAlreadyEnabled]
     * if metadata already exists for this account.
     */
    suspend fun enableBackup(): BackupResult<RecoveryKey>

    /** Encrypts and uploads/overwrites the given entries under the caller's uid. */
    suspend fun uploadEntries(entries: List<BackupEntry>, recoveryKey: RecoveryKey): BackupResult<Unit>

    /** Downloads and decrypts all entries backed up for the current uid. */
    suspend fun restoreEntries(recoveryKey: RecoveryKey): BackupResult<List<BackupEntry>>

    suspend fun deleteEntry(entryId: String): BackupResult<Unit>

    suspend fun isBackupEnabled(): BackupResult<Boolean>
}
