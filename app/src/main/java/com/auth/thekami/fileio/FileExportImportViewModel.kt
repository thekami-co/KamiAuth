package com.auth.thekami.fileio

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Process
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.migration.GoogleAuthMigrationParser
import com.auth.thekami.migration.KamiQrTransfer
import com.auth.thekami.settings.AppSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.thekami.kamiauth.storage.domain.ImportWrite
import tech.thekami.kamiauth.storage.domain.ImportAccount
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageResult
import java.io.ByteArrayOutputStream
import javax.inject.Inject

data class TransferState(
    val chooseDestination: Boolean = false,
    val busy: Boolean = false,
    val preview: ImportReview? = null,
    val passwordFormat: String? = null,
    val progress: String? = null,
    val message: String? = null,
    val error: Boolean = false
)

@HiltViewModel
class FileExportImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val codec: AccountFileCodec,
    private val storage: OtpAccountRepository,
    private val settings: AppSettingsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(TransferState())
    val state = _state.asStateFlow()
    private val frames = KamiQrTransfer.Collector()
    private sealed interface EncryptedInput {
        data class Kami(val bytes: ByteArray) : EncryptedInput
        data class AndOtp(val bytes: ByteArray, val legacy: Boolean) : EncryptedInput
        data class External(val vendor: BackupVendor, val envelope: String) : EncryptedInput
    }
    private var encrypted: EncryptedInput? = null
    // Only encrypted bytes survive the trip to the document picker, never a password.
    private var pendingBackup: ByteArray? = null

    fun reset() {
        if (_state.value.busy) return
        clearEncrypted()
        frames.clear()
        _state.value = TransferState()
    }

    fun scan(raw: String) {
        if (_state.value.preview != null || _state.value.passwordFormat != null) return
        runTransfer("Couldn't read that QR code") {
            if (_state.value.progress != null && !raw.startsWith(KamiQrTransfer.Prefix)) {
                throw ImportFailure("Finish this QR transfer or reset it before scanning a different code.")
            }
            val decoded = withContext(Dispatchers.Default) {
                when {
                    raw.startsWith(KamiQrTransfer.Prefix) -> {
                        val progress = frames.accept(raw)
                        val complete = progress.message
                        if (complete == null) {
                            _state.update { it.copy(progress = "Received ${progress.received} of ${progress.total} frames") }
                            null
                        } else codec.decode(complete.text).also {
                            if (it.entries.size != complete.accounts || it.skipped != 0) throw ImportFailure("QR account count doesn't match")
                        }
                    }
                    GoogleAuthMigrationParser.canParse(raw) -> {
                        val entries = GoogleAuthMigrationParser.parseRows(raw)
                        if (entries.isEmpty()) throw ImportFailure("No supported accounts in this Google transfer QR")
                        DecodedAccounts("Google Authenticator QR (one batch)", entries.mapIndexed { index, entry ->
                            val source = "Entry ${index + 1}"
                            if (entry == null) ImportRow(source, null, null, "Invalid or unsupported Google OTP fields")
                            else codec.prepared(source, entry)
                        })
                    }
                    raw.startsWith("otpauth://", ignoreCase = true) -> codec.decode(raw)
                    else -> throw ImportFailure("This is not a supported account QR code")
                }
            }
            if (decoded != null) prepare(decoded)
        }
    }

    fun open(uri: Uri, andOtpLegacy: Boolean? = null) = runTransfer("Couldn't read the selected file") {
        clearEncrypted()
        val bytes = withContext(Dispatchers.IO) { readBounded(uri) }
        if (andOtpLegacy != null) {
            encrypted = EncryptedInput.AndOtp(bytes, andOtpLegacy)
            _state.update { it.copy(passwordFormat = if (andOtpLegacy) "Legacy andOTP" else "andOTP") }
        } else if (KamiBackup.recognizes(bytes)) {
            if (bytes.size < KamiBackup.MinBytes) {
                bytes.fill(0)
                throw ImportFailure("This .kami backup is incomplete. Choose another copy.")
            }
            if (bytes.size >= 5 && bytes[4] != 1.toByte()) throw ImportFailure("Unsupported .kami backup version")
            encrypted = EncryptedInput.Kami(bytes)
            _state.update { it.copy(passwordFormat = ".kami") }
        } else {
            try {
                val decoded = withContext(Dispatchers.Default) {
                    val text = bytes.decodeToString(throwOnInvalidSequence = true)
                    if (EnteHtmlExport.recognizes(text)) EnteHtmlExport.decode(text, EmbeddedQrReader::read, codec::qrRow)
                    else codec.decode(text)
                }
                prepare(decoded)
            }
            catch (e: BackupPasswordRequired) {
                encrypted = EncryptedInput.External(e.vendor, e.envelope)
                _state.update { it.copy(passwordFormat = e.vendor.label) }
            }
            finally { bytes.fill(0) }
        }
    }

    fun decrypt(password: String) = runTransfer("Wrong backup password or damaged backup") {
        val input = encrypted ?: return@runTransfer
        val decoded = withContext(Dispatchers.Default) {
            val chars = password.toCharArray()
            try {
                when (input) {
                    is EncryptedInput.Kami -> {
                        val plain = KamiBackup.decrypt(input.bytes, chars)
                        try { codec.decode(plain.decodeToString(throwOnInvalidSequence = true)).copy(format = "Encrypted .kami backup") }
                        finally { plain.fill(0) }
                    }
                    is EncryptedInput.External -> codec.decryptVendor(input.vendor, input.envelope, chars, ::enteMemoryBudget)
                    is EncryptedInput.AndOtp -> {
                        val plain = AndOtpBackup.decrypt(input.bytes, chars, input.legacy)
                        try { codec.decode(plain.decodeToString(throwOnInvalidSequence = true)).copy(format = "Encrypted andOTP") }
                        finally { plain.fill(0) }
                    }
                }
            } finally { chars.fill('\u0000') }
        }
        prepare(decoded)
        clearEncrypted()
    }

    private fun enteMemoryBudget(): Long {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return 0
        val memory = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        return EnteKdfLimits.androidBudget(memory.totalMem, memory.availMem, memory.threshold,
            memory.lowMemory, manager.isLowRamDevice, Process.is64Bit())
    }

    private suspend fun prepare(decoded: DecodedAccounts) {
        val vault = storage.observeVault().first()
        val preview = withContext(Dispatchers.Default) {
            val review = ImportReview.prepare(decoded, vault.accounts.map { it.otpAuthUri })
            if (vault.unreadableCount > 0) review.failed("The vault contains unreadable accounts. No entries were saved.") else review
        }
        _state.update { it.copy(preview = preview, passwordFormat = null, progress = null) }
    }

    fun confirm() = runTransfer("Couldn't save the imported accounts") {
        val preview = _state.value.preview ?: return@runTransfer
        if (preview.completed) return@runTransfer
        val pending = preview.rows.filter { it.status == ImportStatus.READY }
            .map { ImportAccount(checkNotNull(it.row.account), it.row.details) }
        if (pending.isEmpty()) return@runTransfer
        when (val result = storage.importAccounts(pending)) {
            is StorageResult.Failure -> _state.update {
                it.copy(preview = preview.failed(result.error.message), error = true, message = "No accounts were saved")
            }
            is StorageResult.Success -> _state.update {
                val finished = preview.finish(result.value.map { outcome -> outcome == ImportWrite.IMPORTED })
                it.copy(preview = finished, message = "Imported ${result.value.count { outcome -> outcome == ImportWrite.IMPORTED }} account(s)")
            }
        }
    }

    fun prepareBackup(password: String) = runTransfer("Couldn't prepare the backup") {
        val chars = password.toCharArray()
        try {
            pendingBackup?.fill(0)
            pendingBackup = prepareExport(chars, false)
            _state.update { it.copy(chooseDestination = true) }
        } finally { chars.fill('\u0000') }
    }

    fun pickerLaunched() {
        _state.update { it.copy(chooseDestination = false) }
    }

    fun pickerUnavailable() {
        pendingBackup?.fill(0)
        pendingBackup = null
        _state.update { it.copy(chooseDestination = false, error = true, message = "No document picker available") }
    }

    fun finishBackupPicker(uri: Uri?) {
        val data = pendingBackup
        pendingBackup = null
        if (uri == null || _state.value.busy) { data?.fill(0); return }
        if (data == null) {
            _state.update { it.copy(error = true, message = "Backup preparation was interrupted. Please create a new backup.") }
            return
        }
        runTransfer("Could not write the backup. Try a different folder.") {
            writeExport(uri, data, encryptedBackup = true)
        }
    }

    fun exportPlain(uri: Uri, uriText: Boolean = false) = runTransfer("Couldn't write to the selected document") {
        writeExport(uri, prepareExport(null, uriText), encryptedBackup = false)
    }

    private suspend fun prepareExport(password: CharArray?, uriText: Boolean): ByteArray {
        val vault = storage.observeVault().first()
        if (vault.unreadableCount != 0) throw ImportFailure("Backup stopped: some accounts are unreadable")
        if (vault.accounts.isEmpty()) throw ImportFailure("There are no accounts to back up")
        if (vault.accounts.size > MaxImportEntries) throw ImportFailure("Too many accounts for this backup format")
        val data = withContext(Dispatchers.Default) {
            val entries = vault.accounts.map { it.otpAuthUri }
            val plain = (if (uriText) codec.toUriText(entries) else codec.toJson(entries,
                vault.accounts.map { it.details }.takeIf { password != null })).toByteArray(Charsets.UTF_8)
            if (password == null) plain else {
                try { KamiBackup.encrypt(plain, password) }
                finally { plain.fill(0) }
            }
        }
        if (data.size > KamiBackup.MaxBytes) {
            data.fill(0)
            throw ImportFailure("Backup exceeds the file size limit")
        }
        return data
    }

    private suspend fun writeExport(uri: Uri, data: ByteArray, encryptedBackup: Boolean) {
        try {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("No document stream")
                stream.use { it.write(data); it.flush() }
                if (encryptedBackup) {
                    // Some providers publish the file shortly after closing the stream.
                    // Retry reads only; never truncate or rewrite a completed export.
                    suspend fun verify(): Boolean {
                        repeat(3) { attempt ->
                            if (attempt > 0) kotlinx.coroutines.delay(250L * attempt)
                            try {
                                if (context.contentResolver.openInputStream(uri)?.use { it.matchesExport(data) } == true) return true
                            } catch (_: java.io.IOException) { /* Retry a delayed provider. */ }
                            catch (_: SecurityException) { return false }
                        }
                        return false
                    }
                    if (!verify()) throw ImportFailure("Could not verify this backup. Keep your previous backup and try a local folder.")
                }
            }
        } finally { data.fill(0) }
        val reminderSaved = if (encryptedBackup) try {
            settings.recordBackup(); true
        } catch (e: CancellationException) { throw e } catch (_: java.io.IOException) { false } else true
        _state.update { it.copy(message = if (reminderSaved) "File saved" else "File saved; reminder could not be updated") }
    }

    private fun runTransfer(fallback: String, block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = false, message = null) }
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: ImportFailure) { _state.update { it.copy(error = true, message = e.message) } }
            catch (_: Exception) { _state.update { it.copy(error = true, message = fallback) } }
            finally { _state.update { it.copy(busy = false) } }
        }
    }

    private fun readBounded(uri: Uri): ByteArray = checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        try {
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (out.size() + n > KamiBackup.MaxBytes) throw ImportFailure("The selected file exceeds 4 MiB")
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        } finally { buffer.fill(0) }
    }

    private fun clearEncrypted() {
        (encrypted as? EncryptedInput.Kami)?.bytes?.fill(0)
        (encrypted as? EncryptedInput.AndOtp)?.bytes?.fill(0)
        encrypted = null
    }
    override fun onCleared() { clearEncrypted(); frames.clear(); pendingBackup?.fill(0); pendingBackup = null }
}
