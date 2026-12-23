// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * The Find craft screen, opened from the main menu. It does nothing by itself: no voice, no automatic opening. It shows the position to
 * look at (see CraftFinder.choose) as numbers that can be typed into a maps app on a phone, because the radio has no GPS of its own, and
 * a hot-or-cold bar of the radio signal from the aircraft, with an optional beep that comes faster as the signal gets stronger.
 * The logic is in CraftFinder (plain Java, tested on a PC); this class is the screen.
 */
class FindCraft(
    private val activity: Activity,
    private val loss: LinkLoss,
    private val stats: FlightStats,
    private val noteFile: () -> File
) {
    val panel = InfoPanel(activity, { tr("Find craft") }) { build(it) }

    private val hot = CraftFinder.HotCold()
    private var noteText: String? = null
    private var choice: CraftFinder.Choice? = null

    private val mapView = CraftMapView(activity)
    private var headView: TextView? = null
    private var coordsView: TextView? = null
    private var factsView: TextView? = null
    private var otherView: TextView? = null
    private var wordView: TextView? = null
    private var dbmView: TextView? = null
    private var trendView: TextView? = null
    private var bar: ProgressBar? = null
    private var beepButton: Button? = null
    private var lastDrawAt = 0L

    private var tone: ToneGenerator? = null
    private var lastBeepAt = 0L

    private val density = activity.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density + 0.5f).toInt()

    private val sep = "  \u00B7  "

    private fun beepOn(): Boolean = Prefs.bool(activity, "findBeep", false)

    /** Called with the numbers of every tick: keeps the signal reading, and draws and beeps only while the screen is open. */
    fun update(now: Long, numbers: Map<String, Double>) {
        hot.update(now, numbers)
        if (!panel.isShowing) {
            stopBeep()
            return
        }
        if (now - lastDrawAt >= 250 || now < lastDrawAt) {
            lastDrawAt = now
            draw(now, numbers)
        }
        beep(now)
    }

    /** Lets go of the tone generator, e.g. when the app goes to the background. */
    fun stop() {
        stopBeep()
    }

    private fun build(p: InfoPanel) {
        noteText = try {
            val f = noteFile()
            if (f.exists()) f.readText(Charsets.UTF_8) else null
        } catch (e: Exception) {
            null
        }
        hot.reset()
        choice = null

        val c = p.card()
        p.line(c, tr("Where it was last seen"), 13f, CardStyle.LABEL)
        val head = TextView(activity)
        head.textSize = 15f
        head.setTextColor(Color.WHITE)
        c.addView(head)
        headView = head
        val coords = TextView(activity)
        coords.textSize = 26f
        coords.setTextColor(Color.WHITE)
        coords.setTypeface(null, android.graphics.Typeface.BOLD)
        coords.setPadding(0, dp(8), 0, 0)
        c.addView(coords)
        coordsView = coords
        val facts = TextView(activity)
        facts.textSize = 14f
        facts.setTextColor(Color.WHITE)
        facts.setPadding(0, dp(6), 0, 0)
        c.addView(facts)
        factsView = facts
        val other = TextView(activity)
        other.textSize = 13f
        other.setTextColor(CardStyle.LABEL)
        other.setPadding(0, dp(6), 0, 0)
        c.addView(other)
        otherView = other
        c.addView(mapView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(230)).also { it.topMargin = dp(8) })
        p.line(c, tr("The radio has no GPS. Type these numbers into a maps app on your phone, or tap Open in a maps app."), 12f, CardStyle.LABEL, topDp = 8)
        p.button(c, tr("Copy position")) { copyPosition() }
        p.button(c, tr("Open in a maps app")) { openInMaps() }

        val s = p.card()
        p.line(s, tr("Signal from the aircraft"), 13f, CardStyle.LABEL)
        val word = TextView(activity)
        word.textSize = 30f
        word.setTypeface(null, android.graphics.Typeface.BOLD)
        word.setTextColor(Color.WHITE)
        s.addView(word)
        wordView = word
        val dbm = TextView(activity)
        dbm.textSize = 15f
        dbm.setTextColor(Color.WHITE)
        s.addView(dbm)
        dbmView = dbm
        val pb = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal)
        pb.max = 100
        pb.progress = 0
        s.addView(pb)
        bar = pb
        val trend = TextView(activity)
        trend.textSize = 17f
        trend.setTextColor(Color.WHITE)
        trend.setPadding(0, dp(8), 0, 0)
        s.addView(trend)
        trendView = trend
        p.line(s, tr("Walk slowly and watch the bar. Trees, hills and the ground weaken the signal, so it is a hint and not a direction. With the aircraft switched off or its battery empty there is no signal, and only the position helps."), 12f, CardStyle.LABEL, topDp = 8)
        beepButton = p.button(s, beepText()) { toggleBeep() }

        draw(0L, emptyMap())
    }

    private fun beepText(): String = if (beepOn()) tr("Beep: on") else tr("Beep: off")

    private fun toggleBeep() {
        Prefs.setBool(activity, "findBeep", !beepOn())
        beepButton?.text = beepText()
        if (!beepOn()) stopBeep()
    }

    private fun draw(now: Long, numbers: Map<String, Double>) {
        val ch = CraftFinder.choose(now, numbers, loss.lastFix(), noteText)
        choice = ch
        val prim = ch.primary
        if (prim == null) {
            headView?.text = tr("No position is known yet. The radio saves one every 5 seconds in flight, so a flight with a GPS fix has to come first.")
            coordsView?.text = ""
            factsView?.text = ""
            otherView?.text = ""
            mapView.show(Double.NaN, Double.NaN, Double.NaN, Double.NaN)
        } else {
            val f = prim.fix
            headView?.text = when (prim.kind) {
                CraftFinder.Kind.LIVE -> tr("Live position from the aircraft")
                CraftFinder.Kind.LAST_FLIGHT -> tr("Last position received, {0} ago", ApprovalWindow.clock(prim.ageMs / 1000.0))
                else -> tr("Saved position from an earlier flight") + (if (prim.savedAt != null) sep + tr("Saved {0}", prim.savedAt) else "") +
                    (if (prim.ageAtSaveMs >= 2000) sep + tr("The position was already {0} old then", ApprovalWindow.clock(prim.ageAtSaveMs / 1000.0)) else "")
            }
            coordsView?.text = GeoMath.coords(f.lat, f.lon)
            val parts = ArrayList<String>()
            if (stats.hasHome()) {
                val h = LinkLoss.fromHome(f, true, stats.homeLat(), stats.homeLon())
                parts.add(tr("{0} m from home, bearing {1} deg {2}", Math.round(h[0]).toString(), Math.round(h[1]).toString(), Attitude.cardinal(h[1])))
            }
            if (!f.height.isNaN()) parts.add(tr("Height {0} m", Math.round(f.height).toString()))
            if (!f.speedKmh.isNaN()) parts.add(tr("Speed {0} km/h", Math.round(f.speedKmh).toString()))
            if (f.sats >= 0) parts.add(tr("{0} satellites", f.sats.toString()))
            factsView?.text = parts.joinToString(sep)
            val sec = ch.secondary
            mapView.show(f.lat, f.lon, if (sec != null) sec.fix.lat else Double.NaN, if (sec != null) sec.fix.lon else Double.NaN)
            if (sec != null) {
                otherView?.text = tr("The last position in flight is {0} m from this one: {1}", Math.round(ch.apartM).toString(), GeoMath.coords(sec.fix.lat, sec.fix.lon))
            } else {
                otherView?.text = ""
            }
        }

        val has = hot.hasSignal(now)
        val level = hot.level(now)
        if (!has) {
            wordView?.text = tr("No signal")
            wordView?.setTextColor(CardStyle.LABEL)
            dbmView?.text = ""
            trendView?.text = ""
            bar?.progress = 0
        } else {
            wordView?.text = CraftFinder.temperature(level)
            wordView?.setTextColor(if (level >= 75) CardStyle.BAD else if (level >= 50) 0xFFFFB74D.toInt() else CardStyle.ACCENT)
            dbmView?.text = tr("{0} dBm", Math.round(hot.dbm(now)).toString())
            trendView?.text = when (hot.trend(now)) {
                CraftFinder.Trend.WARMER -> tr("Getting warmer")
                CraftFinder.Trend.COLDER -> tr("Getting colder")
                CraftFinder.Trend.STEADY -> tr("Steady")
                else -> ""
            }
            bar?.progress = level
        }
    }

    private fun coordsNow(): String? {
        val prim = choice?.primary ?: return null
        return GeoMath.coords(prim.fix.lat, prim.fix.lon)
    }

    private fun copyPosition() {
        val coords = coordsNow()
        if (coords == null) {
            Toasts.make(activity, tr("No position is known yet."), Toast.LENGTH_SHORT).show()
            return
        }
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("position", coords))
        Toasts.make(activity, tr("Copied: {0}", coords), Toast.LENGTH_SHORT).show()
    }

    private fun openInMaps() {
        val coords = coordsNow()
        if (coords == null) {
            Toasts.make(activity, tr("No position is known yet."), Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val q = coords.replace(" ", "")
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + q + "?q=" + q + "(AX-HUD)")))
        } catch (e: Exception) {
            Toasts.make(activity, tr("No maps app on this radio. Copy the position instead."), Toast.LENGTH_LONG).show()
        }
    }

    private fun beep(now: Long) {
        if (!beepOn() || !hot.hasSignal(now)) {
            stopBeep()
            return
        }
        val gap = CraftFinder.beepIntervalMs(hot.level(now))
        if (now - lastBeepAt < gap && now >= lastBeepAt) return
        lastBeepAt = now
        try {
            if (tone == null) tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 40)
        } catch (e: Exception) {
            tone = null
        }
    }

    private fun stopBeep() {
        val t = tone
        if (t != null) {
            tone = null
            try {
                t.release()
            } catch (e: Exception) {
            }
        }
    }
}
