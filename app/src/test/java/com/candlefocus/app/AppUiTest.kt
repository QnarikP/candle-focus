package com.candlefocus.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    // Sound synthesis runs on background threads and keeps Robolectric's looper busy; keep it silent here.
    init {
        com.candlefocus.app.data.Store(androidx.test.core.app.ApplicationProvider.getApplicationContext())
            .update { it.copy(ambience = com.candlefocus.core.candle.Ambience.SILENT) }
    }

    private fun settle() {
        // The candle animates forever, so drive the clock by hand instead of waiting for idle.
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(300)
    }

    private fun openTab(label: String) {
        rule.onAllNodesWithText(label).onFirst().performClick()
        rule.mainClock.advanceTimeBy(300)
    }

    @Test
    fun focusSetup_showsLightButton_and_clickStartsTimer() {
        settle()
        // The button can sit below the fold of the scrolling setup screen.
        rule.onNodeWithText("Light the candle").assertExists()
        rule.onNodeWithText("Light the candle").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Light the candle").assertDoesNotExistCompat()
        // 25:00 preset (index 1) counting down: a mm:ss clock is on screen
        rule.onAllNodesWithText(":", substring = true).onFirst().assertExists()
    }

    @Test
    fun otherTabs_render() {
        settle()
        for (tab in listOf("Insights", "Candles", "Profile")) {
            openTab(tab)
            rule.onAllNodesWithText(tab).onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun shopTab_isHidden() {
        settle()
        rule.onNodeWithText("Shop").assertDoesNotExistCompat()
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistCompat() = assertDoesNotExist()
