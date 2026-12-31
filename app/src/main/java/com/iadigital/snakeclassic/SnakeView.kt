package com.iadigital.snakeclassic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

private typealias Cell = SnakeBoard.Cell

/** Snake II-style rules and monochrome LCD renderer. */
class SnakeView(
    context: Context,
    private val onScore: (Int) -> Unit,
    private val onGameOver: (Int) -> Unit = {}
) : View(context) {
    companion object {
        const val UP = 0
        const val RIGHT = 1
        const val DOWN = 2
        const val LEFT = 3
        private const val COLS = SnakeBoard.COLUMNS
        private const val ROWS = SnakeBoard.ROWS
        private const val BONUS_LIFETIME_MS = 7_000L
        const val LCD_PAPER = 0xFFB5C98F.toInt()
    }

    private val snake = ArrayDeque<Cell>()
    private var food = Cell(12, 15)
    private var bonusFood: Cell? = null
    private var bonusExpiresAt = 0L
    private var pausedAtMs = 0L
    private var foodsEaten = 0
    private var missedBonuses = 0
    private var direction = RIGHT
    private var queuedDirection = RIGHT
    private var score = 0
    private var speedLevel = 1
    private var maze = 0
    private var running = false
    private var startedOnce = false
    private var gameOver = false
    private var challengeMode = false
    private var challengeStage = 0
    private var challengeWon = false
    private var cellSize = 1f
    private var entityScale = 1f
    private var cellWidth = 1f
    private var cellHeight = 1f
    private var originX = 0f
    private var originY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private val swipeThreshold = maxOf(4f * resources.displayMetrics.density, ViewConfiguration.get(context).scaledTouchSlop * 0.60f)
    private val handler = Handler(Looper.getMainLooper())
    private var soundEnabled = true
    private var soundEngine: NokiaSoundEngine? = NokiaSoundEngine()
    private val lcd = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
    private val pixel = Paint().apply { isAntiAlias = false; isFilterBitmap = false; style = Paint.Style.FILL }
    private val bodyPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private var ink = SnakeAppearance.THEMES[0].snake
    private var wallInk = SnakeAppearance.THEMES[0].wall
    private var paper = SnakeAppearance.THEMES[0].background
    private var shade = SnakeAppearance.THEMES[0].pixels

    fun setAppearanceTheme(index: Int) {
        val theme = SnakeAppearance.THEMES[index.coerceIn(0, SnakeAppearance.THEMES.lastIndex)]
        ink = theme.snake
        wallInk = theme.wall
        paper = theme.background
        shade = theme.pixels
        invalidate()
    }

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
        maze = mazeNumber.coerceIn(0, SnakeRules.MAZE_COUNT)
        reset()
    }
    fun setSoundEnabled(enabled: Boolean) { soundEnabled = enabled }
    fun setEntityScale(scale: Float) { entityScale = scale.coerceIn(0.25f, 1f); invalidate() }
    private fun playSound(cue: NokiaSoundEngine.Cue) {
        if (soundEnabled) soundEngine?.play(cue)
    }

    fun playUiClick() = playSound(NokiaSoundEngine.Cue.KEY)

    fun currentLevel(): Int = speedLevel
    fun currentMaze(): Int = maze
    fun currentScore(): Int = score
    fun isGameOver(): Boolean = gameOver
    fun isChallengeMode(): Boolean = challengeMode
    fun challengeStage(): Int = challengeStage

    /** Start the independent nine-stage challenge without changing classic-mode rules. */
    fun startChallenge() {
        challengeMode = true
        challengeStage = 0
        maze = 0
        reset()
    }

    private fun updateChallengeProgress() {
        if (!challengeMode || challengeWon) return
        if (score < SnakeRules.challengeTargetScore(challengeStage)) return
        if (challengeStage >= SnakeRules.CHALLENGE_LAST_STAGE) {
            challengeWon = true
            gameOver = true
            running = false
            handler.removeCallbacks(tick)
            playSound(NokiaSoundEngine.Cue.VICTORY)
            invalidate()
            onGameOver(score)
            return
        }
        challengeStage++
        maze = SnakeRules.challengeMaze(challengeStage)
        onScore(score)
        snake.clear()
        snake.addAll(SnakeBoard.initialSnake())
        direction = RIGHT
        queuedDirection = RIGHT
        bonusFood = null
        bonusExpiresAt = 0L
        pausedAtMs = 0L
        placeFood()
        playSound(NokiaSoundEngine.Cue.BONUS)
        invalidate()
    }

    fun turn(newDirection: Int) {
        if (newDirection !in UP..LEFT) return
        // Accept at most one turn between game ticks. Otherwise two quick
        // perpendicular inputs could combine into a 180-degree reversal
        // before the snake has physically moved.
        if (!SnakeRules.canAcceptDirection(direction, queuedDirection, newDirection)) return
        queuedDirection = newDirection
        // A new game and a resumed game wait for the player's next direction
        // input, matching the original keypad-driven start/resume behavior.
        if (!running && !gameOver) {
            if (startedOnce && pausedAtMs > 0L) {
                bonusExpiresAt = SnakeRules.resumeBonusExpiry(
                    bonusExpiresAt, pausedAtMs, SystemClock.uptimeMillis()
                )
            }
            pausedAtMs = 0L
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
        if (running) pause() else resume()
    }

    /** Resume a saved game without changing its current heading or board. */
    fun resume() {
        if (gameOver || running) return
        val now = SystemClock.uptimeMillis()
        if (bonusFood != null && pausedAtMs > 0L) {
            bonusExpiresAt = SnakeRules.resumeBonusExpiry(bonusExpiresAt, pausedAtMs, now)
        }
        pausedAtMs = 0L
        startedOnce = true
        running = true
        queuedDirection = direction
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, tickInterval())
        invalidate()
    }

    fun pause() {
        if (running) {
            val now = SystemClock.uptimeMillis()
            if (bonusFood != null && SnakeRules.isBonusExpired(now, bonusExpiresAt)) {
                bonusFood = null
                bonusExpiresAt = 0L
                missedBonuses++
            }
            pausedAtMs = now
        }
        running = false
        queuedDirection = direction
        handler.removeCallbacks(tick)
        invalidate()
    }

    /** Restart after spending one life while preserving score and challenge stage. */
    fun reviveAfterLife() {
        handler.removeCallbacks(tick)
        snake.clear()
        snake.addAll(SnakeBoard.initialSnake())
        direction = RIGHT; queuedDirection = RIGHT
        bonusFood = null; bonusExpiresAt = 0L; pausedAtMs = 0L
        gameOver = false; running = false; startedOnce = false; challengeWon = false
        placeFood()
        invalidate()
    }

    fun reset() {
        handler.removeCallbacks(tick)
        snake.clear()
        snake.addAll(SnakeBoard.initialSnake())
        direction = RIGHT; queuedDirection = RIGHT
        score = 0; foodsEaten = 0; missedBonuses = 0
        bonusFood = null; bonusExpiresAt = 0L; pausedAtMs = 0L
        gameOver = false; running = false; startedOnce = false
        if (challengeMode) { challengeStage = 0; challengeWon = false; maze = 0 }
        placeFood()
        onScore(score)
        invalidate()
    }

    private fun tickInterval(): Long = SnakeRules.tickIntervalMs(speedLevel)

    private fun isWall(c: Cell): Boolean = SnakeBoard.isWall(c, maze)

    private fun nextCell(head: Cell): Cell = SnakeBoard.nextCell(head, direction, maze)

    private fun randomFreeCell(exclude: Cell? = null): Cell? =
        SnakeBoard.availableSpawnCells(maze, snake, exclude, bonusFood).randomOrNull()

    private fun finishGame() {
        if (gameOver) return
        gameOver = true
        running = false
        handler.removeCallbacks(tick)
        onGameOver(score)
    }

    private fun placeFood() {
        val next = randomFreeCell()
        if (next == null) finishGame() else food = next
    }

    private fun placeBonus() {
        bonusFood = randomFreeCell(food)
        if (bonusFood != null) bonusExpiresAt = SystemClock.uptimeMillis() + BONUS_LIFETIME_MS
    }

    private fun step() {
        val now = SystemClock.uptimeMillis()
        if (bonusFood != null && SnakeRules.isBonusExpired(now, bonusExpiresAt)) {
            bonusFood = null
            bonusExpiresAt = 0L
            missedBonuses++
        }
        direction = queuedDirection
        val next = nextCell(snake.first())
        val eatsNormal = next == food
        val eatsBonus = next == bonusFood
        if (SnakeBoard.wouldCollide(next, snake, maze, eatsNormal)) {
            finishGame()
            playSound(NokiaSoundEngine.Cue.CRASH)
            return
        }

        snake.addFirst(next)
        when {
            eatsNormal -> {
                foodsEaten++
                score += SnakeRules.normalFoodScore(speedLevel)
                playSound(NokiaSoundEngine.Cue.FOOD)
                onScore(score)
                placeFood()
                updateChallengeProgress()
                if (SnakeRules.shouldCreateBonus(foodsEaten, bonusFood != null)) placeBonus()
            }
            eatsBonus -> {
                score += SnakeRules.bonusFoodScore(speedLevel, missedBonuses)
                playSound(NokiaSoundEngine.Cue.BONUS)
                onScore(score)
                bonusFood = null
                bonusExpiresAt = 0L
                snake.removeLast()
                updateChallengeProgress()
            }
            else -> snake.removeLast()
        }

    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        // The handset artwork already supplies the physical LCD bezel.
        // Paint only the green display glass so the live board fits edge-to-edge.
        canvas.drawColor(paper)
        // Fill the LCD glass exactly; square-cell fitting left unused side strips.
        cellWidth = w / COLS
        cellHeight = h / ROWS
        cellSize = minOf(cellWidth, cellHeight)
        originX = 0f
        originY = 0f

        // LCD dot matrix, without modern visible square grid lines.
        pixel.color = shade
        for (y in 0 until ROWS) for (x in 0 until COLS) {
            canvas.drawCircle(originX + (x + .5f) * cellWidth, originY + (y + .5f) * cellHeight,
                maxOf(.55f, cellSize * .045f), pixel)
        }
        for (y in 0 until ROWS) for (x in 0 until COLS) {
            val c = Cell(x, y)
            if (isWall(c)) drawCell(canvas, c, .02f, wallInk)
        }
        drawCell(canvas, food, .12f)
        bonusFood?.let { drawBonus(canvas, it) }
        drawSnake(canvas)

        if (!running || gameOver) {
            pixel.color = ink
            pixel.textAlign = Paint.Align.CENTER
            pixel.typeface = android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD)
            pixel.textSize = cellSize * 1.0f
            val centerY = originY + ROWS * cellSize / 2f
            val message = when {
                challengeWon -> listOf("YOU WIN!", "CHALLENGE CLEAR")
                gameOver -> listOf("GAME OVER")
                !startedOnce -> listOf("PRESS DIRECTION")
                else -> listOf("PAUSED", "PRESS DIRECTION")
            }
            if (challengeWon) drawVictoryPixels(canvas, w, h)
            message.forEachIndexed { index, line ->
                canvas.drawText(line, w / 2f,
                    centerY + (index - (message.size - 1) / 2f) * cellSize * 1.4f, pixel)
            }
        }
        if (bonusFood != null) {
            pixel.color = ink
            pixel.textAlign = Paint.Align.RIGHT
            pixel.textSize = cellSize * .8f
            val countdownNow = if (!running && pausedAtMs > 0L) pausedAtMs else SystemClock.uptimeMillis()
            val seconds = SnakeRules.bonusSecondsRemaining(countdownNow, bonusExpiresAt)
            canvas.drawText("B:$seconds", originX + COLS * cellWidth, originY - cellSize * .3f, pixel)
        }
    }



    /** Monochrome pixel confetti and trophy marks, kept inside the LCD. */
    private fun drawVictoryPixels(canvas: Canvas, w: Float, h: Float) {
        pixel.style = Paint.Style.FILL
        val unit = maxOf(2f, minOf(cellWidth, cellHeight) * .55f)
        val dots = listOf(
            2 to 2, 5 to 4, 9 to 1, 14 to 3, 20 to 1, 25 to 4, 28 to 2,
            3 to 15, 7 to 17, 12 to 16, 18 to 17, 23 to 15, 27 to 17,
            5 to 8, 24 to 8, 8 to 12, 21 to 12
        )
        dots.forEachIndexed { index, (x, y) ->
            pixel.color = if (index % 3 == 0) shade else ink
            val left = x * cellWidth + cellWidth * .2f
            val top = y * cellHeight + cellHeight * .2f
            canvas.drawRect(left, top, left + unit, top + unit, pixel)
        }
        pixel.color = ink
        val cx = w / 2f
        val top = h * .22f
        canvas.drawRect(cx - unit * 2, top, cx + unit * 2, top + unit, pixel)
        canvas.drawRect(cx - unit * 1.4f, top + unit, cx + unit * 1.4f, top + unit * 2.2f, pixel)
        canvas.drawRect(cx - unit * 2.5f, top + unit * .3f, cx - unit * 1.7f, top + unit * 1.5f, pixel)
        canvas.drawRect(cx + unit * 1.7f, top + unit * .3f, cx + unit * 2.5f, top + unit * 1.5f, pixel)
        canvas.drawRect(cx - unit * .5f, top + unit * 2.2f, cx + unit * .5f, top + unit * 3f, pixel)
        canvas.drawRect(cx - unit * 1.7f, top + unit * 3f, cx + unit * 1.7f, top + unit * 3.6f, pixel)
    }

    /** Draw one connected ribbon instead of separated square body segments. */
    private fun drawSnake(canvas: Canvas) {
        if (snake.isEmpty()) return
        val path = android.graphics.Path()
        var previous: Cell? = null
        snake.forEach { cell ->
            val cx = originX + (cell.x + .5f) * cellWidth
            val cy = originY + (cell.y + .5f) * cellHeight
            val prior = previous
            // A wrapped edge is a discontinuity on the LCD. Start a new
            // visible segment rather than drawing a ribbon across the board.
            if (prior == null || abs(cell.x - prior.x) + abs(cell.y - prior.y) != 1) {
                path.moveTo(cx, cy)
            } else {
                path.lineTo(cx, cy)
            }
            previous = cell
        }
        bodyPaint.color = ink
        bodyPaint.strokeWidth = cellSize * 1.0f * entityScale
        canvas.drawPath(path, bodyPaint)

        // The round stroke cap is the head. Keep it the same thickness as
        // the body so it reaches the wall cell edge without a separate enlarged head.
        bodyPaint.style = Paint.Style.STROKE
    }

    private fun drawCell(canvas: Canvas, c: Cell, inset: Float, color: Int = ink) {
        pixel.color = color; pixel.style = Paint.Style.FILL
        val effectiveInset = .5f - (.5f - inset) * entityScale
        val l = originX + c.x * cellWidth + cellWidth * effectiveInset
        val t = originY + c.y * cellHeight + cellHeight * effectiveInset
        canvas.drawRect(l, t, originX + (c.x + 1) * cellWidth - cellWidth * effectiveInset,
            originY + (c.y + 1) * cellHeight - cellHeight * effectiveInset, pixel)
    }

    private fun drawBonus(canvas: Canvas, c: Cell) {
        pixel.color = ink; pixel.style = Paint.Style.STROKE
        pixel.strokeWidth = maxOf(1f, minOf(cellWidth, cellHeight) * .12f * entityScale)
        val cx = originX + (c.x + .5f) * cellWidth
        val cy = originY + (c.y + .5f) * cellHeight
        canvas.drawCircle(cx, cy, minOf(cellWidth, cellHeight) * .34f * entityScale, pixel)
        pixel.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, minOf(cellWidth, cellHeight) * .12f * entityScale, pixel)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (soundEngine == null) soundEngine = NokiaSoundEngine()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        soundEngine?.release()
        soundEngine = null
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> { lastTouchX = event.x; lastTouchY = event.y; return true }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                if (abs(dx) > abs(dy) && abs(dx) > swipeThreshold) turn(if (dx > 0) RIGHT else LEFT)
                else if (abs(dy) > swipeThreshold) turn(if (dy > 0) DOWN else UP)
                return true
            }
        }
        return true
    }
}
