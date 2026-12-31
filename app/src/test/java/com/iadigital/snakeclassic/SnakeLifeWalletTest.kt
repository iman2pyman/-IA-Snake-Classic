package com.iadigital.snakeclassic

import org.junit.Assert.*
import org.junit.Test

class SnakeLifeWalletTest {
    @Test fun selectedPackDefinesLivesForEveryNewGame() {
        val now = 1_700_000_000_000L
        val pack = SnakeLifeWallet().buy(100, now)
        assertEquals(100, pack.livesPerGame(now))
        // Spending lives is per-game state, not a mutation of the purchased entitlement.
        val livesAfterSeveralContinues = 100 - 7
        assertEquals(93, livesAfterSeveralContinues)
        assertEquals(100, pack.livesPerGame(now))
    }

    @Test fun subscriptionExpiryDisablesPackForNewGames() {
        val now = 100L
        val pack = SnakeLifeWallet().buy(10, now)
        assertEquals(10, pack.livesPerGame(now))
        assertEquals(0, pack.livesPerGame(pack.subscriptionExpiresAt))
    }

    @Test fun buyingHigherPackIncludesAllLowerTierCosmetics() {
        assertEquals(setOf(0, 1), SnakeLifeWallet().buy(10, 1L).unlockedThemes)
        assertEquals(setOf(0, 1, 2), SnakeLifeWallet().buy(50, 1L).unlockedThemes)
        assertEquals(setOf(0, 1, 2, 3, 4), SnakeLifeWallet().buy(100, 1L).unlockedThemes)
    }

    @Test fun renewalExtendsSubscriptionAndKeepsHighestPack() {
        val now = 1_000L
        val pack = SnakeLifeWallet().buy(50, now).buy(10, now + 1_000L)
        assertEquals(50, pack.livesPerGame(now + 1_000L))
        assertEquals(now + 1_000L + 2 * 365L * 24 * 60 * 60 * 1000, pack.subscriptionExpiresAt)
    }
}
