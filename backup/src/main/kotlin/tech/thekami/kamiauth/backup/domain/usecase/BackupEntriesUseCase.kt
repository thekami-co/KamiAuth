package tech.thekami.kamiauth.backup.domain.usecase

import tech.thekami.kamiauth.backup.domain.BackupRepository
import tech.thekami.kamiauth.backup.domain.BackupResult
import tech.thekami.kamiauth.backup.domain.model.BackupEntry
import javax.inject.Inject

class BackupEntriesUseCase @Inject constructor(
    private val repository: BackupRepository
) {
    suspend operator fun invoke(entries: List<BackupEntry>): BackupResult<Unit> =
        repository.uploadEntries(entries)
}
