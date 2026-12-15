package com.candlefocus.app

import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.candlefocus.core.session.FocusPlan
import com.candlefocus.core.session.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppServicesTest {
    private lateinit var s: AppServices
    private val min = 60_000L

    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        s = AppServices(activity)
        s.store.clearAll()
    }

    @Test
    fun store_roundTrip_and_clearAll() {
        s.store.update { it.copy(strict = true, weeklyGoalMinutes = 300, wallet = it.wallet.earn(42)) }
        val reopened = com.candlefocus.app.data.Store(ApplicationProvider.getApplicationContext())
        assertTrue(reopened.state.value.strict)
        assertEquals(300, reopened.state.value.weeklyGoalMinutes)
        assertEquals(42, reopened.state.value.wallet.balance)
        reopened.clearAll()
        assertFalse(reopened.state.value.strict)
        assertEquals(0, reopened.state.value.wallet.balance)
        assertFalse(com.candlefocus.app.data.Store(ApplicationProvider.getApplicationContext()).state.value.strict)
    }

    @Test
    fun activeSession_survivesRestart() {
        s.start(FocusPlan(25), "task", "tag", now = 1_000_000L)
        val reopened = com.candlefocus.app.data.Store(ApplicationProvider.getApplicationContext())
        assertNotNull(reopened.state.value.active)
        assertEquals("task", reopened.state.value.active!!.task)
    }

    @Test
    fun completes_and_awardsPointsOnce() {
        val t0 = System.currentTimeMillis()
        s.start(FocusPlan(25), "t", "", now = t0)
        s.tick(t0 + 10 * min)
        assertNull(s.result.value)
        s.tick(t0 + 26 * min)
        val r = s.result.value!!
        assertEquals(Outcome.COMPLETED, r.session.outcome)
        assertTrue(r.award.total > 0)
        assertEquals(r.award.total, s.store.state.value.wallet.balance)
        s.tick(t0 + 27 * min)
        assertEquals(1, s.store.state.value.sessions.size)
        assertEquals(r.award.total, s.store.state.value.wallet.balance)
        assertNull(s.store.state.value.active)
    }

    @Test
    fun strictLeave_blowsOut_noPoints() {
        val t0 = System.currentTimeMillis()
        s.store.update { it.copy(strict = true) }
        s.start(FocusPlan(15), "t", "", now = t0)
        s.onLeaveApp(t0 + 1_000)
        s.onReturnToApp(t0 + 1_000 + min)
        val r = s.result.value!!
        assertEquals(Outcome.BLOWN_OUT, r.session.outcome)
        assertEquals(0, r.session.points)
        assertEquals(0, s.store.state.value.wallet.balance)
        assertNull(s.store.state.value.active)
    }

    @Test
    fun relaxedLeave_countsInterruption_keepsBurning() {
        val t0 = System.currentTimeMillis()
        s.start(FocusPlan(15), "t", "", now = t0)
        s.onLeaveApp(t0 + 1_000)
        s.onReturnToApp(t0 + 1_000 + min)
        assertNull(s.result.value)
        assertEquals(1, s.store.state.value.active!!.interruptions)
    }

    @Test
    fun relaxedLeave_tooLong_putsCandleOut() {
        val t0 = System.currentTimeMillis()
        s.start(FocusPlan(60), "t", "", now = t0)
        s.onLeaveApp(t0 + 1_000)
        s.onReturnToApp(t0 + 1_000 + 11 * min)
        assertEquals(Outcome.BLOWN_OUT, s.result.value!!.session.outcome)
        assertEquals(0, s.result.value!!.session.points)
    }

    @Test
    fun endEarly_givesNoPoints() {
        val t0 = System.currentTimeMillis()
        s.start(FocusPlan(25), "t", "", now = t0)
        s.endEarly(t0 + 5 * min)
        val r = s.result.value!!
        assertEquals(Outcome.ENDED_EARLY, r.session.outcome)
        assertEquals(0, r.award.total)
        assertEquals(1, s.store.state.value.sessions.size)
    }

    @Test
    fun chooseCandle_needsPoints() {
        assertFalse(s.chooseCandle("lavender"))
        assertFalse("lavender" in s.store.state.value.owned)
        s.store.update { it.copy(wallet = it.wallet.earn(150)) }
        assertTrue(s.chooseCandle("lavender"))
        val st = s.store.state.value
        assertEquals("lavender", st.candleId)
        assertTrue("lavender" in st.owned)
        assertEquals(0, st.wallet.balance)
        // already owned: free to reselect
        assertTrue(s.chooseCandle("lavender"))
        assertEquals(0, s.store.state.value.wallet.balance)
    }
}
