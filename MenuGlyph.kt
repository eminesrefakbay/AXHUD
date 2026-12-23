// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** The MENU button: a framed square with three dashes, one above the other (what every app knows as a menu). */
class MenuGlyph(private val density: Float) : Drawable() {
    private val frame = FrameDrawable(Sunlight.c(0xE6232C36.toInt()), Sunlight.c(0xFF546E7A.toInt()), maxOf(1f, density), density, Sunlight.c(CardStyle.ACCENT))
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun setBounds(left: Int, top: Int, right: Int, bottom: Int) {
        super.setBounds(left, top, right, bottom)
        frame.setBounds(left, top, right, bottom)
    }

    override fun draw(canvas: Canvas) {
        frame.draw(canvas)
        val b = bounds
        val size = minOf(b.width(), b.height()).toFloat()
        val half = size * 0.26f                              // half the length of a dash
        val gap = size * 0.2f                                // between the dashes
        bar.style = Paint.Style.STROKE
        bar.strokeCap = Paint.Cap.ROUND
        bar.strokeWidth = maxOf(2f * density, size * 0.08f)
        bar.color = Sunlight.c(CardStyle.ICON)
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        for (i in -1..1) canvas.drawLine(cx - half, cy + i * gap, cx + half, cy + i * gap, bar)
    }

    override fun setAlpha(alpha: Int) { frame.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { frame.colorFilter = colorFilter }
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
