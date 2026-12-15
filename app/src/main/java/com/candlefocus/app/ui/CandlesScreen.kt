package com.candlefocus.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.candlefocus.app.AppServices
import com.candlefocus.app.data.AppState
import com.candlefocus.app.ui.candle.CandleView
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.candle.CandleCatalog
import com.candlefocus.core.candle.Rarity

@Composable
fun CandlesScreen(services: AppServices, state: AppState) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column {
                Text("Your candles", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Finish sessions to earn points, then unlock new candles. Each one melts in its own way.",
                    color = Warm.Muted, fontSize = 13.sp,
                )
            }
        }
        items(CandleCatalog.all, key = { it.id }) { c ->
            val owned = c.id in state.owned
            val selected = c.id == state.candleId
            val canBuy = state.wallet.canAfford(c.price)
            Column(
                Modifier
                    .background(Warm.Card, RoundedCornerShape(16.dp))
                    .border(if (selected) 2.dp else 1.dp, if (selected) Warm.Accent else Warm.Line, RoundedCornerShape(16.dp))
                    .padding(8.dp),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(150f / 165f).clip(RoundedCornerShape(12.dp))) {
                    // Still frames keep the grid smooth; only the Focus screen animates.
                    CandleView(c, seed = 7L, progress = 0.32f, lit = owned, animated = false, modifier = Modifier.matchParentSize())
                    if (!owned) Box(Modifier.matchParentSize().background(Color(0x730A0705)))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    c.name + when (c.rarity) { Rarity.COMMON -> ""; Rarity.RARE -> " · rare"; Rarity.EPIC -> " · epic" },
                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                )
                Text(c.description, color = Warm.Muted, fontSize = 12.sp, minLines = 2, maxLines = 3)
                Spacer(Modifier.height(6.dp))
                when {
                    selected -> OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Selected", fontSize = 13.sp) }
                    owned -> OutlinedButton(onClick = { services.chooseCandle(c.id) }, modifier = Modifier.fillMaxWidth()) { Text("Use", fontSize = 13.sp) }
                    else -> Button(onClick = { services.chooseCandle(c.id) }, enabled = canBuy, modifier = Modifier.fillMaxWidth()) {
                        Text("Unlock · ${c.price}", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
