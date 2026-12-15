package com.candlefocus.core.rewards

import com.candlefocus.core.session.Outcome
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Breakdown of the points for one session, shown on the "candle finished" card. */
data class PointsAward(
    val base: Int,
    val blockBonus: Int,
    val calmBonus: Int,
    val streakBonus: Int,
) {
    val total: Int get() = base + blockBonus + calmBonus + streakBonus
}

/**
 * Points rules. Only a candle that burns all the way down earns points:
 * the reward is for finishing the job, not for starting it.
 */
object Rewards {
    /** Bonus for each full 25 minutes of focus. */
    const val BLOCK_BONUS = 10
    const val BLOCK_MINUTES = 25

    /** +20 % when the user never left the app. */
    const val CALM_BONUS_PERCENT = 20

    /** +5 % per day of streak, at most +50 %. */
    const val STREAK_PERCENT_PER_DAY = 5
    const val STREAK_PERCENT_MAX = 50

    fun award(focusMinutes: Int, outcome: Outcome, interruptions: Int, streakDays: Int): PointsAward {
        if (outcome != Outcome.COMPLETED || focusMinutes <= 0) return PointsAward(0, 0, 0, 0)
        val base = focusMinutes
        val blocks = (focusMinutes / BLOCK_MINUTES) * BLOCK_BONUS
        val sub = base + blocks
        val calm = if (interruptions == 0) (sub * CALM_BONUS_PERCENT / 100.0).roundToInt() else 0
        val streakPct = (streakDays.coerceAtLeast(0) * STREAK_PERCENT_PER_DAY).coerceAtMost(STREAK_PERCENT_MAX)
        val streak = (sub * streakPct / 100.0).roundToInt()
        return PointsAward(base, blocks, calm, streak)
    }

    /** Level from all points ever earned: 50, 200, 450, 800... points for levels 2, 3, 4, 5. */
    fun level(totalEarned: Int): Int = floor(sqrt(totalEarned.coerceAtLeast(0) / 50.0)).toInt() + 1

    /** Points needed to reach [level]. */
    fun pointsForLevel(level: Int): Int = 50 * (level - 1) * (level - 1)
}

/** Points the user has: earned from sessions minus what they spent on candles. */
data class Wallet(val earned: Int = 0, val spent: Int = 0) {
    val balance: Int get() = earned - spent

    fun canAfford(price: Int): Boolean = price in 0..balance

    fun pay(price: Int): Wallet {
        require(canAfford(price)) { "Not enough points: need $price, have $balance" }
        return copy(spent = spent + price)
    }

    fun earn(points: Int): Wallet = copy(earned = earned + points.coerceAtLeast(0))
}
