// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * The main numbers of the video page, drawn by AX-HUD from the telemetry (the Minimal and Dashboard styles of [VideoStyle]).
 * Dashboard: a status bar along the top (mode, aircraft, link, satellites, battery) and a value bar along the bottom (speed, altitude,
 * home distance, heading, flight timer). Minimal: no boxes, large numbers over the video with a compass strip. The view takes no touches:
 * everything under it still works. The cards (sticks, statistics, radar) sit in the space the bars leave, and the MENU button and the
 * warning bar keep their places on top.
 */
class VideoHudView(context: Context) : View(context) {
    private val d = context.resources.displayMetrics.density

    private var style = VideoStyle.CLASSIC
    private var numbers: Map<String, Double> = emptyMap()
    private var texts: Map<String, String> = emptyMap()
    private var craft = ""
    private var flightMs = 0L

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chipText = Paint(Paint.ANTI_ALIAS_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG)
    private val unit = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var topShade: Paint? = null
    private var bottomShade: Paint? = null

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        line.style = Paint.Style.STROKE
        CardStyle.styleLabel(label)
        CardStyle.styleTitle(chipText)
        CardStyle.styleNumbers(big)
        CardStyle.styleLabel(unit)
    }

    /** The height the Dashboard bars take, so that the cards can keep clear of them. */
    fun topBarDp(): Int = if (style == VideoStyle.DASHBOARD) TOP_BAR_DP else 0
    fun bottomBarDp(): Int = if (style == VideoStyle.DASHBOARD) BOTTOM_BAR_DP else 0

    fun update(newStyle: Int, n: Map<String, Double>, t: Map<String, String>, aircraft: String, flightTimeMs: Long) {
        style = VideoStyle.clamp(newStyle)
        numbers = n
        texts = t
        craft = aircraft
        flightMs = flightTimeMs
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val top = Paint()
        top.shader = LinearGradient(0f, 0f, 0f, 170f * d, intArrayOf(0x99000000.toInt(), 0x33000000, 0x00000000), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        topShade = top
        val bottom = Paint()
        bottom.shader = LinearGradient(0f, h - 150f * d, 0f, h.toFloat(), intArrayOf(0x00000000, 0x99000000.toInt()), null, Shader.TileMode.CLAMP)
        bottomShade = bottom
    }

    private fun num(key: String): Double = numbers[key] ?: Double.NaN

    private fun levelColor(level: Int): Int = when (level) {
        2 -> CardStyle.BAD
        1 -> CardStyle.WARN
        else -> CardStyle.OK
    }

    override fun onDraw(canvas: Canvas) {
        when (style) {
            VideoStyle.DASHBOARD -> drawDashboard(canvas)
            VideoStyle.MINIMAL -> drawMinimal(canvas)
            else -> {}
        }
    }

    // ------------------------------------------------------------------ Dashboard: a bar on top, a bar at the bottom

    /** A rounded chip with a text; returns its width. With draw = false it only measures. */
    private fun chip(c: Canvas, x: Float, cy: Float, text: String, fg: Int, bg: Int, draw: Boolean): Float {
        chipText.textSize = 13f * d
        val w = chipText.measureText(text) + 24f * d
        if (draw) {
            val h = 30f * d
            rect.set(x, cy - h / 2f, x + w, cy + h / 2f)
            fill.color = bg
            CardStyle.drawFill(c, rect, fill, d)              // the corners follow the shape style that is chosen
            chipText.color = fg
            c.drawText(text, x + 12f * d, cy + 4.6f * d, chipText)
        }
        return w
    }

    private fun drawDashboard(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val barBg = Sunlight.c(CardStyle.SEE_THROUGH)
        val chipBg = Sunlight.c(0x26FFFFFF)
        val text = Sunlight.c(CardStyle.VALUE)
        val topH = TOP_BAR_DP * d
        fill.color = barBg
        c.drawRect(0f, 0f, w, topH, fill)
        line.color = Sunlight.c(0x33FFFFFF)
        line.strokeWidth = 1f * d
        c.drawLine(0f, topH, w, topH, line)

        // left: mode, aircraft, link, satellites, signal
        val cy = topH / 2f
        var x = 12f * d
        val gap = 8f * d
        val limit = w - 110f * d                       // the MENU button sits at the right end
        val mode = (texts["fm"] ?: "").trim().uppercase()
        if (mode.isNotEmpty()) x += chip(c, x, cy, mode, Sunlight.c(0xFF101820.toInt()), Sunlight.c(CardStyle.ACCENT), true) + gap
        if (craft.isNotEmpty()) x += chip(c, x, cy, craft, text, chipBg, true) + gap
        val lq = VideoStyle.link(numbers)
        if (!lq.isNaN()) x += chip(c, x, cy, tr("Link") + " " + VideoStyle.num(lq, 0) + "%", Sunlight.c(levelColor(VideoStyle.linkLevel(lq))), chipBg, true) + gap
        val sats = num("sats")
        if (!sats.isNaN()) x += chip(c, x, cy, VideoStyle.num(sats, 0) + " " + tr("Sats").lowercase(Lang.locale(I18n.language())), text, chipBg, true) + gap
        val dbm = VideoStyle.signal(numbers)
        if (!dbm.isNaN()) x += chip(c, x, cy, VideoStyle.num(dbm, 0) + " dBm", text, chipBg, true) + gap
        val leftEnd = x

        // right: battery figures, the nearest to the MENU button first
        val items = ArrayList<Pair<String, Int>>()
        val cur = num("curr")
        if (!cur.isNaN()) items.add(Pair(VideoStyle.num(cur, 1) + " A", text))
        val pct = num("batpct")
        if (!pct.isNaN()) items.add(Pair(VideoStyle.num(pct, 0) + "%", Sunlight.c(levelColor(VideoStyle.batteryLevel(pct)))))
        val pack = num("vbat")
        if (!pack.isNaN()) items.add(Pair(VideoStyle.num(pack, 1) + " V", text))
        val cell = num("cell")
        if (!cell.isNaN()) items.add(Pair(VideoStyle.num(cell, 2) + " V/" + tr("Cell").lowercase(Lang.locale(I18n.language())), text))
        var rx = limit
        for (item in items) {
            val cw = chip(c, 0f, cy, item.first, item.second, chipBg, false)
            if (rx - cw < leftEnd) break                // no room: the rest stay off
            rx -= cw
            chip(c, rx, cy, item.first, item.second, chipBg, true)
            rx -= gap
        }

        // the bottom bar
        val bh = BOTTOM_BAR_DP * d
        val top = h - bh
        fill.color = barBg
        c.drawRect(0f, top, w, h, fill)
        c.drawLine(0f, top, w, top, line)
        var bx = 20f * d
        val col = 138f * d
        bx = cell(c, bx, top, CardStyle.upper(tr("Speed")), VideoStyle.num(num("gps_speed"), 0), "km/h", col)
        bx = cell(c, bx, top, CardStyle.upper(tr("Altitude")), VideoStyle.num(VideoStyle.altitude(numbers), 0), "m", col)
        bx = cell(c, bx, top, CardStyle.upper(tr("Home")), VideoStyle.num(num("dist"), 0), "m", col)
        val hdg = VideoStyle.heading(numbers)
        cell(c, bx, top, CardStyle.upper(tr("Heading")), VideoStyle.num(hdg, 0), if (hdg.isNaN()) "" else "\u00B0 " + VideoStyle.wind(hdg), col)
        // the timer, at the right end
        label.textSize = 11f * d
        label.color = Sunlight.c(CardStyle.LABEL)
        label.textAlign = Paint.Align.RIGHT
        c.drawText(CardStyle.upper(tr("Timer")), w - 20f * d, top + 19f * d, label)
        big.textSize = 24f * d * CardStyle.numberScale
        big.color = text
        big.textAlign = Paint.Align.RIGHT
        c.drawText(VideoStyle.clock(flightMs), w - 20f * d, top + 44f * d, big)
        label.textAlign = Paint.Align.LEFT
        big.textAlign = Paint.Align.LEFT
    }

    /** One value of the bottom bar: a small title, the number and its unit. Returns where the next one starts. */
    private fun cell(c: Canvas, x: Float, top: Float, title: String, value: String, suffix: String, width: Float): Float {
        label.textSize = 11f * d
        label.color = Sunlight.c(CardStyle.LABEL)
        c.drawText(title, x, top + 19f * d, label)
        big.textSize = 24f * d * CardStyle.numberScale
        big.color = Sunlight.c(CardStyle.VALUE)
        c.drawText(value, x, top + 44f * d, big)
        if (suffix.isNotEmpty()) {
            unit.textSize = 12f * d
            unit.color = Sunlight.c(CardStyle.LABEL)
            c.drawText(suffix, x + big.measureText(value) + 4f * d, top + 44f * d, unit)
        }
        return x + width
    }

    // ------------------------------------------------------------------ Minimal: numbers over the video

    private fun ink(color: Int): Int = if (Theme.night) Sunlight.c(color) else color      // no card behind: white stays white, except at night

    private fun shadow(p: Paint) = p.setShadowLayer(3f * d, 0f, 1f * d, 0xCC000000.toInt())

    private fun bigNumber(c: Canvas, x: Float, y: Float, title: String, value: String, suffix: String, align: Paint.Align, color: Int, sizeDp: Float) {
        label.textSize = 11f * d
        label.color = ink(0xFFE4ECC9.toInt())
        label.textAlign = align
        shadow(label)
        c.drawText(title.uppercase(), x, y, label)
        big.textSize = sizeDp * d * CardStyle.numberScale
        big.color = color
        big.textAlign = align
        shadow(big)
        val by = y + sizeDp * d * 0.95f
        c.drawText(value, x, by, big)
        if (suffix.isNotEmpty()) {
            unit.textSize = 15f * d
            unit.color = ink(0xFFE4ECC9.toInt())
            unit.textAlign = Paint.Align.LEFT
            shadow(unit)
            val ux = if (align == Paint.Align.RIGHT) x + 4f * d else x + big.measureText(value) + 4f * d
            c.drawText(suffix, ux, by, unit)
            unit.clearShadowLayer()
        }
        big.clearShadowLayer()
        label.clearShadowLayer()
        label.textAlign = Paint.Align.LEFT
        big.textAlign = Paint.Align.LEFT
    }

    private fun drawMinimal(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        topShade?.let { c.drawRect(0f, 0f, w, 170f * d, it) }
        bottomShade?.let { c.drawRect(0f, h - 150f * d, w, h, it) }
        val white = ink(Color.WHITE)
        val y0 = 20f * d
        bigNumber(c, 24f * d, y0, tr("Speed"), VideoStyle.num(num("gps_speed"), 0), "km/h", Paint.Align.LEFT, white, 56f)
        bigNumber(c, 176f * d, y0, tr("Altitude"), VideoStyle.num(VideoStyle.altitude(numbers), 0), "m", Paint.Align.LEFT, white, 56f)
        bigNumber(c, 318f * d, y0, tr("Home"), VideoStyle.num(num("dist"), 0), "m", Paint.Align.LEFT, white, 56f)

        // the battery, right-aligned, clear of the MENU button
        val rx = w - 110f * d
        val pack = num("vbat")
        label.textSize = 11f * d
        bigNumber(c, rx - 30f * d, y0, tr("Battery"), VideoStyle.num(pack, 1), "V", Paint.Align.RIGHT, white, 56f)
        val cell = num("cell")
        val pct = num("batpct")
        val cur = num("curr")
        val capa = num("capa")
        val sub = ArrayList<String>()
        if (!cell.isNaN()) sub.add(VideoStyle.num(cell, 2) + " V/" + tr("Cell").lowercase(Lang.locale(I18n.language())))
        if (!pct.isNaN()) sub.add(VideoStyle.num(pct, 0) + "%")
        val sub2 = ArrayList<String>()
        if (!cur.isNaN()) sub2.add(VideoStyle.num(cur, 1) + " A")
        if (!capa.isNaN()) sub2.add(VideoStyle.num(capa, 0) + " mAh")
        label.textSize = 15f * d
        label.color = ink(0xFFE4ECC9.toInt())
        label.textAlign = Paint.Align.RIGHT
        shadow(label)
        if (sub.isNotEmpty()) c.drawText(sub.joinToString("  \u00B7  "), rx, y0 + 80f * d, label)
        if (sub2.isNotEmpty()) c.drawText(sub2.joinToString("  \u00B7  "), rx, y0 + 100f * d, label)
        label.clearShadowLayer()
        label.textAlign = Paint.Align.LEFT

        // the link, below the speed
        val lq = VideoStyle.link(numbers)
        if (!lq.isNaN()) bigNumber(c, 24f * d, 96f * d, tr("Link"), VideoStyle.num(lq, 0), "%", Paint.Align.LEFT, ink(levelColor(VideoStyle.linkLevel(lq))), 38f)

        drawCompass(c, w / 2f, 16f * d)

        // the foot: aircraft and mode at the left, the flight timer at the right
        label.textSize = 15f * d
        label.color = ink(0xFFE4ECC9.toInt())
        shadow(label)
        val mode = (texts["fm"] ?: "").trim().uppercase()
        val foot = if (mode.isEmpty()) craft else if (craft.isEmpty()) mode else "$craft  \u00B7  $mode"
        c.drawText(foot, 24f * d, h - 14f * d, label)
        label.textAlign = Paint.Align.RIGHT
        c.drawText(VideoStyle.clock(flightMs), w - 24f * d, h - 14f * d, label)
        label.textAlign = Paint.Align.LEFT
        label.clearShadowLayer()
    }

    /** A strip of ticks with the heading in the middle: 90 degrees wide, a long tick every 10 and a name every 45. */
    private fun drawCompass(c: Canvas, cx: Float, top: Float) {
        val hdg = VideoStyle.heading(numbers)
        val stripW = 300f * d
        val perDeg = stripW / 90f
        val tickTop = top + 26f * d
        line.strokeWidth = 2f * d
        line.color = ink(Color.WHITE)
        line.setShadowLayer(3f * d, 0f, 1f * d, 0xCC000000.toInt())
        label.textSize = 13f * d
        label.color = ink(Color.WHITE)
        label.textAlign = Paint.Align.CENTER
        shadow(label)
        if (!hdg.isNaN()) {
            val first = Math.ceil((hdg - 45.0) / 5.0).toInt() * 5
            var deg = first
            while (deg <= hdg + 45.0) {
                val x = cx + ((deg - hdg) * perDeg).toFloat()
                val major = ((deg % 10) + 10) % 10 == 0
                c.drawLine(x, tickTop, x, tickTop + (if (major) 14f else 8f) * d, line)
                if (((deg % 45) + 45) % 45 == 0) c.drawText(VideoStyle.wind(deg.toDouble()), x, tickTop - 6f * d, label)
                deg += 5
            }
        }
        line.clearShadowLayer()
        // the heading itself, in the accent colour, with a marker below the strip
        big.textSize = 24f * d * CardStyle.numberScale
        big.color = Sunlight.c(CardStyle.ACCENT)
        big.textAlign = Paint.Align.CENTER
        shadow(big)
        c.drawText(if (hdg.isNaN()) "-" else VideoStyle.num(hdg, 0) + "\u00B0", cx, tickTop + 44f * d, big)
        big.clearShadowLayer()
        big.textAlign = Paint.Align.LEFT
        label.clearShadowLayer()
        label.textAlign = Paint.Align.LEFT
    }

    companion object {
        const val TOP_BAR_DP = 44
        const val BOTTOM_BAR_DP = 48
    }
}
