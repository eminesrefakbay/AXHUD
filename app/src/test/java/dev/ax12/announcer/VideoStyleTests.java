// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.HashMap;
import java.util.Map;

/** The numbers and colours of the Minimal and Dashboard video styles. Plain Java: run VideoStyleTests.main. Exits 1 on any failure. */
public class VideoStyleTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static boolean same(double a, double b) { return Math.abs(a - b) < 1e-9; }

    public static void main(String[] args) {
        // the choice of the style
        check(VideoStyle.clamp(-1) == VideoStyle.CLASSIC, "a negative style is the classic one");
        check(VideoStyle.clamp(3) == VideoStyle.CLASSIC, "a style past the last is the classic one");
        check(VideoStyle.clamp(2) == VideoStyle.DASHBOARD, "the last style is kept");
        check(VideoStyle.next(0) == 1 && VideoStyle.next(1) == 2 && VideoStyle.next(2) == 0, "the styles go round");
        check(VideoStyle.next(99) == 1, "a wrong stored style goes on from the classic one");
        for (int s = 0; s < VideoStyle.COUNT; s++) check(!VideoStyle.name(s).isEmpty() && !VideoStyle.about(s).isEmpty(), "style " + s + " has a name and a line");

        // numbers as text
        check(VideoStyle.num(24.14, 1).equals("24.1"), "one decimal");
        check(VideoStyle.num(458, 0).equals("458"), "no decimals");
        check(VideoStyle.num(Double.NaN, 1).equals("-"), "no number is a dash");
        check(VideoStyle.num(Double.POSITIVE_INFINITY, 1).equals("-"), "infinity is a dash");
        check(VideoStyle.num(1.23456, 9).equals("1.235"), "at most three decimals");
        check(VideoStyle.clock(108000).equals("01:48"), "108 s is 01:48");
        check(VideoStyle.clock(-5).equals("00:00"), "a negative time is zero");
        check(VideoStyle.clock(59999).equals("00:59"), "59.999 s is 00:59");
        check(VideoStyle.clock(6000000).equals("100:00"), "a long flight keeps its minutes");

        // which number is shown
        Map<String, Double> n = new HashMap<String, Double>();
        check(Double.isNaN(VideoStyle.altitude(n)) && Double.isNaN(VideoStyle.heading(n)) && Double.isNaN(VideoStyle.link(n)) && Double.isNaN(VideoStyle.signal(n)), "an empty set has no numbers");
        check(Double.isNaN(VideoStyle.altitude(null)), "no map at all has no numbers");
        n.put("gps_alt", 130.0);
        check(same(VideoStyle.altitude(n), 130.0), "the GPS altitude on the ground");
        n.put("height", 72.0);
        check(same(VideoStyle.altitude(n), 72.0), "the height above the arming point wins in flight");
        n.put("yaw", -90.0);
        check(same(VideoStyle.heading(n), 270.0), "a negative yaw is turned into 0 to 360");
        n.put("gps_heading", 186.0);
        check(same(VideoStyle.heading(n), 186.0), "the GPS course wins over the yaw");
        n.put("gps_heading", 725.0);
        check(same(VideoStyle.heading(n), 5.0), "a heading past 360 wraps");
        n.put("lq", 60.0);
        check(same(VideoStyle.link(n), 60.0), "the radio's link figure when there is no uplink");
        n.put("up_lq", 100.0);
        check(same(VideoStyle.link(n), 100.0), "the uplink wins");
        n.put("dn_rssi", -90.0);
        check(same(VideoStyle.signal(n), -90.0), "the downlink signal when there is no uplink antenna");
        n.put("up_rssi1", -79.0);
        check(same(VideoStyle.signal(n), -79.0), "the uplink antenna 1 wins");

        // colours
        check(VideoStyle.linkLevel(100) == 0 && VideoStyle.linkLevel(80) == 0, "a link of 80 or more is fine");
        check(VideoStyle.linkLevel(79.9) == 1 && VideoStyle.linkLevel(50) == 1, "50 to 80 is a warning");
        check(VideoStyle.linkLevel(49.9) == 2 && VideoStyle.linkLevel(0) == 2, "under 50 is bad");
        check(VideoStyle.linkLevel(Double.NaN) == 0, "an unknown link is not coloured");
        check(VideoStyle.batteryLevel(92) == 0 && VideoStyle.batteryLevel(30) == 0, "30 % or more is fine");
        check(VideoStyle.batteryLevel(29) == 1 && VideoStyle.batteryLevel(15) == 1, "15 to 30 is a warning");
        check(VideoStyle.batteryLevel(14) == 2, "under 15 is bad");
        check(VideoStyle.batteryLevel(Double.NaN) == 0, "an unknown battery is not coloured");

        // the wind rose
        check(VideoStyle.wind(0).equals("N") && VideoStyle.wind(359).equals("N"), "north");
        check(VideoStyle.wind(90).equals("E") && VideoStyle.wind(180).equals("S") && VideoStyle.wind(270).equals("W"), "the four main directions");
        check(VideoStyle.wind(45).equals("NE") && VideoStyle.wind(186).equals("S") && VideoStyle.wind(225).equals("SW"), "the others");
        check(VideoStyle.wind(22.4).equals("N") && VideoStyle.wind(22.5).equals("NE"), "the edge of north");
        check(VideoStyle.wind(-90).equals("W"), "a negative heading");
        check(VideoStyle.wind(Double.NaN).equals("-"), "no heading");

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
