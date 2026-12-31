// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/**
 * The stick card: a title, two pads with the stick position (a dot, a short trail, the numbers under each pad), the aux switches as
 * small tiles that say what each switch does (see ChannelRules: ACRO / HORIZON / ANGLE, ARMED, OFF), and, when one switch is marked as
 * the flight mode switch, a line that compares it with the flight mode the flight controller reports. Drawn in the shape style of
 * the other cards. Which channel is which stick axis is set by StickLayout; which channels get a tile, their names and ranges, by AuxBars.
 */
class SticksView(context: Context) : View(context) {
    /** Whether the card is drawn in the sunlight style (dark on light); set by the dashboard page. */
    var light = false

    private val density = context.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG)
    private val value = Paint(Paint.ANTI_ALIAS_FLAG)
    private val state = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val inner = RectF()
    private val trail = Path()

    private var boxDp = 96
    private var layoutInfo: StickLayout = StickLayout.forMode(2, 1, 2, 3, 4)
    private var invert = 0
    private var names = arrayOf("T", "Y", "P", "R")      // left vertical, left horizontal, right vertical, right horizontal
    private var modeNumber = 2

    // the four stick axes, -1..1, or NaN when the radio has not sent that channel
    private val axes = DoubleArray(4) { Double.NaN }
    private var drawn = DoubleArray(4) { 2.0 }

    /** The last positions of each pad (x then y, newest last), for the short trail. */
    private val trails = Array(2) { FloatArray(TRAIL * 2) { Float.NaN } }

    private var bars: List<AuxBars.Bar> = emptyList()      // the left column first, then the right one
    private var leftCount = 0
    private var stateIndex = IntArray(0)          // which range each switch is in now, -1 for none, -2 for no value
    private var shownIndex = IntArray(0)
    private var modeBar = -1                      // the bar that picks the flight mode, if there is one
    private var reported = ""                     // the flight mode the controller reports ("" = not known)
    private var shownReported = ""

    /** Called when the overlay is held down: the app opens the bars editor. */
    var onLongPress: (() -> Unit)? = null

    init {
        fill.style = Paint.Style.FILL
        edge.style = Paint.Style.STROKE
        edge.strokeWidth = CardStyle.EDGE_DP * density
        line.style = Paint.Style.STROKE
        line.strokeWidth = 1f * density
        ring.style = Paint.Style.STROKE
        ring.strokeWidth = 1f * density
        trailPaint.style = Paint.Style.STROKE
        trailPaint.strokeCap = Paint.Cap.ROUND
        trailPaint.strokeJoin = Paint.Join.ROUND
        CardStyle.styleLabel(label)
        CardStyle.styleNumbers(value)
        CardStyle.styleTitle(state)
        isLongClickable = true
        setOnLongClickListener {
            onLongPress?.invoke()
            true
        }
    }

    /** The sunlight look: dark text on a light card (and back). The colours are taken when drawing, so only a redraw is needed. */
    fun applyLight(on: Boolean) {
        light = on
        invalidate()
    }

    private fun c(color: Int): Int = Sunlight.cIf(light, color)

    /** @param boxDp the side of one stick pad; the rest of the card scales with it */
    fun configure(layout: StickLayout, invertMask: Int, axisNames: Array<String>, boxDp: Int, mode: Int = 2) {
        layoutInfo = layout
        invert = invertMask
        names = axisNames
        this.boxDp = boxDp
        modeNumber = mode
        requestLayout()
        invalidate()
    }

    /** @param all the eight bars in order; @param show false hides all of them. The enabled ones become tiles. */
    fun setBars(all: List<AuxBars.Bar>, show: Boolean) {
        val left = if (show) AuxBars.side(all, true) else emptyList()
        val right = if (show) AuxBars.side(all, false) else emptyList()
        leftCount = left.size
        bars = left + right
        stateIndex = IntArray(bars.size) { -2 }
        shownIndex = IntArray(bars.size) { -3 }
        modeBar = bars.indexOfFirst { it.mode }
        requestLayout()
        invalidate()
    }

    fun update(numbers: Map<String, Double>, texts: Map<String, String> = emptyMap()) {
        val l = layoutInfo
        val chans = intArrayOf(l.leftVertical, l.leftHorizontal, l.rightVertical, l.rightHorizontal)
        val flags = intArrayOf(StickLayout.INV_LEFT_V, StickLayout.INV_LEFT_H, StickLayout.INV_RIGHT_V, StickLayout.INV_RIGHT_H)
        var changed = false
        for (i in 0 until 4) {
            val us = numbers["ch" + chans[i]]
            val v = if (us == null) Double.NaN else StickLayout.axis(us, (invert and flags[i]) != 0)
            axes[i] = v
            if (differs(v, drawn[i], 0.004)) changed = true
        }
        if (changed) {
            for (i in 0 until 4) drawn[i] = axes[i]
            pushTrail(0, drawn[1], drawn[0])
            pushTrail(1, drawn[3], drawn[2])
        }
        for (i in bars.indices) {
            val us = numbers["ch" + bars[i].channel]
            val idx = if (us == null) -2 else ChannelRules.indexOf(bars[i].shown(), us)
            stateIndex[i] = idx
            if (idx != shownIndex[i]) {
                shownIndex[i] = idx
                changed = true
            }
        }
        val fm = (texts["fm"] ?: "").trim()
        if (fm != shownReported) {
            shownReported = fm
            reported = fm
            changed = true
        }
        if (changed) invalidate()
    }

    private fun pushTrail(pad: Int, h: Double, v: Double) {
        val t = trails[pad]
        System.arraycopy(t, 2, t, 0, (TRAIL - 1) * 2)
        t[(TRAIL - 1) * 2] = if (h.isNaN() || v.isNaN() || h > 1.5 || v > 1.5) Float.NaN else h.toFloat()
        t[(TRAIL - 1) * 2 + 1] = if (h.isNaN() || v.isNaN() || h > 1.5 || v > 1.5) Float.NaN else v.toFloat()
    }

    private fun differs(a: Double, b: Double, eps: Double): Boolean =
        a.isNaN() != b.isNaN() || (!a.isNaN() && Math.abs(a - b) > eps)

    // ------------------------------------------------------------------ sizes

    private val s: Float get() = (boxDp / 96f).coerceIn(0.7f, 1.4f)
    private fun px(dp: Float): Float = dp * density * s
    private val boxPx: Float get() = boxDp * density
    private val padPx: Float get() = px(12f)
    private val gapPx: Float get() = px(12f)
    private val centerWidth: Float get() = 2 * boxPx + gapPx
    private val headerHeight: Float get() = px(22f)
    private val readoutHeight: Float get() = px(22f)
    private val tileGap: Float get() = px(4f)
    private val tileWidth: Float get() = px(54f)
    private val sideGap: Float get() = px(10f)
    private fun leftTiles(): Int = leftCount
    private fun rightTiles(): Int = bars.size - leftCount

    /** Four tiles fill the height of the header, the pads and the numbers, so the columns end where the card ends. */
    private val contentHeight: Float get() = headerHeight + boxPx + readoutHeight
    private val tileHeight: Float get() = (contentHeight - tileGap) / 2f

    private fun columnsFor(count: Int): Int = if (count > 2) 2 else if (count > 0) 1 else 0
    private fun blockWidth(count: Int): Float {
        val cols = columnsFor(count)
        return if (cols == 0) 0f else cols * tileWidth + (cols - 1) * tileGap + sideGap
    }
    private fun leftColumnWidth(): Float = blockWidth(leftTiles())
    private fun rightColumnWidth(): Float = blockWidth(rightTiles())

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = 2 * padPx + leftColumnWidth() + centerWidth + rightColumnWidth()
        setMeasuredDimension(w.toInt(), (2 * padPx + contentHeight).toInt())
    }

    // ------------------------------------------------------------------ drawing

    override fun onDraw(canvas: Canvas) {
        val accent = c(CardStyle.ACCENT)
        rect.set(1f, 1f, width - 1f, height - 1f)
        fill.color = c(CardStyle.BG)
        edge.color = c(CardStyle.EDGE)
        CardStyle.drawFill(canvas, rect, fill, density)
        CardStyle.drawEdge(canvas, rect, edge, density, accent)

        val top = padPx
        val centerLeft = padPx + leftColumnWidth()
        for (i in 0 until leftTiles()) {
            val cols = columnsFor(leftTiles())
            drawTile(canvas, padPx + (i % cols) * (tileWidth + tileGap), top + (i / cols) * (tileHeight + tileGap), i)
        }
        val rightLeft = centerLeft + centerWidth + sideGap
        for (k in 0 until rightTiles()) {
            val cols = columnsFor(rightTiles())
            drawTile(canvas, rightLeft + (k % cols) * (tileWidth + tileGap), top + (k / cols) * (tileHeight + tileGap), leftTiles() + k)
        }

        drawHeader(canvas, centerLeft, top)
        val padTop = top + headerHeight
        drawPad(canvas, centerLeft, padTop, drawn[1], drawn[0], names[1], names[0], 0, accent)
        drawPad(canvas, centerLeft + boxPx + gapPx, padTop, drawn[3], drawn[2], names[3], names[2], 1, accent)
    }

    /**
     * The line above the pads: the title with the stick mode at the left; at the right the flight mode switch and, when the
     * controller reports a mode, that mode with a check mark (the two agree) or an exclamation mark (they differ).
     */
    private fun drawHeader(canvas: Canvas, x: Float, y: Float) {
        val right = x + centerWidth
        var edgeX = right
        if (modeBar in bars.indices) {
            val sw = stateName(modeBar)
            val swColor = if (stateIndex[modeBar] >= 0) colorOf(bars[modeBar].shown()[stateIndex[modeBar]].color) else colorOf(ChannelRules.GRAY)
            if (reported.isNotEmpty()) {
                val verdict = ChannelRules.sameMode(sw, reported)
                val col = when (verdict) {
                    1 -> colorOf(ChannelRules.GREEN)
                    0 -> colorOf(ChannelRules.AMBER)
                    else -> colorOf(ChannelRules.GRAY)
                }
                edgeX -= drawChip(canvas, edgeX, y, "FC " + reported.uppercase(), col, verdict) + px(4f)
            }
            edgeX -= drawChip(canvas, edgeX, y, sw, swColor, -1) + px(6f)
        }
        label.textSize = px(9.5f)
        label.color = c(CardStyle.LABEL)
        label.textAlign = Paint.Align.LEFT
        var title = CardStyle.upper(tr("Sticks")) + "  " + CardStyle.upper(tr("Mode {0}", modeNumber))
        if (label.measureText(title) > edgeX - x) title = CardStyle.upper(tr("Sticks"))
        if (label.measureText(title) > edgeX - x) title = ""
        canvas.drawText(title, x, y + headerHeight * 0.66f, label)
    }

    /** A chip that ends at the right edge; returns its width. verdict 1 adds a check mark, 0 an exclamation mark. */
    private fun drawChip(canvas: Canvas, right: Float, top: Float, text: String, color: Int, verdict: Int): Float {
        state.textSize = px(10.5f)
        val mark = if (verdict >= 0) px(12f) else 0f
        val w = state.measureText(text) + px(14f) + mark
        val h = px(18f)
        val t = top + (headerHeight - h) / 2f
        rect.set(right - w, t, right, t + h)
        fill.color = (color and 0x00FFFFFF) or 0x30000000
        CardStyle.drawFill(canvas, rect, fill, density, true)
        state.color = color
        state.textAlign = Paint.Align.LEFT
        canvas.drawText(text, rect.left + px(7f), rect.centerY() + state.textSize * 0.34f, state)
        if (verdict == 1) {
            val cx = rect.right - px(9f)
            val cy = rect.centerY()
            line.color = color
            line.strokeWidth = 1.8f * density
            canvas.drawLine(cx - px(3.5f), cy, cx - px(1f), cy + px(3f), line)
            canvas.drawLine(cx - px(1f), cy + px(3f), cx + px(4f), cy - px(3.5f), line)
            line.strokeWidth = 1f * density
        } else if (verdict == 0) {
            state.textAlign = Paint.Align.CENTER
            canvas.drawText("!", rect.right - px(9f), rect.centerY() + state.textSize * 0.34f, state)
            state.textAlign = Paint.Align.LEFT
        }
        return w
    }

    private fun axisCode(name: String): String = when (name) {
        "R" -> "ROL"
        "P" -> "PIT"
        "T" -> "THR"
        "Y" -> "YAW"
        else -> name
    }

    private fun percent(v: Double): String = if (v.isNaN() || v > 1.5) "-" else Math.round(v * 100).toString()

    private fun drawPad(canvas: Canvas, left: Float, top: Float, h: Double, v: Double, hName: String, vName: String, pad: Int, accent: Int) {
        rect.set(left, top, left + boxPx, top + boxPx)
        fill.color = c(0x14FFFFFF)
        edge.color = c(0x30FFFFFF)
        CardStyle.drawFill(canvas, rect, fill, density, true)
        CardStyle.drawEdge(canvas, rect, edge, density, accent, true)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val travel = boxPx / 2f - px(12f)
        line.color = c(0x24FFFFFF)
        canvas.drawLine(rect.left + px(8f), cy, rect.right - px(8f), cy, line)
        canvas.drawLine(cx, rect.top + px(8f), cx, rect.bottom - px(8f), line)
        ring.color = c(0x28FFFFFF)
        ring.pathEffect = DashPathEffect(floatArrayOf(3f * density, 4f * density), 0f)
        canvas.drawCircle(cx, cy, travel * 0.5f, ring)
        ring.pathEffect = null
        ring.color = c(0x18FFFFFF)
        canvas.drawCircle(cx, cy, travel, ring)

        val valid = !h.isNaN() && !v.isNaN() && h <= 1.5 && v <= 1.5
        if (valid) {
            drawTrail(canvas, trails[pad], cx, cy, travel, accent)
            val x = cx + (h * travel).toFloat()
            val y = cy - (v * travel).toFloat()
            line.color = (accent and 0x00FFFFFF) or 0x8C000000.toInt()
            canvas.drawLine(cx, cy, x, y, line)
            dot.color = (accent and 0x00FFFFFF) or 0x38000000
            canvas.drawCircle(x, y, boxPx * 0.105f, dot)
            dot.color = accent
            canvas.drawCircle(x, y, boxPx * 0.062f, dot)
        }

        // the numbers under the pad: horizontal axis at the left, vertical axis at the right
        val base = top + boxPx + readoutHeight * 0.72f
        drawReadout(canvas, left, base, axisCode(hName), percent(h), false)
        drawReadout(canvas, left + boxPx, base, axisCode(vName), percent(v), true)
    }

    private fun drawTrail(canvas: Canvas, t: FloatArray, cx: Float, cy: Float, travel: Float, accent: Int) {
        trailPaint.strokeWidth = px(3f)
        for (i in 0 until TRAIL - 1) {
            val x0 = t[i * 2]
            val y0 = t[i * 2 + 1]
            val x1 = t[i * 2 + 2]
            val y1 = t[i * 2 + 3]
            if (x0.isNaN() || x1.isNaN()) continue
            val a = (20 + 90 * (i + 1) / TRAIL)
            trailPaint.color = (accent and 0x00FFFFFF) or (a shl 24)
            trail.reset()
            trail.moveTo(cx + x0 * travel, cy - y0 * travel)
            trail.lineTo(cx + x1 * travel, cy - y1 * travel)
            canvas.drawPath(trail, trailPaint)
        }
    }

    private fun drawReadout(canvas: Canvas, x: Float, baseline: Float, code: String, number: String, right: Boolean) {
        label.textSize = px(8.5f)
        label.color = c(CardStyle.LABEL)
        value.textSize = px(14f) * CardStyle.numberScale
        value.color = c(CardStyle.VALUE)
        val numW = CardStyle.measureNumber(number, value)
        if (right) {
            value.textAlign = Paint.Align.RIGHT
            CardStyle.drawNumber(canvas, number, x, baseline, value)
            label.textAlign = Paint.Align.RIGHT
            canvas.drawText(code, x - numW - px(4f), baseline, label)
        } else {
            label.textAlign = Paint.Align.LEFT
            canvas.drawText(code, x, baseline, label)
            value.textAlign = Paint.Align.LEFT
            CardStyle.drawNumber(canvas, number, x + label.measureText(code) + px(4f), baseline, value)
        }
        label.textAlign = Paint.Align.LEFT
    }

    private fun colorOf(code: Int): Int = c(when (code) {
        ChannelRules.AMBER -> CardStyle.WARN
        ChannelRules.GREEN -> CardStyle.OK
        ChannelRules.ACCENT -> CardStyle.ACCENT
        ChannelRules.RED -> CardStyle.BAD
        else -> 0xFF8497A8.toInt()
    })

    /** The state name of a bar now: its range's name, "-" without a value, a dash when the value is in no range. */
    private fun stateName(i: Int): String {
        val idx = stateIndex.getOrElse(i) { -2 }
        val rules = bars[i].shown()
        return if (idx >= 0 && idx < rules.size) rules[idx].name else "-"
    }

    private fun drawTile(canvas: Canvas, x: Float, y: Float, i: Int) {
        val bar = bars[i]
        val idx = stateIndex.getOrElse(i) { -2 }
        val rules = bar.shown()
        val known = idx >= 0 && idx < rules.size
        val color = if (known) colorOf(rules[idx].color) else colorOf(ChannelRules.GRAY)
        val quiet = !known || rules[idx].color == ChannelRules.GRAY      // an off switch fades back
        rect.set(x, y, x + tileWidth, y + tileHeight)
        fill.color = c(if (quiet) 0x10FFFFFF else 0x1CFFFFFF)
        CardStyle.drawFill(canvas, rect, fill, density, true)
        val alpha = if (quiet) 0.62f else 1f

        // a dot for every position of the switch, the one it is in lit
        val pad = px(6f)
        val n = rules.size.coerceIn(2, ChannelRules.MAX_RULES)
        val r = px(1.6f)
        val dotGap = px(2.5f)
        val dotsWidth = n * 2 * r + (n - 1) * dotGap

        // the name of the switch (beside the dots), then its state; both shrink to fit the tile
        val name = CardStyle.upper(bar.name)
        label.textSize = px(8.5f)
        var avail = tileWidth - 2 * pad
        var w = label.measureText(name)
        if (w > avail) label.textSize = label.textSize * avail / w
        label.color = withAlpha(c(CardStyle.LABEL), alpha)
        label.textAlign = Paint.Align.LEFT
        canvas.drawText(name, x + pad, y + tileHeight * 0.27f, label)

        val text = stateName(i)
        state.textSize = px(11.5f)
        avail = tileWidth - 2 * pad
        w = state.measureText(text)
        if (w > avail) state.textSize = state.textSize * avail / w
        state.color = withAlpha(color, alpha)
        state.textAlign = Paint.Align.LEFT
        canvas.drawText(text, x + pad, y + tileHeight * 0.60f, state)

        var dx = x + pad + r
        val dy = y + tileHeight * 0.84f
        for (k in 0 until n) {
            dot.color = if (k == idx) color else c(0x40FFFFFF)
            canvas.drawCircle(dx, dy, r, dot)
            dx += 2 * r + dotGap
        }
    }

    private fun withAlpha(color: Int, a: Float): Int = (color and 0x00FFFFFF) or (((color ushr 24) * a).toInt() shl 24)

    companion object {
        private const val TRAIL = 8
    }
}
