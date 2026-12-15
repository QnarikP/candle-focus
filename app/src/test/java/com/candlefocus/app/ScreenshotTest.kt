package com.candlefocus.app

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.candlefocus.app.ui.candle.CandleView
import com.candlefocus.app.ui.theme.CandleTheme
import com.candlefocus.app.ui.theme.Warm
import com.candlefocus.core.candle.CandleCatalog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun candle(id: String, progress: Float) {
        rule.mainClock.autoAdvance = false
        rule.activity.setContent {
            CandleTheme {
                CandleView(
                    candle = CandleCatalog.byId(id), seed = 7L, progress = progress, lit = true,
                    modifier = Modifier.size(260.dp, 420.dp).background(Warm.Bg), animated = false,
                )
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/candle_${id}_${(progress * 100).toInt()}.png")
    }

    @Test fun pillar() = listOf(0.1f, 0.5f, 0.9f).forEach { candle("ivory", it) }
    @Test fun taper() = listOf(0.1f, 0.5f, 0.9f).forEach { candle("midnight", it) }
    @Test fun jar() = listOf(0.1f, 0.5f, 0.9f).forEach { candle("lavender", it) }

    @Test
    fun focusAndInsightsScreens() {
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/screen_focus.png")
        rule.onAllNodesWithText("Insights").onFirst().performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/screen_insights.png")
    }
}
