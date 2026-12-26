package com.iadigital.snakeclassic

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var game: SnakeView
    private lateinit var score: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF202820.toInt()
        window.navigationBarColor = 0xFF202820.toInt()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(0xFF202820.toInt())
        }
        val brand = TextView(this).apply {
            text = "IA DIGITAL  •  SNAKE"
            textSize = 14f
            setTextColor(0xFFB7C7A0.toInt())
            gravity = Gravity.CENTER
        }
        score = TextView(this).apply {
            text = "SCORE 0000"
            textSize = 16f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFFB7C7A0.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }
        game = SnakeView(this) { value -> score.text = "SCORE %04d".format(value) }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        }
        val rowTop = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val rowBottom = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun key(label: String, direction: Int): Button = Button(this).apply {
            text = label
            textSize = 18f
            minWidth = 72
            setOnClickListener { game.turn(direction) }
        }
        rowTop.addView(key("▲", SnakeView.UP))
        rowBottom.addView(key("◀", SnakeView.LEFT))
        rowBottom.addView(key("▼", SnakeView.DOWN))
        rowBottom.addView(key("▶", SnakeView.RIGHT))
        controls.addView(rowTop)
        controls.addView(rowBottom)

        val actions = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        actions.addView(Button(this).apply {
            text = "START / PAUSE"
            setOnClickListener { game.startOrPause() }
        })
        actions.addView(Button(this).apply {
            text = "RESTART"
            setOnClickListener { game.reset() }
        })

        page.addView(brand, LinearLayout.LayoutParams(-1, -2))
        page.addView(score, LinearLayout.LayoutParams(-1, -2))
        page.addView(game, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(controls, LinearLayout.LayoutParams(-1, -2))
        page.addView(actions, LinearLayout.LayoutParams(-1, -2))
        setContentView(page)
    }

    override fun onPause() {
        super.onPause()
        if (::game.isInitialized) game.pause()
    }
}
