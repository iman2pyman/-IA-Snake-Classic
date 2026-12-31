package com.iadigital.snakeclassic

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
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
    private var selectedTheme = 0
    private var selectedMenuIndex = 0
    private var bestScore = 0
    private var challengeBestScore = 0
    private val highScores = mutableListOf<Int>()
    private var soundEnabled = true
    private var largeHandset = false
    private var inGame = false
    private var lastBackPressedAt = 0L
    private var menuSoundEngine: NokiaSoundEngine? = NokiaSoundEngine()
    private var lifeWallet = SnakeLifeWallet()
    private var currentGameLives = 0

    private val lcdText = 0xFFE6EBDD.toInt()
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the Nokia shell portrait by default; gameplay can explicitly request landscape.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.statusBarColor = 0xFF171D24.toInt()
        window.navigationBarColor = 0xFF171D24.toInt()
        bestScore = getPreferences(MODE_PRIVATE).getInt("best_score", 0)
        challengeBestScore = getPreferences(MODE_PRIVATE).getInt("challenge_best_score", 0)
        highScores.addAll(getPreferences(MODE_PRIVATE).getString("high_scores", "")
            .orEmpty().split(',').mapNotNull { it.toIntOrNull() }.sortedDescending().take(5))
        soundEnabled = getPreferences(MODE_PRIVATE).getBoolean("sound_enabled", true)
        selectedTheme = getPreferences(MODE_PRIVATE).getInt("appearance_theme", 0).coerceIn(0, SnakeAppearance.THEMES.lastIndex)
        loadLifeWallet()
        largeHandset = true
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

    // In the local test build every appearance can be previewed without payment.
    // Production billing can later apply the purchased-theme entitlement check.
    private fun nextOwnedTheme(delta: Int): Int {
        val available = SnakeAppearance.THEMES.indices.toList()
        val current = available.indexOf(selectedTheme).let { if (it < 0) 0 else it }
        return available[(current + delta + available.size) % available.size]
    }

    private fun menuRows(): List<String> = buildList {
        add("APPEARANCE  " + SnakeAppearance.THEMES[selectedTheme].name)
        add("MAZE       %d / %d".format(selectedMaze, SnakeRules.MAZE_COUNT))
        add("SPEED      %d / 9".format(selectedLevel))
        add(if (largeHandset) "PHONE SIZE  LARGE" else "PHONE SIZE  NORMAL")
        add("START GAME")
        add("CHALLENGE MODE")
        add("LIVES  %d".format(lifeWallet.livesPerGame(System.currentTimeMillis())))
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
        // Use the portrait-side display dimension even if Android has not yet
        // completed rotation back from full-screen landscape.
        val portraitWidth = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val handsetWidth = (portraitWidth * 1.26f).toInt()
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
            "APPEARANCE" -> {
                selectedTheme = nextOwnedTheme(1)
                getPreferences(MODE_PRIVATE).edit().putInt("appearance_theme", selectedTheme).apply()
            }
            "MAZE" -> selectedMaze = (selectedMaze + 1) % (SnakeRules.MAZE_COUNT + 1)
            "SPEED" -> selectedLevel = if (selectedLevel >= 9) 1 else selectedLevel + 1
            "START" -> startGame()
            "CHALLENGE" -> startGame(challengeMode = true)
            "LIVES" -> showTestLifePacks()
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

    private fun changeMenuValue(delta: Int) {
        when (selectedMenuIndex) {
            0 -> {
                selectedTheme = nextOwnedTheme(delta)
                getPreferences(MODE_PRIVATE).edit().putInt("appearance_theme", selectedTheme).apply()
            }
            1 -> selectedMaze = (selectedMaze + delta).coerceIn(0, SnakeRules.MAZE_COUNT)
            2 -> selectedLevel = (selectedLevel + delta).coerceIn(1, 9)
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
                0 -> selectedTheme = nextOwnedTheme(-1)
                1 -> selectedMaze = (selectedMaze - 1).coerceAtLeast(0)
                2 -> selectedLevel = (selectedLevel - 1).coerceAtLeast(1)
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_6 -> when (selectedMenuIndex) {
                0 -> selectedTheme = nextOwnedTheme(1)
                1 -> selectedMaze = (selectedMaze + 1).coerceAtMost(SnakeRules.MAZE_COUNT)
                2 -> selectedLevel = (selectedLevel + 1).coerceAtMost(9)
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

    private fun recordChallengeScore(value: Int) {
        if (value > challengeBestScore) {
            challengeBestScore = value
            getPreferences(MODE_PRIVATE).edit()
                .putInt("challenge_best_score", challengeBestScore).apply()
        }
    }

    private fun recordHighScore(value: Int) {
        if (value <= 0) return
        val top = SnakeRules.topScores(highScores, value)
        highScores.clear()
        highScores.addAll(top)
        getPreferences(MODE_PRIVATE).edit()
            .putString("high_scores", highScores.joinToString(","))
            .putInt("best_score", highScores.firstOrNull() ?: bestScore).apply()
        bestScore = maxOf(bestScore, value)
    }


    private fun loadLifeWallet() {
        val p = getPreferences(MODE_PRIVATE)
        lifeWallet = SnakeLifeWallet(
            p.getInt("test_pack_size", 0),
            p.getLong("test_subscription_expiry", 0L),
            (p.getString("test_unlocked_themes", "0") ?: "0").split(',')
                .mapNotNull { it.toIntOrNull() }.toSet() + 0
        )
    }

    private fun saveLifeWallet() {
        getPreferences(MODE_PRIVATE).edit()
            .putInt("test_pack_size", lifeWallet.packSize)
            .putLong("test_subscription_expiry", lifeWallet.subscriptionExpiresAt)
            .putString("test_unlocked_themes", lifeWallet.unlockedThemes.sorted().joinToString(","))
            .apply()
    }

    private fun showTestLifePacks() {
        val now = System.currentTimeMillis()
        val expiry = if (lifeWallet.active(now))
            java.text.DateFormat.getDateInstance().format(java.util.Date(lifeWallet.subscriptionExpiresAt))
            else "INACTIVE"
        val choices = arrayOf(
            "10 LIVES — OCEAN BLUE SKIN",
            "50 LIVES — OCEAN BLUE + AMBER GOLD",
            "100 LIVES — ALL FOUR PREMIUM SKINS",
            "CANCEL"
        )
        AlertDialog.Builder(this).setTitle("SUBSCRIPTION PACKS — TEST")
            .setMessage("Current lives per new game: ${lifeWallet.livesPerGame(now)}\nSubscription expiry: $expiry\n\nSelect a pack to view its benefits and duration.")
            .setItems(choices) { dialog, which ->
                if (which in 0..2) {
                    val size = listOf(10, 50, 100)[which]
                    val skinNames = when (size) {
                        10 -> "Ocean Blue"
                        50 -> "Ocean Blue + Amber Gold"
                        else -> "Ocean Blue + Amber Gold + Purple Night + Ruby Red"
                    }
                    val details = "LIVES PER NEW GAME: $size\nDURATION: 1 year\nINCLUDES: $skinNames\n\nThis is a local test activation. No payment is taken. The real purchase button will be enabled in the signed Cafe Bazaar release."
                    val detailDialog = AlertDialog.Builder(this)
                        .setTitle("$size LIVES — TEST PACK")
                        .setMessage(details)
                        .setPositiveButton("ACTIVATE FOR TEST") { _, _ ->
                            lifeWallet = lifeWallet.buy(size, System.currentTimeMillis())
                            if (inGame && ::game.isInitialized && game.isGameOver()) {
                                currentGameLives = lifeWallet.livesPerGame(System.currentTimeMillis())
                            }
                            saveLifeWallet()
                            selectedTheme = lifeWallet.unlockedThemes.maxOrNull() ?: 0
                            getPreferences(MODE_PRIVATE).edit().putInt("appearance_theme", selectedTheme).apply()
                            if (inGame && ::game.isInitialized && game.isGameOver()) showGameOverDialog()
                            else showMenu()
                        }
                        .setNegativeButton("CLOSE", null)
                        .setNeutralButton("FINAL PURCHASE — DISABLED", null)
                        .create()
                    detailDialog.setOnShowListener {
                        detailDialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.isEnabled = false
                    }
                    dialog.dismiss()
                    detailDialog.show()
                }
            }.show()
    }

    private fun showGameOverDialog() {
        if (isFinishing || isDestroyed) return
        val now = System.currentTimeMillis()
        val remaining = currentGameLives
        val expiry = if (lifeWallet.active(now))
            java.text.DateFormat.getDateInstance().format(java.util.Date(lifeWallet.subscriptionExpiresAt))
            else "INACTIVE"
        val dialog = AlertDialog.Builder(this)
            .setTitle("GAME OVER")
            .setMessage("SCORE: ${game.currentScore()}\nLIVES THIS GAME: $remaining\nSUBSCRIPTION: $expiry")
            .setNeutralButton("BUY TEST LIVES") { _, _ -> showTestLifePacks() }
            .setNegativeButton("MAIN MENU") { _, _ -> returnToMenu() }
        if (remaining > 0) {
            dialog.setPositiveButton("CONTINUE — 1 LIFE") { _, _ ->
                currentGameLives = (currentGameLives - 1).coerceAtLeast(0)
                game.reviveAfterLife()
                showGameScreen()
            }
        } else {
            dialog.setPositiveButton("OK") { _, _ -> returnToMenu() }
        }
        dialog.show()
    }

    private fun showInstructions() {
        AlertDialog.Builder(this).setTitle("SNAKE II")
            .setMessage("2/4/6/8 move the snake. * and # turn left or right. 5 or the Navi key pauses. C pauses; Android Back returns to the menu. SPEED controls movement speed; MAZE selects the wall layout.")
            .setPositiveButton("OK", null).show()
    }

    private fun startGame(challengeMode: Boolean = false) {
        currentGameLives = lifeWallet.livesPerGame(System.currentTimeMillis())
        game = SnakeView(this, onScore = { value ->
            if (::scoreView.isInitialized) {
                scoreView.text = if (challengeMode) {
                    "STAGE %d/8  SCORE %04d".format((value / 100).coerceIn(0, 8), value)
                } else "SCORE %04d".format(value)
            }
            if (challengeMode) {
                if (value > challengeBestScore) {
                    challengeBestScore = value
                    getPreferences(MODE_PRIVATE).edit()
                        .putInt("challenge_best_score", challengeBestScore).apply()
                }
            } else if (value > bestScore) {
                bestScore = value
                getPreferences(MODE_PRIVATE).edit().putInt("best_score", bestScore).apply()
            }
        }, onGameOver = { value ->
            if (challengeMode) recordChallengeScore(value) else recordHighScore(value)
            showGameOverDialog()
        })
        game.setOptions(selectedLevel, if (challengeMode) 0 else selectedMaze)
        game.setAppearanceTheme(selectedTheme)
        if (challengeMode) game.startChallenge()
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
        game.setAppearanceTheme(selectedTheme)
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
        game.setEntityScale(1f)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        inGame = true
        scoreView = text(
            if (game.isChallengeMode()) "STAGE %d/8  SCORE %04d".format(game.challengeStage(), game.currentScore())
            else "SCORE %04d".format(game.currentScore()),
            if (game.isChallengeMode()) 8.5f else 11f, 0xFF263B2A.toInt()
        ).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
        val handset = NokiaHandsetLayout(this)
        // The live game is drawn only inside the empty green LCD glass.
        handset.addOverlay(game, 0.242f, 0.232f, 0.516f, 0.196f)
        // Keep the score strip above the game canvas.
        handset.addOverlay(scoreView, 0.33f, 0.202f, 0.34f, 0.032f)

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

        // Use the portrait-side display dimension even if Android has not yet
        // completed rotation back from full-screen landscape.
        val portraitWidth = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val handsetWidth = (portraitWidth * if (largeHandset) 1.20f else 1f).toInt()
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

    private fun playKeyClick() {
        if (!soundEnabled) return
        if (inGame && ::game.isInitialized) game.playUiClick()
        else menuSoundEngine?.play(NokiaSoundEngine.Cue.KEY)
    }

    private fun returnToMenu() {
        game.pause()
        if (!game.isGameOver()) savedGame = game
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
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
