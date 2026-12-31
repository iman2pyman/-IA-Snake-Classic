package com.iadigital.snakeclassic

/** Local-only test wallet. It never invokes a billing provider. */
internal data class SnakeLifeWallet(
    val lives: Int = 0,
    val subscriptionExpiresAt: Long = 0L,
    val unlockedThemes: Set<Int> = setOf(0)
) {
    fun active(now: Long) = now < subscriptionExpiresAt
    fun usableLives(now: Long) = if (active(now)) lives else 0
    fun consume(now: Long) = if (usableLives(now) > 0) copy(lives = lives - 1) else this
    fun buy(size: Int, now: Long): SnakeLifeWallet {
        require(size == 10 || size == 50 || size == 100)
        val year = 365L * 24 * 60 * 60 * 1000
        val gifts = when (size) { 10 -> setOf(1); 50 -> setOf(1, 2); else -> setOf(1, 2, 3, 4) }
        return copy(
            lives = usableLives(now) + size,
            subscriptionExpiresAt = maxOf(now, subscriptionExpiresAt) + year,
            unlockedThemes = unlockedThemes + gifts
        )
    }
}
