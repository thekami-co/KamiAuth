package com.auth.thekami.icons

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.LruCache
import java.io.File
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Called only on the icon IO dispatcher. No account IDs, labels or OTP URIs in requests. */
internal class WebsiteLogos(private val context: Context) {
    private val directory by lazy {
        context.assets.open("issuer_domains.tsv").bufferedReader().useLines { LogoDomains(it) }
    }
    private val root by lazy { File(context.noBackupFilesDir, "website-logos") }
    private val legacyCache by lazy { File(context.cacheDir, "website-logos") }
    private val locks = Array(3) { Mutex() }
    private val retryAfter = LruCache<String, Long>(256)

    private fun domain(issuer: String?, overrideDomain: String) =
        if (overrideDomain.isEmpty()) directory.match(issuer) else LogoDomains.normalize(overrideDomain)

    fun filename(issuer: String?, overrideDomain: String) = domain(issuer, overrideDomain)?.let {
        UUID.nameUUIDFromBytes(it.toByteArray()).toString()
    }

    fun candidates() = listOf(root, legacyCache).flatMap { dir -> dir.listFiles().orEmpty().filter {
        it.isFile && it.name.matches(Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
    } }

    fun nextRetry(issuer: String?, overrideDomain: String): Long? =
        filename(issuer, overrideDomain)?.let { retryAfter.get(it) }

    suspend fun find(issuer: String?, overrideDomain: String, decode: (File) -> Bitmap?): Bitmap? {
        val domain = domain(issuer, overrideDomain) ?: return null
        val name = UUID.nameUUIDFromBytes(domain.toByteArray()).toString()
        val target = File(root, name)
        if (target.isFile) decode(target)?.let { return it }
        return locks[Math.floorMod(name.hashCode(), locks.size)].withLock {
            currentCoroutineContext().ensureActive()
            if (target.isFile) {
                decode(target)?.let { return@withLock it }
                target.delete()
            }
            // Preserve v3.0.7 downloads on first use, even when upgrading offline.
            val cached = File(legacyCache, name)
            if (cached.isFile) {
                root.mkdirs()
                val migrated = if (cached.renameTo(target)) target else cached
                decode(migrated)?.let { return@withLock it }
                migrated.delete()
            }
            if ((retryAfter.get(name) ?: 0L) > SystemClock.elapsedRealtime()) return@withLock null
            try {
                val data = download(domain)
                currentCoroutineContext().ensureActive()
                root.mkdirs()
                val tmp = File.createTempFile("logo-", ".tmp", root)
                try {
                    tmp.outputStream().use { IconRasterizer.render("png", data, it) }
                    Files.move(tmp.toPath(), target.toPath(), ATOMIC_MOVE)
                    val bitmap = decode(target) ?: run {
                        target.delete()
                        error("Invalid website logo")
                    }
                    retryAfter.remove(name)
                    bitmap
                } finally { tmp.delete() }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                retryAfter.put(name, SystemClock.elapsedRealtime() + 60_000L)
                null
            }
        }
    }

    private fun download(domain: String): ByteArray {
        val request = URL("https://icons.bitwarden.net/$domain/icon.png").openConnection() as HttpsURLConnection
        return try {
            request.instanceFollowRedirects = false
            request.useCaches = false
            request.connectTimeout = 4_000
            request.readTimeout = 5_000
            check(request.responseCode == 200 && request.contentType?.substringBefore(';') == "image/png")
            request.inputStream.use { it.readBounded(256 * 1024) }
        } finally { request.disconnect() }
    }
}
