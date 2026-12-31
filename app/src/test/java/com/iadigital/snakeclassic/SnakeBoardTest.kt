package com.iadigital.snakeclassic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnakeBoardTest {
    @Test fun initialSnakeStartsOnWalkableCellsInEveryMaze() {
        val initial = SnakeBoard.initialSnake()
        assertEquals(3, initial.size)
        assertEquals(SnakeBoard.Cell(SnakeBoard.COLUMNS / 2, SnakeBoard.ROWS / 2), initial.first())
        assertEquals(3, initial.toSet().size)
        for (maze in 0..SnakeRules.MAZE_COUNT) {
            assertTrue(initial.none { SnakeBoard.isWall(it, maze) })
        }
    }

    @Test fun noMazeWrapsAcrossEveryBoardEdge() {
        assertEquals(SnakeBoard.Cell(0, 8),
            SnakeBoard.nextCell(SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 8), 1, 0))
        assertEquals(SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 8),
            SnakeBoard.nextCell(SnakeBoard.Cell(0, 8), 3, 0))
        assertEquals(SnakeBoard.Cell(12, 0),
            SnakeBoard.nextCell(SnakeBoard.Cell(12, SnakeBoard.ROWS - 1), 2, 0))
        assertEquals(SnakeBoard.Cell(12, SnakeBoard.ROWS - 1),
            SnakeBoard.nextCell(SnakeBoard.Cell(12, 0), 0, 0))
    }

    @Test fun mazesOneThroughSevenDoNotWrapAndTreatOutsideCellsAsWalls() {
        for (maze in 1..7) {
            val outside = SnakeBoard.nextCell(
                SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 8), 1, maze
            )
            assertEquals(SnakeBoard.COLUMNS, outside.x)
            assertTrue(SnakeBoard.isWall(outside, maze))
        }
    }


    @Test fun mazeEightHasAnOpenPerimeterAndWrapsAcrossEveryEdge() {
        for (x in 0 until SnakeBoard.COLUMNS) {
            assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(x, 0), 8))
            assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(x, SnakeBoard.ROWS - 1), 8))
        }
        for (y in 0 until SnakeBoard.ROWS) {
            assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(0, y), 8))
            assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, y), 8))
        }

        assertEquals(SnakeBoard.Cell(0, 8),
            SnakeBoard.nextCell(SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 8), 1, 8))
        assertEquals(SnakeBoard.Cell(SnakeBoard.COLUMNS - 1, 8),
            SnakeBoard.nextCell(SnakeBoard.Cell(0, 8), 3, 8))
        assertEquals(SnakeBoard.Cell(12, 0),
            SnakeBoard.nextCell(SnakeBoard.Cell(12, SnakeBoard.ROWS - 1), 2, 8))
        assertEquals(SnakeBoard.Cell(12, SnakeBoard.ROWS - 1),
            SnakeBoard.nextCell(SnakeBoard.Cell(12, 0), 0, 8))
    }

    @Test fun perimeterMazeHasClosedBorderAndOpenInterior() {
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(0, 10), 1))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(29, 10), 1))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(10, 0), 1))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(10, 19), 1))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(10, 10), 1))
    }

    @Test fun mazeTwoHorizontalBarriersMatchConfiguredSegments() {
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(12, 6), 2))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(12, 13), 2))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(4, 6), 2))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(25, 13), 2))
    }

    @Test fun mazeThreeVerticalBarriersMatchConfiguredSegments() {
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(9, 10), 3))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(20, 10), 3))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(9, 2), 3))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(20, 17), 3))
    }

    @Test fun mazeFourUsesItsConfiguredOffsetBarriers() {
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(7, 6), 4))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(22, 14), 4))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(14, 5), 4))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(15, 15), 4))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(12, 6), 4))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(14, 9), 4))
    }

    @Test fun mazeFiveUsesItsConfiguredOuterAndInnerBarriers() {
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(12, 5), 5))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(12, 14), 5))
        // The chamber's left wall has a clear one-cell exit at y=9.
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(6, 9), 5))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(5, 9), 5))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(7, 9), 5))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(6, 8), 5))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(6, 10), 5))
        assertTrue(SnakeBoard.isWall(SnakeBoard.Cell(23, 10), 5))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(4, 5), 5))
        assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(6, 4), 5))
    }

    @Test fun everyMazeHasADistinctWallLayoutIncludingNoWalls() {
        val layouts = (0..SnakeRules.MAZE_COUNT).map { maze ->
            buildSet {
                for (y in 0 until SnakeBoard.ROWS) {
                    for (x in 0 until SnakeBoard.COLUMNS) {
                        val cell = SnakeBoard.Cell(x, y)
                        if (SnakeBoard.isWall(cell, maze)) add(cell)
                    }
                }
            }
        }
        assertTrue(layouts[0].isEmpty())
        assertEquals(layouts.size, layouts.toSet().size)
    }

    @Test fun noMazeHasNoInteriorWalls() {
        for (y in 0 until SnakeBoard.ROWS) {
            for (x in 0 until SnakeBoard.COLUMNS) {
                assertFalse(SnakeBoard.isWall(SnakeBoard.Cell(x, y), 0))
            }
        }
    }
    @Test fun movingIntoVacatedTailIsAllowedOnlyWhenNotEatingFood() {
        val head = SnakeBoard.Cell(5, 5)
        val body = listOf(head, SnakeBoard.Cell(5, 6), SnakeBoard.Cell(4, 6))
        val tail = body.last()
        assertFalse(SnakeBoard.wouldCollide(tail, body, 0, eatsNormalFood = false))
        assertTrue(SnakeBoard.wouldCollide(tail, body, 0, eatsNormalFood = true))
    }

    @Test fun movingIntoAnyOtherSnakeSegmentIsCollision() {
        val head = SnakeBoard.Cell(5, 5)
        val body = listOf(head, SnakeBoard.Cell(5, 6), SnakeBoard.Cell(4, 6))
        assertTrue(SnakeBoard.wouldCollide(body[1], body, 0, eatsNormalFood = false))
    }

    @Test fun movingIntoMazeWallIsCollision() {
        val body = listOf(SnakeBoard.Cell(1, 1), SnakeBoard.Cell(2, 1))
        assertTrue(
            SnakeBoard.wouldCollide(SnakeBoard.Cell(0, 1), body, 1, eatsNormalFood = false)
        )
    }

    @Test fun movingIntoFreeCellIsNotCollision() {
        val body = listOf(SnakeBoard.Cell(5, 5), SnakeBoard.Cell(4, 5))
        assertFalse(
            SnakeBoard.wouldCollide(SnakeBoard.Cell(6, 5), body, 1, eatsNormalFood = false)
        )
    }

    @Test fun spawnValidationRejectsWallsSnakeFoodAndBonus() {
        val snake = listOf(SnakeBoard.Cell(10, 10), SnakeBoard.Cell(9, 10))
        val candidate = SnakeBoard.Cell(12, 12)
        assertTrue(SnakeBoard.isAvailableForSpawn(candidate, 1, snake))
        assertFalse(SnakeBoard.isAvailableForSpawn(SnakeBoard.Cell(0, 5), 1, snake))
        assertFalse(SnakeBoard.isAvailableForSpawn(snake.first(), 1, snake))
        assertFalse(
            SnakeBoard.isAvailableForSpawn(candidate, 1, snake, food = candidate)
        )
        assertFalse(
            SnakeBoard.isAvailableForSpawn(candidate, 1, snake, bonus = candidate)
        )
    }

    @Test fun availableSpawnCellsExcludeAllOccupiedAndBlockedCells() {
        val snake = listOf(SnakeBoard.Cell(10, 10), SnakeBoard.Cell(11, 10))
        val food = SnakeBoard.Cell(12, 10)
        val bonus = SnakeBoard.Cell(13, 10)
        val available = SnakeBoard.availableSpawnCells(1, snake, food, bonus)
        assertTrue(available.isNotEmpty())
        assertFalse(available.any { SnakeBoard.isWall(it, 1) })
        assertFalse(available.any { it in snake })
        assertFalse(food in available)
        assertFalse(bonus in available)
        assertEquals(available.size, available.toSet().size)
    }

    @Test fun completelyBlockedBoardHasNoSpawnCells() {
        val occupied = buildList {
            for (y in 0 until SnakeBoard.ROWS) for (x in 0 until SnakeBoard.COLUMNS) {
                add(SnakeBoard.Cell(x, y))
            }
        }
        assertTrue(SnakeBoard.availableSpawnCells(0, occupied).isEmpty())
    }

    @Test fun spawnValidationAllowsOpenCellsInNoMaze() {
        val snake = listOf(SnakeBoard.Cell(10, 10))
        assertTrue(
            SnakeBoard.isAvailableForSpawn(SnakeBoard.Cell(0, 0), 0, snake)
        )
        assertFalse(
            SnakeBoard.isAvailableForSpawn(SnakeBoard.Cell(10, 10), 0, snake)
        )
    }

}
