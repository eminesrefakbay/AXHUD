// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.List;

/** What the positions of a switch channel mean, and whether it agrees with the flight mode the controller reports. */
public final class ChannelRulesTests {
    private static int failures = 0;

    private static void check(boolean ok, String what) {
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    public static void main(String[] args) {
        List<ChannelRules.Rule> three = ChannelRules.threeWay();
        check(three.size() == 3 && three.get(0).name.equals("ACRO") && three.get(1).name.equals("HORIZON") && three.get(2).name.equals("ANGLE"), "three position switch: acro, horizon, angle");
        check(ChannelRules.indexOf(three, 1000) == 0 && ChannelRules.indexOf(three, 1299) == 0 && ChannelRules.indexOf(three, 1300) == 1, "edges: from is in, to is out");
        check(ChannelRules.indexOf(three, 1500) == 1 && ChannelRules.indexOf(three, 1700) == 2 && ChannelRules.indexOf(three, 2000) == 2, "the middle and the last range take their value, the last takes its upper edge");
        check(ChannelRules.indexOf(three, 900) == -1 && ChannelRules.indexOf(three, 2100) == -1 && ChannelRules.indexOf(three, Double.NaN) == -1, "outside every range, no state");

        String text = ChannelRules.encode(three);
        check(text.equals("1000-1300=ACRO:0;1300-1700=HORIZON:1;1700-2000=ANGLE:2"), "plain text form: " + text);
        check(ChannelRules.encode(ChannelRules.parse(text)).equals(text), "parse and encode agree");

        List<ChannelRules.Rule> bad = ChannelRules.parse("garbage;2000-1000=X:1;1000-1500=:2;1000-1500=OK:9;nonsense=1;-5-10=Q:1;1500-2000=GO");
        check(bad.size() == 2 && bad.get(0).name.equals("OK") && bad.get(0).color == ChannelRules.GRAY && bad.get(1).name.equals("GO"), "damaged ranges are left out, a bad color is gray: " + bad.size());
        check(ChannelRules.parse(null).isEmpty() && ChannelRules.parse("").isEmpty(), "nothing stored, no ranges");
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 12; i++) many.append(1000 + i * 80).append('-').append(1080 + i * 80).append("=R").append(i).append(":1;");
        check(ChannelRules.parse(many.toString()).size() == ChannelRules.MAX_RULES, "at most six ranges");

        check(ChannelRules.cleanName("a;b=c:d|e").equals("a b c d e") && ChannelRules.cleanName("  ").isEmpty() && ChannelRules.cleanName("ABCDEFGHIJKLMNOP").length() == ChannelRules.MAX_NAME, "names are made safe");
        List<ChannelRules.Rule> plain = ChannelRules.effective(new java.util.ArrayList<ChannelRules.Rule>());
        check(plain.size() == 2 && ChannelRules.indexOf(plain, 1100) == 0 && ChannelRules.indexOf(plain, 1900) == 1 && plain.get(1).name.equals("ON"), "a bar without ranges is an off / on switch");

        // inside the bars
        List<AuxBars.Bar> d = AuxBars.defaults();
        check(d.get(1).mode && !d.get(0).mode && d.get(1).rules.size() == 3 && d.get(0).rules.get(1).name.equals("ARMED"), "the starting bars: MODE is the flight mode switch with three positions");
        List<AuxBars.Bar> back = AuxBars.decode(AuxBars.encode(d));
        check(AuxBars.encode(back).equals(AuxBars.encode(d)) && back.get(1).mode && back.get(1).rules.get(2).name.equals("ANGLE"), "the ranges and the mode flag survive storage");
        List<AuxBars.Bar> old = AuxBars.decode("1|5|ARM|0\n1|6|MODE|1\n");
        check(old.get(0).rules.isEmpty() && !old.get(0).mode && old.get(1).invert && old.get(1).shown().size() == 2, "settings without ranges still load as plain switches");
        check(AuxBars.encode(old).startsWith("1|5|ARM|0\n1|6|MODE|1\n"), "a bar without ranges is stored as before");

        // the flight mode the controller reports
        check(ChannelRules.sameMode("HORIZON", "HRZN") == 1 && ChannelRules.sameMode("ANGLE", "ANGL") == 1 && ChannelRules.sameMode("acro", "ACRO") == 1, "long and short names are the same mode");
        check(ChannelRules.sameMode("HORIZON", "ANGL") == 0 && ChannelRules.sameMode("ACRO", "HRZN") == 0, "different modes");
        check(ChannelRules.sameMode("ACRO", "") == -1 && ChannelRules.sameMode("", "ACRO") == -1 && ChannelRules.sameMode(null, null) == -1, "no name on one side: cannot tell");
        check(ChannelRules.sameMode("ANGLE", "ANGL*") == 1 && ChannelRules.sameMode("RTH", "!RTH!") == 1, "marks around the name are ignored");
        check(ChannelRules.sameMode("POSHOLD", "PH") == 1 && ChannelRules.sameMode("ALTHOLD", "AH") == 1, "hold modes");

        if (failures > 0) { System.out.println(failures + " failed"); System.exit(1); }
        System.out.println("ChannelRulesTests: all passed");
    }
}
