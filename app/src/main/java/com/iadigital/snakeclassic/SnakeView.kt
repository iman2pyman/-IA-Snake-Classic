package com.iadigital.snakeclassic

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.random.Random

/** Snake II-style rules and monochrome LCD renderer. */
class SnakeView(context: Context, private val onScore: (Int) -> Unit) : View(context) {
    companion object {
        const val UP = 0
        const val RIGHT = 1
        const val DOWN = 2
        const val LEFT = 3
        private const val COLS = 30
        private const val ROWS = 20
        private const val BONUS_LIFETIME_MS = 7_000L
    }

    private data class Cell(val x: Int, val y: Int)
    private val snake = ArrayDeque<Cell>()
    private var food = Cell(12, 15)
    private var bonusFood: Cell? = null
    private var bonusExpiresAt = 0L
    private var foodsEaten = 0
    private var direction = RIGHT
    private var queuedDirection = RIGHT
    private var score = 0
    private var speedLevel = 1
    private var maze = 0
    private var running = false
    private var startedOnce = false
    private var gameOver = false
    private var cellSize = 1f
    private var originX = 0f
    private var originY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private val handler = Handler(Looper.getMainLooper())
    private var soundEnabled = true
    private val tones = ToneGenerator(AudioManager.STREAM_MUSIC, 45)
    private val lcd = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
    private val pixel = Paint().apply { isAntiAlias = false; isFilterBitmap = false; style = Paint.Style.FILL }
    private val ink = 0xFF263B2A.toInt()
    private val paper = 0xFFB8C99A.toInt()
    private val shade = 0xFFA9BB8D.toInt()

    private val tick = object : Runnable {
        override fun run() {
            if (!running || gameOver) return
            step()
            invalidate()
            if (running) handler.postDelayed(this, tickInterval())
        }
    }

    init { isFocusable = true; reset() }

    fun setOptions(level: Int = speedLevel, mazeNumber: Int = maze) {
        speedLevel = level.coerceIn(1, 9)
        maze = mazeNumber.coerceIn(0, 5)
        reset()
    }
    fun setSoundEnabled(enabled: Boolean) { soundEnabled = enabled }
    private fun playTone(tone: Int, durationMs: Int) {
        if (soundEnabled) tones.startTone(tone, durationMs)
    }

    fun currentLevel(): Int = speedLevel
    fun currentMaze(): Int = maze

    fun turn(newDirection: Int) {
        if (newDirection !in UP..LEFT) return
        // Accept at most one turn between game ticks. Otherwise two quick
        // perpendicular inputs could combine into a 180-degree reversal
        // before the snake has physically moved.
        if (queuedDirection != direction) return
        if (!SnakeRules.isReverseDirection(direction, newDirection)) {
            queuedDirection = newDirection
        }
        // A new game and a resumed game wait for the player's next direction
        // input, matching the original keypad-driven start/resume behavior.
        if (!running && !gameOver) {
            startedOnce = true
            running = true
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, tickInterval())
            invalidate()
        }
    }

    /** Rotate relative to the snake's current heading: -1 left, +1 right. */
    fun turnRelative(quarterTurns: Int) {
        if (quarterTurns != -1 && quarterTurns != 1) return
        turn((direction + quarterTurns + 4) % 4)
    }

    fun startOrPause() {
        if (gameOver) {
            reset()
            return
        }
        if (running) {
            pause()
        }

    }

    fun pause() {
        running = false
        handler.removeCallbacks(tick)
        invalidate()
    }

    fun reset() {
        handler.removeCallbacks(tick)
        snake.clear()
        val x = COLS / 2
        val y = ROWS / 2
        snake.add(Cell(x, y)); snake.add(Cell(x - 1, y)); snake.add(Cell(x - 2, y))
        direction = RIGHT; queuedDirection = RIGHT
        score = 0; foodsEaten = 0
        bonusFood = null; bonusExpiresAt = 0L
        gameOver = false; running = false; startedOnce = false
        placeFood()
        onScore(score)
        invalidate()
    }

    private fun tickInterval(): Long = SnakeRules.tickIntervalMs(speedLevel)

    private fun isWall(c: Cell): Boolean {
        if (c.x !in 0 until COLS || c.y !in 0 until ROWS) return true
        val border = c.x == 0 || c.x == COLS - 1 || c.y == 0 || c.y == ROWS - 1
        return when (maze) {
            0 -> false
            1 -> border
            2 -> border || (c.x in 5..24 && c.y == 6) || (c.x in 5..24 && c.y == 13)
            3 -> border || (c.x == 9 && c.y in 3..16) || (c.x == 20 && c.y in 3..16)
            4 -> border || (c.y == 6 && c.x in 3..11) || (c.y == 14 && c.x in 18..26) ||
                (c.x == 14 && c.y in 2..8) || (c.x == 15 && c.y in 12..17)
            else -> border || (c.x in 5..24 && c.y == 5) || (c.x in 5..24 && c.y == 14) ||
                (c.x == 6 && c.y in 6..13) || (c.x == 23 && c.y in 6..13)
        }
    }

    private fun nextCell(head: Cell): Cell {
        val raw = when (direction) {
            UP -> Cell(head.x, head.y - 1)
            RIGHT -> Cell(head.x + 1, head.y)
            DOWN -> Cell(head.x, head.y + 1)
            else -> Cell(head.x - 1, head.y)
        }
        return if (maze == 0) Cell((raw.x + COLS) % COLS, (raw.y + ROWS) % ROWS) else raw
    }

    private fun randomFreeCell(exclude: Cell? = null): Cell? {
        val free = ArrayList<Cell>()
        for (y in 0 until ROWS) for (x in 0 until COLS) {
            val c = Cell(x, y)
            if (!isWall(c) && c !in snake && c != exclude && c != bonusFood) free.add(c)
        }
        return free.randomOrNull()
    }

    private fun placeFood() {
        val next = randomFreeCell()
        if (next == null) { gameOver = true; running = false } else food = next
    }

    private fun placeBonus() {
        bonusFood = randomFreeCell(food)
        if (bonusFood != null) bonusExpiresAt = SystemClock.uptimeMillis() + BONUS_LIFETIME_MS
    }

    private fun step() {
        direction = queuedDirection
        val next = nextCell(snake.first())
        val eatsNormal = next == food
        val eatsBonus = next == bonusFood
        val movingIntoVacatedTail = next == snake.last() && !eatsNormal
        if (isWall(next) || (next in snake && !movingIntoVacatedTail)) {
            gameOver = true; running = false; handler.removeCallbacks(tick)
            playTone(ToneGenerator.TONE_PROP_NACK, 220)
            return
        }

        snake.addFirst(next)
        when {
            eatsNormal -> {
                foodsEaten++
                score += SnakeRules.normalFoodScore(speedLevel)
                playTone(ToneGenerator.TONE_PROP_BEEP, 75)
                onScore(score)
                placeFood()
                if (SnakeRules.shouldSpawnBonus(foodsEaten)) placeBonus()
            }
            eatsBonus -> {
                score += SnakeRules.bonusFoodScore(speedLevel)
                playTone(ToneGenerator.TONE_PROP_ACK, 130)
                onScore(score)
                bonusFood = null
                bonusExpiresAt = 0L
                snake.removeLast()
            }
            else -> snake.removeLast()
        }

        if (bonusFood != null && SystemClock.uptimeMillis() >= bonusExpiresAt) {
            bonusFood = null
            bonusExpiresAt = 0L
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        cellSize = minOf((w - 18f) / COLS, (h - 18f) / ROWS)
        originX = (w - cellSize * COLS) / 2f
        originY = (h - cellSize * ROWS) / 2f
        lcd.color = paper
        canvas.drawRect(RectF(0f, 0f, w, h), lcd)

        // LCD dot matrix, without modern visible square grid lines.
        pixel.color = shade
        for (y in 0 until ROWS) for (x in 0 until COLS) {
            canvas.drawCircle(originX + (x + .5f) * cellSize, originY + (y + .5f) * cellSize,
                maxOf(.55f, cellSize * .045f), pixel)
        }
        for (y in 0 until ROWS) for (x in 0 until COLS) {
            val c = Cell(x, y)
            if (isWall(c)) drawCell(canvas, c, .02f)
        }
        drawCell(canvas, food, .12f)
        bonusFood?.let { drawBonus(canvas, it) }
        snake.forEachIndexed { index, c -> drawCell(canvas, c, if (index == 0) .02f else .09f) }

        if (!running || gameOver) {
            pixel.color = ink
            pixel.textAlign = Paint.Align.CENTER
            pixel.typeface = android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD)
            pixel.textSize = cellSize * 1.0f
            val centerY = originY + ROWS * cellSize / 2f
            val message = when {
                gameOver -> listOf("GAME OVER")
                !startedOnce -> listOf("PRESS DIRECTION")
                else -> listOf("PAUSED", "PRESS DIRECTION")
            }
            message.forEachIndexed { index, line ->
                canvas.drawText(line, w / 2f,
                    centerY + (index - (message.size - 1) / 2f) * cellSize * 1.4f, pixel)
            }
        }
        if (bonusFood != null) {
            pixel.color = ink
            pixel.textAlign = Paint.Align.RIGHT
            pixel.textSize = cellSize * .8f
            val seconds = ((bonusExpiresAt - SystemClock.uptimeMillis()).coerceAtLeast(0L) / 1000L) + 1
            canvas.drawText("B:$seconds", originX + COLS * cellSize, originY - cellSize * .3f, pixel)
        }
    }

    private fun drawCell(canvas: Canvas, c: Cell, inset: Float) {
        pixel.color = ink; pixel.style = Paint.Style.FILL
        val l = originX + c.x * cellSize + cellSize * inset
        val t = originY + c.y * cellSize + cellSize * inset
        canvas.drawRect(l, t, originX + (c.x + 1) * cellSize - cellSize * inset,
            originY + (c.y + 1) * cellSize - cellSize * inset, pixel)
    }

    private fun drawBonus(canvas: Canvas, c: Cell) {
        pixel.color = ink; pixel.style = Paint.Style.STROKE
        pixel.strokeWidth = maxOf(1f, cellSize * .12f)
        val cx = originX + (c.x + .5f) * cellSize
        val cy = originY + (c.y + .5f) * cellSize
        canvas.drawCircle(cx, cy, cellSize * .34f, pixel)
        pixel.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, cellSize * .12f, pixel)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        tones.release()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> { lastTouchX = event.x; lastTouchY = event.y; return true }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                if (abs(dx) > abs(dy) && abs(dx) > 12f) turn(if (dx > 0) RIGHT else LEFT)
                else if (abs(dy) > 12f) turn(if (dy > 0) DOWN else UP)
                return true
            }
        }
        return true
    }
}
