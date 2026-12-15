package com.candlefocus.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.candlefocus.app.AppServices
import com.candlefocus.app.data.AppState
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.candle.Ambience
import com.candlefocus.core.rewards.Rewards
import com.candlefocus.core.stats.Analytics
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(services: AppServices, state: AppState) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var armedDelete by remember { mutableStateOf(false) }
    val privacyRequired by services.ads.privacyOptionsRequired.collectAsState()

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("Profile", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))

        SectionCard {
            if (state.accountEmail != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(state.accountName ?: state.accountEmail, fontWeight = FontWeight.Bold)
                        Text(state.accountEmail, color = Warm.Muted, fontSize = 13.sp)
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            services.auth.signOut()
                            services.store.update { it.copy(accountName = null, accountEmail = null) }
                        }
                    }) { Text("Sign out") }
                }
            } else {
                Text("Not connected", fontWeight = FontWeight.Bold)
                Text("Connect your Google account. Cloud backup of candles and insights comes next.", color = Warm.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    scope.launch {
                        services.auth.signIn()
                            .onSuccess { acc -> services.store.update { it.copy(accountName = acc.name, accountEmail = acc.email) }; message = null }
                            .onFailure { e -> message = if (services.auth.isCancel(e)) null else "Couldn't sign in. Please try again." }
                    }
                }) { Text("Sign in with Google") }
                message?.let { Text(it, color = Warm.Down, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
        }

        val level = Rewards.level(state.wallet.earned)
        val lo = Rewards.pointsForLevel(level)
        val hi = Rewards.pointsForLevel(level + 1)
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Level", color = Warm.Muted, fontSize = 12.sp)
                    Text("$level", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Warm.Accent2)
                }
                Text("${state.wallet.earned - lo} / ${hi - lo} to level ${level + 1}", color = Warm.Muted, fontSize = 12.sp)
            }
            LinearProgressIndicator(
                progress = { ((state.wallet.earned - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f) },
                color = Warm.Accent, trackColor = Warm.Card2, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }

        val zone = services.zone
        val weekMinutes = Analytics.minutesInWeek(state.sessions, LocalDate.now(zone), zone)
        SectionCard {
            Row {
                Text("Weekly goal", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${state.weeklyGoalMinutes / 60} h")
            }
            Slider(
                value = state.weeklyGoalMinutes / 60f,
                onValueChange = { v -> services.store.update { it.copy(weeklyGoalMinutes = (v.toInt() * 60).coerceAtLeast(60)) } },
                valueRange = 1f..40f, steps = 38,
            )
            LinearProgressIndicator(
                progress = { (weekMinutes / state.weeklyGoalMinutes).toFloat().coerceIn(0f, 1f) },
                color = Warm.Accent, trackColor = Warm.Card2, modifier = Modifier.fillMaxWidth(),
            )
            Text("${fmtMinutes(weekMinutes)} of ${state.weeklyGoalMinutes / 60} h this week", color = Warm.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }

        SectionCard {
            Text("Settings", fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 10.dp)) {
                Text("Strict mode grace time", fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${state.graceSeconds} s", fontSize = 13.sp)
            }
            Slider(
                value = state.graceSeconds.toFloat(),
                onValueChange = { v -> services.store.update { it.copy(graceSeconds = v.toInt()) } },
                valueRange = 5f..60f, steps = 10,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Keep screen on while a candle burns", fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = state.keepScreenOn, onCheckedChange = { v -> services.store.update { it.copy(keepScreenOn = v) } })
            }
            var open by remember { mutableStateOf(false) }
            val label = state.ambience?.label ?: "Match the candle"
            ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = Modifier.padding(top = 8.dp)) {
                OutlinedTextField(
                    value = label, onValueChange = {}, readOnly = true, label = { Text("Ambient sound") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(text = { Text("Match the candle") }, onClick = { services.store.update { it.copy(ambience = null) }; open = false })
                    Ambience.entries.forEach { a ->
                        DropdownMenuItem(text = { Text(a.label) }, onClick = { services.store.update { it.copy(ambience = a) }; open = false })
                    }
                }
            }
        }

        Text(
            "Coming later: blocking distracting apps and Do Not Disturb while a candle burns.",
            color = Warm.Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp),
        )
        if (privacyRequired) {
            OutlinedButton(onClick = services.ads::showPrivacyOptions, modifier = Modifier.fillMaxWidth()) { Text("Privacy options") }
        }
        OutlinedButton(
            onClick = {
                if (armedDelete) {
                    services.sound.stop()
                    services.store.clearAll()
                    scope.launch { services.auth.signOut() }
                    armedDelete = false
                } else armedDelete = true
            },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) { Text(if (armedDelete) "Tap again to delete everything" else "Delete all my data") }
        Spacer(Modifier.height(16.dp))
    }
}
