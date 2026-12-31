package com.iadigital.snakeclassic

/**
 * Deterministic Snake II rule calculations shared by the game and JVM tests.
 * Values are isolated here so gameplay tuning can be verified without Android UI.
 */
internal object SnakeRules {
    const val MAZE_COUNT = 8
    const val SPEED_LEVELS = 9
    const val FOODS_PER_BONUS = 5
    const val BONUS_SCORE_MULTIPLIER = 3
    const val CHALLENGE_LAST_STAGE = 8
    const val CHALLENGE_POINTS_PER_STAGE = 100

    fun challengeTargetScore(stage: Int): Int =
        (stage.coerceIn(0, CHALLENGE_LAST_STAGE) + 1) * CHALLENGE_POINTS_PER_STAGE

    fun challengeMaze(stage: Int): Int = stage.coerceIn(0, CHALLENGE_LAST_STAGE)

    fun normalizeLevel(level: Int): Int = level.coerceIn(1, SPEED_LEVELS)

    fun topScores(existing: Collection<Int>, newScore: Int, limit: Int = 5): List<Int> =
        (existing + listOfNotNull(newScore.takeIf { it > 0 }))
            .sortedDescending().take(limit.coerceAtLeast(0))

    fun isReverseDirection(current: Int, requested: Int): Boolean =
        requested == (current + 2) % 4

    fun canAcceptDirection(current: Int, queued: Int, requested: Int): Boolean =
        queued == current && requested in 0..3 && !isReverseDirection(current, requested)

    fun shouldCreateBonus(normalFoodsEaten: Int, bonusAlreadyActive: Boolean): Boolean =
        !bonusAlreadyActive && shouldSpawnBonus(normalFoodsEaten)

    fun normalFoodScore(level: Int): Int = normalizeLevel(level)

    fun bonusScoreMultiplier(missedBonuses: Int): Int =
        BONUS_SCORE_MULTIPLIER + missedBonuses.coerceAtLeast(0)

    fun bonusFoodScore(level: Int, missedBonuses: Int = 0): Int =
        normalizeLevel(level) * bonusScoreMultiplier(missedBonuses)

    fun isBonusExpired(nowMs: Long, expiresAtMs: Long): Boolean =
        nowMs >= expiresAtMs

    fun bonusSecondsRemaining(nowMs: Long, expiresAtMs: Long): Int {
        val remaining = (expiresAtMs - nowMs).coerceAtLeast(0L)
        return ((remaining + 999L) / 1_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** Preserve a bonus countdown while gameplay is paused. */
    fun resumeBonusExpiry(expiresAtMs: Long, pausedAtMs: Long, resumedAtMs: Long): Long {
        if (pausedAtMs <= 0L || resumedAtMs <= pausedAtMs || expiresAtMs <= 0L) return expiresAtMs
        return expiresAtMs + (resumedAtMs - pausedAtMs)
    }

    fun shouldSpawnBonus(normalFoodsEaten: Int): Boolean =
        normalFoodsEaten > 0 && normalFoodsEaten % FOODS_PER_BONUS == 0

    /**
     * Nokia-style pacing: level 1 is deliberately slow, then each level
     * shortens the movement interval by 52 ms.
     */
    fun tickIntervalMs(level: Int): Long =
        (628L - normalizeLevel(level) * 52L).coerceAtLeast(160L)
}
