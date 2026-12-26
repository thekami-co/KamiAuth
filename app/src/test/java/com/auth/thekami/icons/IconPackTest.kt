package com.auth.thekami.icons

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconPackTest {
    private fun zip(version: Int, path: String = "services/site.png", extra: String? = null,
                    size: Int = 1, files: Int = 0): ByteArray {
        val manifest = """{"uuid":"5bda2357-1ff7-4f00-b8ae-633263d85c39","name":"Sample","version":$version,
            "icons":[{"category":"Sites","filename":"$path","issuer":["Site","SITE.COM"]}]}"""
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            fun file(name: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
            }
            file("pack.json", manifest.toByteArray())
            file("services/site.png", ByteArray(size) { version.toByte() })
            if (extra != null) file(extra, byteArrayOf(1))
            repeat(files) { file("other-$it", byteArrayOf(1)) }
        }
        return output.toByteArray()
    }

    private fun withDisk(block: (IconPackDisk) -> Unit) {
        val root = Files.createTempDirectory("icons-test").toFile()
        try { block(IconPackDisk(root)) } finally { root.deleteRecursively() }
    }

    private fun IconPackDisk.installZip(bytes: ByteArray) = install(load(), { bytes.inputStream() }) { _, data, out ->
        out.writeBytes(data)
    }

    @Test fun rejectsUntrustedPathsMissingImagesAndLimitsEvenForExtraEntries() = withDisk { disk ->
        for (data in listOf(zip(1, "../escape.png"), zip(1, "missing.png"), zip(1, extra = "/absolute"),
            zip(1, extra = "folder/../escape"), zip(1, extra = "folder\\name"),
            zip(1, size = IconPackArchive.MaxImage + 1), zip(1, files = IconPackArchive.MaxEntries))) {
            assertTrue(runCatching { disk.installZip(data) }.exceptionOrNull() is IconImportError)
            assertTrue(disk.load().isEmpty())
        }
    }

    @Test fun failedUpgradePreservesPreviousGenerationAndReplacementSurvivesReload() = withDisk { disk ->
        val old = disk.installZip(zip(1)).single()
        val failed = runCatching {
            disk.install(listOf(old), { zip(2).inputStream() }) { _, _, _ -> throw IconImportError("Invalid image") }
        }
        assertTrue(failed.isFailure)
        assertEquals(old.directory, disk.load().single().directory)
        assertEquals(1, old.image(0).readBytes().single().toInt())
        val next = disk.installZip(zip(2, extra = "ignored.txt"))
        disk.prune(next)
        val active = disk.load().single()
        assertEquals(2, active.definition.version)
        assertTrue(!old.directory.exists() && !active.directory.resolve("ignored.txt").exists())
        assertTrue(runCatching { disk.installZip(zip(1)) }.isFailure)
        assertEquals(2, disk.load().single().definition.version)
        disk.prune(disk.remove(next, active.definition.id))
        assertTrue(disk.load().isEmpty() && !active.directory.exists())
    }

    @Test fun exactMatchingPrefersIssuerAndAcceptsMissingNameInManifest() = withDisk { disk ->
        val pack = disk.installZip(zip(1)).single()
        assertEquals("site", pack.definition.icons.single().name)
        assertTrue(pack.matching(iconMatchKey(" Site ", "other")!!).any())
        assertTrue(pack.matching(iconMatchKey(" ", "Site.Com")!!).any())
        assertTrue(pack.matching(iconMatchKey("not-site", "Site")!!).none())
    }
}
