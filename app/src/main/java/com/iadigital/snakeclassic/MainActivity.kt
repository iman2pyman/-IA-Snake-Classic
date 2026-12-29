package com.iadigital.snakeclassic

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var game: SnakeView
    private lateinit var scoreView: TextView
    private var savedGame: SnakeView? = null
    private var selectedLevel = 1
    private var selectedMaze = 0
    private var selectedMenuIndex = 0
    private var bestScore = 0
    private val highScores = mutableListOf<Int>()
    private var soundEnabled = true
    private var largeHandset = false
    private var fullScreenMode = false
    private var fullScreenActive = false
    private var inGame = false
    private var lastBackPressedAt = 0L
    private var menuSoundEngine: NokiaSoundEngine? = NokiaSoundEngine()

    private val lcdText = 0xFFE6EBDD.toInt()
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the Nokia shell portrait by default; gameplay can explicitly request landscape.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.statusBarColor = 0xFF171D24.toInt()
        window.navigationBarColor = 0xFF171D24.toInt()
        bestScore = getPreferences(MODE_PRIVATE).getInt("best_score", 0)
        highScores.addAll(getPreferences(MODE_PRIVATE).getString("high_scores", "")
            .orEmpty().split(',').mapNotNull { it.toIntOrNull() }.sortedDescending().take(5))
        soundEnabled = getPreferences(MODE_PRIVATE).getBoolean("sound_enabled", true)
        fullScreenMode = getPreferences(MODE_PRIVATE).getBoolean("full_screen_mode", false)
        largeHandset = getPreferences(MODE_PRIVATE).getBoolean("large_handset", false) && !fullScreenMode
        // Android 13+ routes system Back through OnBackInvokedDispatcher.
        // Register explicitly so the same two-stage behavior works with
        // gesture navigation as well as the legacy three-button navigation.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) {
                handleSystemBack()
            }
        }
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

    private fun lcdLabel(value: String, size: Float = 8.5f, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            typeface = android.graphics.Typeface.create("monospace",
                if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            setTextColor(0xFF263B2A.toInt())
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), 0)
            includeFontPadding = false
        }

    private fun menuRows(): List<String> = buildList {
        add("MAZE       %d / 5".format(selectedMaze))
        add("SPEED      %d / 9".format(selectedLevel))
        add(when { fullScreenMode -> "PHONE SIZE  FULL SCREEN"; largeHandset -> "PHONE SIZE  LARGE"; else -> "PHONE SIZE  NORMAL" })
        add("START GAME")
        if (savedGame != null) add("CONTINUE")
        add(if (soundEnabled) "SOUND       ON" else "SOUND      OFF")
        add("HIGH SCORES")
        add("HELP")
    }

    private fun showMenu() {
        inGame = false
        val handset = NokiaHandsetLayout(this)
        val lcdMenu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(1), dp(3), dp(1))
        }
        lcdMenu.addView(lcdLabel("SNAKE II   BEST %04d".format(bestScore), 8f, true),
            LinearLayout.LayoutParams(-1, 0, 1f))
        menuRows().forEachIndexed { index, label ->
            val selected = index == selectedMenuIndex
            val row = lcdLabel((if (selected) ">" else " ") + label,
                if (selected) 8.2f else 7.6f, selected)
            if (selected) row.setBackgroundColor(0xFF8FA77A.toInt())
            lcdMenu.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        handset.addOverlay(lcdMenu, 0.242f, 0.232f, 0.516f, 0.196f)

        // Invisible hit areas follow the printed Nokia navigation keys.
        handset.addDirectionTarget("UP", 0.465f, 0.488f, 0.07f, 0.035f) { moveMenuSelection(-1) }
        handset.addDirectionTarget("LEFT", 0.397f, 0.535f, 0.055f, 0.055f) { changeMenuValue(-1) }
        handset.addDirectionTarget("RIGHT", 0.548f, 0.535f, 0.055f, 0.055f) { changeMenuValue(1) }
        handset.addDirectionTarget("DOWN", 0.465f, 0.595f, 0.07f, 0.035f) { moveMenuSelection(1) }
        handset.addDirectionTarget("NAVI", 0.46f, 0.535f, 0.08f, 0.055f) { playKeyClick(); activateMenuSelection() }
        handset.addDirectionTarget("C", 0.64f, 0.55f, 0.16f, 0.07f) { selectedMenuIndex = 0; showMenu() }

        // Keep the original keypad visible and unobstructed.
        val handsetWidth = (resources.displayMetrics.widthPixels * if (largeHandset) 1.20f else 1f).toInt()
        val handsetHeight = (handsetWidth * 1.5f).toInt()
        val centeredStage = FrameLayout(this).apply {
            setBackgroundColor(0xFF080B0E.toInt())
            clipChildren = true
            clipToPadding = true
            addView(handset, FrameLayout.LayoutParams(handsetWidth, handsetHeight, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(0xFF080B0E.toInt())
            addView(centeredStage, android.view.ViewGroup.LayoutParams(-1, handsetHeight))
        })
    }

    private fun activateMenuSelection() {
        when (menuRows()[selectedMenuIndex].substringBefore(' ')) {
            "MAZE" -> selectedMaze = (selectedMaze + 1) % 6
            "SPEED" -> selectedLevel = if (selectedLevel >= 9) 1 else selectedLevel + 1
            "PHONE" -> changePhoneSize(1)
            "START" -> startGame()
            "CONTINUE" -> continueGame()
            "SOUND" -> {
                soundEnabled = !soundEnabled
                getPreferences(MODE_PRIVATE).edit().putBoolean("sound_enabled", soundEnabled).apply()
            }
            "HIGH" -> showHighScores()
            "HELP" -> showInstructions()
        }
        if (!inGame) showMenu()
    }

    private fun moveMenuSelection(delta: Int) {
        selectedMenuIndex = (selectedMenuIndex + delta + menuRows().size) % menuRows().size
        playKeyClick()
        showMenu()
    }

    private fun changePhoneSize(delta: Int) {
        val current = when {
            fullScreenMode -> 2
            largeHandset -> 1
            else -> 0
        }
        val next = (current + delta + 3) % 3
        largeHandset = next == 1
        fullScreenMode = next == 2
        getPreferences(MODE_PRIVATE).edit()
            .putBoolean("large_handset", largeHandset)
            .putBoolean("full_screen_mode", fullScreenMode).apply()
    }

    private fun changeMenuValue(delta: Int) {
        when (selectedMenuIndex) {
            0 -> selectedMaze = (selectedMaze + delta).coerceIn(0, 5)
            1 -> selectedLevel = (selectedLevel + delta).coerceIn(1, 9)
            2 -> changePhoneSize(delta)
        }
        playKeyClick()
        showMenu()
    }

    private fun handleMenuKey(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_2 -> selectedMenuIndex =
                (selectedMenuIndex - 1 + menuRows().size) % menuRows().size
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_8 -> selectedMenuIndex =
                (selectedMenuIndex + 1) % menuRows().size
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_4 -> when (selectedMenuIndex) {
                0 -> selectedMaze = (selectedMaze - 1).coerceAtLeast(0)
                1 -> selectedLevel = (selectedLevel - 1).coerceAtLeast(1)
                2 -> changePhoneSize(-1)
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_6 -> when (selectedMenuIndex) {
                0 -> selectedMaze = (selectedMaze + 1).coerceAtMost(5)
                1 -> selectedLevel = (selectedLevel + 1).coerceAtMost(9)
                2 -> changePhoneSize(1)
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_5,
            KeyEvent.KEYCODE_SPACE -> {
                playKeyClick()
                activateMenuSelection()
                return true
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BACK -> selectedMenuIndex = 0
            else -> return false
        }
        showMenu()
        if (soundEnabled) playKeyClick()
        return true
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
        // The saved SnakeView is still a child of the previous handset layout
        // even after that layout is no longer the Activity content view.
        // Detach it explicitly before adding it to the newly-created handset;
        // otherwise Android throws IllegalStateException (child already has a parent).
        (previous.parent as? android.view.ViewGroup)?.removeView(previous)
        game = previous
        game.setSoundEnabled(soundEnabled)
        showGameScreen()
        // Resume only after the saved SnakeView is attached to the new LCD
        // hierarchy. This avoids losing its tick callback during view reparenting.
        game.post {
            if (inGame && ::game.isInitialized && game === previous) {
                game.resume()
                if (::scoreView.isInitialized) {
                    scoreView.text = "SCORE %04d".format(game.currentScore())
                }
                savedGame = null
            }
        }
    }

    private fun showGameScreen() {
        if (fullScreenMode) {
            enterFullScreenGame()
            return
        }
        fullScreenActive = false
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        restoreSystemBars()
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

        val handsetWidth = (resources.displayMetrics.widthPixels * if (largeHandset) 1.20f else 1f).toInt()
        val handsetHeight = (handsetWidth * 1.5f).toInt()
        val centeredStage = FrameLayout(this).apply {
            setBackgroundColor(0xFF080B0E.toInt())
            clipChildren = true
            clipToPadding = true
            addView(handset, FrameLayout.LayoutParams(handsetWidth, handsetHeight, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(0xFF080B0E.toInt())
            addView(centeredStage, android.view.ViewGroup.LayoutParams(-1, handsetHeight))
        })
    }

    private fun enterFullScreenGame() {
        fullScreenActive = true
        inGame = true
        scoreView = text("SCORE %04d".format(game.currentScore()), 15f, 0xFFE0EBCB.toInt()).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setBackgroundColor(0x660D1A10)
            elevation = dp(4).toFloat()
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF101A12.toInt())
            clipChildren = true
            clipToPadding = true
        }
        root.addView(game, FrameLayout.LayoutParams(-1, -1))
        root.addView(scoreView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { topMargin = dp(8) })

        fun directionKey(symbol: String, direction: Int, gravity: Int) {
            val key = TextView(this).apply {
                text = symbol
                textSize = 29f
                typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
                this.gravity = Gravity.CENTER
                setTextColor(0xFFE3F0D5.toInt())
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(0x992B492F.toInt())
                    setStroke(dp(2), 0xAAABC99A.toInt())
                }
                alpha = 0.88f
                elevation = dp(7).toFloat()
                contentDescription = symbol
                setOnClickListener { game.turn(direction); playKeyClick() }
            }
            val size = dp(66)
            root.addView(key, FrameLayout.LayoutParams(size, size, gravity).apply {
                val margin = dp(15)
                leftMargin = margin; rightMargin = margin
                topMargin = margin; bottomMargin = margin
            })
        }
        directionKey("▲", SnakeView.UP, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        directionKey("▼", SnakeView.DOWN, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        directionKey("◀", SnakeView.LEFT, Gravity.CENTER_VERTICAL or Gravity.START)
        directionKey("▶", SnakeView.RIGHT, Gravity.CENTER_VERTICAL or Gravity.END)
        // Request a fixed landscape orientation (not SENSOR_LANDSCAPE): some
        // phones keep sensor rotation disabled, which otherwise leaves this screen portrait.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(root)
        root.post {
            hideSystemBars()
            root.requestLayout()
        }
        game.post {
            if (inGame && fullScreenActive) {
                game.resume()
                scoreView.text = "SCORE %04d".format(game.currentScore())
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        window.statusBarColor = 0xFF101A12.toInt()
        window.navigationBarColor = 0xFF101A12.toInt()
    }

    @Suppress("DEPRECATION")
    private fun restoreSystemBars() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        window.statusBarColor = 0xFF171D24.toInt()
        window.navigationBarColor = 0xFF171D24.toInt()
    }

    private fun playKeyClick() {
        if (!soundEnabled) return
        if (inGame && ::game.isInitialized) game.playUiClick()
        else menuSoundEngine?.play(NokiaSoundEngine.Cue.KEY)
    }

    private fun returnToMenu() {
        game.pause()
        if (!game.isGameOver()) savedGame = game
        fullScreenActive = false
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        restoreSystemBars()
        showMenu()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Handle the physical/gesture Back key at the Activity dispatch layer.
        // This is deliberately consumed here so Android 11 devices do not
        // depend on the deprecated onBackPressed callback being invoked.
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                handleSystemBack()
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && !inGame) {
            if (handleMenuKey(event.keyCode)) return true
        }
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

    private fun handleSystemBack() {
        // First Back in a game always returns to the main menu.
        if (inGame) {
            lastBackPressedAt = 0L
            returnToMenu()
            return
        }

        // On the main menu, two consecutive presses within two seconds exit.
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastBackPressedAt != 0L && now - lastBackPressedAt <= 2_000L) {
            lastBackPressedAt = 0L
            finish()
            return
        }

        lastBackPressedAt = now
        android.widget.Toast.makeText(
            this,
            "برای خروج، دوباره دکمه بازگشت را بزنید",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    @Deprecated("Deprecated in Android API 33; retained for older Android versions")
    override fun onBackPressed() {
        handleSystemBack()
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
