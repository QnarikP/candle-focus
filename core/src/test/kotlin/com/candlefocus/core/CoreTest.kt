package com.candlefocus.core

import com.candlefocus.core.audio.AmbienceSynth
import com.candlefocus.core.candle.Ambience
import com.candlefocus.core.candle.CandleCatalog
import com.candlefocus.core.candle.CandleShape
import com.candlefocus.core.candle.MeltModel
import com.candlefocus.core.data.Codec
import com.candlefocus.core.data.CsvExport
import com.candlefocus.core.rewards.Rewards
import com.candlefocus.core.rewards.Wallet
import com.candlefocus.core.session.ActiveSession
import com.candlefocus.core.session.FocusPlan
import com.candlefocus.core.session.Outcome
import com.candlefocus.core.session.PhaseKind
import com.candlefocus.core.session.Session
import com.candlefocus.core.shop.ShopLinks
import com.candlefocus.core.stats.Analytics
import com.candlefocus.core.stats.DateRange
import com.candlefocus.core.stats.RangeKind
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CandleTest {
    @Test fun catalogIdsUniqueAndStarterExists() {
        val ids = CandleCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(CandleCatalog.starterIds.size >= 2)
        assertEquals("ivory", CandleCatalog.byId("nope").id)
    }

    @Test fun candleShrinksSteadilyToAStub() {
        for (c in CandleCatalog.all) {
            val m = MeltModel(c, 42)
            var last = 2f
            for (i in 0..100) {
                val s = m.stateAt(i / 100f)
                assertTrue(s.height <= last, "${c.id} grew at $i")
                last = s.height
            }
            assertEquals(1f, m.stateAt(0f).height)
            assertTrue(m.stateAt(1f).height in 0.05f..0.1f)
            assertEquals(0f, m.stateAt(1f).flame)
            assertEquals(1f, m.stateAt(0.5f).flame)
        }
    }

    @Test fun dripsStayOnTheCandleAndDependOnSeed() {
        val c = CandleCatalog.byId("midnight")
        val a = MeltModel(c, 1)
        val b = MeltModel(c, 2)
        assertTrue(a.plannedDrips() != b.plannedDrips())
        assertEquals(a.plannedDrips(), MeltModel(c, 1).plannedDrips())
        for (i in 0..50) {
            val s = a.stateAt(i / 50f)
            for (d in s.drips) {
                assertTrue(d.top <= s.height + s.rim + 1e-4f)
                assertTrue(d.bottom >= 0f && d.bottom < d.top)
                assertTrue(abs(d.x) <= 1f)
            }
        }
        assertTrue(a.stateAt(0.7f).drips.isNotEmpty())
    }

    @Test fun meltChangesSmoothlyFrameToFrame() {
        // Over a whole burn, nothing about a drip jumps between two close moments.
        for (c in CandleCatalog.all) {
            val m = MeltModel(c, 5)
            var prev = m.stateAt(0f)
            for (i in 1..4000) {
                val s = m.stateAt(i / 4000f)
                assertTrue(abs(s.height - prev.height) < 0.001f)
                assertTrue(abs(s.shoulder - prev.shoulder) < 0.01f)
                val before = prev.drips.associateBy { it.x }
                for (d in s.drips) {
                    val p = before[d.x] ?: run { assertTrue(d.alpha < 0.1f, "${c.id} drip popped in at $i"); null } ?: continue
                    assertTrue(abs(d.alpha - p.alpha) < 0.1f, "${c.id} drip alpha jumped at $i")
                    assertTrue(abs(d.width - p.width) < 0.01f)
                }
                val now = s.drips.associateBy { it.x }
                for (p in prev.drips) if (p.x !in now) assertTrue(p.alpha < 0.1f, "${c.id} drip vanished at $i")
                prev = s
            }
        }
    }

    @Test fun jarsDoNotDrip() {
        val jar = CandleCatalog.all.first { it.shape == CandleShape.JAR }
        val m = MeltModel(jar, 9)
        assertTrue(m.stateAt(0.8f).drips.isEmpty())
        assertTrue(m.stateAt(0.8f).soot > m.stateAt(0.1f).soot)
    }
}

class SessionTest {
    private val t0 = 1_700_000_000_000L
    private val min = 60_000L

    @Test fun singlePlanRunsThenEnds() {
        val a = ActiveSession(t0, FocusPlan(25), "Essay", "English", "ivory", strict = false)
        val mid = a.phaseAt(t0 + 10 * min)
        assertEquals(PhaseKind.FOCUS, mid.kind)
        assertEquals(15 * min, mid.remainingMs)
        assertEquals(0.4f, mid.candleProgress, 1e-4f)
        assertEquals(PhaseKind.DONE, a.phaseAt(t0 + 26 * min).kind)
    }

    @Test fun pomodoroBreaksDoNotMeltWax() {
        val a = ActiveSession(t0, FocusPlan(25, rounds = 2, breakMinutes = 5), "", "", "ivory", false)
        val br = a.phaseAt(t0 + 27 * min)
        assertEquals(PhaseKind.BREAK, br.kind)
        assertEquals(0.5f, br.candleProgress, 1e-4f)
        assertEquals(0.5f, a.phaseAt(t0 + 29 * min).candleProgress, 1e-4f)
        val second = a.phaseAt(t0 + 40 * min)
        assertEquals(PhaseKind.FOCUS, second.kind)
        assertEquals(1, second.round)
        assertEquals(PhaseKind.DONE, a.phaseAt(t0 + 55 * min).kind)
        assertEquals(t0 + 55 * min, a.endsAt())
    }

    @Test fun strictModeBlowsOutAfterGrace() {
        val a = ActiveSession(t0, FocusPlan(25), "", "", "ivory", strict = true, graceSeconds = 15)
        val (short, blownShort) = a.leave(t0 + min).comeBack(t0 + min + 10_000)
        assertFalse(blownShort)
        assertEquals(1, short.interruptions)
        val (_, blown) = a.leave(t0 + min).comeBack(t0 + min + 20_000)
        assertTrue(blown)
        val (glance, _) = a.leave(t0 + min).comeBack(t0 + min + 1_000)
        assertEquals(0, glance.interruptions)
    }

    @Test fun relaxedModeOnlyCounts() {
        val a = ActiveSession(t0, FocusPlan(25), "", "", "ivory", strict = false)
        val (b, blown) = a.leave(t0).comeBack(t0 + 5 * min)
        assertFalse(blown)
        assertEquals(1, b.interruptions)
        // Leaving the phone for a long time doesn't count as focus, even in relaxed mode.
        val (_, longAway) = a.leave(t0).comeBack(t0 + 11 * min)
        assertTrue(longAway)
    }

    @Test fun leavingDuringBreakIsFine() {
        val a = ActiveSession(t0, FocusPlan(25, 2, 5), "", "", "ivory", strict = true)
        val (_, blown) = a.leave(t0 + 25 * min + 1000).comeBack(t0 + 29 * min)
        assertFalse(blown)
    }

    @Test fun finishCountsFocusOnly() {
        val a = ActiveSession(t0, FocusPlan(25, 2, 5), " Read ", "Bio", "ivory", false)
        val done = a.finish(t0 + 90 * min, Outcome.COMPLETED, rating = 9)
        assertEquals(50 * min, done.focusedMs)
        assertEquals("Read", done.task)
        assertEquals(5, done.rating)
        val early = a.finish(t0 + 10 * min, Outcome.ENDED_EARLY)
        assertEquals(10 * min, early.focusedMs)
    }

    @Test fun planValidates() {
        assertFailsWith<IllegalArgumentException> { FocusPlan(0) }
        assertFailsWith<IllegalArgumentException> { FocusPlan(25, rounds = 99) }
    }
}

class RewardsTest {
    @Test fun onlyFinishedCandlesEarn() {
        assertEquals(0, Rewards.award(25, Outcome.ENDED_EARLY, 0, 3).total)
        assertEquals(0, Rewards.award(25, Outcome.BLOWN_OUT, 0, 3).total)
        val a = Rewards.award(50, Outcome.COMPLETED, interruptions = 0, streakDays = 0)
        assertEquals(50, a.base)
        assertEquals(20, a.blockBonus)
        assertEquals(14, a.calmBonus)
        assertEquals(84, a.total)
        val capped = Rewards.award(50, Outcome.COMPLETED, interruptions = 2, streakDays = 100)
        assertEquals(0, capped.calmBonus)
        assertEquals(35, capped.streakBonus)
    }

    @Test fun levelsAndWallet() {
        assertEquals(1, Rewards.level(0))
        assertEquals(2, Rewards.level(50))
        assertEquals(3, Rewards.level(200))
        assertEquals(200, Rewards.pointsForLevel(3))
        val w = Wallet().earn(300)
        assertTrue(w.canAfford(300))
        assertEquals(50, w.pay(250).balance)
        assertFailsWith<IllegalArgumentException> { w.pay(301) }
    }
}

class AnalyticsTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(date: String, hour: Int): Long =
        LocalDate.parse(date).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun s(date: String, hour: Int, minutes: Int, tag: String, outcome: Outcome = Outcome.COMPLETED, rating: Int = 4) = Session(
        id = at(date, hour), startedAt = at(date, hour), endedAt = at(date, hour) + minutes * 60_000L,
        plannedMinutes = minutes, focusedMs = minutes * 60_000L, task = "t-$tag", tag = tag,
        candleId = "ivory", outcome = outcome, interruptions = 1, rating = rating, points = minutes,
    )

    private val data = listOf(
        s("2026-12-07", 9, 30, "Math"),       // Monday
        s("2026-12-08", 9, 60, "Math"),
        s("2026-12-08", 20, 25, "History"),
        s("2026-12-10", 9, 15, "Math", Outcome.ENDED_EARLY, 0),
        s("2026-12-01", 9, 40, "Math"),       // previous week
        s("2026-11-15", 9, 40, "Bio"),
    )

    @Test fun weekReport() {
        val r = Analytics.report(data, DateRange.week(LocalDate.parse("2026-12-09")), zone)
        assertEquals(RangeKind.WEEK, r.range.kind)
        assertEquals(LocalDate.parse("2026-12-07"), r.range.start)
        assertEquals(130.0, r.totalMinutes, 1e-9)
        assertEquals(4, r.sessions)
        assertEquals(3, r.completed)
        assertEquals(7, r.buckets.size)
        assertEquals(85.0, r.buckets[1].minutes, 1e-9)
        assertEquals("Math", r.subjects.first().subject)
        assertEquals(9, r.bestHour)
        assertEquals(105.0, r.heatmap[0][9] + r.heatmap[1][9] + r.heatmap[3][9] - 0.0, 1e-9)
        assertEquals(4.0, r.averageRating, 1e-9)
        assertEquals(40.0, r.previousTotalMinutes, 1e-9)
        assertEquals(225.0, assertNotNull(r.changePercent), 1e-9)
        assertEquals(3, r.activeDays)
    }

    @Test fun yearUsesMonthlyBars() {
        val r = Analytics.report(data, DateRange.year(LocalDate.parse("2026-06-01")), zone)
        assertEquals(12, r.buckets.size)
        assertEquals(40.0, r.buckets[10].minutes, 1e-9)
        assertEquals(170.0, r.buckets[11].minutes, 1e-9)
    }

    @Test fun customRangeAndNavigation() {
        val c = DateRange.custom(LocalDate.parse("2026-12-10"), LocalDate.parse("2026-12-01"))
        assertEquals(LocalDate.parse("2026-12-01"), c.start)
        assertEquals(10, c.days)
        assertEquals(LocalDate.parse("2026-11-21"), c.previous().start)
        assertEquals(LocalDate.parse("2026-11-01"), DateRange.month(LocalDate.parse("2026-12-15")).previous().start)
        val r = Analytics.report(data, c, zone)
        assertEquals(170.0, r.totalMinutes, 1e-9)
        assertNull(Analytics.report(emptyList(), c, zone).changePercent)
    }

    @Test fun streaks() {
        val today = LocalDate.parse("2026-12-09")
        assertEquals(2, Analytics.currentStreak(data, today, zone))
        assertEquals(0, Analytics.currentStreak(data, LocalDate.parse("2026-12-20"), zone))
        assertEquals(2, Analytics.longestStreak(data, zone))
    }

    @Test fun recentTasksAreUnique() {
        val r = Analytics.recentTasks(data)
        assertEquals(r.size, r.map { it.first }.toSet().size)
        assertEquals("t-Math", r.first().first)
    }
}

class DataTest {
    @Test fun sessionsRoundTripWithTricklyText() {
        val s = Session(1, 2, 3, 25, 1_500_000, "Read\tchapter\n3 \\ notes", "Bio", "ivory", Outcome.BLOWN_OUT, 2, 4, 0)
        val back = Codec.decodeSessions(Codec.encodeSessions(listOf(s, s.copy(id = 9))) + "\ngarbage\n")
        assertEquals(listOf(s, s.copy(id = 9)), back)
    }

    @Test fun activeRoundTrip() {
        val a = ActiveSession(5, FocusPlan(25, 4, 5), "Essay", "", "rose", true, 20, 77, 3)
        assertEquals(a, Codec.decodeActive(Codec.encodeActive(a)))
        assertEquals(a.copy(awaySince = null), Codec.decodeActive(Codec.encodeActive(a.copy(awaySince = null))))
        assertNull(Codec.decodeActive("nonsense"))
        assertNull(Codec.decodeActive(null))
    }

    @Test fun csvEscapesFormulas() {
        val s = Session(1, 0, 60_000, 1, 60_000, "=HYPERLINK(\"x\")", "a,b", "ivory", Outcome.COMPLETED, 0, 0, 1)
        val csv = CsvExport.toCsv(listOf(s), ZoneOffset.UTC)
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""))
        assertTrue(csv.contains("\"a,b\""))
        assertEquals(2, csv.trim().lines().size)
    }
}

class SoundAndShopTest {
    @Test fun ambienceLoopsAreQuietAndFull() {
        for (k in Ambience.entries) {
            val pcm = AmbienceSynth.loop(k)
            if (k == Ambience.SILENT) { assertEquals(0, pcm.size); continue }
            assertEquals(AmbienceSynth.SAMPLE_RATE * 8, pcm.size)
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue(peak in 10_000..17_000, "$k peak $peak")
        }
    }

    @Test fun shopLinksAreHttpsAndTagged() {
        assertTrue(ShopLinks.links("Rose Blush").all { it.url.startsWith("https://") })
        ShopLinks.affiliateTags = mapOf("amazon" to "tag=test-20")
        try {
            assertTrue(ShopLinks.links().first { it.id == "amazon" }.url.endsWith("&tag=test-20"))
            assertTrue(ShopLinks.hasAffiliateLinks)
        } finally {
            ShopLinks.affiliateTags = emptyMap()
        }
    }
}
