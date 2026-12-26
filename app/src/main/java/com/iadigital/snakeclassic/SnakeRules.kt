package com.iadigital.snakeclassic

/**
 * Deterministic Snake II rule calculations shared by the game and JVM tests.
 * Values are isolated here so gameplay tuning can be verified without Android UI.
 */
internal object SnakeRules {
    const val MAZE_COUNT = 5
    const val SPEED_LEVELS = 9
    const val FOODS_PER_BONUS = 5
    const val BONUS_SCORE_MULTIPLIER = 3

    fun normalizeLevel(level: Int): Int = level.coerceIn(1, SPEED_LEVELS)

    fun isReverseDirection(current: Int, requested: Int): Boolean =
        requested == (current + 2) % 4

    fun normalFoodScore(level: Int): Int = normalizeLevel(level)

    fun bonusFoodScore(level: Int): Int =
        normalizeLevel(level) * BONUS_SCORE_MULTIPLIER

    fun shouldSpawnBonus(normalFoodsEaten: Int): Boolean =
        normalFoodsEaten > 0 && normalFoodsEaten % FOODS_PER_BONUS == 0

    fun tickIntervalMs(level: Int): Long =
        (310L - normalizeLevel(level) * 24L).coerceAtLeast(94L)
}
