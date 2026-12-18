package it.intesys.audiototext.ui

import it.intesys.audiototext.history.HistoryEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayGroup(val day: LocalDate, val entries: List<HistoryEntry>)

object HistoryGrouping {
    /** Groups consecutive entries sharing the local day of `sharedAtMs`; keeps the incoming order. */
    fun group(entries: List<HistoryEntry>, zone: ZoneId = ZoneId.systemDefault()): List<DayGroup> {
        val groups = mutableListOf<DayGroup>()
        for (e in entries) {
            val day = Instant.ofEpochMilli(e.sharedAtMs).atZone(zone).toLocalDate()
            val last = groups.lastOrNull()
            if (last != null && last.day == day) groups[groups.lastIndex] = last.copy(entries = last.entries + e)
            else groups += DayGroup(day, listOf(e))
        }
        return groups
    }
}
