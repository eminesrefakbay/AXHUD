// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The cards on the video page belong to the look (style) of the page: Classic keeps the settings it always had, and each other style
 * keeps its own copy, stored under the same key with "@" and the number of the style ("statsOn@1"). Which cards are on, how big,
 * how opaque and where they sit is therefore set for each style on its own, in the settings and in the layout editor alike (both
 * read and write the same keys). What a card shows (the chart values, the statistics rows) stays shared.
 * Plain Java, tested on a PC.
 */
public final class VideoCards {

    public static final String[] TILES = {"sticks", "stats", "radar", "check", "chart"};
    private static final String[] TILE_PARTS = {"On", "Size", "Pos", "Opacity", "X", "Y", "Scale"};
    private static final String[] OTHER = {"barsOn", "warnBarOn", "warnBarPos", "reserveOn", "reserveSize", "reserveOpacity", "reserveHide", "reservePos"};

    private static final List<String> KEYS = new ArrayList<String>();
    private static final Set<String> SET = new HashSet<String>();

    static {
        for (String t : TILES) for (String p : TILE_PARTS) KEYS.add(t + p);
        KEYS.addAll(Arrays.asList(OTHER));
        SET.addAll(KEYS);
    }

    private VideoCards() {}

    /** The settings that each style of the video page keeps for itself. */
    public static List<String> keys() { return new ArrayList<String>(KEYS); }

    public static boolean isStyleKey(String key) { return SET.contains(key); }

    /** The key a setting has in a style: the plain key for Classic (0) and for settings that are shared. */
    public static String key(int style, String key) {
        if (style <= 0 || style >= VideoStyle.COUNT || !SET.contains(key)) return key;
        return key + "@" + style;
    }

    /** Every key of the styles after Classic: the plain keys of the settings above, each with "@1", "@2". */
    public static List<String> variants() {
        List<String> out = new ArrayList<String>();
        for (int s = 1; s < VideoStyle.COUNT; s++) for (String k : KEYS) out.add(k + "@" + s);
        return out;
    }

    /** The plain key of a variant ("statsOn@2" gives "statsOn"), or null for any other key. */
    public static String baseOf(String variant) {
        int at = variant == null ? -1 : variant.indexOf('@');
        if (at <= 0) return null;
        String base = variant.substring(0, at);
        return SET.contains(base) ? base : null;
    }

    /**
     * A style that is chosen for the first time starts as a copy of what Classic has now, so the cards are where the pilot put them
     * and not back at the starting layout. Only keys the style does not have yet are copied, and only those Classic has changed.
     * @param stored the settings as they are stored (a missing key is a setting that was never changed)
     */
    public static Map<String, Object> seed(Map<String, ?> stored, int style) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (style <= 0 || style >= VideoStyle.COUNT) return out;
        for (String k : KEYS) {
            String v = k + "@" + style;
            Object base = stored.get(k);
            if (base != null && stored.get(v) == null) out.put(v, base);
        }
        return out;
    }
}
