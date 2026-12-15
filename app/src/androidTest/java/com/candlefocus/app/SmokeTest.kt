package com.candlefocus.app

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-device smoke test: light a candle, leave and come back, put it out early.
 * The candle animates forever, so the test clock does not auto-advance (otherwise
 * Compose would wait for "idle" that never comes).
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun click(text: String) {
        rule.onNodeWithText(text).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(500)
    }

    private fun waitFor(text: String) {
        rule.mainClock.advanceTimeBy(500)
        rule.waitUntil(10_000) { rule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun lightLeaveReturnAndPutOut() {
        waitFor("Light the candle")
        click("Light the candle")
        waitFor("Put it out early")

        // Home button and back: the session keeps running.
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("Put it out early")

        click("Put it out early")
        waitFor("Put it out")
        rule.onAllNodes(hasText("Put it out") and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .fetchSemanticsNodes().let { check(it.isNotEmpty()) }
        rule.onNodeWithText("Put it out", substring = false).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("You put the candle out")
    }
}
