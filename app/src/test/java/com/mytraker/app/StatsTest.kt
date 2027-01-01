package com.mytraker.app

import com.mytraker.app.backup.Backup
import com.mytraker.app.backup.BackupException
import com.mytraker.app.data.*
import com.mytraker.app.domain.*
import com.mytraker.app.reminders.nextReminder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class StatsTest {
    private val zone = ZoneId.of("Australia/Sydney")
    private val mon = DayOfWeek.MONDAY
    private val today = LocalDate.of(2027, 1, 1) // Friday

    private fun ms(d: LocalDate, h: Int = 9) = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun data(
        target: Int, start: LocalDate, vararg v: Pair<LocalDate, Int>, period: Period = Period.DAY,
    ) = HabitData(
        Habit(1, "x", HabitType.COUNT, 0, target, period = period, startedAt = ms(start)),
        v.map { Entry(1, it.first.toEpochDay(), it.second) }, emptyList(), zone,
    )

    private fun quit(start: LocalDate, vararg relapses: Long) = HabitData(
        Habit(1, "x", HabitType.QUIT, 0, startedAt = ms(start)), emptyList(),
        relapses.mapIndexed { i, t -> Relapse(i + 1L, 1, t) }, zone,
    )

    @Test fun `unfinished today keeps the streak, across the year boundary`() {
        val d = data(8, today.minusDays(5),
            today.minusDays(1) to 8, today.minusDays(2) to 9, today.minusDays(3) to 7, today to 3)
        assertEquals(2, d.streak(today, mon))
        assertEquals(2, d.bestStreak(today, mon))
    }

    @Test fun `finished today extends the streak`() {
        assertEquals(2, data(1, today, today to 1, today.minusDays(1) to 1).streak(today, mon))
    }

    @Test fun `no entries means no streak`() {
        val d = data(1, today)
        assertEquals(0, d.streak(today, mon)); assertEquals(0, d.bestStreak(today, mon))
    }

    @Test fun `weekly streak counts weeks`() {
        val w = today.startOfWeek(mon)
        val d = data(3, w.minusWeeks(3),
            w.minusWeeks(1) to 2, w.minusDays(1) to 1, w.minusWeeks(2) to 3, w to 1, period = Period.WEEK)
        assertEquals(2, d.streak(today, mon))
        assertFalse(d.isDone(today, mon))
    }

    @Test fun `completion averages and leaves out unfinished today`() {
        val d = data(10, today.minusDays(2), today.minusDays(2) to 10, today.minusDays(1) to 5, today to 1)
        assertEquals(.75f, d.completion(today.minusDays(300), today, today, mon)!!, .001f)
    }

    @Test fun `completion on the first day uses today as it stands`() {
        assertEquals(.75f, data(8, today, today to 6).completion(today, today, today, mon)!!, .001f)
    }

    @Test fun `overachieving is capped`() {
        val d = data(10, today.minusDays(2), today.minusDays(2) to 100)
        assertEquals(.5f, d.completion(today.minusDays(9), today, today, mon)!!, .001f)
    }

    @Test fun `completion is null outside the tracked range`() {
        assertNull(data(1, today).completion(today.minusYears(1), today.minusDays(1), today, mon))
    }

    @Test fun `weekly completion ignores partial first and running weeks`() {
        val w = today.startOfWeek(mon)
        val d = data(4, w.minusDays(9), w.minusDays(9) to 1, w.minusDays(3) to 2, w to 1, period = Period.WEEK)
        assertEquals(.5f, d.completion(w.minusDays(30), today, today, mon)!!, .001f)
    }

    @Test fun `intensity`() {
        val d = data(8, today.minusDays(1), today to 4)
        assertEquals(.5f, d.intensity(today, today)!!, .001f)
        assertEquals(0f, d.intensity(today.minusDays(1), today)!!, .001f)
        assertNull(d.intensity(today.minusDays(2), today)); assertNull(d.intensity(today.plusDays(1), today))
    }

    @Test fun `backfilling moves the first day`() {
        assertEquals(today.minusDays(4), data(1, today, today.minusDays(4) to 1).firstDay)
    }

    @Test fun `quit timer restarts on relapse and remembers the longest run`() {
        val start = today.minusDays(10)
        val now = ms(today)
        val d = quit(start, ms(today.minusDays(3)))
        assertEquals(3, d.cleanMillis(now) / 86_400_000)
        assertEquals(7, d.longestCleanMillis(now) / 86_400_000)
        assertEquals(10f / 11, d.completion(start, today, today, mon)!!, .001f)
        assertEquals(7, d.milestone(now).second)
    }

    @Test fun `milestones continue after a year`() {
        assertEquals(730, quit(today.minusDays(400)).milestone(ms(today)).second)
    }

    @Test fun `reminder picks today or tomorrow`() {
        val now = today.atTime(9, 0).atZone(zone)
        assertEquals(today.atTime(9, 30).atZone(zone), nextReminder(570, now))
        assertEquals(today.plusDays(1).atTime(9, 0).atZone(zone), nextReminder(540, now))
    }

    private val backup = Backup(
        Backup.APP, 1, 5, listOf(Habit(7, "Água", HabitType.COUNT, -1, 8, "cups", startedAt = 1, reminderMinute = 60)),
        listOf(Entry(7, 20000, 6)), listOf(Relapse(1, 7, 99)),
    )

    @Test fun `backup round trip`() = assertEquals(backup, Backup.decode(backup.encode()))

    @Test fun `bad backups are refused`() {
        val bad = listOf(
            "", "hello", "{}", backup.copy(app = "other").encode(), backup.copy(version = 2).encode(),
            backup.copy(entries = listOf(Entry(8, 1, 1))).encode(),
            backup.copy(habits = backup.habits.map { it.copy(target = 0) }).encode(),
        )
        bad.forEach { assertThrows(it, BackupException::class.java) { Backup.decode(it) } }
    }

    @Test fun `formats`() {
        assertEquals("35d 2h 15min 33s", formatElapsed(((35L * 24 + 2) * 60 + 15) * 60_000 + 33_000))
        assertEquals("1h 30m", formatMinutes(90))
        val h = Habit(name = "x", type = HabitType.DURATION, color = 0, target = 30, startedAt = 0)
        assertEquals("35 / 30 min", h.progressText(35))
        assertEquals("1h 7m / 1h 30m", h.copy(target = 90).progressText(67))
        assertEquals("0 / 1 time", h.copy(type = HabitType.COUNT, target = 1).progressText(0))
    }
}
