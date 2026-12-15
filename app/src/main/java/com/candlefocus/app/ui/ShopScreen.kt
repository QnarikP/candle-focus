package com.candlefocus.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.candlefocus.app.AppServices
import com.candlefocus.app.ads.BannerAd
import com.candlefocus.app.data.AppState
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.candle.CandleCatalog
import com.candlefocus.core.shop.ShopLinks

@Composable
fun ShopScreen(services: AppServices, state: AppState) {
    val context = LocalContext.current
    val adsReady by services.ads.ready.collectAsState()
    val candle = CandleCatalog.byId(state.candleId)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("Buy real candles", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text("Love a candle in the app? Light a real one at your desk too.", color = Warm.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        ShopLinks.links(candle.name).forEach { link ->
            SectionCard(
                Modifier.clickable {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                    } catch (_: ActivityNotFoundException) { /* no browser */ }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(link.title, fontWeight = FontWeight.Bold)
                        Text(link.subtitle, color = Warm.Muted, fontSize = 13.sp)
                    }
                    Text("↗", color = Warm.Accent2, fontSize = 18.sp)
                }
            }
        }
        if (ShopLinks.hasAffiliateLinks) {
            Text("Some links may earn us a small commission at no extra cost to you.", color = Warm.Muted, fontSize = 12.sp)
        }
        Text("CANDLE SAFETY", color = Warm.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        ShopLinks.safetyTips.forEach { Text("•  $it", fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        Spacer(Modifier.height(12.dp))
        if (adsReady) BannerAd(services.ads.bannerId)
        Spacer(Modifier.height(12.dp))
    }
}
