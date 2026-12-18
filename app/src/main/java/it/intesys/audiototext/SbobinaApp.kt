package it.intesys.audiototext

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import it.intesys.audiototext.audio.AudioDecoder
import it.intesys.audiototext.audio.AudioVault
import it.intesys.audiototext.crash.CrashReporter
import it.intesys.audiototext.ui.MainViewModel

class SbobinaApp : Application(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    /** One [MainViewModel] for the whole process, shared by the main activity and the share sheet. */
    fun mainViewModel(): MainViewModel =
        ViewModelProvider(this, MainViewModel.Factory(this))[MainViewModel::class.java]

    override fun onCreate() {
        super.onCreate()
        CrashReporter.get(this).install()
        // The temporary audio copy is normally deleted right after decoding; a killed process can leave one.
        AudioDecoder.deleteStaleTempFiles(cacheDir)
        // A process killed mid-transcription leaves working copies (.part) in the vault. Synchronous, so it runs
        // before any activity can start a job.
        AudioVault.get(this).deleteWorkingFiles()
    }
}
