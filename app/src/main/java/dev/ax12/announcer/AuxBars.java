// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.ArrayList;
import java.util.List;

/**
 * The channel bars beside the sticks: eight bars (four on each side), each with a channel number, a name
 * an on/off switch and a "reversed" switch. Stored as eight text lines "on|channel|name|reversed"
 * (older settings without the last field still load). Plain Java, tested on a PC.
 */
public final class AuxBars {

    public static final int SLOTS = 8;
    public static final int MAX_NAME = 12;

    public static final class Bar {
        public boolean enabled;
        public int channel;
        public String name;
        /** The switch is reversed in the radio: the bar shows it the other way round. */
        public boolean invert;
        /** What the positions of the switch mean (see ChannelRules); empty = a two position switch that reads OFF and ON. */
        public List<ChannelRules.Rule> rules = new ArrayList<ChannelRules.Rule>();
        /** This switch picks the flight mode: the card compares it with the mode the flight controller reports. */
        public boolean mode;

        public Bar(boolean enabled, int channel, String name) {
            this(enabled, channel, name, false);
        }

        public Bar(boolean enabled, int channel, String name, boolean invert) {
            this.enabled = enabled;
            this.channel = channel;
            this.name = name;
            this.invert = invert;
        }

        public Bar(boolean enabled, int channel, String name, boolean invert, List<ChannelRules.Rule> rules, boolean mode) {
            this(enabled, channel, name, invert);
            if (rules != null) this.rules = ChannelRules.copy(rules);
            this.mode = mode;
        }

        public Bar copy() { return new Bar(enabled, channel, name, invert, rules, mode); }

        /** The rules in use: the bar's own, or those of a plain on / off switch. */
        public List<ChannelRules.Rule> shown() { return ChannelRules.effective(rules); }
    }

    private static final String[] DEFAULT_NAMES = {"ARM", "MODE", "RTH", "PREARM", "AIRMODE", "HOLD", "OSD", "BEEP"};

    private AuxBars() {}

    /** Channels 5 to 12, named for the AKB7's INAV modes. Rename them in the editor. */
    public static List<Bar> defaults() {
        List<Bar> out = new ArrayList<Bar>();
        for (int i = 0; i < SLOTS; i++) out.add(new Bar(true, 5 + i, DEFAULT_NAMES[i], false, starter(i), i == 1));
        return out;
    }

    /**
     * The rules a new setup starts with: ARM and the plain switches read OFF / name, MODE is a three position switch (acro, horizon,
     * angle). The ranges are a starting point to match to the modes of the flight controller.
     */
    public static List<ChannelRules.Rule> starter(int slot) {
        if (slot == 1) return ChannelRules.threeWay();
        String[] on = {"ARMED", "", "RTH", "ON", "AIRMODE", "HOLD", "ON", "BEEP"};
        return ChannelRules.twoWay(on[slot]);
    }

    /** A name that is safe to store and short enough to draw. Empty names fall back to CHn. */
    public static String cleanName(String raw, int channel) {
        String s = raw == null ? "" : raw.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        s = s.replaceAll("\\s+", " ");
        if (s.length() > MAX_NAME) s = s.substring(0, MAX_NAME).trim();
        return s.isEmpty() ? "CH" + channel : s;
    }

    public static String encode(List<Bar> bars) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SLOTS; i++) {
            Bar b = i < bars.size() ? bars.get(i) : defaults().get(i);
            sb.append(b.enabled ? 1 : 0).append('|').append(b.channel).append('|').append(cleanName(b.name, b.channel))
              .append('|').append(b.invert ? 1 : 0);
            if (!b.rules.isEmpty() || b.mode) sb.append('|').append(ChannelRules.encode(b.rules)).append('|').append(b.mode ? 1 : 0);
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Reads the stored text. A missing or damaged line falls back to that slot's default. */
    public static List<Bar> decode(String text) {
        List<Bar> out = defaults();
        if (text == null) return out;
        String[] lines = text.split("\\r?\\n");
        for (int i = 0; i < SLOTS && i < lines.length; i++) {
            String[] p = lines[i].split("\\|", 6);
            if (p.length < 2) continue;
            int ch;
            try {
                ch = Integer.parseInt(p[1].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            if (ch < 1 || ch > 16) continue;
            boolean on = !p[0].trim().equals("0");
            String name = p.length >= 3 ? p[2] : "";
            boolean inv = p.length >= 4 && p[3].trim().equals("1");
            List<ChannelRules.Rule> rules = p.length >= 5 ? ChannelRules.parse(p[4]) : new ArrayList<ChannelRules.Rule>();
            boolean mode = p.length >= 6 && p[5].trim().equals("1");
            out.set(i, new Bar(on, ch, cleanName(name, ch), inv, rules, mode));
        }
        return out;
    }

    /** @return null if fine, otherwise a message */
    public static String validate(List<Bar> bars) {
        for (int i = 0; i < bars.size(); i++) {
            int ch = bars.get(i).channel;
            if (ch < 1 || ch > 16) return I18n.t("Bar {0}: the channel must be 1 to 16.", (i + 1));
        }
        return null;
    }

    /** The enabled bars of one side, in order. Slots 1 to 4 are the left side, 5 to 8 the right side. */
    public static List<Bar> side(List<Bar> all, boolean left) {
        List<Bar> out = new ArrayList<Bar>();
        int from = left ? 0 : 4;
        for (int i = from; i < from + 4 && i < all.size(); i++) if (all.get(i).enabled) out.add(all.get(i));
        return out;
    }

    /** 0 (1000 microseconds) .. 1 (2000 microseconds). */
    public static double fraction(double us) {
        return Math.max(0.0, Math.min(1.0, (us - 1000.0) / 1000.0));
    }

    /** The same, for a reversed switch: 1000 microseconds reads as full and 2000 as empty. */
    public static double fraction(double us, boolean invert) {
        double f = fraction(us);
        return invert ? 1.0 - f : f;
    }

    /** 0 = low, 1 = middle, 2 = high: what a two or three position switch is showing. */
    public static int level(double fraction) {
        if (fraction < 0.33) return 0;
        if (fraction > 0.67) return 2;
        return 1;
    }
}
