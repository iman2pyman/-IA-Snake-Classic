package com.iadigital.snakeclassic

/**
 * Grid topology used by the renderer and game loop.
 *
 * The maze layouts here preserve the project's current hand-authored layouts;
 * they are not claimed to be verified original Nokia maze maps.
 */
internal object SnakeBoard {
    const val COLUMNS = 30
    const val ROWS = 20

    data class Cell(val x: Int, val y: Int)

    fun initialSnake(): List<Cell> {
        val x = COLUMNS / 2
        val y = ROWS / 2
        return listOf(Cell(x, y), Cell(x - 1, y), Cell(x - 2, y))
    }

    fun isWall(cell: Cell, maze: Int): Boolean {
        if (cell.x !in 0 until COLUMNS || cell.y !in 0 until ROWS) return true
        val border = cell.x == 0 || cell.x == COLUMNS - 1 ||
            cell.y == 0 || cell.y == ROWS - 1
        return when (maze.coerceIn(0, SnakeRules.MAZE_COUNT)) {
            0 -> false
            1 -> border
            2 -> border || (cell.x in 5..24 && cell.y == 6) ||
                (cell.x in 5..24 && cell.y == 13)
            3 -> border || (cell.x == 9 && cell.y in 3..16) ||
                (cell.x == 20 && cell.y in 3..16)
            4 -> border || (cell.y == 6 && cell.x in 3..11) ||
                (cell.y == 14 && cell.x in 18..26) ||
                (cell.x == 14 && cell.y in 2..8) ||
                (cell.x == 15 && cell.y in 12..17)
            // Maze 5: central rectangular chamber with a one-cell doorway
            // in its left wall, opening into the outer lane.
            5 -> border || (cell.x in 5..24 && cell.y == 5) ||
                (cell.x in 5..24 && cell.y == 14) ||
                (cell.x == 6 && cell.y in 6..8) ||
                (cell.x == 6 && cell.y in 10..13) ||
                (cell.x == 23 && cell.y in 6..13)
            // Maze 6: four clear exits and a connected, symmetric cross-corridor layout.
            6 -> border ||
                (cell.y == 4 && cell.x in 3..11) ||
                (cell.y == 4 && cell.x in 18..26) ||
                (cell.y == 15 && cell.x in 3..11) ||
                (cell.y == 15 && cell.x in 18..26) ||
                (cell.x == 7 && cell.y in 5..8) ||
                (cell.x == 22 && cell.y in 5..8) ||
                (cell.x == 7 && cell.y in 11..14) ||
                (cell.x == 22 && cell.y in 11..14)
            // Maze 7: asymmetric winding lanes with four different perimeter exits.
            7 -> border ||
                (cell.y == 4 && cell.x in 9..18) ||
                (cell.x == 23 && cell.y in 6..12) ||
                (cell.y == 15 && cell.x in 8..19) ||
                (cell.x == 6 && cell.y in 7..12) ||
                (cell.y == 9 && cell.x in 11..18)
            // Maze 8: open perimeter and two separate, connected zigzag walls
            // across the central playfield. The outermost cells remain traversable.
            else -> {
                val upperLevel = if (((cell.x - 4) / 4) % 2 == 0) 6 else 8
                val lowerLevel = if (((cell.x - 4) / 4) % 2 == 0) 12 else 14
                val upperConnector = cell.x in 8..24 && cell.x % 4 == 0 && cell.y in 6..8
                val lowerConnector = cell.x in 8..24 && cell.x % 4 == 0 && cell.y in 12..14
                (cell.x in 4..25 && (cell.y == upperLevel || cell.y == lowerLevel)) ||
                    upperConnector || lowerConnector
            }
        }
    }


    fun isAvailableForSpawn(
        cell: Cell,
        maze: Int,
        snake: Collection<Cell>,
        food: Cell? = null,
        bonus: Cell? = null
    ): Boolean =
        !isWall(cell, maze) && cell !in snake && cell != food && cell != bonus

    fun availableSpawnCells(
        maze: Int,
        snake: Collection<Cell>,
        food: Cell? = null,
        bonus: Cell? = null
    ): List<Cell> = buildList {
        for (y in 0 until ROWS) for (x in 0 until COLUMNS) {
            val cell = Cell(x, y)
            if (isAvailableForSpawn(cell, maze, snake, food, bonus)) add(cell)
        }
    }

    fun wouldCollide(
        next: Cell,
        snake: Collection<Cell>,
        maze: Int,
        eatsNormalFood: Boolean
    ): Boolean {
        if (isWall(next, maze)) return true
        if (next !in snake) return false
        // The tail moves away on an ordinary step, but stays when food is eaten.
        return !(next == snake.lastOrNull() && !eatsNormalFood)
    }

    fun nextCell(head: Cell, direction: Int, maze: Int): Cell {
        val raw = when (direction) {
            0 -> Cell(head.x, head.y - 1)
            1 -> Cell(head.x + 1, head.y)
            2 -> Cell(head.x, head.y + 1)
            else -> Cell(head.x - 1, head.y)
        }
        // Maze 0 and maze 8 both have an open perimeter: crossing an edge
        // must continue from the opposite edge instead of treating the screen
        // boundary as an invisible wall.
        return if (maze.coerceIn(0, SnakeRules.MAZE_COUNT) in setOf(0, 8)) {
            Cell((raw.x + COLUMNS) % COLUMNS, (raw.y + ROWS) % ROWS)
        } else raw
    }
}
