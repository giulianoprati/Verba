package it.intesys.audiototext.audio

import android.content.Context
import it.intesys.audiototext.history.HistoryEntry
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Private store of the audio files kept for the player. Operations never throw. */
interface AudioStore {
    fun newWorkingFile(): File?
    fun commit(working: File, id: String): Boolean
    fun discard(working: File)
    fun fileFor(id: String): File?
    fun delete(id: String)
    fun deleteAll()

    object None : AudioStore {
        override fun newWorkingFile(): File? = null
        override fun commit(working: File, id: String): Boolean = false
        override fun discard(working: File) {}
        override fun fileFor(id: String): File? = null
        override fun delete(id: String) {}
        override fun deleteAll() {}
    }
}

class AudioVault(private val dir: File) : AudioStore {

    override fun newWorkingFile(): File? = runCatching {
        dir.mkdirs()
        File.createTempFile("w-p-", ".part", dir)
    }.getOrNull()

    override fun commit(working: File, id: String): Boolean {
        if (!isValidId(id)) {
            discard(working)
            return false
        }
        return runCatching {
            Files.move(
                working.toPath(),
                File(dir, "$id.audio").toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
            true
        }.getOrElse {
            discard(working)
            false
        }
    }

    override fun discard(working: File) {
        runCatching { working.delete() }
    }

    override fun fileFor(id: String): File? {
        if (!isValidId(id)) return null
        return runCatching { File(dir, "$id.audio").takeIf { it.isFile } }.getOrNull()
    }

    override fun delete(id: String) {
        if (!isValidId(id)) return
        runCatching { File(dir, "$id.audio").delete() }
    }

    override fun deleteAll() {
        runCatching {
            dir.listFiles()?.forEach { f ->
                if (f.name.endsWith(".audio") || f.name.endsWith(".part")) runCatching { f.delete() }
            }
        }
    }

    fun deleteWorkingFiles(): Int = runCatching {
        var n = 0
        dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { f ->
            if (runCatching { f.delete() }.getOrDefault(false)) n++
        }
        n
    }.getOrDefault(0)

    /** Lists the directory first, then reads the known ids, so audio committed in between is never swept. */
    fun sweepOrphans(knownIds: () -> Set<String>): Int = runCatching {
        val audio = dir.listFiles { f -> f.name.endsWith(".audio") }?.toList().orEmpty()
        val known = knownIds()
        var n = 0
        for (f in audio) {
            if (f.name.removeSuffix(".audio") !in known &&
                runCatching { f.delete() }.getOrDefault(false)
            ) n++
        }
        n
    }.getOrDefault(0)

    fun expire(entries: List<HistoryEntry>, olderThanMs: Long): Int = runCatching {
        var n = 0
        for (e in entries) {
            if (e.transcribedAtMs < olderThanMs) {
                val f = fileFor(e.id) ?: continue
                if (runCatching { f.delete() }.getOrDefault(false)) n++
            }
        }
        n
    }.getOrDefault(0)

    private fun isValidId(id: String) = ID_REGEX.matches(id)

    companion object {
        const val RETENTION_MS: Long = 30L * 24 * 60 * 60 * 1000
        private val ID_REGEX = Regex("[A-Za-z0-9-]{1,64}")

        @Volatile private var instance: AudioVault? = null

        fun get(context: Context): AudioVault =
            instance ?: synchronized(this) {
                instance ?: AudioVault(File(context.applicationContext.filesDir, "audio")).also { instance = it }
            }
    }
}
