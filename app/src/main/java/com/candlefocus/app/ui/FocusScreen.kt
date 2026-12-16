package com.candlefocus.app.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.candlefocus.app.AppServices
import com.candlefocus.app.data.AppState
import com.candlefocus.app.ui.candle.CandleView
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.candle.CandleCatalog
import com.candlefocus.core.session.ActiveSession
import com.candlefocus.core.session.FocusPlan
import com.candlefocus.core.session.PhaseKind
import com.candlefocus.core.stats.Analytics

@Composable
fun FocusScreen(services: AppServices, state: AppState) {
    val active = state.active
    if (active != null) Running(services, active) else Setup(services, state)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Setup(services: AppServices, state: AppState) {
    val candle = CandleCatalog.byId(state.candleId)
    var task by rememberSaveable { mutableStateOf("") }
    var tag by rememberSaveable { mutableStateOf("") }
    var presetIndex by rememberSaveable { mutableStateOf(1) }
    var customMinutes by rememberSaveable { mutableStateOf(25f) }
    val plan = if (presetIndex >= 0) FocusPlan.presets[presetIndex].second else FocusPlan(customMinutes.toInt())
    val recent = remember(state.sessions.size) { Analytics.recentTasks(state.sessions, 5) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        CandleView(
            candle = candle, seed = 1L, progress = 0f, lit = false,
            modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(20.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(candle.name, fontWeight = FontWeight.Bold)
        Text("Pick another one in Candles", color = Warm.Muted, fontSize = 13.sp)

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = task, onValueChange = { task = it.take(ActiveSession.MAX_TEXT) },
            label = { Text("What are you working on?") }, placeholder = { Text("e.g. Linear algebra homework") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = tag, onValueChange = { tag = it.take(ActiveSession.MAX_TEXT) },
            label = { Text("Subject or project (optional)") }, placeholder = { Text("e.g. Math") },
            singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        )
        if (recent.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                recent.forEach { (t, g) ->
                    FilterChip(selected = false, onClick = { task = t; tag = g }, label = { Text(if (g.isBlank()) t else "$t · $g", fontSize = 12.sp) })
                }
            }
        }

        Text("How long should the candle burn?", color = Warm.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusPlan.presets.forEachIndexed { i, (label, _) ->
                FilterChip(
                    selected = presetIndex == i, onClick = { presetIndex = i }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Warm.Accent, selectedLabelColor = Warm.OnAccent),
                )
            }
            // The length slider stays hidden until the user asks for a custom time.
            FilterChip(
                selected = presetIndex == -1, onClick = { presetIndex = -1 }, label = { Text("Custom") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Warm.Accent, selectedLabelColor = Warm.OnAccent),
            )
        }
        if (presetIndex == -1) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Custom length", color = Warm.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${customMinutes.toInt()} min", color = Warm.Muted, fontSize = 13.sp)
            }
            Slider(value = customMinutes, onValueChange = { customMinutes = it }, valueRange = 5f..180f, steps = 34)
        }
        Text(
            if (plan.rounds > 1) "${plan.rounds} rounds of ${plan.focusMinutes} min with ${plan.breakMinutes} min breaks. The candle rests during breaks."
            else "The candle burns for ${plan.focusMinutes} minutes, then it's gone.",
            color = Warm.Muted, fontSize = 13.sp,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Strict mode", fontWeight = FontWeight.Bold)
                Text("Leaving the app for more than ${state.graceSeconds} s blows the candle out", color = Warm.Muted, fontSize = 13.sp)
            }
            Switch(checked = state.strict, onCheckedChange = { v -> services.store.update { it.copy(strict = v) } })
        }
        Button(onClick = { services.start(plan, task, tag) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Light the candle", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Running(services: AppServices, active: ActiveSession) {
    val candle = CandleCatalog.byId(active.candleId)
    val gust by services.gust.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmEnd by remember { mutableStateOf(false) }

    LaunchedEffect(active.startedAt) {
        while (true) {
            withFrameMillis { }
            now = System.currentTimeMillis()
            services.tick(now)
        }
    }
    val phase = active.phaseAt(now)
    var lastKind by remember { mutableStateOf(phase.kind) }
    LaunchedEffect(phase.kind) {
        // Sound follows the flame: quiet during breaks, back on when the candle is relit.
        if (lastKind != phase.kind) {
            if (phase.kind == PhaseKind.BREAK) services.sound.stop() else if (phase.kind == PhaseKind.FOCUS) services.playAmbience(active.candleId)
            lastKind = phase.kind
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CandleView(
            candle = candle, seed = active.startedAt, progress = phase.candleProgress, lit = phase.kind == PhaseKind.FOCUS,
            gustKey = gust, modifier = Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(20.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                phase.kind == PhaseKind.BREAK -> "BREAK · ROUND ${phase.round + 1} OF ${active.plan.rounds} DONE"
                active.plan.rounds > 1 -> "FOCUS · ROUND ${phase.round + 1} OF ${active.plan.rounds}"
                else -> "FOCUS"
            },
            color = Warm.Accent2, fontSize = 13.sp, letterSpacing = 1.sp,
        )
        Text(clock(phase.remainingMs), fontSize = 54.sp, fontWeight = FontWeight.Light)
        Text(active.task.ifBlank { "Focus session" }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (active.tag.isNotBlank()) Text(active.tag, color = Warm.Muted, fontSize = 13.sp)
        LinearProgressIndicator(
            progress = { phase.candleProgress }, color = Warm.Accent, trackColor = Warm.Card2,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        )
        Text(
            when (active.interruptions) { 0 -> "No interruptions"; 1 -> "1 interruption"; else -> "${active.interruptions} interruptions" } +
                if (active.strict) " · strict mode" else "",
            color = Warm.Muted, fontSize = 13.sp,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { confirmEnd = true }, modifier = Modifier.fillMaxWidth()) { Text("Put it out early") }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            containerColor = Warm.Card,
            title = { Text("Put the candle out?") },
            text = { Text("Only a candle that burns all the way down earns points. Your focused time still counts in Insights.") },
            confirmButton = { Button(onClick = { confirmEnd = false }) { Text("Keep focusing") } },
            dismissButton = { TextButton(onClick = { confirmEnd = false; services.endEarly() }) { Text("Put it out") } },
        )
    }
}

private fun clock(ms: Long): String {
    val s = (ms + 999) / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val x = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, x) else "%d:%02d".format(m, x)
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .background(Warm.Card, RoundedCornerShape(16.dp))
            .border(1.dp, Warm.Line, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) { content() }
}
