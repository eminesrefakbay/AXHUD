// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tests of the hardening pass: missing variables in rules, the cell value, unknown names, home and re-arm, the link check and the position note. */
public class AuditTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static String read(String path) throws Exception { return new String(Files.readAllBytes(new File(path).toPath()), "UTF-8"); }

    static final class Rec implements Announcer, RuleEngine.StateListener {
        final List<String> said = new ArrayList<String>();
        final List<String> events = new ArrayList<String>();
        public void say(String t, boolean u) { said.add(t); }
        public void changed(int i, Rule r, boolean on) { events.add("changed:" + on); }
        public void unknown(int i, Rule r) { events.add("unknown"); }
    }

    static Map<String, Double> m(Object... kv) {
        Map<String, Double> out = new HashMap<String, Double>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        return out;
    }

    public static void main(String[] args) throws Exception {
        I18n.load(I18nTests.FILES, "en");
        Map<String, String> noText = new HashMap<String, String>();

        // ---------- rule engine: three-valued logic ----------
        {
            Rec rec = new Rec();
            RuleParser.Result r = RuleParser.parse("hold = 0\ncell < 3.3 or bat_age > 5 -> alarm\n", new HashMap<String, Double>());
            RuleEngine e = new RuleEngine(r, rec, rec);
            e.update(m("bat_age", 30), noText, 1000);
            check(rec.events.contains("changed:true"), "OR: the second part is true while the first variable is missing: the rule is on (" + rec.events + ")");
            check(rec.said.isEmpty() || rec.said.size() == 1, "OR: no crash and at most one call");
        }
        {
            Rec rec = new Rec();
            RuleParser.Result r = RuleParser.parse("hold = 0\ncell < 3.3 and bat_age > 5 -> alarm\n", new HashMap<String, Double>());
            RuleEngine e = new RuleEngine(r, rec, rec);
            e.update(m("bat_age", 1), noText, 1000);
            check(rec.events.contains("changed:false"), "AND: one known false atom makes the rule off although the other variable is missing (" + rec.events + ")");
            Rec rec2 = new Rec();
            RuleEngine e2 = new RuleEngine(r, rec2, rec2);
            e2.update(m("bat_age", 30), noText, 1000);
            check(rec2.events.contains("unknown") && !rec2.events.contains("changed:true"), "AND: true known atom and a missing one stays unknown (" + rec2.events + ")");
        }
        {
            Rec rec = new Rec();
            RuleParser.Result r = RuleParser.parse("hold = 0\ncell < 3.3 or vbat < 10 -> alarm\n", new HashMap<String, Double>());
            RuleEngine e = new RuleEngine(r, rec, rec);
            e.update(m("vbat", 15), noText, 1000);
            check(rec.events.contains("unknown"), "OR: both false or missing is unknown, not off (" + rec.events + ")");
        }
        {
            Rec rec = new Rec();
            RuleParser.Result r = RuleParser.parse("hold = 0\nvbat < 10 or lq < 20 -> alarm\n", new HashMap<String, Double>());
            RuleEngine e = new RuleEngine(r, rec, rec);
            e.update(m("vbat", 15, "lq", 90), noText, 1000);
            check(rec.events.contains("changed:false") && !rec.events.contains("unknown"), "OR: all known and false is off");
            e.update(m("vbat", Double.NaN, "lq", 5), noText, 1100);
            check(rec.events.contains("changed:true"), "a NaN value counts as missing, so the other part still decides (" + rec.events + ")");
        }
        check(RuleSource.contains("isChannelLike") && !RuleSource.contains("name.matches"), "isChannelLike does not use a regular expression");

        // ---------- the cell value ----------
        for (double v : new double[]{25.2, 15.0, 14.9, 13.0, 9.0}) {
            Map<String, Double> n = m("vbat", v);
            BatteryProfiles.addDerived(n, 6);
            check(n.get("cell") != null && Math.abs(n.get("cell") - v / 6) < 1e-9, "cell exists for " + v + " V on 6S");
        }
        { Map<String, Double> n = m("vbat", 0.2); BatteryProfiles.addDerived(n, 6); check(n.get("cell") == null, "no cell value for a disconnected pack"); }
        { Map<String, Double> n = m("vbat", 20); BatteryProfiles.addDerived(n, 0); check(n.get("cell") == null, "no cell value without a cell count"); }

        // ---------- unknown names ----------
        {
            java.util.Set<String> known = new java.util.HashSet<String>(Arrays.asList("cell", "vbat", "fm", "ch5"));
            RuleParser.Result r = RuleParser.parse("cel < 3.3 -> battery low\nvbat < 20 and gpss > 5 -> x\nfm ~ \"RTH\" -> rth\n", new HashMap<String, Double>());
            List<String> u = RuleParser.unknownNames(r, known);
            check(u.equals(Arrays.asList("cel", "gpss")), "the typos are found, once each, in order: " + u);
            check(RuleParser.unknownNames(RuleParser.parse("cell < 3.3 -> ok\n", new HashMap<String, Double>()), known).isEmpty(), "known names give no warning");
        }

        // ---------- flight stats: home and re-arm ----------
        {
            FlightStats fs = new FlightStats();
            fs.configure(5, 1750, 1650, 6);
            long t = 0;
            Map<String, Double> v = m("ch5", 2000, "gps_lat", 36.8000000, "gps_lon", 34.6000000, "gps_alt", 10, "sats", 5, "gps_speed", 0);
            for (int i = 0; i < 10; i++) { fs.update(v, t); t += 100; }
            check(fs.armed() && fs.hasHome(), "armed with a home");
            double lat1 = fs.homeLat();
            v = m("ch5", 2000, "gps_lat", 36.8000200, "gps_lon", 34.6000200, "gps_alt", 11, "sats", 12, "gps_speed", 0);
            for (int i = 0; i < 5; i++) { fs.update(v, t); t += 100; }
            check(Math.abs(fs.homeLat() - 36.80002) < 1e-9 && fs.homeLat() != lat1, "home moves to the fix with more satellites while still on the ground");
            // fly away
            v = m("ch5", 2000, "gps_lat", 36.8010000, "gps_lon", 34.6010000, "gps_alt", 60, "sats", 14, "gps_speed", 40);
            for (int i = 0; i < 5; i++) { fs.update(v, t); t += 100; }
            double home = fs.homeLat();
            v = m("ch5", 2000, "gps_lat", 36.8011000, "gps_lon", 34.6011000, "gps_alt", 62, "sats", 20, "gps_speed", 40);
            fs.update(v, t); t += 100;
            check(fs.homeLat() == home, "home is not refined once the aircraft is away");
            double maxH = fs.maxHeight(), maxD = fs.maxDistance();
            check(maxH > 40 && maxD > 100, "the flight has a height and a distance");
            // disarm, then arm again 5 seconds later in the air
            v = m("ch5", 1000, "gps_lat", 36.8011000, "gps_lon", 34.6011000, "gps_alt", 62, "sats", 14, "gps_speed", 40);
            for (int i = 0; i < 6; i++) { fs.update(v, t); t += 100; }
            check(!fs.armed(), "disarmed");
            t += 5000;
            v = m("ch5", 2000, "gps_lat", 36.8011000, "gps_lon", 34.6011000, "gps_alt", 62, "sats", 14, "gps_speed", 40);
            for (int i = 0; i < 6; i++) { fs.update(v, t); t += 100; }
            check(fs.armed() && fs.resumed(), "a re-arm in the air is a resume");
            check(fs.hasHome() && fs.homeLat() == home && fs.maxHeight() >= maxH && fs.maxDistance() >= maxD, "a re-arm in the air keeps home and the maximums");
            // land, disarm, wait, arm on the ground: a new flight
            v = m("ch5", 2000, "gps_lat", 36.8000200, "gps_lon", 34.6000200, "gps_alt", 11, "sats", 14, "gps_speed", 0);
            for (int i = 0; i < 6; i++) { fs.update(v, t); t += 100; }
            v = m("ch5", 1000, "gps_lat", 36.8000200, "gps_lon", 34.6000200, "gps_alt", 11, "sats", 14, "gps_speed", 0);
            for (int i = 0; i < 6; i++) { fs.update(v, t); t += 100; }
            t += 10000;
            v = m("ch5", 2000, "gps_lat", 36.8000200, "gps_lon", 34.6000200, "gps_alt", 11, "sats", 14, "gps_speed", 0);
            for (int i = 0; i < 6; i++) { fs.update(v, t); t += 100; }
            check(fs.armed() && !fs.resumed(), "arming on the ground is a new flight");
            check(Double.isNaN(fs.maxDistance()) || fs.maxDistance() < 5, "a new flight starts with new maximums");
        }
        {
            FlightStats fs = new FlightStats();
            fs.configure(5, 1750, 1650, 6);
            long t = 0;
            Map<String, Double> up = m("ch5", 2000, "gps_lat", 36.8, "gps_lon", 34.6, "gps_alt", 10, "sats", 10);
            for (int i = 0; i < 5; i++) { fs.update(up, t); t += 100; }
            Map<String, Double> dn = m("ch5", 1000, "gps_lat", 36.8, "gps_lon", 34.6, "gps_alt", 10, "sats", 10);
            for (int i = 0; i < 5; i++) { fs.update(dn, t); t += 100; }
            t += 500;
            for (int i = 0; i < 5; i++) { fs.update(up, t); t += 100; }
            check(fs.armed() && !fs.resumed(), "a quick re-arm at home is not a resume");
        }

        // ---------- link check ----------
        check(LinkLoss.linkGood(m("tlm", 1, "up_lq", 100, "link_age", 0.2)), "a live link is good");
        check(!LinkLoss.linkGood(m("tlm", 1, "up_lq", 100, "link_age", 4)), "no link statistics for 4 s is a bad link even when the old values are still there");
        check(!LinkLoss.linkGood(m("link_age", 9)), "an expired link (only the age is left) is bad");
        check(LinkLoss.linkGood(m()), "nothing known at all is not called lost");
        check(!LinkLoss.linkGood(m("tlm", 0)), "tlm 0 is bad");

        // ---------- position note ----------
        {
            LinkLoss.Fix f = new LinkLoss.Fix(36.8, 34.6, 50, 40, 30, 90, 12, 10_000);
            String note = PositionNote.build("disarmed", "2026-01-01 10:00:00", "7in", f, true, 36.79, 34.59, 14_000);
            check(PositionNote.parse(note).get("fix_age_s").equals("4"), "the note says how old the position was: " + PositionNote.parse(note).get("fix_age_s"));
            check(PositionNote.parse(note).get("reason").equals("disarmed"), "the reason is written");
            check(!PositionNote.build("x", "t", "", f, false, 0, 0).contains("fix_age_s"), "the old call writes no age");
        }

        // ---------- wiring ----------
        String main = read("app/src/main/java/dev/ax12/announcer/MainActivity.kt");
        check(main.contains("checkFeed(") && main.contains("FEED_STALE_MS") && main.contains("MAX_PENDING_SAMPLES"), "the feed watchdog and the sample limit are in the tick");
        check(main.contains("warningBar.setFeedLost(false)"), "the watchdog starts again when the screen comes back");
        check(read("app/src/main/java/dev/ax12/announcer/WarningBar.kt").contains("NO DATA FROM THE RADIO"), "the warning bar shows the lost feed");
        String cam = read("app/src/main/java/dev/ax12/announcer/CameraPreview.kt");
        check(cam.contains("SESSION_MODES") && cam.contains("modeFailed = true") && cam.contains("d.createCaptureSession(targets, cb, handler)"), "an experimental session mode that the camera refuses falls back to the normal session");
        check(cam.contains("modeFailed = false"), "a new video start tries the chosen session mode again");
        check(read("app/src/main/java/dev/ax12/announcer/SettingsFile.java").contains("\"latMode\""), "the session mode is in the settings backup");
        String sp = read("app/src/main/java/dev/ax12/announcer/Speaker.kt");
        check(sp.contains("synchronized(lock)") && sp.contains("onFailed") && sp.contains("MAX_ATTEMPTS") && sp.contains("MAX_WAIT_MS"), "the speaker is locked, retries, gives up loudly and drops old words");
        String fx = read("app/src/main/java/dev/ax12/announcer/FlightExtras.kt");
        check(fx.contains("saveNote(\"disarmed\"") && fx.contains("fd.sync()"), "the note is saved at disarm and written to the card");
        check(read("app/src/main/java/dev/ax12/announcer/RulesActivity.kt").contains("unknownNames"), "the rule editor warns about unknown names");
        check(read("app/src/main/java/dev/ax12/announcer/LinkState.java").contains("synchronized void reset"), "LinkState is safe to reset from another thread");

        // ---------- second pass ----------
        {
            LinkLoss.Fix f = new LinkLoss.Fix(36.8, 34.6, 50, 40, 30, 90, 12, 10_000);
            String note = PositionNote.build("disarmed", "2026-01-01 10:00:00", "", f, false, 0, 0, 17_000);
            CraftFinder.Choice c = CraftFinder.choose(99_000, new HashMap<String, Double>(), null, note);
            check(c.primary != null && c.primary.kind == CraftFinder.Kind.SAVED && c.primary.ageAtSaveMs == 7000, "Find craft knows how old a saved position was when the note was written");
            String old = PositionNote.build("x", "t", "", f, false, 0, 0);
            CraftFinder.Choice c2 = CraftFinder.choose(99_000, new HashMap<String, Double>(), null, old);
            check(c2.primary != null && c2.primary.ageAtSaveMs == -1, "an old note without the age says nothing about it");
        }
        String fl = read("app/src/main/java/dev/ax12/announcer/FlightLogger.java");
        check(fl.contains("lastSync") && fl.contains("getFD().sync(); lastSync = now"), "the log is synced to the card every 5 seconds");
        check(main.contains("checkLog()") && main.contains("warningBar.setLogStopped(stopped)") && read("app/src/main/java/dev/ax12/announcer/WarningBar.kt").contains("LOG STOPPED"), "a log that stops in flight is shown on the bar and spoken");
        check(read("app/src/main/java/dev/ax12/announcer/FindCraft.kt").contains("ageAtSaveMs"), "Find craft shows the age of a saved position");

        check(read("app/src/main/java/dev/ax12/announcer/VideoRecorder.kt").contains("it was kept") && !read("app/src/main/java/dev/ax12/announcer/VideoRecorder.kt").contains("out?.delete()"), "a recording whose end failed is kept and reported, not deleted");
        check(read("app/src/main/java/dev/ax12/announcer/MapPage.kt").contains("CardStyle.fitText(t, 10, 13)"), "the map buttons shrink a long label to fit");
        check(read("app/src/main/java/dev/ax12/announcer/FlightExtras.kt").contains("it.topMargin = dp(8)") && read("app/src/main/java/dev/ax12/announcer/FlightExtras.kt").contains("dp(if (on) 140 else 72)"), "the window chip sits in the top strip, left of the MENU button");
        check(main.contains("\"checkOpacity\", 2"), "the pre-flight card is opaque by default");
        {
            RuleParser.Result r = RuleParser.parse("cell ~ \"$low\" -> a\nfm ~ \"RTH\" -> b\nvbat < 3 -> c\n", java.util.Collections.<String, Double>emptyMap());
            List<String> bad = RuleParser.textOnNumber(r, java.util.Collections.singleton("fm"));
            check(bad.equals(Arrays.asList("cell")), "a text test on a number is found, a text test on fm is not: " + bad);
        }
        check(read("app/src/main/res/values/styles.xml").contains("AxNightDialog") && read("app/src/main/java/dev/ax12/announcer/Sunlight.kt").contains("R.style.AxNightDialog"), "dialogs have a night style");
        check(read("app/src/main/java/dev/ax12/announcer/Look.kt").contains("fun squareSwitch") && read("app/src/main/java/dev/ax12/announcer/RulesPanel.kt").contains("Look.squareSwitch"), "the rule switches follow the accent colour and the night mode");
        check(main.contains("columnHeader(") && !main.contains("head.text = tr(\"Name"), "the table titles of packs and battery profiles stand over their columns");
        check(read("app/src/main/java/dev/ax12/announcer/WindowChip.kt").contains("Theme.night"), "the window chip is dim red at night");
        check(read("app/src/main/java/dev/ax12/announcer/MapPage.kt").contains("row1.isBaselineAligned = false") && read("app/src/main/java/dev/ax12/announcer/MapPage.kt").contains("row2.isBaselineAligned = false"), "the map button rows are not baseline aligned (a shrunk label moved its button down)");
        System.out.println("AuditTests: checks=" + checks + " fails=" + failures);
        if (failures > 0) System.exit(1);
    }

    /** The source of RuleEngine, for the one wiring check. */
    static final class RuleSource {
        static String text;
        static boolean contains(String s) {
            try {
                if (text == null) text = read("app/src/main/java/dev/ax12/announcer/RuleEngine.java");
            } catch (Exception e) { return false; }
            return text.contains(s);
        }
    }
}
