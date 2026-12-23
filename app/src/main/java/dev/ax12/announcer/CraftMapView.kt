// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Process
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import android.view.View
import java.io.File
import java.util.concurrent.Executors

/**
 * The small map of the Find craft page: the satellite tiles that are already saved on the radio, with the craft's position in the middle.
 * It never goes to the network (the radio is usually at a field with none), it only reads the cache that the live map and the area download
 * fill. It takes the sharpest zoom that has a saved tile under the craft, and draws what is saved around it. Nothing can be dragged.
 */
class CraftMapView(context: Context) : View(context) {
    private val dir = File(context.applicationContext.cacheDir, "maptiles")
    private val template = MapTiles.templateFor(MapTiles.SATELLITE, "")
    private val credit = MapTiles.creditFor(MapTiles.SATELLITE, "", "")
    private val density = context.resources.displayMetrics.density
    private val memory = LruCache<String, Bitmap>(60)
    private val pending = HashSet<String>()
    private val missing = HashSet<String>()
    private val pool = Executors.newSingleThreadExecutor { r -> Thread(r, "craft-map-tiles").also { it.isDaemon = true } }

    private val ground = Paint()
    private val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shade = Paint()
    private val rect = RectF()

    private var lat = Double.NaN
    private var lon = Double.NaN
    private var otherLat = Double.NaN
    private var otherLon = Double.NaN
    private var zoom = -1
    private val baseTile = 256f * 1.5f
    private var pinch = 1f                       // between 0.75 and 1.5 while two fingers zoom: the tiles are drawn that much bigger
    private var viewLat = Double.NaN             // the middle of what is shown: the craft until the map is moved
    private var viewLon = Double.NaN
    private var follow = true
    private val tileSize: Float get() = baseTile * pinch
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private val buttons = Array(3) { RectF() }   // zoom in, zoom out, back to the craft
    private val scaler = android.view.ScaleGestureDetector(context, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: android.view.ScaleGestureDetector): Boolean {
            zoomBy(d.scaleFactor)
            return true
        }
    })

    init {
        ground.color = 0xFF1B2620.toInt()
        text.color = Color.WHITE
        text.textAlign = Paint.Align.CENTER
        fill.style = Paint.Style.FILL
        stroke.style = Paint.Style.STROKE
        stroke.color = Color.WHITE
        shade.color = 0xB30A0E12.toInt()
    }

    /** The position to show in the middle, and a second one (the last position in flight) when there is one; NaN for none. */
    fun show(craftLat: Double, craftLon: Double, secondLat: Double, secondLon: Double) {
        val moved = craftLat.isNaN() != lat.isNaN() || (!craftLat.isNaN() && (Math.abs(craftLat - lat) > 2e-6 || Math.abs(craftLon - lon) > 2e-6))
        val secondMoved = secondLat.isNaN() != otherLat.isNaN() || (!secondLat.isNaN() && (Math.abs(secondLat - otherLat) > 2e-6 || Math.abs(secondLon - otherLon) > 2e-6))
        if (!moved && !secondMoved) return
        val first = lat.isNaN()
        lat = craftLat
        lon = craftLon
        otherLat = secondLat
        otherLon = secondLon
        if (first || craftLat.isNaN()) zoom = -1                 // the zoom is chosen once; a moving craft does not reset what the person set
        if (follow || viewLat.isNaN()) { viewLat = craftLat; viewLon = craftLon }
        invalidate()
    }

    /** Zoom by a factor around the middle: whole steps change the tile zoom, what is left is drawn by stretching the tiles. */
    private fun zoomBy(f: Float) {
        if (zoom < 0) return
        pinch *= f
        val top = MapTiles.maxZoomOf(MapTiles.SATELLITE)
        while (pinch >= 1.5f && zoom < top) { zoom++; pinch /= 2f }
        while (pinch < 0.75f && zoom > MapTiles.MIN_ZOOM) { zoom--; pinch *= 2f }
        pinch = pinch.coerceIn(0.75f, 1.5f)
        invalidate()
    }

    private fun step(up: Boolean) {
        if (zoom < 0) return
        val top = MapTiles.maxZoomOf(MapTiles.SATELLITE)
        if (up && zoom < top) zoom++ else if (!up && zoom > MapTiles.MIN_ZOOM) zoom--
        pinch = 1f
        invalidate()
    }

    private fun home() {
        follow = true
        viewLat = lat
        viewLon = lon
        pinch = 1f
        zoom = -1
        invalidate()
    }

    private fun layoutButtons() {
        val size = 40f * density
        val gap = 8f * density
        var y = gap
        for (b in buttons) { b.set(width - gap - size, y, width - gap, y + size); y += size + gap }
    }

    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        if (lat.isNaN()) return false
        parent?.requestDisallowInterceptTouchEvent(true)          // the page scrolls, the map must not let it
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                lastX = e.x; lastY = e.y
                dragging = true
                layoutButtons()
                for (i in buttons.indices) if (buttons[i].contains(e.x, e.y)) {
                    dragging = false
                    when (i) { 0 -> step(true); 1 -> step(false); else -> home() }
                    return true
                }
            }
            android.view.MotionEvent.ACTION_MOVE -> if (dragging && e.pointerCount == 1 && !scaler.isInProgress && zoom >= 0) {
                val dx = e.x - lastX
                val dy = e.y - lastY
                lastX = e.x; lastY = e.y
                val fx = MapTiles.lonToX(viewLon, zoom) - dx / tileSize
                val fy = MapTiles.latToY(viewLat, zoom) - dy / tileSize
                viewLon = MapTiles.xToLon(fx, zoom)
                viewLat = MapTiles.yToLat(fy.coerceIn(0.0, (1 shl zoom).toDouble()), zoom).coerceIn(-85.0, 85.0)
                follow = false
                invalidate()
            }
            android.view.MotionEvent.ACTION_POINTER_DOWN -> dragging = false
            android.view.MotionEvent.ACTION_POINTER_UP -> {
                val i = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(i); lastY = e.getY(i)
                dragging = e.pointerCount > 2
            }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }

    fun close() {
        pool.shutdownNow()
        memory.evictAll()
    }

    private fun key(t: MapTiles.Tile): String = template + "|" + t.z + "/" + t.x + "/" + t.y

    private fun file(t: MapTiles.Tile): File = File(dir, MapTiles.cachePath(template, t))

    /** The sharpest zoom that has a saved tile under the craft, or -1. */
    private fun chooseZoom(): Int {
        var z = MapTiles.maxZoomOf(MapTiles.SATELLITE)
        while (z >= MapTiles.MIN_ZOOM) {
            val t = MapTiles.Tile(z, MapTiles.wrapX(Math.floor(MapTiles.lonToX(lon, z)).toInt(), z), Math.floor(MapTiles.latToY(lat, z)).toInt())
            if (file(t).exists()) return z
            z--
        }
        return -1
    }

    private fun bitmap(t: MapTiles.Tile): Bitmap? {
        val k = key(t)
        val b = memory.get(k)
        if (b != null) return b
        synchronized(this) {
            if (missing.contains(k) || pending.contains(k)) return null
            pending.add(k)
        }
        try {
            pool.execute {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                    val f = file(t)
                    if (!f.exists()) {
                        synchronized(this) { missing.add(k) }
                    } else {
                        val o = BitmapFactory.Options()
                        o.inPreferredConfig = Bitmap.Config.RGB_565
                        val bmp = BitmapFactory.decodeFile(f.path, o)
                        if (bmp == null) synchronized(this) { missing.add(k) } else { memory.put(k, bmp); postInvalidate() }
                    }
                } catch (e: Throwable) {
                    synchronized(this) { missing.add(k) }
                } finally {
                    synchronized(this) { pending.remove(k) }
                }
            }
        } catch (e: Exception) {
            synchronized(this) { pending.remove(k) }
        }
        return null
    }

    override fun onDraw(c: Canvas) {
        try {
            draw2d(c)
        } catch (e: Throwable) {
            // a map that cannot be drawn must never take the page down: the page shows the numbers without it
        }
    }

    private fun draw2d(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawRect(0f, 0f, w, h, ground)
        text.textSize = 14f * density
        if (lat.isNaN() || lon.isNaN()) {
            c.drawText(tr("No position yet"), w / 2, h / 2, text)
            return
        }
        if (zoom < 0) zoom = chooseZoom()
        if (zoom < 0) {
            val msg = tr("No saved satellite map for this place. Choose Satellite and use Download area on the map page before you fly.")
            val layout = StaticLayout.Builder.obtain(msg, 0, msg.length, TextPaint(text), (w - 32f * density).toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            c.save()
            c.translate(16f * density, (h - layout.height) / 2f)
            layout.draw(c)
            c.restore()
            return
        }
        val z = zoom
        if (viewLat.isNaN()) { viewLat = lat; viewLon = lon }
        val fx = MapTiles.lonToX(viewLon, z)
        val fy = MapTiles.latToY(viewLat, z)
        val x0 = Math.floor(fx - (w / 2f) / tileSize).toInt()
        val x1 = Math.floor(fx + (w / 2f) / tileSize).toInt()
        val y0 = Math.floor(fy - (h / 2f) / tileSize).toInt()
        val y1 = Math.floor(fy + (h / 2f) / tileSize).toInt()
        val n = 1 shl z
        for (ty in y0..y1) for (tx in x0..x1) {
            if (ty < 0 || ty >= n) continue
            val bmp = bitmap(MapTiles.Tile(z, MapTiles.wrapX(tx, z), ty)) ?: continue
            val left = (w / 2f + (tx - fx) * tileSize).toFloat()
            val top = (h / 2f + (ty - fy) * tileSize).toFloat()
            rect.set(left, top, left + tileSize, top + tileSize)
            c.drawBitmap(bmp, null, rect, tilePaint)
        }
        if (!otherLat.isNaN()) {
            val ox = (w / 2f + (MapTiles.lonToX(otherLon, z) - fx) * tileSize).toFloat()
            val oy = (h / 2f + (MapTiles.latToY(otherLat, z) - fy) * tileSize).toFloat()
            if (ox > 0 && ox < w && oy > 0 && oy < h) marker(c, ox, oy, 0xFFFFB300.toInt(), 7f)
        }
        val cx = (w / 2f + (MapTiles.lonToX(lon, z) - fx) * tileSize).toFloat()
        val cy = (h / 2f + (MapTiles.latToY(lat, z) - fy) * tileSize).toFloat()
        if (cx > 0 && cx < w && cy > 0 && cy < h) marker(c, cx, cy, 0xFFFF4D4D.toInt(), 11f)
        drawButtons(c)
        // the scale: how many metres a bar of 80 dp is
        val perPx = MapTiles.tileMeters(viewLat, z) / tileSize
        val metres = perPx * 80f * density
        val nice = niceMetres(metres)
        val barPx = (nice / perPx).toFloat()
        stroke.strokeWidth = 3f * density
        c.drawLine(12f * density, h - 28f * density, 12f * density + barPx, h - 28f * density, stroke)
        text.textAlign = Paint.Align.LEFT
        text.textSize = 12f * density
        c.drawText(Math.round(nice).toString() + " m", 12f * density, h - 34f * density, text)
        text.textAlign = Paint.Align.CENTER
        // the credit line, as the imagery's licence asks
        text.textSize = 11f * density
        val tw = text.measureText(credit) + 16f * density
        c.drawRect(w / 2 - tw / 2, h - 20f * density, w / 2 + tw / 2, h, shade)
        c.drawText(credit, w / 2, h - 6f * density, text)
    }

    /** Zoom in, zoom out and back to the craft: three square buttons on the right. */
    private fun drawButtons(c: Canvas) {
        layoutButtons()
        for (i in buttons.indices) {
            val b = buttons[i]
            c.drawRect(b, shade)
            stroke.strokeWidth = 2.5f * density
            val mx = b.centerX()
            val my = b.centerY()
            val a = 9f * density
            when (i) {
                0 -> { c.drawLine(mx - a, my, mx + a, my, stroke); c.drawLine(mx, my - a, mx, my + a, stroke) }
                1 -> c.drawLine(mx - a, my, mx + a, my, stroke)
                else -> {
                    stroke.strokeWidth = 2f * density
                    c.drawCircle(mx, my, a * 0.7f, stroke)
                    c.drawLine(mx - a * 1.2f, my, mx - a * 0.4f, my, stroke); c.drawLine(mx + a * 0.4f, my, mx + a * 1.2f, my, stroke)
                    c.drawLine(mx, my - a * 1.2f, mx, my - a * 0.4f, stroke); c.drawLine(mx, my + a * 0.4f, mx, my + a * 1.2f, stroke)
                }
            }
        }
    }

    private fun niceMetres(m: Double): Double {
        val steps = doubleArrayOf(5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0)
        var best = steps[0]
        for (s in steps) if (s <= m) best = s
        return best
    }

    private fun marker(c: Canvas, x: Float, y: Float, color: Int, r: Float) {
        fill.color = color
        c.drawCircle(x, y, r * density, fill)
        stroke.strokeWidth = 3f * density
        c.drawCircle(x, y, r * density, stroke)
    }
}
