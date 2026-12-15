package com.candlefocus.core.session

import kotlin.math.max
import kotlin.math.min

enum class PhaseKind { FOCUS, BREAK, DONE }

/** Where a running session is right now. */
data class Phase(
    val kind: PhaseKind,
    /** 0-based focus round (for Pomodoro plans). */
    val round: Int,
    /** Time left in the current focus block or break. */
    val remainingMs: Long,
    /** Length of the current block or break. */
    val lengthMs: Long,
    /** Focus time so far, breaks not counted. */
    val focusedMs: Long,
    /** How far the candle has burned, 0..1 (only focus time melts wax). */
    val candleProgress: Float,
)

/**
 * A session that is burning right now. Immutable: every event returns a new copy, so the
 * app can save it after each change and resume it after the phone restarts the app.
 *
 * Time always comes from the caller (epoch ms), which keeps this testable.
 */
data class ActiveSession(
    val startedAt: Long,
    val plan: FocusPlan,
    val task: String,
    val tag: String,
    val candleId: String,
    /** Strict mode: leaving the app for more than [graceSeconds] of focus time blows the candle out. */
    val strict: Boolean,
    val graceSeconds: Int = DEFAULT_GRACE_SECONDS,
    /** When the user left the app, or null while the app is open. */
    val awaySince: Long? = null,
    val interruptions: Int = 0,
) {
    /** The state at [now]. After the plan ends this keeps returning [PhaseKind.DONE]. */
    fun phaseAt(now: Long): Phase {
        val elapsed = max(0L, now - startedAt)
        val focusMs = plan.focusMinutes * 60_000L
        val breakMs = plan.breakMinutes * 60_000L
        var t = elapsed
        for (round in 0 until plan.rounds) {
            if (t < focusMs) {
                val focused = round * focusMs + t
                return Phase(PhaseKind.FOCUS, round, focusMs - t, focusMs, focused, progress(focused))
            }
            t -= focusMs
            val isLast = round == plan.rounds - 1
            if (!isLast && breakMs > 0) {
                if (t < breakMs) {
                    val focused = (round + 1) * focusMs
                    return Phase(PhaseKind.BREAK, round, breakMs - t, breakMs, focused, progress(focused))
                }
                t -= breakMs
            }
        }
        return Phase(PhaseKind.DONE, plan.rounds - 1, 0L, 0L, plan.totalFocusMs, 1f)
    }

    fun endsAt(): Long = startedAt + plan.totalMs

    /** The user left the app (screen off, home button, another app). */
    fun leave(now: Long): ActiveSession = if (awaySince != null) this else copy(awaySince = now)

    /**
     * The user came back. Returns the updated session and whether the candle blew out:
     * in strict mode after more than the grace time of focus away, in relaxed mode after
     * more than [RELAXED_MAX_AWAY_MS] (so a candle can't "burn" with the phone in a drawer).
     */
    fun comeBack(now: Long): Pair<ActiveSession, Boolean> {
        val since = awaySince ?: return this to false
        val back = copy(awaySince = null)
        val focusAway = phaseAt(now).focusedMs - phaseAt(since).focusedMs
        // Short glances (under 3 s of focus time) do not count as interruptions.
        if (focusAway < GLANCE_MS) return back to false
        val counted = back.copy(interruptions = interruptions + 1)
        val blown = if (strict) focusAway > graceSeconds * 1000L else focusAway > RELAXED_MAX_AWAY_MS
        return counted to blown
    }

    /**
     * Turns this into a stored [Session]. For a blown-out candle pass the moment the user
     * left ([awaySince]) as [endTime], so time away is not counted as focus.
     */
    fun finish(endTime: Long, outcome: Outcome, rating: Int = 0, points: Int = 0): Session {
        val end = if (outcome == Outcome.COMPLETED) max(endTime, endsAt()) else endTime
        val focused = if (outcome == Outcome.COMPLETED) plan.totalFocusMs else phaseAt(end).focusedMs
        return Session(
            id = startedAt,
            startedAt = startedAt,
            endedAt = min(end, endsAt()).coerceAtLeast(startedAt),
            plannedMinutes = plan.totalFocusMinutes,
            focusedMs = focused,
            task = task.trim().take(MAX_TEXT),
            tag = tag.trim().take(MAX_TEXT),
            candleId = candleId,
            outcome = outcome,
            interruptions = interruptions,
            rating = rating.coerceIn(0, 5),
            points = points,
        )
    }

    private fun progress(focusedMs: Long): Float =
        (focusedMs.toDouble() / plan.totalFocusMs).toFloat().coerceIn(0f, 1f)

    companion object {
        const val DEFAULT_GRACE_SECONDS = 15
        const val GLANCE_MS = 3_000L
        /** Relaxed mode: away longer than this (in focus time) also puts the candle out. */
        const val RELAXED_MAX_AWAY_MS = 10 * 60_000L
        const val MAX_TEXT = 60
    }
}
