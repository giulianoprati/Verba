package it.intesys.audiototext.ui

import it.intesys.audiototext.history.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class HistoryGroupingTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val utc = ZoneId.of("UTC")

    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int, zone: ZoneId) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    @Test fun two_entries_of_the_same_day_make_one_group() {
        val a = entry(id = "a", sharedAt = ms(2026, 12, 18, 9, 0, rome))
        val b = entry(id = "b", sharedAt = ms(2026, 12, 18, 18, 0, rome))
        val groups = HistoryGrouping.group(listOf(a, b), rome)
        assertEquals(1, groups.size)
        assertEquals(LocalDate.of(2026, 12, 18), groups[0].day)
        assertEquals(listOf(a, b), groups[0].entries)
    }

    @Test fun entries_across_midnight_in_rome_make_two_groups() {
        val late = entry(id = "late", sharedAt = ms(2026, 12, 18, 23, 59, rome))
        val early = entry(id = "early", sharedAt = ms(2026, 12, 19, 0, 1, rome))
        val groups = HistoryGrouping.group(listOf(early, late), rome)
        assertEquals(2, groups.size)
        assertEquals(LocalDate.of(2026, 12, 19), groups[0].day)
        assertEquals(LocalDate.of(2026, 12, 18), groups[1].day)
    }

    @Test fun the_same_pair_can_share_a_group_in_another_zone() {
        val late = entry(id = "late", sharedAt = ms(2026, 12, 18, 23, 59, rome))
        val early = entry(id = "early", sharedAt = ms(2026, 12, 19, 0, 1, rome))
        val groups = HistoryGrouping.group(listOf(early, late), utc)
        assertEquals(1, groups.size)
        assertEquals(LocalDate.of(2026, 12, 18), groups[0].day)
    }

    @Test fun empty_list_gives_no_groups() = assertTrue(HistoryGrouping.group(emptyList(), rome).isEmpty())

    @Test fun entries_of_the_same_day_merge_even_when_not_adjacent() {
        val a = entry(id = "a", sharedAt = ms(2026, 12, 18, 10, 0, rome))
        val b = entry(id = "b", sharedAt = ms(2026, 12, 17, 10, 0, rome))
        val c = entry(id = "c", sharedAt = ms(2026, 12, 18, 11, 0, rome))
        val groups = HistoryGrouping.group(listOf(a, b, c), rome)
        assertEquals(listOf(listOf(a, c), listOf(b)), groups.map { it.entries })
        assertEquals(listOf(LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 17)), groups.map { it.day })
    }
}
