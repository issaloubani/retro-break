package com.github.issaloubani.retrobreak

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.util.io.FileUtil
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Largest ROM read. Real NES cartridges top out around 1 MB. */
internal const val MAX_ROM_BYTES = 8L * 1024 * 1024

/** What a game may store, and the largest size accepted for each. */
internal enum class SaveKind(val fileName: String, val maxBytes: Int) {
    AUTO_STATE("auto.state", 32 shl 20),
    MANUAL_STATE("manual.state", 32 shl 20),
    BATTERY("battery.sav", 64 shl 10),
    COVER("cover.png", 2 shl 20),
}

/** "Captain_Tsubasa (Japan) [T-En by X]" -> "Captain Tsubasa": file-name tags don't belong on labels or tabs. */
internal fun cleanGameName(name: String): String =
    name.replace(Regex("""[\[(][^\])]*[\])]"""), " ").replace('_', ' ').replace(Regex("""\s+"""), " ").trim().ifEmpty { name }

internal data class Game(val id: String, val name: String, val path: String, val sizeKb: Long, val recent: Boolean, val hasCover: Boolean, val hasSave: Boolean)

/** Per-game saves and covers under the IDE config folder, keyed by a hash of the ROM so renamed files keep them. */
internal object RetroStore {
    private val root: Path get() = PathManager.getConfigDir().resolve("retro-break")

    fun readRom(file: File): ByteArray? = try {
        if (!file.isFile || file.length() > MAX_ROM_BYTES) null else file.readBytes()
    } catch (e: IOException) {
        null
    }

    fun gameId(rom: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(rom).joinToString("") { "%02x".format(it) }.take(16)

    private fun pathOf(id: String, kind: SaveKind): Path? =
        if (id.matches(Regex("[0-9a-f]{16}"))) root.resolve(id).resolve(kind.fileName) else null

    fun read(id: String, kind: SaveKind): ByteArray? = try {
        pathOf(id, kind)?.takeIf(Files::isRegularFile)?.let(Files::readAllBytes)
    } catch (e: IOException) {
        null
    }

    fun write(id: String, kind: SaveKind, bytes: ByteArray): Boolean {
        val target = pathOf(id, kind) ?: return false
        if (bytes.isEmpty() || bytes.size > kind.maxBytes) return false
        return try {
            Files.createDirectories(target.parent)
            // Write then move, so a crash mid-write never leaves a broken save.
            val tmp = Files.createTempFile(target.parent, kind.fileName, ".tmp")
            Files.write(tmp, bytes)
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            true
        } catch (e: IOException) {
            false
        }
    }

    fun has(id: String, kind: SaveKind) = pathOf(id, kind)?.let(Files::isRegularFile) == true

    /** Recent plays first, then the games folder, without duplicates or unreadable files. */
    fun library(): List<Game> {
        val settings = RetroBreakSettings.get()
        val recent = settings.state.recent.map(::File).filter(File::isFile)
        val inFolder = settings.state.gamesFolder?.let { dir ->
            File(dir).listFiles { f -> f.isFile && f.extension.equals("nes", true) }?.sortedBy { it.name.lowercase() }
        }.orEmpty()
        val recentKeys = recent.map(::key).toSet()
        return (recent + inFolder).distinctBy(::key).mapNotNull { file ->
            val id = readRom(file)?.let(::gameId) ?: return@mapNotNull null
            Game(
                id, file.nameWithoutExtension, file.absolutePath, file.length() / 1024, key(file) in recentKeys,
                has(id, SaveKind.COVER), has(id, SaveKind.AUTO_STATE) || has(id, SaveKind.MANUAL_STATE),
            )
        }
    }

    private fun key(file: File) = FileUtil.toSystemIndependentName(file.absolutePath).lowercase()
}
