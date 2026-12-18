package it.intesys.audiototext.ui

import it.intesys.audiototext.history.FakeHistoryStore
import it.intesys.audiototext.history.entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import it.intesys.audiototext.audio.AudioVault
import it.intesys.audiototext.history.HistoryStore
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val store = FakeHistoryStore().apply { add(entry(id = "a")); add(entry(id = "b", transcribedAt = 2_000)) }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @get:Rule val tmp = TemporaryFolder()

    private fun vm() = HistoryViewModel(store, dispatcher)

    private fun vaultWithAudio(vararg ids: String): AudioVault {
        val vault = AudioVault(tmp.newFolder())
        ids.forEach { id ->
            val w = vault.newWorkingFile()!!
            w.writeBytes(byteArrayOf(1, 2, 3))
            check(vault.commit(w, id))
        }
        return vault
    }

    @Test fun starts_on_Main() = assertEquals(Screen.Main, vm().screen.value)

    @Test fun history_then_back_returns_to_Main() {
        val v = vm()
        v.openHistory()
        assertEquals(Screen.History, v.screen.value)
        assertEquals(true, v.back())
        assertEquals(Screen.Main, v.screen.value)
    }

    @Test fun stats_then_back_returns_to_Main() {
        val v = vm()
        v.openStats()
        assertEquals(Screen.Stats, v.screen.value)
        assertEquals(true, v.back())
        assertEquals(Screen.Main, v.screen.value)
    }

    @Test fun back_on_Main_is_not_handled() = assertEquals(false, vm().back())

    @Test fun entry_then_back_goes_to_History() {
        val v = vm()
        v.openEntry("a")
        assertEquals(Screen.Detail("a"), v.screen.value)
        v.back()
        assertEquals(Screen.History, v.screen.value)
    }

    @Test fun opening_unknown_entry_falls_back_to_History() {
        val v = vm()
        v.openEntry("gone")
        assertEquals(Screen.History, v.screen.value)
    }

    @Test fun delete_removes_entry_and_leaves_its_detail() {
        val v = vm()
        v.openEntry("a")
        v.delete("a")
        assertEquals(listOf("b"), v.entries.value.map { it.id })
        assertEquals(Screen.History, v.screen.value)
    }

    @Test fun deleting_another_entry_keeps_the_current_detail() {
        val v = vm()
        v.openEntry("a")
        v.delete("b")
        assertEquals(Screen.Detail("a"), v.screen.value)
    }

    @Test fun clear_all_empties_history_and_shows_History() {
        val v = vm()
        v.openEntry("a")
        v.clearAll()
        assertEquals(emptyList<Any>(), v.entries.value)
        assertEquals(Screen.History, v.screen.value)
    }

    @Test fun goMain_leaves_any_screen() {
        val v = vm()
        v.openEntry("a")
        v.goMain()
        assertEquals(Screen.Main, v.screen.value)
    }

    @Test fun delete_removes_the_entry_and_its_audio() {
        val vault = vaultWithAudio("a", "b")
        HistoryViewModel(store, dispatcher, vault).delete("a")
        assertNull(vault.fileFor("a"))
        assertNotNull(vault.fileFor("b"))
    }

    @Test fun clearAll_removes_every_audio() {
        val vault = vaultWithAudio("a", "b")
        HistoryViewModel(store, dispatcher, vault).clearAll()
        assertNull(vault.fileFor("a"))
        assertNull(vault.fileFor("b"))
    }

    @Test fun delete_of_an_entry_without_audio_is_fine() {
        val vault = vaultWithAudio("b")
        HistoryViewModel(store, dispatcher, vault).delete("a")
        assertEquals(listOf("b"), store.entries.value.map { it.id })
        assertNotNull(vault.fileFor("b"))
    }

    @Test fun audio_is_kept_when_deleting_the_entry_fails() {
        val vault = vaultWithAudio("a")
        val failing = object : HistoryStore by store {
            override fun delete(id: String) = throw java.io.IOException("disk")
            override fun clear() = throw java.io.IOException("disk")
        }
        val v = HistoryViewModel(failing, dispatcher, vault)
        v.delete("a")
        v.clearAll()
        assertNotNull(vault.fileFor("a"))
    }
}
