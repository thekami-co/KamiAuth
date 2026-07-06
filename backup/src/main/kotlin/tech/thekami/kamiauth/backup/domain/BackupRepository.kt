package tech.thekami.kamiauth.backup.domain

import tech.thekami.kamiauth.backup.domain.model.BackupEntry

interface BackupRepository {

    /**
     * First-time backup setup: stores backup metadata (salt) in Firestore
     * under the caller's uid. The encryption key is always derived from the
     * signed-in user's Firebase uid, so backup/restore requires no secret
     * the user must remember — only being signed into the correct account.
     * Fails with [BackupError.BackupAlreadyEnabled] if metadata already
     * exists for this account.
     */
    suspend fun enableBackup(): BackupResult<Unit>

    /** Encrypts and uploads/overwrites the given entries under the caller's uid. */
    suspend fun uploadEntries(entries: List<BackupEntry>): BackupResult<Unit>

    /** Downloads and decrypts all entries backed up for the current uid. */
    suspend fun restoreEntries(): BackupResult<List<BackupEntry>>

    suspend fun deleteEntry(entryId: String): BackupResult<Unit>

    suspend fun isBackupEnabled(): BackupResult<Boolean>
}
