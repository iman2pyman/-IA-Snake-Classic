package com.iadigital.snakeclassic

/** Local-only test subscription and cosmetic entitlement. No billing provider is called. */
internal data class SnakeLifeWallet(
    val packSize: Int = 0,
    val subscriptionExpiresAt: Long = 0L,
    val unlockedThemes: Set<Int> = setOf(0)
) {
    fun active(now: Long): Boolean = packSize > 0 && now < subscriptionExpiresAt
    fun livesPerGame(now: Long): Int = if (active(now)) packSize else 0

    fun buy(size: Int, now: Long): SnakeLifeWallet {
        require(size == 10 || size == 50 || size == 100)
        val year = 365L * 24 * 60 * 60 * 1000
        val gifts = when (size) {
            10 -> setOf(1)
            50 -> setOf(1, 2)
            else -> setOf(1, 2, 3, 4)
        }
        return copy(
            packSize = maxOf(packSize, size),
            subscriptionExpiresAt = maxOf(now, subscriptionExpiresAt) + year,
            unlockedThemes = unlockedThemes + gifts
        )
    }
}
