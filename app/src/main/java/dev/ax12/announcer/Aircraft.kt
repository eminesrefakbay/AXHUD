// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.content.Context

/**
 * The aircraft profiles. The settings that belong to an aircraft live in the normal settings while it is in use;
 * switching saves them into its slot and loads the next one's (see AircraftStore).
 */
object Aircraft {
    /** The kinds of aircraft. The type decides the look a new aircraft starts with (the 3D model, the FPV camera tilt, the cards). */
    val TYPES = arrayOf("quad", "plane", "vtol")

    fun typeOf(c: Context): String = Prefs.string(c, "acType", "quad").let { if (TYPES.contains(it)) it else "quad" }

    fun typeLabel(type: String): String = when (type) {
        "plane" -> tr("Plane")
        "vtol" -> tr("VTOL")
        else -> tr("Quad")
    }

    /** The look of the flight for a type: a plane and a VTOL are drawn as a plane and their camera looks along the nose. */
    fun lookOf(type: String): Map<String, Any> {
        val m = LinkedHashMap<String, Any>()
        m["acType"] = type
        m["replayModel"] = if (type == "quad") 0 else 1
        m["fpvTilt"] = if (type == "quad") 25 else 0
        return m
    }

    /** What a new aircraft of a type starts with: the starting settings and the look of its type. The rules stay the general
     *  starting rules for every type: thresholds such as a stall speed belong to the aircraft, so they are not guessed here. */
    fun startingValues(c: Context, type: String): Map<String, Any> {
        val m = LinkedHashMap<String, Any>(startingValues(c))
        m.putAll(lookOf(type))
        if (type != "quad") { m["radarOn"] = true; m["statsOn"] = true }
        return m
    }

    /** Gives a stored aircraft another type (and its look). The aircraft in use is changed in the live settings. */
    fun retype(c: Context, s: AircraftStore, id: String, type: String) {
        val look = lookOf(type)
        s.find(id)?.values?.putAll(look)
        if (id == s.activeId()) for ((k, v) in look) { if (v is Int) Prefs.setInt(c, k, v) else if (v is String) Prefs.setString(c, k, v) }
    }

    fun store(c: Context): AircraftStore = AircraftStore.decode(Prefs.aircraftStoreText(c), Prefs.aircraftActive(c))

    fun save(c: Context, s: AircraftStore) {
        Prefs.setAircraftStoreText(c, s.encode())
        Prefs.setAircraftActive(c, s.activeId())
    }

    fun activeName(c: Context): String = store(c).active().name

    /** The settings of the aircraft in use, as they are now. */
    fun live(c: Context): Map<String, Any> = Prefs.exportMap(c).filterKeys { AircraftStore.isAircraftKey(it) }

    /** What a new aircraft starts with when it is not a copy: the starting rules, warnings, checks, profiles and no packs. */
    fun startingValues(c: Context): Map<String, Any> {
        val m = LinkedHashMap<String, Any>()
        for (k in AircraftStore.keys()) SettingsFile.defaultOf(k)?.let { m[k] = it }
        m["rules"] = DefaultRules.text(c)
        m["warnRules"] = DefaultWarnings.text()
        m["checkRules"] = DefaultChecks.text()
        m["barsConfig"] = AuxBars.encode(AuxBars.defaults())
        m["batProfiles"] = BatteryProfiles.encode(BatteryProfiles.defaults())
        m["packs"] = ""
        return m
    }

    /** Saves the aircraft in use and loads another one's settings. @return false if there is no such aircraft */
    fun switchTo(c: Context, id: String): Boolean {
        val s = store(c)
        val values = s.switchTo(id, live(c), Prefs.bool(c, "layoutWithAircraft", true)) ?: return false
        Prefs.applyAll(c, values)
        save(c, s)
        return true
    }
}
