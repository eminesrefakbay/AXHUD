// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.HashMap;
import java.util.Map;

/** The cards of the video page belong to its look (style): their keys, the schema, the aircraft and the first copy. */
public final class VideoCardsTests {
    private static int failures = 0;

    private static void check(boolean ok, String what) {
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    public static void main(String[] args) {
        check(VideoCards.key(0, "statsOn").equals("statsOn"), "Classic keeps the plain key");
        check(VideoCards.key(1, "statsOn").equals("statsOn@1") && VideoCards.key(2, "chartX").equals("chartX@2"), "other styles add @ and their number");
        check(VideoCards.key(1, "chartSeries").equals("chartSeries") && VideoCards.key(2, "language").equals("language"), "what a card shows stays shared");
        check(VideoCards.key(9, "statsOn").equals("statsOn") && VideoCards.key(-1, "statsOn").equals("statsOn"), "a style out of range falls back to Classic");
        check(VideoCards.isStyleKey("sticksScale") && VideoCards.isStyleKey("warnBarPos") && VideoCards.isStyleKey("reserveOn") && !VideoCards.isStyleKey("chartWindow") && !VideoCards.isStyleKey("statsRows"), "which settings are per style");
        check(VideoCards.variants().size() == VideoCards.keys().size() * (VideoStyle.COUNT - 1), "a variant for every style after Classic");
        for (String v : VideoCards.variants()) {
            String base = VideoCards.baseOf(v);
            check(base != null && SettingsFile.isKnown(v) && SettingsFile.isKnown(base), "in the schema: " + v);
            check(AircraftStore.isAircraftKey(v) && AircraftStore.isLayoutKey(v), "goes with the aircraft and its layout: " + v);
            Object d = SettingsFile.defaultOf(base);
            check(d == null || d.equals(SettingsFile.defaultOf(v)), "same default as the plain key: " + v);
        }
        check(VideoCards.baseOf("statsOn") == null && VideoCards.baseOf("foo@1") == null && VideoCards.baseOf(null) == null, "only real variants have a base");

        Map<String, Object> stored = new HashMap<String, Object>();
        stored.put("statsOn", Boolean.FALSE);
        stored.put("radarX", Integer.valueOf(300));
        stored.put("radarX@1", Integer.valueOf(700));
        Map<String, Object> seed = VideoCards.seed(stored, 1);
        check(Boolean.FALSE.equals(seed.get("statsOn@1")), "the first copy takes what Classic changed");
        check(!seed.containsKey("radarX@1") && !seed.containsKey("chartOn@1"), "nothing the style has, nothing Classic never changed");
        check(VideoCards.seed(stored, 0).isEmpty() && VideoCards.seed(stored, 7).isEmpty(), "Classic and a style out of range are not seeded");

        if (failures > 0) { System.out.println(failures + " failed"); System.exit(1); }
        System.out.println("VideoCardsTests: all passed");
    }
}
