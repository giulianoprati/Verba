package it.intesys.audiototext.audio

import it.intesys.audiototext.history.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AudioMaintenanceTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var vault: AudioVault
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000 * day
    private lateinit var entries: List<it.intesys.audiototext.history.HistoryEntry>

    private fun put(id: String) {
        val w = vault.newWorkingFile()!!
        w.writeBytes(byteArrayOf(1))
        vault.commit(w, id)
    }

    @Before fun setUp() {
        vault = AudioVault(File(tmp.root, "audio"))
        entries = listOf(
            entry(id = "old", transcribedAt = now - 100 * day),
            entry(id = "recent", transcribedAt = now - 10 * day),
            entry(id = "edge", transcribedAt = now - (29.9 * day).toLong()),
        )
        listOf("old", "recent", "edge", "orphan").forEach(::put)
    }

    @Test fun cleanUp_off_removes_only_the_orphan() {
        val before = entries.toList()
        AudioMaintenance.cleanUp(vault, { entries }, expireOld = false, nowMs = now)
        assertNull(vault.fileFor("orphan"))
        assertNotNull(vault.fileFor("old"))
        assertNotNull(vault.fileFor("recent"))
        assertNotNull(vault.fileFor("edge"))
        assertEquals(before, entries)
    }

    @Test fun cleanUp_on_removes_orphan_and_audio_older_than_30_days() {
        val before = entries.toList()
        AudioMaintenance.cleanUp(vault, { entries }, expireOld = true, nowMs = now)
        assertNull(vault.fileFor("orphan"))
        assertNull(vault.fileFor("old"))
        assertNotNull(vault.fileFor("recent"))
        assertNotNull(vault.fileFor("edge"))
        assertEquals(before, entries)
    }

    @Test fun expireNow_returns_the_number_removed_and_keeps_entries() {
        val before = entries.toList()
        assertEquals(1, AudioMaintenance.expireNow(vault, entries, now))
        assertNull(vault.fileFor("old"))
        assertNotNull(vault.fileFor("orphan"))
        assertEquals(0, AudioMaintenance.expireNow(vault, entries, now))
        assertEquals(before, entries)
    }
}
