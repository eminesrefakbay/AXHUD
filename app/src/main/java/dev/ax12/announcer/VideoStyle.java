// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.Locale;
import java.util.Map;

/**
 * The look of the video page. Classic is the page as it always was (the numbers come from the flight controller's own OSD in the video).
 * Minimal and Dashboard make AX-HUD draw the main numbers itself, from the telemetry: floating numbers over the video, or a status bar
 * along the top and a value bar along the bottom. Plain Java, so that the choice of the numbers and their colours can be tested.
 */
public final class VideoStyle {
    private VideoStyle() {}

    public static final String KEY = "videoStyle";
    public static final int CLASSIC = 0, MINIMAL = 1, DASHBOARD = 2, COUNT = 3;

    /** A stored style that is not one of the three is the classic one. */
    public static int clamp(int style) { return style < 0 || style >= COUNT ? CLASSIC : style; }

    public static int next(int style) { return (clamp(style) + 1) % COUNT; }

    /** The number with the decimals, or a dash when there is no number. */
    public static String num(double v, int decimals) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "-";
        return String.format(Locale.US, "%." + Math.max(0, Math.min(3, decimals)) + "f", v);
    }

    /** Minutes and seconds, such as 01:48 (more than 99 minutes just get a longer minutes part). */
    public static String clock(long ms) {
        long s = Math.max(0L, ms) / 1000L;
        return String.format(Locale.US, "%02d:%02d", s / 60L, s % 60L);
    }

    private static double get(Map<String, Double> n, String key) {
        Double v = n == null ? null : n.get(key);
        return v == null ? Double.NaN : v.doubleValue();
    }

    /** The height above the arming point while armed, else the GPS altitude; NaN when neither is known. */
    public static double altitude(Map<String, Double> n) {
        double h = get(n, "height");
        return Double.isNaN(h) ? get(n, "gps_alt") : h;
    }

    /** The heading in 0 to 360 degrees: the GPS course, else the flight controller's yaw; NaN when neither is known. */
    public static double heading(Map<String, Double> n) {
        double h = get(n, "gps_heading");
        if (Double.isNaN(h)) h = get(n, "yaw");
        if (Double.isNaN(h) || Double.isInfinite(h)) return Double.NaN;
        return ((h % 360.0) + 360.0) % 360.0;
    }

    /** The link quality in percent: the uplink's, else the radio's own figure; NaN when neither is known. */
    public static double link(Map<String, Double> n) {
        double l = get(n, "up_lq");
        return Double.isNaN(l) ? get(n, "lq") : l;
    }

    /** The signal strength in dBm: the uplink antenna 1, else the downlink; NaN when neither is known. */
    public static double signal(Map<String, Double> n) {
        double s = get(n, "up_rssi1");
        return Double.isNaN(s) ? get(n, "dn_rssi") : s;
    }

    /** 0 fine, 1 warning, 2 bad. Only the colour of a figure on the screen; the sounds and the warning bar have their own rules. */
    public static int linkLevel(double percent) {
        if (Double.isNaN(percent)) return 0;
        return percent >= 80 ? 0 : percent >= 50 ? 1 : 2;
    }

    /** The same for the battery that is left, in percent. */
    public static int batteryLevel(double percent) {
        if (Double.isNaN(percent)) return 0;
        return percent >= 30 ? 0 : percent >= 15 ? 1 : 2;
    }

    private static final String[] WIND = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    /** N, NE, E ... for a heading. */
    public static String wind(double degrees) {
        if (Double.isNaN(degrees)) return "-";
        double d = ((degrees % 360.0) + 360.0) % 360.0;
        return WIND[(int) Math.floor((d + 22.5) / 45.0) % 8];
    }

    /** The English name of a style; the screen translates it. */
    public static String name(int style) {
        switch (clamp(style)) {
            case MINIMAL: return I18n.n("Minimal");
            case DASHBOARD: return I18n.n("Dashboard bars");
            default: return I18n.n("Classic");
        }
    }

    /** One line about a style, for the chooser. */
    public static String about(int style) {
        switch (clamp(style)) {
            case MINIMAL: return I18n.n("No boxes: large numbers float over the video, with a compass strip at the top");
            case DASHBOARD: return I18n.n("A status bar along the top and a value bar along the bottom");
            default: return I18n.n("The page as it was: the numbers come from the flight controller's OSD");
        }
    }
}
