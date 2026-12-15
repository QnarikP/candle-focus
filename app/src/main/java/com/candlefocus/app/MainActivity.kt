package com.candlefocus.app

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.candlefocus.app.ui.AppRoot
import com.candlefocus.app.ui.theme.CandleTheme

class MainActivity : ComponentActivity() {
    private lateinit var services: AppServices

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        services = AppServices(this)
        // Ads must never take the app down (also lets Robolectric tests run without Play services).
        runCatching { services.ads.gatherConsentThenStart() }.onFailure { Log.w("MainActivity", "Ads init failed", it) }

        setContent {
            val state by services.store.state.collectAsState()
            // Keep the screen awake while a candle burns, so the user can watch it melt.
            LaunchedEffect(state.active != null, state.keepScreenOn) {
                if (state.active != null && state.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            CandleTheme { AppRoot(services) }
        }
    }

    override fun onStart() {
        super.onStart()
        // Back in the app: count the interruption, and in strict mode check if the candle blew out.
        services.onReturnToApp()
    }

    override fun onStop() {
        // Leaving (home button, other app, screen off) starts the "away" clock.
        if (!isChangingConfigurations) services.onLeaveApp()
        super.onStop()
    }

    override fun onDestroy() {
        // The activity is not recreated on config changes (see manifest), so always release.
        services.release()
        super.onDestroy()
    }
}
