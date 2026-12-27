package com.iadigital.snakeclassic

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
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
    private var menuSoundEngine: NokiaSoundEngine? = NokiaSoundEngine()

    private val lcdText = 0xFFE6EBDD.toInt()
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF171D24.toInt()
        window.navigationBarColor = 0xFF171D24.toInt()
        bestScore = getPreferences(MODE_PRIVATE).getInt("best_score", 0)
        highScores.addAll(getPreferences(MODE_PRIVATE).getString("high_scores", "")
            .orEmpty().split(',').mapNotNull { it.toIntOrNull() }.sortedDescending().take(5))
        soundEnabled = getPreferences(MODE_PRIVATE).getBoolean("sound_enabled", true)
        showMenu()
    }

    private fun text(value: String, size: Float = 16f, color: Int = lcdText): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(color)
            gravity = Gravity.CENTER
            setPadding(8, 7, 8, 7)
        }

    private fun button(value: String, action: () -> Unit): TextView = TextView(this).apply {
        text = value
        textSize = 15f
        typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        setTextColor(0xFF25313A.toInt())
        gravity = Gravity.CENTER
        minWidth = dp(72)
        minHeight = dp(48)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFE9ECE8.toInt(), 0xFF9DA7AA.toInt())
        ).apply { setStroke(2, 0xFF9AA4AA.toInt()); cornerRadius = 11f }
        elevation = 5f
        setOnClickListener { playKeyClick(); action() }
    }

    private fun showMenu() {
        inGame = false
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(16), dp(14), dp(18))
            setBackgroundColor(0xFF151B21.toInt())
        }
        page.addView(text("IA SNAKE CLASSIC", 23f))
        page.addView(text("NOKIA 1100 STYLE", 12f))
        page.addView(button("NEW GAME") { startGame() })
        if (savedGame != null) page.addView(button("CONTINUE") { continueGame() })
        page.addView(button("HIGH SCORES") { showHighScores() })
        page.addView(text("SPEED  $selectedLevel / 9", 14f))
        val levels = LinearLayout(this).apply { gravity = Gravity.CENTER }
        levels.addView(button("−") { selectedLevel = (selectedLevel - 1).coerceAtLeast(1); showMenu() })
        levels.addView(button("+") { selectedLevel = (selectedLevel + 1).coerceAtMost(9); showMenu() })
        page.addView(levels)
        page.addView(text("MAZE  ${if (selectedMaze == 0) "NONE (0/5)" else "$selectedMaze / 5"}", 14f))
        val mazes = LinearLayout(this).apply { gravity = Gravity.CENTER }
        mazes.addView(button("−") { selectedMaze = (selectedMaze - 1).coerceAtLeast(0); showMenu() })
        mazes.addView(button("+") { selectedMaze = (selectedMaze + 1).coerceAtMost(5); showMenu() })
        page.addView(mazes)
        page.addView(button("TEST SOUND") {
            if (soundEnabled) menuSoundEngine?.play(NokiaSoundEngine.Cue.BONUS)
        })
        page.addView(button("SOUND  ${if (soundEnabled) "ON" else "OFF"}") {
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
        AlertDialog.Builder(this).setTitle("HIGH SCORES").setMessage(lines)
            .setPositiveButton("OK", null).show()
    }

    private fun recordHighScore(value: Int) {
        savedGame = null
        if (value <= 0) return
        val top = SnakeRules.topScores(highScores, value)
        highScores.clear()
        highScores.addAll(top)
        getPreferences(MODE_PRIVATE).edit()
            .putString("high_scores", highScores.joinToString(","))
            .putInt("best_score", highScores.firstOrNull() ?: bestScore).apply()
        bestScore = maxOf(bestScore, value)
    }

    private fun showInstructions() {
        AlertDialog.Builder(this).setTitle("SNAKE II")
            .setMessage("2/4/6/8 move the snake. * and # turn left or right. 5 or the Navi key pauses. C pauses; Android Back returns to the menu. SPEED controls movement speed; MAZE selects the wall layout.")
            .setPositiveButton("OK", null).show()
    }

    private fun startGame() {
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
        scoreView = text("0000", 11f, 0xFF263B2A.toInt()).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
        val handset = NokiaHandsetLayout(this)
        // The live game is drawn only inside the empty green LCD glass.
        handset.addOverlay(game, 0.242f, 0.232f, 0.516f, 0.196f)
        // Keep the score strip above the game canvas.
        handset.addOverlay(scoreView, 0.37f, 0.207f, 0.26f, 0.022f)

        // Transparent touch targets are registered against the artwork itself,
        // so their positions remain aligned when the handset scales.
        handset.addDirectionTarget("UP", 0.465f, 0.488f, 0.07f, 0.035f) { game.turn(SnakeView.UP); playKeyClick() }
        handset.addDirectionTarget("LEFT", 0.397f, 0.535f, 0.055f, 0.055f) { game.turn(SnakeView.LEFT); playKeyClick() }
        handset.addDirectionTarget("RIGHT", 0.548f, 0.535f, 0.055f, 0.055f) { game.turn(SnakeView.RIGHT); playKeyClick() }
        handset.addDirectionTarget("DOWN", 0.465f, 0.595f, 0.07f, 0.035f) { game.turn(SnakeView.DOWN); playKeyClick() }
        handset.addDirectionTarget("NAVI", 0.46f, 0.535f, 0.08f, 0.055f) { game.startOrPause(); playKeyClick() }
        handset.addDirectionTarget("C", 0.64f, 0.55f, 0.16f, 0.07f) { game.startOrPause(); playKeyClick() }
        handset.addDirectionTarget("2", 0.435f, 0.646f, 0.13f, 0.065f) { game.turn(SnakeView.UP); playKeyClick() }
        handset.addDirectionTarget("4", 0.235f, 0.725f, 0.13f, 0.065f) { game.turn(SnakeView.LEFT); playKeyClick() }
        handset.addDirectionTarget("5", 0.435f, 0.725f, 0.13f, 0.065f) { game.startOrPause(); playKeyClick() }
        handset.addDirectionTarget("6", 0.635f, 0.725f, 0.13f, 0.065f) { game.turn(SnakeView.RIGHT); playKeyClick() }
        handset.addDirectionTarget("8", 0.435f, 0.785f, 0.13f, 0.065f) { game.turn(SnakeView.DOWN); playKeyClick() }
        handset.addDirectionTarget("*", 0.235f, 0.865f, 0.13f, 0.065f) { game.turnRelative(-1); playKeyClick() }
        handset.addDirectionTarget("#", 0.635f, 0.865f, 0.13f, 0.065f) { game.turnRelative(1); playKeyClick() }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(0xFF080B0E.toInt())
        }
        page.addView(handset, LinearLayout.LayoutParams(-1, -2))
        page.addView(button("MENU  /  BACK") { returnToMenu() })
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(page)
        })
    }

    private fun playKeyClick() {
        if (!soundEnabled) return
        if (inGame && ::game.isInitialized) game.playUiClick()
        else menuSoundEngine?.play(NokiaSoundEngine.Cue.KEY)
    }

    private fun returnToMenu() {
        game.pause()
        if (!game.isGameOver()) savedGame = game
        showMenu()
    }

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
                KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_C -> { game.startOrPause(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Deprecated in Android API 33; retained for classic back navigation")
    override fun onBackPressed() {
        if (inGame) returnToMenu() else super.onBackPressed()
    }

    override fun onPause() {
        super.onPause()
        if (::game.isInitialized) game.pause()
    }

    override fun onDestroy() {
        menuSoundEngine?.release()
        menuSoundEngine = null
        super.onDestroy()
    }
}
