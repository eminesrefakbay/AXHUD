// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a switch channel means: ranges of the channel value (microseconds) with a name and a color, for example a three position
 * switch at 1000 / 1500 / 2000 reading ACRO / HORIZON / ANGLE. They describe the radio's real values (the "reversed" tick of a bar only
 * changes its picture). Stored as one text: "1000-1300=ACRO:0;1300-1700=HORIZON:1;1700-2000=ANGLE:2". Colors: 0 gray, 1 amber, 2 green,
 * 3 accent, 4 red. Also compares a switch's name with the flight mode the flight controller reports. Plain Java, tested on a PC.
 */
public final class ChannelRules {

    public static final int MAX_RULES = 6;
    public static final int MAX_NAME = 10;
    public static final int GRAY = 0, AMBER = 1, GREEN = 2, ACCENT = 3, RED = 4, COLORS = 5;

    public static final class Rule {
        public int lo, hi;
        public String name;
        public int color;

        public Rule(int lo, int hi, String name, int color) {
            this.lo = lo;
            this.hi = hi;
            this.name = name;
            this.color = color;
        }

        public Rule copy() { return new Rule(lo, hi, name, color); }
    }

    private ChannelRules() {}

    /** A name that is safe to store and short enough to draw (no separators, no line breaks). */
    public static String cleanName(String raw) {
        String s = raw == null ? "" : raw.replaceAll("[|;=:\\r\\n\\t]", " ").trim().replaceAll("\\s+", " ");
        if (s.length() > MAX_NAME) s = s.substring(0, MAX_NAME).trim();
        return s;
    }

    public static List<Rule> copy(List<Rule> rules) {
        List<Rule> out = new ArrayList<Rule>();
        for (Rule r : rules) out.add(r.copy());
        return out;
    }

    public static String encode(List<Rule> rules) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rules.size() && i < MAX_RULES; i++) {
            Rule r = rules.get(i);
            if (sb.length() > 0) sb.append(';');
            sb.append(r.lo).append('-').append(r.hi).append('=').append(cleanName(r.name)).append(':').append(clampColor(r.color));
        }
        return sb.toString();
    }

    /** Reads the stored text; a damaged range is left out, so a bad text never breaks the card. */
    public static List<Rule> parse(String text) {
        List<Rule> out = new ArrayList<Rule>();
        if (text == null) return out;
        for (String part : text.split(";")) {
            if (out.size() >= MAX_RULES) break;
            int eq = part.indexOf('=');
            int dash = part.indexOf('-');
            if (eq < 0 || dash <= 0 || dash > eq) continue;
            try {
                int lo = Integer.parseInt(part.substring(0, dash).trim());
                int hi = Integer.parseInt(part.substring(dash + 1, eq).trim());
                String rest = part.substring(eq + 1);
                int colon = rest.lastIndexOf(':');
                String name = colon >= 0 ? rest.substring(0, colon) : rest;
                int color = colon >= 0 ? Integer.parseInt(rest.substring(colon + 1).trim()) : GRAY;
                if (lo < 0 || hi > 3000 || hi <= lo) continue;
                String clean = cleanName(name);
                if (clean.isEmpty()) continue;
                out.add(new Rule(lo, hi, clean, clampColor(color)));
            } catch (NumberFormatException e) {
                // leave this range out
            }
        }
        return out;
    }

    private static int clampColor(int c) { return c < 0 || c >= COLORS ? GRAY : c; }

    /** The first range the value falls in: from lo up to, not including, hi (the last range also takes its hi). -1 if none. */
    public static int indexOf(List<Rule> rules, double us) {
        if (Double.isNaN(us)) return -1;
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            boolean last = i == rules.size() - 1;
            if (us >= r.lo && (us < r.hi || (last && us <= r.hi))) return i;
        }
        return -1;
    }

    /** Off and on, split at 1500: what a bar without its own rules says. */
    public static List<Rule> twoWay(String on) {
        List<Rule> l = new ArrayList<Rule>();
        l.add(new Rule(1000, 1500, I18n.t("OFF"), GRAY));
        l.add(new Rule(1500, 2000, cleanName(on), GREEN));
        return l;
    }

    /** Three positions: acro, horizon, angle. */
    public static List<Rule> threeWay() {
        List<Rule> l = new ArrayList<Rule>();
        l.add(new Rule(1000, 1300, "ACRO", GRAY));
        l.add(new Rule(1300, 1700, "HORIZON", AMBER));
        l.add(new Rule(1700, 2000, "ANGLE", GREEN));
        return l;
    }

    /** What a bar says when it has no rules of its own: the ones of a two position switch. */
    public static List<Rule> effective(List<Rule> own) {
        return own == null || own.isEmpty() ? twoWay(I18n.t("ON")) : own;
    }

    // ------------------------------------------------------------------ the flight mode the flight controller reports

    /** The short name the controller uses for a mode, so ANGLE and ANGL (or HORIZON and HRZN) are the same. */
    static String modeKey(String s) {
        if (s == null) return "";
        String u = s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        if (u.startsWith("ANGLE") || u.startsWith("ANGL")) return "ANGL";
        if (u.startsWith("HORIZON") || u.startsWith("HRZN")) return "HRZN";
        if (u.startsWith("MANUAL") || u.startsWith("MANU")) return "MANU";
        if (u.startsWith("POSHOLD") || u.equals("PH") || u.startsWith("POSITION")) return "PH";
        if (u.startsWith("ALTHOLD") || u.equals("AH") || u.startsWith("ALTITUDE")) return "AH";
        if (u.startsWith("WAYPOINT") || u.startsWith("MISSION") || u.equals("WP")) return "WP";
        if (u.startsWith("CRUISE") || u.startsWith("CRUZ")) return "CRUZ";
        if (u.startsWith("RETURN") || u.equals("RTH")) return "RTH";
        return u;
    }

    /**
     * Does the mode a switch asks for match the mode the controller reports?
     * @return 1 same, 0 different, -1 cannot tell (no mode name on one side)
     */
    public static int sameMode(String switchState, String reported) {
        String a = modeKey(switchState);
        String b = modeKey(reported);
        if (a.isEmpty() || b.isEmpty()) return -1;
        return a.equals(b) ? 1 : 0;
    }
}
