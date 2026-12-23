// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.widget.Switch
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton

/** What a screen needs after it is built: its fonts and the shape style of its buttons. Call it again after a screen is rebuilt. */
object Look {
    /** The system switch is round; this one is a square thumb in a square track, in the accent colour (and the night red), to match everything else. */
    fun squareSwitch(sw: Switch, d: Float) {
        fun box(fill: Int, edge: Int, w: Float, h: Float): GradientDrawable {
            val g = GradientDrawable()
            g.setColor(fill)
            g.setStroke((1f * d).toInt().coerceAtLeast(1), edge)
            g.setSize((w * d).toInt(), (h * d).toInt())
            return g
        }
        val accent = CardStyle.ACCENT
        val thumb = StateListDrawable()
        thumb.addState(intArrayOf(android.R.attr.state_checked), box(Sunlight.c(accent), Sunlight.c(0xFFFFFFFF.toInt()), 22f, 22f))
        thumb.addState(intArrayOf(), box(Sunlight.c(0xFFB0BEC5.toInt()), Sunlight.c(0xFF78909C.toInt()), 22f, 22f))
        val track = StateListDrawable()
        track.addState(intArrayOf(android.R.attr.state_checked), box(Sunlight.c((accent and 0x00FFFFFF) or 0x88000000.toInt()), Sunlight.c(accent), 46f, 26f))
        track.addState(intArrayOf(), box(Sunlight.c(0x66263238), Sunlight.c(0xFF546E7A.toInt()), 46f, 26f))
        sw.thumbDrawable = thumb
        sw.trackDrawable = track
    }

    fun apply(view: View?) {
        Fonts.apply(view)
        ShapeSkin.apply(view)
    }
}

/**
 * The buttons of a screen in the shape style that is chosen. A plain Android button is a sharp, flat rectangle with a shadow that no cut
 * corner can follow, so it is given the same frame as a tile or a row. Switches and check boxes keep their own look.
 */
object ShapeSkin {
    fun apply(view: View?) {
        if (view == null) return
        if (view is Button && view !is CompoundButton && view.background !is MenuGlyph) style(view)         // the MENU button draws its own three dashes
        if (view is ViewGroup) for (i in 0 until view.childCount) apply(view.getChildAt(i))
    }

    private fun style(b: Button) {
        b.background = CardStyle.buttonBackground(b.resources.displayMetrics.density)
        b.stateListAnimator = null                      // the lift of a Material button is a rectangle shadow
        b.elevation = 0f
        val on = Sunlight.c(0xFFFFFFFF.toInt())
        b.setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf((on and 0x00FFFFFF) or 0x80000000.toInt(), on)))
    }
}
