package it.intesys.audiototext.audio

import it.intesys.audiototext.history.HistoryEntry

/** Housekeeping of the kept audio. Only ever deletes audio files, never history entries. */
object AudioMaintenance {
    /** Removes orphans; when [expireOld] also audio older than 30 days. Without it nothing is deleted by age. */
    fun cleanUp(vault: AudioVault, entries: () -> List<HistoryEntry>, expireOld: Boolean, nowMs: Long) {
        // Accepted edge case: if history.json was unreadable and set aside as .corrupt-*, entries() is empty
        // and the orphan sweep deletes every kept audio.
        vault.sweepOrphans { entries().map { it.id }.toSet() }
        if (expireOld) vault.expire(entries(), nowMs - AudioVault.RETENTION_MS)
    }

    /** Deletes the audio older than 30 days; returns how many were removed. */
    fun expireNow(vault: AudioVault, entries: List<HistoryEntry>, nowMs: Long): Int =
        vault.expire(entries, nowMs - AudioVault.RETENTION_MS)
}
