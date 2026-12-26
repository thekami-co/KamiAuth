package com.auth.thekami.icons

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

internal data class InstalledPack(val directory: File, val definition: IconPack) {
    private val aliases = buildMap<String, List<Int>> {
        val matches = linkedMapOf<String, MutableList<Int>>()
        definition.icons.forEachIndexed { index, icon ->
            icon.issuers.mapNotNull { iconMatchKey(it, null) }.distinct().forEach { key ->
                matches.getOrPut(key) { mutableListOf() }.add(index)
            }
        }
        putAll(matches)
    }

    fun image(index: Int) = File(directory, "icon-$index.png")
    fun matching(key: String): Sequence<File> = aliases[key].orEmpty().asSequence().map(::image)
}

/** Called under the repository's writer mutex. The index is the only publish point. */
internal class IconPackDisk(private val root: File) {
    private val index = File(root, "packs.index")
    private val maxPacks = 8

    fun load(): List<InstalledPack> {
        if (!index.exists()) return emptyList()
        val names = index.inputStream().use { it.readBounded(1024) }.decodeToString().lineSequence().filter { it.isNotEmpty() }.toList()
        check(names.size <= maxPacks && names.distinct().size == names.size)
        return names.mapNotNull { name ->
            check(name.startsWith("pack-") && UUID.fromString(name.removePrefix("pack-")).toString() == name.removePrefix("pack-"))
            val directory = File(root, name)
            try {
                val definition = File(directory, "pack.json").inputStream().use { IconPackArchive.parse(it.readBounded(IconPackArchive.MaxManifest)) }
                InstalledPack(directory, definition)
            } catch (_: java.io.IOException) { null }
            catch (_: IconImportError) { null }
        }
    }

    fun install(current: List<InstalledPack>, source: () -> InputStream,
                render: (String, ByteArray, File) -> Unit): List<InstalledPack> {
        root.mkdirs()
        val stage = Files.createTempDirectory(root.toPath(), "staging-").toFile()
        val generation = File(root, "pack-${UUID.randomUUID()}")
        var committed = false
        try {
            val archive = File(stage, "source.zip")
            source().use { input -> archive.outputStream().use { input.copyBoundedTo(it, IconPackArchive.MaxArchive) } }
            val definition = IconPackArchive.stage(archive, stage, render)
            val previous = current.firstOrNull { it.definition.id == definition.id }
            if (previous != null && previous.definition.version >= definition.version) {
                throw IconImportError("Pack is up to date")
            }
            checkLimit(previous != null || current.size < maxPacks)
            check(archive.delete())
            Files.move(stage.toPath(), generation.toPath(), ATOMIC_MOVE)
            val next = listOf(InstalledPack(generation, definition)) + current.filter { it.definition.id != definition.id }
            publish(next)
            committed = true
            return next
        } finally {
            stage.deleteRecursively()
            if (!committed) generation.deleteRecursively()
        }
    }

    fun remove(current: List<InstalledPack>, id: UUID): List<InstalledPack> =
        current.filterNot { it.definition.id == id }.also { if (it.size != current.size) publish(it) }

    fun prune(active: List<InstalledPack>) {
        val names = active.mapTo(HashSet()) { it.directory.name }
        root.listFiles()?.forEach { file ->
            if (file.name.startsWith("staging-") || file.name.startsWith("index-") ||
                file.name.startsWith("pack-") && file.name !in names) file.deleteRecursively()
        }
    }

    private fun publish(packs: List<InstalledPack>) {
        val next = Files.createTempFile(root.toPath(), "index-", ".tmp").toFile()
        try {
            next.outputStream().use { output ->
                output.write(packs.joinToString("\n") { it.directory.name }.toByteArray())
                output.fd.sync()
            }
            Files.move(next.toPath(), index.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally { next.delete() }
    }
}
