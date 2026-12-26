package com.auth.thekami.icons

import kotlinx.serialization.json.*
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

internal class IconImportError(message: String) : Exception(message)

internal data class PackIcon(val name: String, val filename: String, val category: String, val issuers: List<String>)
internal data class IconPack(val id: UUID, val name: String, val version: Int, val icons: List<PackIcon>)

internal fun iconMatchKey(issuer: String?, accountName: String?): String? =
    (issuer?.trim()?.takeIf { it.isNotEmpty() } ?: accountName?.trim())
        ?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)

internal object IconPackArchive {
    const val MaxArchive = 24 * 1024 * 1024
    const val MaxManifest = 512 * 1024
    const val MaxImage = 2 * 1024 * 1024
    const val MaxEntries = 2_048
    private const val MaxExpanded = 64L * 1024 * 1024

    fun stage(archive: File, output: File, render: (String, ByteArray, File) -> Unit): IconPack {
        checkLimit(archive.isFile && archive.length() in 1..MaxArchive.toLong())
        return ZipFile(archive).use { zip ->
            val paths = HashSet<String>()
            val files = HashMap<String, ZipEntry>()
            var total = 0L
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val path = if (entry.isDirectory) entry.name.dropLast(1) else entry.name
                if (!safePath(path) || !paths.add(path) || path == "pack.json" && entry.isDirectory) {
                    throw IconImportError("Unsafe ZIP path")
                }
                checkLimit(paths.size <= MaxEntries && entry.size in 0..MaxExpanded - total)
                total += entry.size
                if (!entry.isDirectory) files[path] = entry
            }
            val manifestEntry = files["pack.json"] ?: throw IconImportError("Missing pack.json")
            val manifest = read(zip, manifestEntry, MaxManifest)
            val pack = parse(manifest)
            var outputSize = 0L
            var decodedSize = 0L
            pack.icons.forEachIndexed { index, icon ->
                val entry = files[icon.filename] ?: throw IconImportError("Missing icon: ${icon.name}")
                decodedSize += entry.size
                checkLimit(decodedSize <= MaxExpanded)
                val target = File(output, "icon-$index.png")
                render(icon.filename.substringAfterLast('.').lowercase(Locale.ROOT), read(zip, entry, MaxImage), target)
                checkLimit(target.isFile && target.length() in 1..MaxImage.toLong())
                outputSize += target.length()
                checkLimit(outputSize <= MaxArchive)
            }
            File(output, "pack.json").writeBytes(manifest)
            pack
        }
    }

    fun parse(bytes: ByteArray): IconPack {
        checkLimit(bytes.size in 1..MaxManifest)
        val root = try { Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)) as? JsonObject }
        catch (_: IllegalArgumentException) { null }
        catch (_: java.nio.charset.CharacterCodingException) { null }
        if (root == null) invalid()
        val id = text(root["uuid"], 36).let { value ->
            val uuid = try { UUID.fromString(value) } catch (_: IllegalArgumentException) { invalid() }
            if (!uuid.toString().equals(value, ignoreCase = true)) invalid()
            uuid
        }
        val version = (root["version"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
            ?.takeIf { it > 0 } ?: invalid()
        val icons = root["icons"] as? JsonArray ?: invalid()
        checkLimit(icons.size in 1 until MaxEntries)
        return IconPack(id, text(root["name"], 100), version, icons.map { value ->
            val row = value as? JsonObject ?: invalid()
            val filename = text(row["filename"], 256)
            if (!safePath(filename)) throw IconImportError("Unsafe icon path")
            if (filename.substringAfterLast('.').lowercase(Locale.ROOT) !in setOf("svg", "png", "jpg", "jpeg")) {
                throw IconImportError("Unsupported icon format")
            }
            val aliases = row["issuer"] as? JsonArray ?: invalid()
            checkLimit(aliases.size <= 64)
            val name = row["name"]?.let { text(it, 100) } ?: filename.substringAfterLast('/').substringBeforeLast('.')
            PackIcon(name, filename, text(row["category"], 100), aliases.map { text(it, 160) })
        })
    }

    private fun text(value: JsonElement?, limit: Int): String = (value as? JsonPrimitive)
        ?.takeIf { it.isString }?.content?.takeIf { it.length in 1..limit && it.isNotBlank() && it.none(Char::isISOControl) }
        ?: invalid()

    private fun safePath(value: String): Boolean = value.length in 1..256 && value.split('/').all {
        it.isNotBlank() && it != "." && it != ".." && it.none { c -> c == '\\' || c == ':' || c.isISOControl() }
    }

    private fun read(zip: ZipFile, entry: ZipEntry, limit: Int): ByteArray {
        checkLimit(entry.size in 1..limit.toLong())
        val bytes = zip.getInputStream(entry).use { it.readBounded(limit) }
        if (bytes.size.toLong() != entry.size || CRC32().apply { update(bytes) }.value != entry.crc) {
            throw IconImportError("Damaged icon pack")
        }
        return bytes
    }

    private fun invalid(): Nothing = throw IconImportError("Invalid pack.json")
}

internal fun checkLimit(ok: Boolean) {
    if (!ok) throw IconImportError("Icon limit exceeded")
}

internal fun InputStream.copyBoundedTo(out: java.io.OutputStream, limit: Int) {
    val buffer = ByteArray(8 * 1024)
    var count = 0
    while (true) {
        val read = read(buffer)
        if (read == -1) return
        count += read
        checkLimit(count <= limit)
        out.write(buffer, 0, read)
    }
}

internal fun InputStream.readBounded(limit: Int): ByteArray = java.io.ByteArrayOutputStream().use {
    copyBoundedTo(it, limit)
    it.toByteArray()
}
