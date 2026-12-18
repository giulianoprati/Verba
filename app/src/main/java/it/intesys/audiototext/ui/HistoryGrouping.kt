package it.intesys.audiototext.ui

import it.intesys.audiototext.history.HistoryEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayGroup(val day: LocalDate, val entries: List<HistoryEntry>)

object HistoryGrouping {
    /** Merges all entries of the same local day of `sharedAtMs`; groups and entries keep the incoming order. */
    fun group(entries: List<HistoryEntry>, zone: ZoneId = ZoneId.systemDefault()): List<DayGroup> {
        val byDay = LinkedHashMap<LocalDate, MutableList<HistoryEntry>>()
        for (e in entries) {
            val day = Instant.ofEpochMilli(e.sharedAtMs).atZone(zone).toLocalDate()
            byDay.getOrPut(day) { mutableListOf() } += e
        }
        return byDay.map { (day, list) -> DayGroup(day, list) }
    }
}
