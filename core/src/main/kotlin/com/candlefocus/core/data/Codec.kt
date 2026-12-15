package com.candlefocus.core.data

import com.candlefocus.core.session.ActiveSession
import com.candlefocus.core.session.FocusPlan
import com.candlefocus.core.session.Outcome
import com.candlefocus.core.session.Session
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Plain-text storage for sessions: one line per session, tab-separated, with a version
 * prefix. No JSON library needed, easy to read in a backup, and bad lines are skipped
 * instead of crashing the app.
 */
object Codec {
    private const val V1 = "s1"
    private const val ACTIVE_V1 = "a1"

    fun encodeSessions(list: List<Session>): String = list.joinToString("\n") { encode(it) }

    fun decodeSessions(text: String): List<Session> =
        text.lineSequence().filter { it.isNotBlank() }.mapNotNull { decode(it) }.toList()

    fun encode(s: Session): String = listOf(
        V1, s.id, s.startedAt, s.endedAt, s.plannedMinutes, s.focusedMs,
        esc(s.task), esc(s.tag), esc(s.candleId), s.outcome.name, s.interruptions, s.rating, s.points,
    ).joinToString("\t")

    fun decode(line: String): Session? = runCatching {
        val f = line.split('\t')
        if (f.size < 13 || f[0] != V1) return null
        Session(
            id = f[1].toLong(),
            startedAt = f[2].toLong(),
            endedAt = f[3].toLong(),
            plannedMinutes = f[4].toInt(),
            focusedMs = f[5].toLong().coerceAtLeast(0),
            task = unesc(f[6]),
            tag = unesc(f[7]),
            candleId = unesc(f[8]),
            outcome = Outcome.valueOf(f[9]),
            interruptions = f[10].toInt().coerceAtLeast(0),
            rating = f[11].toInt().coerceIn(0, 5),
            points = f[12].toInt().coerceAtLeast(0),
        )
    }.getOrNull()

    fun encodeActive(a: ActiveSession): String = listOf(
        ACTIVE_V1, a.startedAt, a.plan.focusMinutes, a.plan.rounds, a.plan.breakMinutes,
        esc(a.task), esc(a.tag), esc(a.candleId), a.strict, a.graceSeconds, a.awaySince ?: -1L, a.interruptions,
    ).joinToString("\t")

    fun decodeActive(line: String?): ActiveSession? = runCatching {
        if (line.isNullOrBlank()) return null
        val f = line.split('\t')
        if (f.size < 12 || f[0] != ACTIVE_V1) return null
        ActiveSession(
            startedAt = f[1].toLong(),
            plan = FocusPlan(f[2].toInt(), f[3].toInt(), f[4].toInt()),
            task = unesc(f[5]),
            tag = unesc(f[6]),
            candleId = unesc(f[7]),
            strict = f[8].toBooleanStrict(),
            graceSeconds = f[9].toInt(),
            awaySince = f[10].toLong().takeIf { it >= 0 },
            interruptions = f[11].toInt(),
        )
    }.getOrNull()

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "")

    private fun unesc(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    't' -> sb.append('\t'); 'n' -> sb.append('\n'); else -> sb.append(s[i + 1])
                }
                i += 2
            } else { sb.append(c); i++ }
        }
        return sb.toString()
    }
}

/** CSV export for spreadsheets (Excel, Google Sheets). */
object CsvExport {
    private val fmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun toCsv(list: List<Session>, zone: ZoneId): String = buildString {
        append("date,task,subject,candle,planned_min,focused_min,outcome,interruptions,rating,points\n")
        for (s in list.sortedBy { it.startedAt }) {
            append(Instant.ofEpochMilli(s.startedAt).atZone(zone).format(fmt)).append(',')
            append(cell(s.task)).append(',')
            append(cell(s.tag)).append(',')
            append(cell(s.candleId)).append(',')
            append(s.plannedMinutes).append(',')
            append(String.format(java.util.Locale.US, "%.1f", s.focusedMinutes)).append(',')
            append(s.outcome.name.lowercase()).append(',')
            append(s.interruptions).append(',')
            append(s.rating).append(',')
            append(s.points).append('\n')
        }
    }

    /** Quotes a cell and stops spreadsheet formula injection (cells starting with = + - @). */
    private fun cell(v: String): String {
        val safe = if (v.isNotEmpty() && v[0] in "=+-@") "'$v" else v
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
}
