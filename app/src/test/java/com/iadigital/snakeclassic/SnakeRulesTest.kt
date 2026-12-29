package com.iadigital.snakeclassic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnakeRulesTest {
    @Test fun highScoresAreSortedDescendingAndLimitedToFive() {
        assertEquals(listOf(120, 90, 75, 40, 10),
            SnakeRules.topScores(listOf(40, 120, 10, 90), 75))
        assertEquals(listOf(120, 90, 75, 40, 10),
            SnakeRules.topScores(listOf(40, 120, 10, 90, 75), 0))
        assertEquals(emptyList<Int>(), SnakeRules.topScores(emptyList(), -1))
        assertEquals(listOf(9, 8), SnakeRules.topScores(listOf(8, 9), 7, limit = 2))
    }

    @Test fun speedLevelIsClampedToOriginalNineLevelRange() {
        assertEquals(1, SnakeRules.normalizeLevel(-3))
        assertEquals(1, SnakeRules.normalizeLevel(1))
        assertEquals(9, SnakeRules.normalizeLevel(9))
        assertEquals(9, SnakeRules.normalizeLevel(20))
    }

    @Test fun directionCannotReverseDirectly() {
        for (direction in 0..3) {
            assertTrue(SnakeRules.isReverseDirection(direction, (direction + 2) % 4))
            assertFalse(SnakeRules.isReverseDirection(direction, direction))
            assertFalse(SnakeRules.isReverseDirection(direction, (direction + 1) % 4))
            assertFalse(SnakeRules.isReverseDirection(direction, (direction + 3) % 4))
        }
    }

    @Test fun onlyOneValidDirectionCanBeQueuedPerMovementTick() {
        assertTrue(SnakeRules.canAcceptDirection(1, 1, 0))
        assertFalse(SnakeRules.canAcceptDirection(1, 0, 2))
        assertFalse(SnakeRules.canAcceptDirection(1, 1, 3))
        assertFalse(SnakeRules.canAcceptDirection(1, 1, 8))
    }

    @Test fun normalFoodAwardsPointsEqualToSpeedLevel() {
        for (level in 1..9) assertEquals(level, SnakeRules.normalFoodScore(level))
    }

    @Test fun bonusFoodStartsAtThreeTimesNormalScore() {
        for (level in 1..9) assertEquals(level * 3, SnakeRules.bonusFoodScore(level))
    }

    @Test fun eachMissedBonusIncreasesTheNextBonusMultiplier() {
        assertEquals(3, SnakeRules.bonusScoreMultiplier(0))
        assertEquals(4, SnakeRules.bonusScoreMultiplier(1))
        assertEquals(5, SnakeRules.bonusScoreMultiplier(2))
        assertEquals(49, SnakeRules.bonusFoodScore(7, missedBonuses = 4))
        assertEquals(3, SnakeRules.bonusScoreMultiplier(-5))
    }

    @Test fun activeBonusIsNotReplacedByAnotherBonusSpawn() {
        assertFalse(SnakeRules.shouldCreateBonus(10, bonusAlreadyActive = true))
        assertTrue(SnakeRules.shouldCreateBonus(10, bonusAlreadyActive = false))
        assertFalse(SnakeRules.shouldCreateBonus(9, bonusAlreadyActive = false))
    }

    @Test fun bonusExpiresAtItsDeadlineBeforeItCanBeCollected() {
        assertFalse(SnakeRules.isBonusExpired(6_999L, 7_000L))
        assertTrue(SnakeRules.isBonusExpired(7_000L, 7_000L))
        assertTrue(SnakeRules.isBonusExpired(7_001L, 7_000L))
    }

    @Test fun bonusCountdownUsesCeilingSecondsAndNeverGoesNegative() {
        assertEquals(7, SnakeRules.bonusSecondsRemaining(0L, 7_000L))
        assertEquals(6, SnakeRules.bonusSecondsRemaining(1_000L, 7_000L))
        assertEquals(1, SnakeRules.bonusSecondsRemaining(6_001L, 7_000L))
        assertEquals(0, SnakeRules.bonusSecondsRemaining(7_000L, 7_000L))
        assertEquals(0, SnakeRules.bonusSecondsRemaining(8_000L, 7_000L))
    }

    @Test fun bonusCountdownIsFrozenForTheWholePauseDuration() {
        assertEquals(12_000L, SnakeRules.resumeBonusExpiry(7_000L, 5_000L, 10_000L))
        assertEquals(7_000L, SnakeRules.resumeBonusExpiry(7_000L, 0L, 10_000L))
        assertEquals(7_000L, SnakeRules.resumeBonusExpiry(7_000L, 10_000L, 10_000L))
        assertEquals(0L, SnakeRules.resumeBonusExpiry(0L, 5_000L, 10_000L))
    }

    @Test fun bonusAppearsAfterEachFiveNormalFoods() {
        for (count in 1..30) {
            assertEquals(count % 5 == 0, SnakeRules.shouldSpawnBonus(count))
        }
        assertFalse(SnakeRules.shouldSpawnBonus(0))
    }

    @Test fun firstSpeedLevelIsAboutTwiceAsSlowAsThePreviousBuild() {
        assertEquals(576L, SnakeRules.tickIntervalMs(1))
        assertTrue(SnakeRules.tickIntervalMs(1) >= 2L * 286L)
    }

    @Test fun higherSpeedLevelsNeverHaveLongerTickIntervals() {
        var previous = Long.MAX_VALUE
        for (level in 1..9) {
            val current = SnakeRules.tickIntervalMs(level)
            assertTrue(current < previous)
            assertTrue(current >= 160L)
            previous = current
        }
        assertEquals(160L, previous)
    }
}


class SnakeBoardMazeTest {
    private fun reachableFromCenter(maze: Int): Set<SnakeBoard.Cell> {
        val start = SnakeBoard.Cell(SnakeBoard.COLUMNS / 2, SnakeBoard.ROWS / 2)
        val seen = linkedSetOf(start)
        val queue = ArrayDeque<SnakeBoard.Cell>()
        queue.add(start)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val neighbors = listOf(
                SnakeBoard.Cell(current.x, current.y - 1),
                SnakeBoard.Cell(current.x + 1, current.y),
                SnakeBoard.Cell(current.x, current.y + 1),
                SnakeBoard.Cell(current.x - 1, current.y)
            )
            for (next in neighbors) {
                if (next.x !in 0 until SnakeBoard.COLUMNS ||
                    next.y !in 0 until SnakeBoard.ROWS ||
                    SnakeBoard.isWall(next, maze) || !seen.add(next)
                ) continue
                queue.add(next)
            }
        }
        return seen
    }

    @Test fun mazeSixHasFourReachablePerimeterExits() {
        val reachable = reachableFromCenter(6)
        val exits = listOf(
            SnakeBoard.Cell(14, 0), SnakeBoard.Cell(15, 0),
            SnakeBoard.Cell(14, SnakeBoard.ROWS - 1), SnakeBoard.Cell(15, SnakeBoard.ROWS - 1),
            SnakeBoard.Cell(0, 9), SnakeBoard.Cell(0, 10),
            SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 9),
            SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 10)
        )
        exits.forEach { assertTrue("Maze 6 exit $it must connect to the center", it in reachable) }
    }

    @Test fun mazeSevenHasFourReachablePerimeterExits() {
        val reachable = reachableFromCenter(7)
        val exits = listOf(
            SnakeBoard.Cell(5, 0), SnakeBoard.Cell(6, 0), SnakeBoard.Cell(7, 0),
            SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 5),
            SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 6),
            SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 7),
            SnakeBoard.Cell(22, SnakeBoard.ROWS - 1),
            SnakeBoard.Cell(23, SnakeBoard.ROWS - 1),
            SnakeBoard.Cell(24, SnakeBoard.ROWS - 1),
            SnakeBoard.Cell(0, 13), SnakeBoard.Cell(0, 14), SnakeBoard.Cell(0, 15)
        )
        exits.forEach { assertTrue("Maze 7 exit $it must connect to the center", it in reachable) }
    }

    @Test fun mazesSixAndSevenHaveDifferentWallLayouts() {
        val wallsSix = (0 until SnakeBoard.ROWS).flatMap { y ->
            (0 until SnakeBoard.COLUMNS).map { x ->
                SnakeBoard.isWall(SnakeBoard.Cell(x, y), 6)
            }
        }
        val wallsSeven = (0 until SnakeBoard.ROWS).flatMap { y ->
            (0 until SnakeBoard.COLUMNS).map { x ->
                SnakeBoard.isWall(SnakeBoard.Cell(x, y), 7)
            }
        }
        assertFalse("Maze 6 and Maze 7 must not be copies", wallsSix == wallsSeven)
    }
}
