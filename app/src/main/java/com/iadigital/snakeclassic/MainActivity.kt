package com.iadigital.snakeclassic

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var game: SnakeView
    private lateinit var scoreView: TextView
    private var savedGame: SnakeView? = null
    private var selectedLevel = 1
    private var selectedMaze = 0
    private var bestScore = 0
    private val highScores = mutableListOf<Int>()
    private var soundEnabled = true
    private var inGame = false

    private val shell = 0xFF202820.toInt()
    private val lcdText = 0xFFB7C7A0.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = shell
        window.navigationBarColor = shell
        bestScore = getPreferences(MODE_PRIVATE).getInt("best_score", 0)
        highScores.addAll(getPreferences(MODE_PRIVATE).getString("high_scores", "")
            .orEmpty().split(',').mapNotNull { it.toIntOrNull() }.sortedDescending().take(5))
        soundEnabled = getPreferences(MODE_PRIVATE).getBoolean("sound_enabled", true)
        showMenu()
    }

    private fun text(value: String, size: Float = 16f): TextView = TextView(this).apply {
        text = value
        textSize = size
        typeface = android.graphics.Typeface.MONOSPACE
        setTextColor(lcdText)
        gravity = Gravity.CENTER
        setPadding(8, 8, 8, 8)
    }

    private fun button(value: String, action: () -> Unit): TextView = TextView(this).apply {
        text = value
        textSize = 15f
        typeface = android.graphics.Typeface.create(
            "sans-serif-condensed", android.graphics.Typeface.BOLD
        )
        letterSpacing = 0.04f
        setTextColor(0xFFE6EBDD.toInt())
        gravity = Gravity.CENTER
        minWidth = 62
        minHeight = 54
        setPadding(14, 9, 14, 9)
        val keycap = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF687166.toInt(), 0xFF303A31.toInt(), 0xFF202820.toInt())
        ).apply {
            setStroke(2, 0xFF9BA991.toInt())
            cornerRadius = 10f
        }
        background = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x668FA17D.toInt()),
            keycap,
            null
        )
        elevation = 4f
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
    }

    private fun basePage(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(18, 18, 18, 18)
        setBackgroundColor(shell)
    }

    private fun showMenu() {
        inGame = false
        val page = basePage()
        page.addView(text("NOKIA 1100", 18f))
        page.addView(text("____________________", 12f))
        page.addView(text("SNAKE II", 24f))
        page.addView(text("BEST SCORE  %04d".format(bestScore), 14f))
        page.addView(button("NEW GAME") { startGame() })
        if (savedGame != null) page.addView(button("CONTINUE") { continueGame() })
        page.addView(button("HIGH SCORES") { showHighScores() })
        page.addView(text("SPEED   $selectedLevel / 9"))
        val levels = LinearLayout(this).apply { gravity = Gravity.CENTER }
        levels.addView(button("−") { selectedLevel = (selectedLevel - 1).coerceAtLeast(1); showMenu() })
        levels.addView(button("+") { selectedLevel = (selectedLevel + 1).coerceAtMost(9); showMenu() })
        page.addView(levels)
        page.addView(text("MAZE   ${if (selectedMaze == 0) "NONE (0/5)" else "$selectedMaze / 5"}"))
        val mazes = LinearLayout(this).apply { gravity = Gravity.CENTER }
        mazes.addView(button("−") { selectedMaze = (selectedMaze - 1).coerceAtLeast(0); showMenu() })
        mazes.addView(button("+") { selectedMaze = (selectedMaze + 1).coerceAtMost(5); showMenu() })
        page.addView(mazes)
        page.addView(button("SOUND   ${if (soundEnabled) "ON" else "OFF"}") {
            soundEnabled = !soundEnabled
            getPreferences(MODE_PRIVATE).edit().putBoolean("sound_enabled", soundEnabled).apply()
            showMenu()
        })
        page.addView(button("INSTRUCTIONS") { showInstructions() })
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(page)
        })
    }

    private fun showHighScores() {
        val lines = if (highScores.isEmpty()) "NO SCORES YET" else highScores.mapIndexed { index, value ->
            "%d. %04d".format(index + 1, value)
        }.joinToString("\n")
        AlertDialog.Builder(this)
            .setTitle("HIGH SCORES")
            .setMessage(lines)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun recordHighScore(value: Int) {
        savedGame = null
        if (value <= 0) return
        val top = SnakeRules.topScores(highScores, value)
        highScores.clear()
        highScores.addAll(top)
        getPreferences(MODE_PRIVATE).edit()
            .putString("high_scores", highScores.joinToString(","))
            .putInt("best_score", highScores.firstOrNull() ?: bestScore)
            .apply()
        bestScore = maxOf(bestScore, value)
        savedGame = null
    }

    private fun showInstructions() {
        AlertDialog.Builder(this)
            .setTitle("SNAKE II")
            .setMessage("Guide the snake to the food. It grows after each meal. Do not hit your tail or maze walls. In the clear field, the snake wraps around the edges. Choose one of 9 speed levels and 5 mazes.")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun startGame() {
        scoreView = text("SCORE 0000", 14f)
        game = SnakeView(this, onScore = { value ->
            if (::scoreView.isInitialized) scoreView.text = "SCORE %04d".format(value)
            if (value > bestScore) {
                bestScore = value
                getPreferences(MODE_PRIVATE).edit().putInt("best_score", bestScore).apply()
            }
        }, onGameOver = { value -> recordHighScore(value) })
        game.setOptions(selectedLevel, selectedMaze)
        game.setSoundEnabled(soundEnabled)
        savedGame = null
        showGameScreen()
    }

    private fun continueGame() {
        val previous = savedGame ?: return
        savedGame = null
        game = previous
        game.setSoundEnabled(soundEnabled)
        showGameScreen()
    }

    private fun showGameScreen() {
        inGame = true
        scoreView = text("SCORE %04d".format(game.currentScore()), 14f)
        val page = basePage()
        page.addView(text("NOKIA 1100  •  SNAKE II", 14f))
        val stats = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val modeView = text("SPEED ${game.currentLevel()}/9  •  MAZE ${if (game.currentMaze() == 0) "NONE" else game.currentMaze()}", 12f)
        stats.addView(scoreView, LinearLayout.LayoutParams(0, -2, 1f))
        stats.addView(modeView, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(stats)
        val displayFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(9, 9, 9, 9)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF596255.toInt(), 0xFF242B24.toInt(), 0xFF151B16.toInt())
            ).apply {
                setStroke(3, 0xFF89947F.toInt())
                cornerRadius = 13f
            }
            elevation = 5f
        }
        displayFrame.addView(game, LinearLayout.LayoutParams(-1, -1))
        page.addView(displayFrame, LinearLayout.LayoutParams(-1, 0, 1f))
        val up = LinearLayout(this).apply { gravity = Gravity.CENTER }
        up.addView(button("▲") { game.turn(SnakeView.UP) })
        val directions = LinearLayout(this).apply { gravity = Gravity.CENTER }
        directions.addView(button("◀") { game.turn(SnakeView.LEFT) })
        directions.addView(button("▼") { game.turn(SnakeView.DOWN) })
        directions.addView(button("▶") { game.turn(SnakeView.RIGHT) })
        page.addView(up)
        page.addView(directions)
        val actions = LinearLayout(this).apply { gravity = Gravity.CENTER }
        actions.addView(button("PAUSE") { game.startOrPause() })
        actions.addView(button("MENU") { returnToMenu() })
        page.addView(actions)
        setContentView(page)
    }

    private fun returnToMenu() {
        game.pause()
        if (!gameOverNow()) savedGame = game
        showMenu()
    }

    private fun gameOverNow(): Boolean = game.isGameOver()

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && inGame && ::game.isInitialized) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_2 -> { game.turn(SnakeView.UP); return true }
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_6 -> { game.turn(SnakeView.RIGHT); return true }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_8 -> { game.turn(SnakeView.DOWN); return true }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_4 -> { game.turn(SnakeView.LEFT); return true }
                KeyEvent.KEYCODE_STAR -> { game.turnRelative(-1); return true }
                KeyEvent.KEYCODE_POUND -> { game.turnRelative(1); return true }
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_C -> { game.startOrPause(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Deprecated in Android API 33; retained for classic back navigation")
    override fun onBackPressed() {
        if (inGame) {
            returnToMenu()
        } else {
            super.onBackPressed()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::game.isInitialized) game.pause()
    }
}
