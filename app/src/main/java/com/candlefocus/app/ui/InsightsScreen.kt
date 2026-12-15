package com.candlefocus.app.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.candlefocus.app.AppServices
import com.candlefocus.app.ads.BannerAd
import com.candlefocus.app.data.AppState
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.data.CsvExport
import com.candlefocus.core.stats.Analytics
import com.candlefocus.core.stats.DateRange
import com.candlefocus.core.stats.RangeKind
import com.candlefocus.core.stats.Report
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(services: AppServices, state: AppState) {
    val zone = services.zone
    var range by remember { mutableStateOf(DateRange.week(LocalDate.now(zone))) }
    var pickCustom by remember { mutableStateOf(false) }
    val report = remember(state.sessions, range) { Analytics.report(state.sessions, range, zone) }
    val adsReady by services.ads.ready.collectAsState()
    val context = LocalContext.current

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("Your focus", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            RangeKind.entries.forEachIndexed { i, k ->
                SegmentedButton(
                    selected = range.kind == k,
                    onClick = {
                        val today = LocalDate.now(zone)
                        when (k) {
                            RangeKind.WEEK -> range = DateRange.week(today)
                            RangeKind.MONTH -> range = DateRange.month(today)
                            RangeKind.YEAR -> range = DateRange.year(today)
                            RangeKind.CUSTOM -> pickCustom = true
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(i, RangeKind.entries.size),
                    label = { Text(k.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 13.sp) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
            IconButton(onClick = { range = range.previous() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous") }
            Text(label(range), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { range = range.next() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next") }
        }

        if (state.sessions.isEmpty()) {
            SectionCard { Text("No sessions yet. Burn your first candle and your focus story starts here.") }
        } else {
            Text(fmtMinutes(report.totalMinutes), fontSize = 40.sp, fontWeight = FontWeight.Bold)
            val change = report.changePercent
            Row {
                Text("focused · ", color = Warm.Muted)
                if (change == null) Text("no earlier data to compare", color = Warm.Muted)
                else Text(
                    "${if (change >= 0) "▲" else "▼"} ${"%.0f".format(abs(change))}% vs previous",
                    color = if (change >= 0) Warm.Up else Warm.Down,
                )
            }

            Heading("Focus time")
            BarChart(report)
            Heading("By subject")
            if (report.subjects.isEmpty()) Text("No sessions in this period.", color = Warm.Muted)
            val smax = report.subjects.maxOfOrNull { it.minutes }?.coerceAtLeast(1.0) ?: 1.0
            report.subjects.take(8).forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(s.subject, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(96.dp))
                    Box(Modifier.weight(1f).height(10.dp).background(Warm.Card2, RoundedCornerShape(6.dp))) {
                        Box(Modifier.fillMaxWidth((s.minutes / smax).toFloat()).height(10.dp).background(Warm.Accent, RoundedCornerShape(6.dp)))
                    }
                    Text(fmtMinutes(s.minutes), fontSize = 13.sp, color = Warm.Muted, modifier = Modifier.width(70.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
            Heading("When you focus")
            Heatmap(report)
            if (report.bestHour >= 0) {
                Text("You focus most around %02d:00. Plan hard tasks then.".format(report.bestHour), color = Warm.Muted, fontSize = 13.sp)
            }
            Heading("Summary")
            val tiles = listOf(
                "Sessions" to "${report.sessions}",
                "Finished" to if (report.sessions > 0) "${(report.completionRate * 100).toInt()}%" else "–",
                "Avg session" to fmtMinutes(report.avgSessionMinutes),
                "Longest" to fmtMinutes(report.longestSessionMinutes),
                "Focus rating" to if (report.averageRating > 0) "%.1f / 5".format(report.averageRating) else "–",
                "Interruptions" to "%.1f / session".format(report.interruptionsPerSession),
                "Active days" to "${report.activeDays}",
                "Points earned" to "${report.pointsEarned}",
            )
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    row.forEach { (k, v) ->
                        Column(Modifier.weight(1f).background(Warm.Card, RoundedCornerShape(12.dp)).padding(10.dp)) {
                            Text(k, color = Warm.Muted, fontSize = 12.sp)
                            Text(v, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                }
            }
            val today = LocalDate.now(zone)
            Text(
                "Current streak ${Analytics.currentStreak(state.sessions, today, zone)} days · Longest ${Analytics.longestStreak(state.sessions, zone)} days",
                fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
            OutlinedButton(
                onClick = {
                    val csv = CsvExport.toCsv(state.sessions, zone)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "Candle Focus sessions")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(Intent.createChooser(send, "Export sessions"))
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Export all sessions (CSV)") }
        }
        Spacer(Modifier.height(12.dp))
        if (adsReady) BannerAd(services.ads.bannerId)
        Spacer(Modifier.height(12.dp))
    }

    if (pickCustom) {
        val picker = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { pickCustom = false },
            confirmButton = {
                TextButton(
                    enabled = picker.selectedStartDateMillis != null,
                    onClick = {
                        val a = picker.selectedStartDateMillis
                        val b = picker.selectedEndDateMillis ?: a
                        if (a != null && b != null) {
                            // The picker returns UTC midnight for the chosen days.
                            val d1 = Instant.ofEpochMilli(a).atZone(ZoneOffset.UTC).toLocalDate()
                            val d2 = Instant.ofEpochMilli(b).atZone(ZoneOffset.UTC).toLocalDate()
                            range = DateRange.custom(d1, d2)
                        }
                        pickCustom = false
                    },
                ) { Text("Show") }
            },
            dismissButton = { TextButton(onClick = { pickCustom = false }) { Text("Cancel") } },
        ) {
            DateRangePicker(state = picker, modifier = Modifier.height(480.dp))
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text.uppercase(), color = Warm.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

/** One series in one color. Tap a bar to read its exact value. */
@Composable
private fun BarChart(report: Report) {
    var selected by remember(report) { mutableStateOf(-1) }
    val buckets = report.buckets
    val max = buckets.maxOfOrNull { it.minutes }?.coerceAtLeast(1.0) ?: 1.0
    val sel = buckets.getOrNull(selected)
    Text(
        if (sel != null) "${sel.label}: ${fmtMinutes(sel.minutes)}" else "Tallest bar: ${fmtMinutes(max)} · tap a bar",
        color = Warm.Muted, fontSize = 12.sp,
    )
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .pointerInput(buckets) {
                detectTapGestures { p -> selected = (p.x / (size.width.toFloat() / buckets.size)).toInt().coerceIn(0, buckets.size - 1) }
            },
    ) {
        val n = buckets.size.coerceAtLeast(1)
        val slot = size.width / n
        val gap = 2.dp.toPx()
        val barW = (slot - gap).coerceAtMost(26.dp.toPx())
        drawLine(Warm.Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        buckets.forEachIndexed { i, b ->
            val h = (b.minutes / max).toFloat() * (size.height - 4.dp.toPx())
            if (h <= 0f) return@forEachIndexed
            val x = i * slot + (slot - barW) / 2f
            drawRoundRect(
                if (i == selected) Warm.Accent2 else Warm.Accent,
                topLeft = Offset(x, size.height - h), size = Size(barW, h), cornerRadius = CornerRadius(4.dp.toPx()),
            )
            // Square off the bottom so only the data end is rounded.
            drawRect(if (i == selected) Warm.Accent2 else Warm.Accent, topLeft = Offset(x, size.height - minOf(h, 4.dp.toPx())), size = Size(barW, minOf(h, 4.dp.toPx())))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        val step = if (buckets.size > 14) 5 else 1
        buckets.forEachIndexed { i, b ->
            Text(
                if (i % step == 0 || i == buckets.lastIndex) b.label else "",
                fontSize = 10.sp, color = Warm.Muted, maxLines = 1, modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Weekday × hour grid: one warm hue, darker cells = less focus. */
@Composable
private fun Heatmap(report: Report) {
    val max = report.heatmap.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    var picked by remember(report) { mutableStateOf<Pair<Int, Int>?>(null) }
    picked?.let { (d, h) -> Text("${days[d]} %02d:00 · %s".format(h, fmtMinutes(report.heatmap[d][h])), color = Warm.Muted, fontSize = 12.sp) }
    report.heatmap.forEachIndexed { d, row ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
            Text(days[d], fontSize = 10.sp, color = Warm.Muted, modifier = Modifier.width(30.dp))
            row.forEachIndexed { h, m ->
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .padding(1.dp)
                        .background(
                            if (m > 0) Color(1f, 0.67f, 0.27f, (0.15f + 0.85f * (m / max)).toFloat()) else Warm.Cell,
                            RoundedCornerShape(2.dp),
                        )
                        .pointerInput(d, h) { detectTapGestures { picked = d to h } },
                )
            }
        }
    }
    Row {
        Spacer(Modifier.width(30.dp))
        (0 until 24).forEach { h -> Text(if (h % 6 == 0) "$h" else "", fontSize = 9.sp, color = Warm.Muted, modifier = Modifier.weight(1f)) }
    }
}

private fun label(r: DateRange): String {
    val md = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    return when (r.kind) {
        RangeKind.WEEK, RangeKind.CUSTOM -> "${r.start.format(md)} – ${r.end.format(md)}, ${r.end.year}"
        RangeKind.MONTH -> r.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        RangeKind.YEAR -> "${r.start.year}"
    }
}
