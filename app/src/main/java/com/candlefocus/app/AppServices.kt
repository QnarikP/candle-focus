package com.candlefocus.app

import android.app.Activity
import com.candlefocus.app.ads.AdsManager
import com.candlefocus.app.audio.AmbiencePlayer
import com.candlefocus.app.auth.GoogleAuth
import com.candlefocus.app.data.Store
import com.candlefocus.core.candle.CandleCatalog
import com.candlefocus.core.rewards.PointsAward
import com.candlefocus.core.rewards.Rewards
import com.candlefocus.core.session.ActiveSession
import com.candlefocus.core.session.FocusPlan
import com.candlefocus.core.session.Outcome
import com.candlefocus.core.session.PhaseKind
import com.candlefocus.core.session.Session
import com.candlefocus.core.stats.Analytics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.ZoneId

/** What the "candle finished" card shows. */
data class FinishResult(val session: Session, val award: PointsAward)

/** Connects the screens to storage, sessions, points, sound, sign-in and ads. */
class AppServices(activity: Activity) {
    val store = Store(activity)
    val auth = GoogleAuth(activity)
    val ads = AdsManager(activity)
    val sound = AmbiencePlayer()

    private val _result = MutableStateFlow<FinishResult?>(null)
    val result: StateFlow<FinishResult?> = _result.asStateFlow()

    /** Bumped when the user comes back to the app, so the flame wavers. */
    private val _gust = MutableStateFlow(0)
    val gust: StateFlow<Int> = _gust.asStateFlow()

    val zone: ZoneId get() = ZoneId.systemDefault()

    fun start(plan: FocusPlan, task: String, tag: String, now: Long = System.currentTimeMillis()) {
        val s = store.update {
            if (it.active != null) it
            else it.copy(active = ActiveSession(now, plan, task.trim(), tag.trim(), it.candleId, it.strict, it.graceSeconds))
        }
        s.active?.let { playAmbience(it.candleId) }
    }

    fun playAmbience(candleId: String) {
        val st = store.state.value
        sound.play(st.ambience ?: CandleCatalog.byId(candleId).ambience)
    }

    /** Called every frame by the Focus screen: finishes the candle when time is up. */
    fun tick(now: Long = System.currentTimeMillis()) {
        val a = store.state.value.active ?: return
        if (a.awaySince != null) return
        if (a.phaseAt(now).kind == PhaseKind.DONE) finish(Outcome.COMPLETED, now)
    }

    fun onLeaveApp(now: Long = System.currentTimeMillis()) {
        store.update { st -> st.active?.let { st.copy(active = it.leave(now)) } ?: st }
        sound.stop()
    }

    fun onReturnToApp(now: Long = System.currentTimeMillis()) {
        val a = store.state.value.active ?: return
        val since = a.awaySince
        val (back, blown) = a.comeBack(now)
        if (blown && since != null) {
            store.update { it.copy(active = back) }
            finish(Outcome.BLOWN_OUT, since)
            return
        }
        store.update { it.copy(active = back) }
        _gust.value++
        val ph = back.phaseAt(now)
        if (ph.kind == PhaseKind.DONE) finish(Outcome.COMPLETED, now)
        else if (ph.kind == PhaseKind.FOCUS) playAmbience(back.candleId)
    }

    fun endEarly(now: Long = System.currentTimeMillis()) {
        val a = store.state.value.active ?: return
        // Tapping "put it out" in the very last moment still counts as finished.
        finish(if (a.phaseAt(now).kind == PhaseKind.DONE) Outcome.COMPLETED else Outcome.ENDED_EARLY, now)
    }

    private fun finish(outcome: Outcome, endTime: Long) {
        val st = store.state.value
        val a = st.active ?: return
        val draft = a.finish(endTime, outcome)
        // Count today's finished candle too, so every session of a day gets the same streak bonus.
        val streak = if (outcome == Outcome.COMPLETED) {
            Analytics.currentStreak(st.sessions + draft.copy(outcome = Outcome.COMPLETED), LocalDate.now(zone), zone) - 1
        } else 0
        val award = Rewards.award((draft.focusedMs / 60_000L).toInt(), outcome, a.interruptions, streak)
        val session = draft.copy(points = award.total)
        store.update { it.copy(active = null, sessions = it.sessions + session, wallet = it.wallet.earn(award.total)) }
        sound.stop()
        _result.value = FinishResult(session, award)
    }

    fun rate(sessionId: Long, rating: Int) {
        store.update { st -> st.copy(sessions = st.sessions.map { if (it.id == sessionId) it.copy(rating = rating.coerceIn(1, 5)) else it }) }
        _result.value = _result.value?.let { r -> r.copy(session = r.session.copy(rating = rating)) }
    }

    fun dismissResult() { _result.value = null }

    /** Unlocks (if needed) and selects a candle. Returns false when there are not enough points. */
    fun chooseCandle(id: String): Boolean {
        val candle = CandleCatalog.byId(id)
        var ok = true
        store.update { st ->
            when {
                candle.id in st.owned -> st.copy(candleId = candle.id)
                st.wallet.canAfford(candle.price) -> st.copy(wallet = st.wallet.pay(candle.price), owned = st.owned + candle.id, candleId = candle.id)
                else -> { ok = false; st }
            }
        }
        return ok
    }

    fun release() = sound.release()
}
