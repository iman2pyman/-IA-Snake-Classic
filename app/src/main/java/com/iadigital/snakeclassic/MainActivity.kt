package com.iadigital.snakeclassic

import android.app.Activity
import android.app.AlertDialog
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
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

    private val bodyDark = 0xFF252D36.toInt()
    private val bodyMid = 0xFF56616B.toInt()
    private val lcdText = 0xFFE6EBDD.toInt()
    private val keyText = 0xFFF5F5EF.toInt()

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
        minHeight = dp(54)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = keycapDrawable(0xFFE9ECE8.toInt(), 0xFF9DA7AA.toInt(), 11f)
        elevation = 5f
        isClickable = true
        isFocusable = true
        setOnClickListener {
            playKeyClick()
            action()
        }
    }

    private fun keycapDrawable(top: Int, bottom: Int, radius: Float): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(top, (top + bottom) / 2, bottom)
        ).apply {
            setStroke(2, 0xFF9AA4AA.toInt())
            cornerRadius = radius
        }

    private fun pageShell(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(14, 14, 14, 18)
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF10161D.toInt(), 0xFF29333C.toInt(), 0xFF11171D.toInt())
        )
    }

    private fun phoneBody(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(16, 16, 16, 18)
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF46515A.toInt(), 0xFF161C22.toInt(), 0xFF303A43.toInt())
        ).apply {
            setStroke(3, 0xFF89939A.toInt())
            cornerRadius = 34f
        }
        elevation = 9f
    }


    private fun facePanel(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(11), dp(12), dp(11), dp(14))
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFE2E5E1.toInt(), 0xFFB7BFC0.toInt(), 0xFFD8DCD8.toInt())
        ).apply {
            setStroke(2, 0xFFF3F4EF.toInt())
            cornerRadius = 25f
        }
    }

    private fun brandHeader(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        addView(text("••••••••••••", 10f, 0xFF202A32.toInt()))
        addView(text("NOKIA", 25f, 0xFF173A58.toInt()))
        addView(text("1100", 10f, 0xFF26323A.toInt()))
    }

    private fun showMenu() {
        inGame = false
        val phone = phoneBody()
        val face = facePanel()
        face.addView(brandHeader())
        val menuScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(12, 12, 12, 12)
            background = GradientDrawable().apply {
                setColor(0xFFB8C99A.toInt())
                setStroke(5, 0xFF303A31.toInt())
                cornerRadius = 8f
            }
        }
        menuScreen.addView(text("SNAKE II", 24f, 0xFF263B2A.toInt()))
        menuScreen.addView(text("BEST SCORE  %04d".format(bestScore), 13f, 0xFF263B2A.toInt()))
        face.addView(menuScreen, LinearLayout.LayoutParams(-1, dp(170)))
        face.addView(button("NEW GAME") { startGame() })
        if (savedGame != null) face.addView(button("CONTINUE") { continueGame() })
        face.addView(button("HIGH SCORES") { showHighScores() })
        face.addView(text("SPEED  $selectedLevel / 9", 14f, 0xFF18232B.toInt()))
        val levels = LinearLayout(this).apply { gravity = Gravity.CENTER }
        levels.addView(button("−") { selectedLevel = (selectedLevel - 1).coerceAtLeast(1); showMenu() })
        levels.addView(button("+") { selectedLevel = (selectedLevel + 1).coerceAtMost(9); showMenu() })
        face.addView(levels)
        face.addView(text("MAZE  ${if (selectedMaze == 0) "NONE (0/5)" else "$selectedMaze / 5"}", 14f, 0xFF18232B.toInt()))
        val mazes = LinearLayout(this).apply { gravity = Gravity.CENTER }
        mazes.addView(button("−") { selectedMaze = (selectedMaze - 1).coerceAtLeast(0); showMenu() })
        mazes.addView(button("+") { selectedMaze = (selectedMaze + 1).coerceAtMost(5); showMenu() })
        face.addView(mazes)
        face.addView(button("TEST SOUND") {
            if (soundEnabled) menuSoundEngine?.play(NokiaSoundEngine.Cue.BONUS)
        })
        face.addView(button("SOUND  ${if (soundEnabled) "ON" else "OFF"}") {
            soundEnabled = !soundEnabled
            getPreferences(MODE_PRIVATE).edit().putBoolean("sound_enabled", soundEnabled).apply()
            showMenu()
        })
        face.addView(button("INSTRUCTIONS") { showInstructions() })
        phone.addView(face, LinearLayout.LayoutParams(-1, -2))
        val page = pageShell()
        page.addView(phone, LinearLayout.LayoutParams(-1, -2))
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
            .setMessage("2/4/6/8 move the snake. * and # turn left or right. 5 pauses. SPEED controls movement speed; MAZE selects the wall layout. Eat normal food to grow.")
            .setPositiveButton("OK", null).show()
    }

    private fun startGame() {
        scoreView = text("SCORE 0000", 13f, 0xFF1F2D22.toInt())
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

    private fun addKeyRow(parent: LinearLayout, labels: List<String>, onKey: (String) -> Unit) {
        val letters = mapOf(
            "1" to "∞", "2" to "abc", "3" to "def",
            "4" to "ghi", "5" to "jkl", "6" to "mno",
            "7" to "pqrs", "8" to "tuv", "9" to "wxyz",
            "*" to "+", "0" to "_", "#" to ""
        )
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        labels.forEach { label ->
            val key = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = keycapDrawable(0xFFF0F1ED.toInt(), 0xFF9CA6A9.toInt(), 15f)
                elevation = 6f
                isClickable = true
                isFocusable = true
                addView(TextView(this@MainActivity).apply {
                    text = label
                    textSize = 19f
                    typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
                    setTextColor(0xFF27333B.toInt())
                    gravity = Gravity.CENTER
                })
                addView(TextView(this@MainActivity).apply {
                    text = letters[label].orEmpty()
                    textSize = 8f
                    letterSpacing = 0.08f
                    setTextColor(0xFF45525A.toInt())
                    gravity = Gravity.CENTER
                })
                setOnClickListener {
                    playKeyClick()
                    onKey(label)
                }
            }
            val lp = LinearLayout.LayoutParams(0, dp(58), 1f)
            lp.setMargins(dp(5), dp(4), dp(5), dp(4))
            row.addView(key, lp)
        }
        parent.addView(row, LinearLayout.LayoutParams(-1, -2))
    }

    private fun addNaviCluster(parent: LinearLayout) {
        val cluster = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(5))
        }
        val leftColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        leftColumn.addView(button("●") { game.startOrPause() })
        leftColumn.addView(button("C") { returnToMenu() })
        cluster.addView(leftColumn, LinearLayout.LayoutParams(0, -2, 1f))

        cluster.addView(button("━") { game.startOrPause() },
            LinearLayout.LayoutParams(0, dp(76), 1.25f))

        val scrollColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        scrollColumn.addView(button("▲") { game.turn(SnakeView.UP) })
        scrollColumn.addView(button("▼") { game.turn(SnakeView.DOWN) })
        cluster.addView(scrollColumn, LinearLayout.LayoutParams(0, -2, 1f))
        parent.addView(cluster, LinearLayout.LayoutParams(-1, -2))
    }

    private fun showGameScreen() {
        inGame = true
        scoreView = text("SCORE %04d".format(game.currentScore()), 13f, 0xFF1F2D22.toInt())
        val phone = phoneBody()
        val face = facePanel()
        face.addView(brandHeader())

        val stats = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
            setPadding(2, 4, 2, 6)
        }
        stats.addView(scoreView, LinearLayout.LayoutParams(0, -2, 1f))
        stats.addView(text("SPEED ${game.currentLevel()}/9", 11f, 0xFF17242C.toInt()),
            LinearLayout.LayoutParams(0, -2, 1f))
        stats.addView(text("MAZE ${if (game.currentMaze() == 0) "0" else game.currentMaze()}", 11f, 0xFF17242C.toInt()),
            LinearLayout.LayoutParams(0, -2, 1f))
        face.addView(stats)

        val displayFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF202A2D.toInt(), 0xFF0D1517.toInt(), 0xFF26302D.toInt())
            ).apply {
                setStroke(3, 0xFFBBC1B5.toInt())
                cornerRadius = 9f
            }
            elevation = 5f
        }
        displayFrame.addView(game, LinearLayout.LayoutParams(-1, -1))
        face.addView(displayFrame, LinearLayout.LayoutParams(-1, dp(224)))

        val keypad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(5, 3, 5, 0)
        }
        addNaviCluster(face)
        addKeyRow(keypad, listOf("1", "2", "3")) { key -> if (key == "2") game.turn(SnakeView.UP) }
        addKeyRow(keypad, listOf("4", "5", "6")) { key ->
            when (key) {
                "4" -> game.turn(SnakeView.LEFT)
                "5" -> game.startOrPause()
                "6" -> game.turn(SnakeView.RIGHT)
            }
        }
        addKeyRow(keypad, listOf("7", "8", "9")) { key -> if (key == "8") game.turn(SnakeView.DOWN) }
        addKeyRow(keypad, listOf("*", "0", "#")) { key ->
            when (key) {
                "*" -> game.turnRelative(-1)
                "#" -> game.turnRelative(1)
                "0" -> game.startOrPause()
            }
        }
        face.addView(keypad)
        phone.addView(face, LinearLayout.LayoutParams(-1, -2))
        val page = pageShell()
        page.addView(phone, LinearLayout.LayoutParams(-1, -2))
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
