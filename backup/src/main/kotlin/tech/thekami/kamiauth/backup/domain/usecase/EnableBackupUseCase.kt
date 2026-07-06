package tech.thekami.kamiauth.backup.domain.usecase

import tech.thekami.kamiauth.backup.domain.BackupRepository
import tech.thekami.kamiauth.backup.domain.BackupResult
import javax.inject.Inject

class EnableBackupUseCase @Inject constructor(
    private val repository: BackupRepository
) {
    suspend operator fun invoke(): BackupResult<Unit> = repository.enableBackup()
}
