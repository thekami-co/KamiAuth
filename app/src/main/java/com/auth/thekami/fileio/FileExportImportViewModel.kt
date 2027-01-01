package com.auth.thekami.fileio

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.auth.thekami.settings.AppSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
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
import kotlinx.serialization.json.buildJsonObject
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

data class TransferState(
    val unknownBinary: Boolean = false,
    val savedFor: String? = null,
    val chooseDestination: Boolean = false,
    val backupFile: String? = null,
    val confirmParts: Int = 0,
    val busy: Boolean = false,
    val preview: ImportReview? = null,
    val passwordFormat: String? = null,
    val progress: String? = null,
    val message: String? = null,
    val error: Boolean = false
)

@HiltViewModel
class FileExportImportViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val codec: AccountFileCodec,
    private val storage: OtpAccountRepository,
    internal val settings: AppSettingsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(TransferState())
    val state = _state.asStateFlow()
    private val frames = QrImport(codec)
    private sealed interface EncryptedInput {
        data class Kami(val bytes: ByteArray) : EncryptedInput
        data class AndOtp(val bytes: ByteArray) : EncryptedInput
        data class External(val vendor: BackupVendor, val envelope: String) : EncryptedInput
    }
    private var encrypted: EncryptedInput? = null
    // Only encrypted bytes survive the trip to the document picker, never a password.
    private var pendingBackup: List<ByteArray> = emptyList()
    private val savedParts = mutableSetOf<Uri>()
    private var setName = ""
    private var restoreSet: BackupPart? = null
    private val reviewedParts = mutableSetOf<Int>()

    fun chooseRow(index: Int, include: Boolean) {
        _state.update { if (it.busy) it else it.copy(preview = it.preview?.choose(index, include)) }
    }

    fun reset() {
        if (_state.value.busy) return
        clearEncrypted()
        frames.clear()
        _state.value = TransferState()
    }

    fun scan(raw: String) = scanImage(listOf(raw))

    fun scanImage(codes: List<String>) {
        if (_state.value.preview != null || _state.value.passwordFormat != null) return
        runTransfer("Couldn't read that QR code") {
            val decoded = try { withContext(Dispatchers.Default) { frames.accept(codes) } }
            finally { _state.update { it.copy(progress = frames.progress) } }
            if (decoded != null) prepare(decoded)
        }
    }

    fun open(uri: Uri) = runTransfer("Couldn't read the selected file") {
        clearEncrypted()
        frames.clear()
        _state.update { it.copy(progress = null) }
        val bytes = withContext(Dispatchers.IO) { readBounded(uri) }
        if (KamiBackup.recognizes(bytes)) {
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
                    val text = try { bytes.decodeToString(throwOnInvalidSequence = true) }
                    catch (_: java.nio.charset.CharacterCodingException) { null }
                    if (text == null || '\u0000' in text) return@withContext null
                    if (EnteHtmlExport.recognizes(text)) EnteHtmlExport.decode(text, EmbeddedQrReader::read, codec::qrRow)
                    else codec.decode(text)
                }
                if (decoded != null) prepare(decoded)
                else if (AndOtpBackup.knownOtherFile(bytes)) throw ImportFailure("Choose an authenticator backup. For a QR image, use Scan QR → Gallery.")
                else if (bytes.size >= 28) {
                    encrypted = EncryptedInput.AndOtp(bytes.copyOf())
                    _state.update { it.copy(unknownBinary = true) }
                } else throw ImportFailure("This file is incomplete. Choose an authenticator backup.")
            }
            catch (e: BackupPasswordRequired) {
                encrypted = EncryptedInput.External(e.vendor, e.envelope)
                _state.update { it.copy(passwordFormat = e.vendor.label) }
            }
            finally { bytes.fill(0) }
        }
    }

    fun confirmAndOtp() {
        if (encrypted is EncryptedInput.AndOtp) _state.update { it.copy(unknownBinary = false, passwordFormat = "andOTP") }
    }

    fun decrypt(password: String) = runTransfer("Wrong backup password or damaged backup") {
        val input = encrypted ?: return@runTransfer
        val decoded = withContext(Dispatchers.Default) {
            val chars = password.toCharArray()
            try {
                when (input) {
                    is EncryptedInput.Kami -> {
                        val plain = KamiBackup.decrypt(input.bytes, chars)
                        try {
                            val decoded = codec.decode(plain.decodeToString(throwOnInvalidSequence = true))
                            if (decoded.format == "KamiAuth JSON") decoded.copy(format = "Encrypted .kami backup") else decoded
                        }
                        finally { plain.fill(0) }
                    }
                    is EncryptedInput.External -> if (input.vendor == BackupVendor.ENTE) {
                        withEnteWorker(context) { worker ->
                            codec.decryptVendor(input.vendor, input.envelope, chars, worker)
                        }
                    } else codec.decryptVendor(input.vendor, input.envelope, chars)
                    is EncryptedInput.AndOtp -> {
                        val plain = AndOtpBackup.decryptDetected(input.bytes, chars)
                        try { codec.decode(plain.decodeToString(throwOnInvalidSequence = true)).copy(format = "Encrypted andOTP") }
                        finally { plain.fill(0) }
                    }
                }
            } finally { chars.fill('\u0000') }
        }
        prepare(decoded)
        clearEncrypted()
    }

    private suspend fun prepare(decoded: DecodedAccounts) {
        val vault = storage.observeVault().first()
        val preview = withContext(Dispatchers.Default) {
            val review = ImportReview.prepare(decoded, vault.accounts.map { it.otpAuthUri }, vault.accounts)
            if (vault.unreadableCount > 0) review.failed("The vault contains unreadable accounts. No entries were saved.") else review
        }
        val part = decoded.part
        val notice = when {
            part == null || restoreSet == null -> null
            restoreSet?.setId != part.setId || restoreSet?.total != part.total -> "Different backup set. Check the set name before continuing."
            part.number in reviewedParts -> "You already processed this part."
            else -> "Processed ${reviewedParts.size} of ${part.total} parts in this session."
        }
        val blocked = vault.unreadableCount > 0
        _state.update { it.copy(preview = preview, passwordFormat = null, progress = null,
            error = blocked, message = if (blocked) "The vault contains unreadable accounts. No entries were saved." else notice) }
    }

    fun confirm() = runTransfer("Couldn't save the imported accounts") {
        val preview = _state.value.preview ?: return@runTransfer
        if (preview.completed) return@runTransfer
        if (preview.rows.any { it.status == ImportStatus.REVIEW }) throw ImportFailure("Choose or skip the flagged accounts first.")
        val pending = preview.rows.filter { it.status == ImportStatus.READY }
            .map { ImportAccount(checkNotNull(it.row.account), it.row.details, it.mergeId) }
        if (pending.isEmpty()) return@runTransfer
        when (val result = storage.importAccounts(pending)) {
            is StorageResult.Failure -> _state.update {
                it.copy(preview = preview.failed(result.error.message), error = true, message = "No accounts were saved")
            }
            is StorageResult.Success -> {
                val finished = preview.finish(result.value.map { outcome -> outcome == ImportWrite.IMPORTED })
                val progress = preview.part?.let { part ->
                    if (part.setId != restoreSet?.setId || part.total != restoreSet?.total) reviewedParts.clear()
                    restoreSet = part
                    reviewedParts.add(part.number)
                    " Processed ${reviewedParts.size} of ${part.total} parts in this session."
                }.orEmpty()
                val saved = result.value.count { it == ImportWrite.IMPORTED }
                _state.update { it.copy(preview = finished, message = "Saved changes to $saved account(s).$progress") }
            }
        }
    }

    fun prepareBackup(password: String) = runTransfer("Couldn't prepare the backup") {
        val chars = password.toCharArray()
        try {
            clearParts()
            val accounts = exportAccounts()
            val setId = java.util.UUID.randomUUID()
            pendingBackup = withContext(Dispatchers.Default) {
                codec.backupParts(accounts.map { it.otpAuthUri }, accounts.map { it.details }, chars, aegis = true, setId = setId) { ensureActive() }
            }
            setName = setId.toString().take(8)
            if (pendingBackup.size == 1) requestPart() else {
                _state.update { it.copy(confirmParts = pendingBackup.size) }
            }
        } finally { chars.fill('\u0000') }
    }

    private fun clearParts() {
        pendingBackup.forEach { it.fill(0) }
        pendingBackup = emptyList()
        savedParts.clear()
    }

    fun requestPart() {
        val count = pendingBackup.size
        val n = savedParts.size + 1
        if (n > count) return
        val file = if (count == 1) "KamiAuth-Backup.json" else "KamiAuth-$setName-$n-of-$count.json"
        _state.update { it.copy(chooseDestination = true, backupFile = file, confirmParts = 0) }
    }

    fun pickerLaunched() {
        _state.update { it.copy(chooseDestination = false) }
    }

    fun cancelBackup(reason: String? = null) {
        val message = backupFailureMessage(reason, savedParts.size, pendingBackup.size)
        clearParts()
        _state.update { it.copy(chooseDestination = false, backupFile = null, confirmParts = 0,
            error = message != null, message = message) }
    }

    fun pickerUnavailable() = cancelBackup("No document picker available")

    fun finishBackupPicker(uri: Uri?) {
        if (_state.value.busy) return
        if (uri == null) return cancelBackup()
        val data = pendingBackup.getOrNull(savedParts.size)
            ?: return cancelBackup("Backup interrupted. Create a new backup.")
        if (uri in savedParts) return cancelBackup("Choose a separate file for each part.")
        runTransfer("Could not write the backup. Keep your previous backup.") {
            try {
                writeExport(uri, data, encryptedBackup = true)
                savedParts.add(uri)
                if (savedParts.size < pendingBackup.size) {
                    requestPart()
                } else {
                    val count = savedParts.size
                    clearParts()
                    val message = try {
                        settings.recordBackup()
                        if (count == 1) "File saved" else "All $count parts verified. Keep and restore every part."
                    } catch (_: java.io.IOException) { "Backup saved; reminder could not be updated" }
                    _state.update { it.copy(backupFile = null, message = message) }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { cancelBackup((e as? ImportFailure)?.message ?: "Could not save backup. Keep your previous backup.") }
        }
    }

    private var pendingTarget: TransferTarget? = null
    internal val draft = TransferDraft(savedState)
    private var pendingFile: ByteArray? = null
    private val _filename = MutableStateFlow<String?>(null)
    internal val filename = _filename.asStateFlow()

    internal fun prepareTransfer(target: TransferTarget, selected: List<OtpAccount>, password: String?) =
        runTransfer("Could not prepare transfer. Your accounts are unchanged.") {
            if (target.qr || selected.isEmpty() || selected.size > MaxImportEntries) throw ImportFailure("Choose 1–2,000 accounts.")
            val current = exportAccounts().associateBy { it.id }
            if (selected.any { current[it.id]?.otpAuthUri != it.otpAuthUri || target.limitation(it.otpAuthUri) != null }) {
                throw ImportFailure("Account details changed or are incompatible. Review your selection again.")
            }
            pendingFile = withContext(Dispatchers.Default) {
                val entries = selected.map { it.otpAuthUri }
                if (target.format != null) codec.portableExport(entries, target.format) else {
                    val bytes = buildJsonObject { aegisDatabase(entries) }.toString().encodeToByteArray()
                    val chars = requireNotNull(password).toCharArray()
                    try { AegisBackup.encrypt(bytes, chars) } finally { chars.fill('\u0000'); bytes.fill(0) }
                }
            }
            pendingTarget = target
            _filename.value = target.format?.filename ?: "KamiAuth-Transfer.json"
        }

    internal fun transferPickerLaunched() { _filename.value = null }
    internal fun finishTransfer(uri: Uri?) {
        val data = pendingFile
        val target = pendingTarget
        pendingFile = null
        pendingTarget = null
        if (uri == null || data == null || target == null) {
            data?.fill(0)
            if (uri != null) _state.update { it.copy(error = true, message = "Transfer interrupted. Open Export accounts to review and save again.") }
            return
        }
        runTransfer("Could not save the file. Check the destination and remove any partial copy.") {
            writeExport(uri, data, encryptedBackup = target.protectedFile)
            draft.clear()
            _state.update { it.copy(savedFor = target.name) }
        }
    }

    internal suspend fun exportAccounts(): List<OtpAccount> {
        val vault = storage.observeVault().first()
        if (vault.unreadableCount != 0) throw ImportFailure("Backup stopped: some accounts are unreadable")
        if (vault.accounts.isEmpty()) throw ImportFailure("There are no accounts to back up")
        return vault.accounts
    }

    private suspend fun writeExport(uri: Uri, data: ByteArray, encryptedBackup: Boolean) {
        try {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("No document stream")
                stream.use { it.write(data); it.flush() }
                run {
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
                    if (!verify()) throw ImportFailure(if (encryptedBackup)
                        "Could not verify this backup. Keep your previous backup and try a local folder."
                    else "Could not verify the exported file. Keep the original accounts and try a local folder.")
                }
            }
        } finally { data.fill(0) }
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
                if (n == 0) throw ImportFailure("File provider stopped responding. Try a local copy.")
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
    override fun onCleared() { pendingFile?.fill(0); clearEncrypted(); frames.clear(); clearParts() }
}
