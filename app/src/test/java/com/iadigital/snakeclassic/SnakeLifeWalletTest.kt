package com.iadigital.snakeclassic

import org.junit.Assert.*
import org.junit.Test

class SnakeLifeWalletTest {
    @Test fun packsActivateAndExtendOneYearSubscription() {
        val start = 1_700_000_000_000L
        val first = SnakeLifeWallet().buy(10, start)
        assertEquals(10, first.usableLives(start))
        val second = first.buy(50, start + 10_000L)
        assertEquals(60, second.usableLives(start + 10_000L))
        assertEquals(start + 10_000L + 2 * 365L * 24 * 60 * 60 * 1000,
            second.subscriptionExpiresAt)
    }

    @Test fun expiredSubscriptionMakesRemainingLivesUnavailable() {
        val wallet = SnakeLifeWallet().buy(10, 100L)
        assertEquals(10, wallet.usableLives(101L))
        assertEquals(0, wallet.usableLives(wallet.subscriptionExpiresAt))
        assertEquals(wallet, wallet.consume(wallet.subscriptionExpiresAt))
    }

    @Test fun higherPacksIncludeLowerTierCosmeticGifts() {
        assertEquals(setOf(0, 1), SnakeLifeWallet().buy(10, 1L).unlockedThemes)
        assertEquals(setOf(0, 1, 2), SnakeLifeWallet().buy(50, 1L).unlockedThemes)
        assertEquals(setOf(0, 1, 2, 3, 4), SnakeLifeWallet().buy(100, 1L).unlockedThemes)
    }

    @Test fun oneContinueConsumesExactlyOneLife() {
        val wallet = SnakeLifeWallet().buy(50, 1L)
        assertEquals(49, wallet.consume(2L).usableLives(2L))
    }
}
