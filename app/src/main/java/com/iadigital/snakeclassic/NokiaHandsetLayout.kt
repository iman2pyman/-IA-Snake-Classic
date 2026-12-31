package com.iadigital.snakeclassic

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

/**
 * Displays the generated Nokia 1100 handset artwork at its native 2:3 ratio.
 * All overlays use normalized coordinates in the artwork's coordinate space.
 */
class NokiaHandsetLayout(context: Context) : FrameLayout(context) {
    private data class Overlay(val view: View, val x: Float, val y: Float, val w: Float, val h: Float)
    private val overlays = mutableListOf<Overlay>()

    init {
        setBackgroundColor(Color.BLACK)
        val handset = ImageView(context).apply {
            setImageResource(R.drawable.nokia_1100_front)
            scaleType = ImageView.ScaleType.FIT_XY
            contentDescription = "Nokia 1100 front panel"
        }
        addView(handset, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun addOverlay(view: View, x: Float, y: Float, width: Float, height: Float) {
        overlays.add(Overlay(view, x, y, width, height))
        addView(view)
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val desiredHeight = (width * 1.5f).toInt()
        val height = resolveSize(desiredHeight, heightMeasureSpec)
        setMeasuredDimension(width, height)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val overlay = overlays.firstOrNull { it.view === child }
            if (overlay == null) {
                child.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
            } else {
                val cw = (width * overlay.w).toInt().coerceAtLeast(1)
                val ch = (height * overlay.h).toInt().coerceAtLeast(1)
                child.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY))
            }
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val width = right - left
        val height = bottom - top
        getChildAt(0).layout(0, 0, width, height)
        overlays.forEach { item ->
            val x = (width * item.x).toInt()
            val y = (height * item.y).toInt()
            val w = (width * item.w).toInt()
            val h = (height * item.h).toInt()
            item.view.layout(x, y, x + w, y + h)
        }
    }

    fun addDirectionTarget(label: String, x: Float, y: Float, w: Float, h: Float, action: () -> Unit) {
        val target = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 1f
            setTextColor(Color.TRANSPARENT)
            setBackgroundColor(Color.TRANSPARENT)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        // Expand invisible touch zones around the printed key without
        // changing the visible handset artwork or key positions.
        val touchScale = 1.18f
        val touchW = w * touchScale
        val touchH = h * touchScale
        addOverlay(target, x - (touchW - w) / 2f, y - (touchH - h) / 2f, touchW, touchH)
    }
}
