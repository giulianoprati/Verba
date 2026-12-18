package it.intesys.audiototext.audio

import it.intesys.audiototext.history.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AudioVaultTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private lateinit var vault: AudioVault

    @Before fun setUp() {
        dir = File(tmp.root, "audio")
        vault = AudioVault(dir)
    }

    private fun put(id: String, bytes: ByteArray = byteArrayOf(1)): Boolean {
        val w = vault.newWorkingFile()!!
        w.writeBytes(bytes)
        return vault.commit(w, id)
    }

    @Test fun working_file_is_a_part_file_inside_the_audio_dir() {
        val w = vault.newWorkingFile()!!
        assertTrue(w.exists())
        assertEquals("part", w.extension)
        assertEquals(dir, w.parentFile)
    }

    @Test fun commit_moves_the_working_file_to_the_id_name() {
        val w = vault.newWorkingFile()!!
        w.writeBytes(byteArrayOf(1, 2, 3))
        assertTrue(vault.commit(w, "abc-1"))
        assertArrayEquals(byteArrayOf(1, 2, 3), vault.fileFor("abc-1")!!.readBytes())
        assertFalse(w.exists())
    }

    @Test fun fileFor_is_null_for_an_unknown_id() {
        assertNull(vault.fileFor("nope"))
    }

    @Test fun unsafe_ids_are_rejected() {
        val outside = File(tmp.root, "outside.audio").apply { writeBytes(byteArrayOf(9)) }
        val history = File(tmp.root, "history.audio").apply { writeBytes(byteArrayOf(9)) }
        for (id in listOf("../history", "../outside", "a/b", "", "x".repeat(65))) {
            val w = vault.newWorkingFile()!!
            w.writeBytes(byteArrayOf(1))
            assertFalse(vault.commit(w, id))
            assertFalse(w.exists())
            assertNull(vault.fileFor(id))
            vault.delete(id)
        }
        assertTrue(outside.exists())
        assertTrue(history.exists())
    }

    @Test fun delete_removes_only_that_audio() {
        put("a"); put("b")
        vault.delete("a")
        assertNull(vault.fileFor("a"))
        assertNotNull(vault.fileFor("b"))
    }

    @Test fun deleteAll_removes_every_audio_but_keeps_working_files() {
        put("a"); put("b")
        val w = vault.newWorkingFile()!!
        vault.deleteAll()
        assertNull(vault.fileFor("a"))
        assertNull(vault.fileFor("b"))
        assertTrue(w.exists())
    }

    @Test fun deleteWorkingFiles_removes_only_part_files() {
        put("a")
        val w1 = vault.newWorkingFile()!!
        val w2 = vault.newWorkingFile()!!
        assertEquals(2, vault.deleteWorkingFiles())
        assertFalse(w1.exists()); assertFalse(w2.exists())
        assertNotNull(vault.fileFor("a"))
    }

    @Test fun sweepOrphans_removes_audio_without_a_known_id() {
        put("a"); put("b")
        val note = File(dir, "note.txt").apply { writeText("x") }
        val w = vault.newWorkingFile()!!
        assertEquals(1, vault.sweepOrphans { setOf("a") })
        assertNotNull(vault.fileFor("a"))
        assertNull(vault.fileFor("b"))
        assertTrue(note.exists())
        assertTrue(w.exists())
    }

    @Test fun sweepOrphans_reads_the_known_ids_after_listing_the_directory() {
        vault.sweepOrphans {
            put("late")
            emptySet()
        }
        assertNotNull(vault.fileFor("late"))
    }

    @Test fun expire_removes_only_audio_of_entries_strictly_older_than_the_cutoff() {
        put("1"); put("2"); put("9")
        val entries = listOf(
            entry(id = "1", transcribedAt = 1_000),
            entry(id = "2", transcribedAt = 5_000),
            entry(id = "9", transcribedAt = 9_000),
            entry(id = "nofile", transcribedAt = 100),
        )
        val copy = entries.toList()
        assertEquals(1, vault.expire(entries, 5_000))
        assertNull(vault.fileFor("1"))
        assertNotNull(vault.fileFor("2"))
        assertNotNull(vault.fileFor("9"))
        assertEquals(copy, entries)
    }
}
