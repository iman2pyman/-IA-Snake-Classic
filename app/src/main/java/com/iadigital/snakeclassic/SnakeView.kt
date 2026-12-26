package com.iadigital.snakeclassic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.os.Handler
import android.os.Looper
import kotlin.random.Random

class SnakeView(context: Context, private val onScore: (Int) -> Unit) : View(context) {
    companion object {
        const val UP = 0
        const val RIGHT = 1
        const val DOWN = 2
        const val LEFT = 3
    }

    private data class Cell(val x: Int, val y: Int)
    private val cols = 24
    private val rows = 30
    private val snake = ArrayDeque<Cell>()
    private var food = Cell(12, 15)
    private var direction = RIGHT
    private var queuedDirection = RIGHT
    private var score = 0
    private var running = false
    private var gameOver = false
    private var cellSize = 1f
    private var originX = 0f
    private var originY = 0f
    private val handler = Handler(Looper.getMainLooper())
    private val lcd = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = 0xFF263B2A.toInt()
    private val paper = 0xFFB8C99A.toInt()
    private val grid = 0xFFA9BB8D.toInt()

    private val tick = object : Runnable {
        override fun run() {
            if (!running || gameOver) return
            step()
            invalidate()
            handler.postDelayed(this, (190L - (score / 5) * 7L).coerceAtLeast(75L))
        }
    }

    init {
        isFocusable = true
        reset()
    }

    fun turn(newDirection: Int) {
        val opposite = (direction + 2) % 4
        if (newDirection != opposite) queuedDirection = newDirection
    }

    fun startOrPause() {
        if (gameOver) reset()
        running = !running
        handler.removeCallbacks(tick)
        if (running) handler.postDelayed(tick, 180)
        invalidate()
    }

    fun pause() {
        running = false
        handler.removeCallbacks(tick)
        invalidate()
    }

    fun reset() {
        handler.removeCallbacks(tick)
        snake.clear()
        snake.add(Cell(8, 15))
        snake.add(Cell(7, 15))
        snake.add(Cell(6, 15))
        direction = RIGHT
        queuedDirection = RIGHT
        score = 0
        gameOver = false
        running = false
        placeFood()
        onScore(score)
        invalidate()
    }

    private fun placeFood() {
        repeat(500) {
            val candidate = Cell(Random.nextInt(cols), Random.nextInt(rows))
            if (!snake.contains(candidate)) {
                food = candidate
                return
            }
        }
    }

    private fun step() {
        direction = queuedDirection
        val head = snake.first()
        val next = when (direction) {
            UP -> Cell(head.x, head.y - 1)
            RIGHT -> Cell(head.x + 1, head.y)
            DOWN -> Cell(head.x, head.y + 1)
            else -> Cell(head.x - 1, head.y)
        }
        if (next.x !in 0 until cols || next.y !in 0 until rows || next in snake) {
            gameOver = true
            running = false
            handler.removeCallbacks(tick)
            return
        }
        snake.addFirst(next)
        if (next == food) {
            score += 10
            onScore(score)
            placeFood()
        } else {
            snake.removeLast()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val availableW = width.toFloat()
        val availableH = height.toFloat()
        cellSize = minOf((availableW - 20f) / cols, (availableH - 20f) / rows)
        originX = (availableW - cellSize * cols) / 2f
        originY = (availableH - cellSize * rows) / 2f

        lcd.color = paper
        canvas.drawRoundRect(RectF(0f, 0f, availableW, availableH), 16f, 16f, lcd)
        lcd.color = grid
        canvas.drawRect(originX, originY, originX + cols * cellSize, originY + rows * cellSize, lcd)

        pixel.color = ink
        pixel.style = Paint.Style.STROKE
        pixel.strokeWidth = maxOf(1f, cellSize * 0.035f)
        for (x in 0..cols) {
            val px = originX + x * cellSize
            canvas.drawLine(px, originY, px, originY + rows * cellSize, pixel)
        }
        for (y in 0..rows) {
            val py = originY + y * cellSize
            canvas.drawLine(originX, py, originX + cols * cellSize, py, pixel)
        }
        pixel.style = Paint.Style.FILL

        drawCell(canvas, food, inset = 0.18f)
        snake.forEachIndexed { index, cell -> drawCell(canvas, cell, if (index == 0) 0.04f else 0.12f) }

        if (!running || gameOver) {
            pixel.color = ink
            pixel.textAlign = Paint.Align.CENTER
            pixel.typeface = android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD)
            pixel.textSize = cellSize * 1.15f
            val message = if (gameOver) "GAME OVER" else "PRESS START"
            canvas.drawText(message, width / 2f, originY + rows * cellSize / 2f, pixel)
        }
    }

    private fun drawCell(canvas: Canvas, cell: Cell, inset: Float) {
        pixel.color = ink
        val l = originX + cell.x * cellSize + cellSize * inset
        val t = originY + cell.y * cellSize + cellSize * inset
        val r = originX + (cell.x + 1) * cellSize - cellSize * inset
        val b = originY + (cell.y + 1) * cellSize - cellSize * inset
        canvas.drawRect(l, t, r, b, pixel)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val dx = event.x - width / 2f
            val dy = event.y - height / 2f
            if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) turn(if (dx > 0) RIGHT else LEFT)
            else turn(if (dy > 0) DOWN else UP)
            return true
        }
        return true
    }
}
