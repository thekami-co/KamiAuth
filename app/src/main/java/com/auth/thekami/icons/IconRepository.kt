package com.auth.thekami.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.ui.components.IssuerBrand
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.file.Files
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository

internal data class ResolvedIcon(val bitmap: Bitmap? = null, val brand: IssuerBrand? = null)
internal data class IconIndex(val packs: List<InstalledPack> = emptyList(), val revision: Long = 0)

@Singleton
internal class IconRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val root by lazy { File(context.noBackupFilesDir, "account-icons") }
    private val disk by lazy { IconPackDisk(root) }
    private val websites = WebsiteLogos(context)
    private val writes = Mutex()
    private val cache = LruCache<String, Bitmap>(32)
    private val current = MutableStateFlow(IconIndex())
    val index = current.asStateFlow()

    private fun choice(id: String) = File(root, "choice-${UUID.nameUUIDFromBytes(id.toByteArray())}")

    private fun load() {
        if (current.value.revision == 0L) {
            val packs = disk.load()
            current.value = IconIndex(packs, 1)
            disk.prune(packs)
        }
    }

    suspend fun initialize() = withContext(Dispatchers.IO) { writes.withLock { load() } }

    suspend fun pruneUnused(vault: OtpAccountRepository) = withContext(Dispatchers.IO) {
        try {
            val choices = root.listFiles().orEmpty().filter { it.isFile && it.name.startsWith("choice-") }
            val logos = websites.candidates()
            if (choices.isEmpty() && logos.isEmpty()) return@withContext
            val references = vault.iconReferences() ?: return@withContext
            val keepChoices = references.mapTo(hashSetOf()) { choice(it.id).name }
            val keepLogos = references.mapNotNullTo(hashSetOf()) { websites.filename(it.issuer, it.domain) }
            writes.withLock {
                for (file in choices) if (file.name !in keepChoices) file.delete()
                for (file in logos) if (file.name !in keepLogos && file.delete()) cache.remove(file.path)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Best effort; retry on the next unlock. */ }
    }

    suspend fun nextRetry(issuer: String?, domain: String) = withContext(Dispatchers.IO) {
        websites.nextRetry(issuer, domain)
    }

    suspend fun changePack(uri: Uri?, remove: UUID? = null) = withContext(Dispatchers.IO) {
        writes.withLock {
            load()
            val snapshot = current.value
            val next = if (remove != null) disk.remove(snapshot.packs, remove) else {
                disk.install(snapshot.packs, { checkNotNull(context.contentResolver.openInputStream(requireNotNull(uri))) }) { ext, bytes, out ->
                    ensureActive()
                    out.outputStream().use { IconRasterizer.render(ext, bytes, it) }
                }
            }
            current.value = IconIndex(next, snapshot.revision + 1)
            disk.prune(next)
        }
    }

    suspend fun removeChoices(ids: List<String>): Boolean = withContext(Dispatchers.IO) {
        writes.withLock {
            var success = true
            var changed = false
            for (id in ids) {
                try {
                    if (Files.deleteIfExists(choice(id).toPath())) changed = true
                } catch (_: java.io.IOException) { success = false }
                catch (_: SecurityException) { success = false }
            }
            if (changed) {
                cache.evictAll()
                current.update { if (it.revision == 0L) it else it.copy(revision = it.revision + 1) }
            }
            success
        }
    }

    private fun decode(file: File, key: String = file.path): Bitmap? {
        cache.get(key)?.let { return it }
        return try {
            if (file.length() !in 1L..IconPackArchive.MaxImage.toLong()) return null
            val bytes = file.inputStream().use { it.readBounded(IconPackArchive.MaxImage) }
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (opts.outWidth !in 1..IconRasterizer.ThumbnailSize || opts.outHeight !in 1..IconRasterizer.ThumbnailSize) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { cache.put(key, it) }
        } catch (_: Exception) { null }
    }

    // Reads don't take the writer mutex. Never wait for a pack import before displaying a code.
    suspend fun resolve(snapshot: IconIndex, id: String, issuer: String?, name: String,
                        domain: String): ResolvedIcon? = withContext(Dispatchers.IO) {
        if (domain.isNotEmpty()) {
            websites.find(null, domain) { decode(it) }?.let { return@withContext ResolvedIcon(bitmap = it) }
            IssuerBrand.match(domain)?.let { return@withContext ResolvedIcon(brand = it) }
        }
        // Keep showing previously saved choices; new accounts use automatic matching.
        val manual = choice(id)
        if (manual.length() in 1L..32L) {
            val brand = try { IssuerBrand.valueOf(manual.inputStream().use { it.readBounded(32) }.decodeToString()) }
            catch (_: Exception) { null }
            if (brand != null) return@withContext ResolvedIcon(brand = brand)
        } else decode(manual, "${manual.path}:${snapshot.revision}")?.let { return@withContext ResolvedIcon(bitmap = it) }
        val key = iconMatchKey(issuer, name)
        if (key != null) for (pack in snapshot.packs) for (file in pack.matching(key)) {
            ensureActive()
            decode(file)?.let { return@withContext ResolvedIcon(bitmap = it) }
        }
        if (domain.isNotEmpty()) return@withContext null
        websites.find(issuer, "") { decode(it) }?.let { ResolvedIcon(bitmap = it) }
    }
}

@HiltViewModel
internal class IconViewModel @Inject constructor(val repository: IconRepository) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    // Picker results may arrive as soon as a recreated screen registers its launcher.
    // Initialization shares the repository mutex, not the user-action busy flag.
    init {
        viewModelScope.launch {
            try { repository.initialize() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _error.value = "Could not load icons" }
        }
    }

    fun clearError() { _error.value = null }
    fun pickerUnavailable() { _error.value = "No file picker available" }
    fun perform(task: suspend () -> Unit) {
        if (!_busy.compareAndSet(false, true)) return
        clearError()
        viewModelScope.launch {
            try { task() }
            catch (e: CancellationException) { throw e }
            catch (e: IconImportError) { _error.value = e.message }
            catch (_: Exception) { _error.value = "Could not load icons" }
            finally { _busy.value = false }
        }
    }
}
