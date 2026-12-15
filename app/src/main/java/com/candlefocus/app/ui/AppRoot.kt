package com.candlefocus.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.candlefocus.app.AppServices
import com.candlefocus.app.FinishResult
import com.candlefocus.app.Features
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.session.Outcome
import com.candlefocus.core.stats.Analytics
import java.time.LocalDate

enum class Tab(val label: String, val icon: ImageVector) {
    FOCUS("Focus", Icons.Filled.Home),
    INSIGHTS("Insights", Icons.Filled.DateRange),
    CANDLES("Candles", Icons.Filled.Star),
    SHOP("Shop", Icons.Filled.ShoppingCart),
    PROFILE("Profile", Icons.Filled.Person),
}

@Composable
fun AppRoot(services: AppServices) {
    val state by services.store.state.collectAsState()
    val result by services.result.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.FOCUS) }
    val streak = Analytics.currentStreak(state.sessions, LocalDate.now(services.zone), services.zone)

    Scaffold(
        containerColor = Warm.Bg,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Candle ", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Focus", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Warm.Accent)
                Spacer(Modifier.weight(1f))
                Pill("✦ ${state.wallet.balance}")
                Spacer(Modifier.width(8.dp))
                Pill("🔥 $streak")
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Warm.Card) {
                Tab.entries.filter { it != Tab.SHOP || Features.REAL_CANDLE_SHOP }.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Warm.OnAccent, indicatorColor = Warm.Accent,
                            selectedTextColor = Warm.Accent2, unselectedIconColor = Warm.Muted, unselectedTextColor = Warm.Muted,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                Tab.FOCUS -> FocusScreen(services, state)
                Tab.INSIGHTS -> InsightsScreen(services, state)
                Tab.CANDLES -> CandlesScreen(services, state)
                Tab.SHOP -> ShopScreen(services, state)
                Tab.PROFILE -> ProfileScreen(services, state)
            }
        }
    }

    result?.let { ResultDialog(it, onRate = { r -> services.rate(it.session.id, r) }, onDone = services::dismissResult) }
}

@Composable
fun Pill(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        modifier = Modifier
            .background(Warm.Card2, RoundedCornerShape(50))
            .border(1.dp, Warm.Line, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun ResultDialog(r: FinishResult, onRate: (Int) -> Unit, onDone: () -> Unit) {
    val s = r.session
    val minutes = fmtMinutes(s.focusedMinutes)
    val title = when (s.outcome) {
        Outcome.COMPLETED -> "Your candle burned down"
        Outcome.BLOWN_OUT -> "The candle blew out"
        Outcome.ENDED_EARLY -> "You put the candle out"
    }
    val body = when (s.outcome) {
        Outcome.COMPLETED -> "$minutes of focus${if (s.task.isNotBlank()) " on ${s.task}" else ""}. The job is done."
        Outcome.BLOWN_OUT -> "You left the app for too long in strict mode. The focused time still counts in Insights, but there are no points this time."
        Outcome.ENDED_EARLY -> "$minutes focused. Only a candle that burns all the way down earns points."
    }
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = Warm.Card,
        title = { Text(title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(body, color = Warm.Muted, textAlign = TextAlign.Center)
                if (r.award.total > 0) {
                    Spacer(Modifier.height(12.dp))
                    Text("+${r.award.total}", fontSize = 42.sp, fontWeight = FontWeight.Bold, color = Warm.Accent2)
                    Text("points", color = Warm.Muted)
                    Spacer(Modifier.height(8.dp))
                    BreakdownRow("Focus minutes", "${r.award.base}")
                    if (r.award.blockBonus > 0) BreakdownRow("Full 25-min blocks", "+${r.award.blockBonus}")
                    if (r.award.calmBonus > 0) BreakdownRow("Never left the app", "+${r.award.calmBonus}")
                    if (r.award.streakBonus > 0) BreakdownRow("Streak bonus", "+${r.award.streakBonus}")
                }
                Spacer(Modifier.height(14.dp))
                Text("How focused were you?")
                Row(horizontalArrangement = Arrangement.Center) {
                    (1..5).forEach { i ->
                        TextButton(onClick = { onRate(i) }, contentPadding = PaddingValues(4.dp)) {
                            Text("★", fontSize = 30.sp, color = if (i <= s.rating) Warm.Accent2 else Warm.Line)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") } },
    )
}

@Composable
private fun BreakdownRow(label: String, value: String) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            Text(label, Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = Warm.Line)
    }
}

fun fmtMinutes(m: Double): String {
    val total = Math.round(m).toInt()
    return if (total >= 60) "${total / 60}h ${"%02d".format(total % 60)}m" else "${total}m"
}
