package com.candlefocus.core.session

/** How a focus session ended. */
enum class Outcome {
    /** The candle burned all the way down: the job is done. */
    COMPLETED,

    /** The user stopped early. */
    ENDED_EARLY,

    /** Strict mode: the user left the app too long and the candle blew out. */
    BLOWN_OUT,
}

/** A finished focus session, as stored and analysed. Times are epoch milliseconds. */
data class Session(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long,
    /** Minutes the user planned to focus (all rounds together). */
    val plannedMinutes: Int,
    /** Time actually spent focusing, without breaks. */
    val focusedMs: Long,
    /** What the user worked on, e.g. "Linear algebra homework". */
    val task: String,
    /** Optional subject or project the task belongs to, e.g. "Math". */
    val tag: String,
    val candleId: String,
    val outcome: Outcome,
    /** How many times the user left the app during the session. */
    val interruptions: Int,
    /** Self rating after the session, 1..5, or 0 when skipped. */
    val rating: Int = 0,
    /** Points earned for this session. */
    val points: Int = 0,
) {
    val focusedMinutes: Double get() = focusedMs / 60_000.0
    val completed: Boolean get() = outcome == Outcome.COMPLETED

    /** The label analytics groups by: the tag when set, else the task. */
    val subject: String get() = tag.ifBlank { task.ifBlank { "Untitled" } }
}

/**
 * The plan for one candle: [rounds] focus blocks of [focusMinutes], with [breakMinutes]
 * between them (a Pomodoro-style plan). A single session is rounds = 1, breakMinutes = 0.
 * The candle melts only during focus blocks and rests (flame out) during breaks.
 */
data class FocusPlan(
    val focusMinutes: Int,
    val rounds: Int = 1,
    val breakMinutes: Int = 0,
) {
    init {
        require(focusMinutes in 1..MAX_FOCUS_MINUTES) { "focusMinutes out of range: $focusMinutes" }
        require(rounds in 1..MAX_ROUNDS) { "rounds out of range: $rounds" }
        require(breakMinutes in 0..MAX_BREAK_MINUTES) { "breakMinutes out of range: $breakMinutes" }
    }

    val totalFocusMs: Long get() = focusMinutes * rounds * 60_000L
    val totalMs: Long get() = totalFocusMs + breakMinutes * (rounds - 1) * 60_000L
    val totalFocusMinutes: Int get() = focusMinutes * rounds

    companion object {
        const val MAX_FOCUS_MINUTES = 240
        const val MAX_ROUNDS = 8
        const val MAX_BREAK_MINUTES = 30

        val presets: List<Pair<String, FocusPlan>> = listOf(
            "15 min" to FocusPlan(15),
            "25 min" to FocusPlan(25),
            "45 min" to FocusPlan(45),
            "60 min" to FocusPlan(60),
            "90 min" to FocusPlan(90),
            "Pomodoro 4×25" to FocusPlan(25, rounds = 4, breakMinutes = 5),
        )
    }
}
