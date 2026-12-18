package it.intesys.audiototext.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import it.intesys.audiototext.audio.AudioStore
import it.intesys.audiototext.audio.AudioVault
import it.intesys.audiototext.history.HistoryEntry
import it.intesys.audiototext.history.HistoryStore
import it.intesys.audiototext.history.HistoryStores
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Which screen is showing, plus the history operations. Small on purpose: no navigation library. */
class HistoryViewModel(
    private val store: HistoryStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val audio: AudioStore = AudioStore.None,
) : ViewModel() {
    val entries: StateFlow<List<HistoryEntry>> = store.entries

    private val _screen = MutableStateFlow<Screen>(Screen.Main)
    val screen: StateFlow<Screen> = _screen

    fun openHistory() { _screen.value = Screen.History }

    fun openStats() { _screen.value = Screen.Stats }

    fun openEntry(id: String) {
        val current = _screen.value
        // Remember the list screen we came from (Main or History); Stats and a Detail count as History.
        val origin = when (current) {
            Screen.Main -> Screen.Main
            is Screen.Detail -> current.from
            else -> Screen.History
        }
        _screen.value = when {
            store.entries.value.any { it.id == id } -> Screen.Detail(id, origin)
            current == Screen.Main -> Screen.Main
            else -> Screen.History
        }
    }

    fun goMain() { _screen.value = Screen.Main }

    /** Goes up one level; false when already on the main screen (let the system handle Back). */
    fun back(): Boolean = when (_screen.value) {
        Screen.Main -> false
        Screen.History, Screen.Stats -> { _screen.value = Screen.Main; true }
        is Screen.Detail -> { _screen.value = (_screen.value as Screen.Detail).from; true }
    }

    fun delete(id: String) {
        (_screen.value as? Screen.Detail)?.takeIf { it.id == id }?.let { _screen.value = it.from }
        viewModelScope.launch(ioDispatcher) { runCatching { store.delete(id); audio.delete(id) } }
    }

    fun clearAll() {
        (_screen.value as? Screen.Detail)?.let { _screen.value = it.from }
        viewModelScope.launch(ioDispatcher) { runCatching { store.clear(); audio.deleteAll() } }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HistoryViewModel(HistoryStores.get(app), audio = AudioVault.get(app)) as T
    }
}
