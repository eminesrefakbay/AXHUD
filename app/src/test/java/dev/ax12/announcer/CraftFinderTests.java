// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** Tests of the Find craft screen: the hot-or-cold reading of the signal, the choice of the position to show, and the wiring of the screen. */
public class CraftFinderTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static boolean near(double a, double b, double tol) { return Math.abs(a - b) <= tol; }

    static Map<String, Double> link(double dn, double up1, double up2, double tlm, double lq) {
        Map<String, Double> v = new HashMap<String, Double>();
        if (!Double.isNaN(dn)) v.put("dn_rssi", dn);
        if (!Double.isNaN(up1)) v.put("up_rssi1", up1);
        if (!Double.isNaN(up2)) v.put("up_rssi2", up2);
        if (!Double.isNaN(tlm)) v.put("tlm", tlm);
        if (!Double.isNaN(lq)) v.put("up_lq", lq);
        return v;
    }

    static Map<String, Double> gps(double lat, double lon, double sats) {
        Map<String, Double> v = new HashMap<String, Double>();
        v.put("gps_lat", lat); v.put("gps_lon", lon); v.put("sats", sats); v.put("gps_alt", 120.0); v.put("height", 0.0);
        v.put("gps_speed", 0.0); v.put("gps_heading", 213.0);
        return v;
    }

    static String read(String path) throws Exception { return new String(Files.readAllBytes(new File(path).toPath()), "UTF-8"); }

    public static void main(String[] args) throws Exception {
        I18n.load(I18nTests.FILES, "en");

        // ---------- the level and the beep ----------
        check(CraftFinder.level(-105) == 0 && CraftFinder.level(-45) == 100 && CraftFinder.level(-75) == 50, "the bar: empty at -105 dBm, full at -45, half at -75");
        check(CraftFinder.level(-130) == 0 && CraftFinder.level(-20) == 100 && CraftFinder.level(Double.NaN) == 0, "beyond the ends and without a number the bar stays in range");
        check(CraftFinder.beepIntervalMs(0) == 1100 && CraftFinder.beepIntervalMs(100) == 100 && CraftFinder.beepIntervalMs(50) == 600, "the beeps come faster as it gets hotter");
        boolean falling = true;
        for (int l = 1; l <= 100; l++) if (CraftFinder.beepIntervalMs(l) >= CraftFinder.beepIntervalMs(l - 1)) falling = false;
        check(falling && CraftFinder.beepIntervalMs(-5) == 1100 && CraftFinder.beepIntervalMs(400) == 100, "the beep interval only ever falls, and is held in range");
        check(CraftFinder.temperature(0).equals("Cold") && CraftFinder.temperature(24).equals("Cold") && CraftFinder.temperature(25).equals("Cool")
            && CraftFinder.temperature(50).equals("Warm") && CraftFinder.temperature(75).equals("Hot") && CraftFinder.temperature(100).equals("Hot"), "the words for the level");

        // ---------- which number is the signal ----------
        check(near(CraftFinder.rawDbm(link(-80, -70, -72, 1, 100)), -80, 0), "the downlink figure is used when there is one");
        check(near(CraftFinder.rawDbm(link(Double.NaN, -85, -75, 1, 100)), -75, 0), "without it, the stronger uplink antenna");
        check(near(CraftFinder.rawDbm(link(Double.NaN, -85, Double.NaN, Double.NaN, Double.NaN)), -85, 0), "one antenna is enough, and an unknown link counts as good");
        check(Double.isNaN(CraftFinder.rawDbm(link(-80, -70, -72, 0, 100))), "no telemetry: the numbers left over are not a signal");
        check(Double.isNaN(CraftFinder.rawDbm(link(-80, -70, -72, 1, 0))), "an uplink quality of zero: the same");
        check(Double.isNaN(CraftFinder.rawDbm(link(Double.NaN, Double.NaN, Double.NaN, 1, 100))) && Double.isNaN(CraftFinder.rawDbm(null)) && Double.isNaN(CraftFinder.rawDbm(new HashMap<String, Double>())), "no number at all");
        check(near(CraftFinder.rawDbm(link(5, -70, -72, 1, 100)), -70, 0) && near(CraftFinder.rawDbm(link(-200, -70, -72, 1, 100)), -70, 0), "a downlink figure that cannot be real is skipped");
        check(Double.isNaN(CraftFinder.rawDbm(link(Double.NaN, 3, -160, 1, 100))), "and so is an uplink one");

        // ---------- the smoothed reading and the trend ----------
        CraftFinder.HotCold hc = new CraftFinder.HotCold();
        check(!hc.hasSignal(0) && hc.trend(0) == CraftFinder.Trend.NONE && hc.level(0) == 0 && Double.isNaN(hc.dbm(0)), "nothing before the first number");
        long t = 0;
        for (; t <= 2000; t += 100) hc.update(t, link(-90, Double.NaN, Double.NaN, 1, 100));
        check(hc.hasSignal(2000) && near(hc.dbm(2000), -90, 0.01) && hc.level(2000) == 25, "a steady signal reads as it is: " + hc.dbm(2000));
        check(hc.trend(2000) == CraftFinder.Trend.NONE, "two seconds are too short for a trend");
        for (; t <= 5000; t += 100) hc.update(t, link(-90, Double.NaN, Double.NaN, 1, 100));
        check(hc.trend(5000) == CraftFinder.Trend.STEADY, "then it is steady");
        for (; t <= 8000; t += 100) hc.update(t, link(-90 + 20.0 * (t - 5000) / 3000.0, Double.NaN, Double.NaN, 1, 100));
        check(hc.trend(8000) == CraftFinder.Trend.WARMER && hc.dbm(8000) > -90 && hc.dbm(8000) < -70, "walking toward it: warmer, and the reading lags a little behind " + hc.dbm(8000));
        for (; t <= 12000; t += 100) hc.update(t, link(-70 - 25.0 * Math.min(1.0, (t - 8000) / 3000.0), Double.NaN, Double.NaN, 1, 100));
        check(hc.trend(12000) == CraftFinder.Trend.COLDER, "walking away: colder");
        for (; t <= 17000; t += 100) hc.update(t, link(-95, Double.NaN, Double.NaN, 1, 100));
        check(hc.trend(17000) == CraftFinder.Trend.STEADY, "and steady again once it stops changing");

        CraftFinder.HotCold sm = new CraftFinder.HotCold();
        for (long k = 0; k <= 3000; k += 100) sm.update(k, link(-90, Double.NaN, Double.NaN, 1, 100));
        sm.update(3100, link(-50, Double.NaN, Double.NaN, 1, 100));
        check(sm.dbm(3100) > -88 && sm.dbm(3100) < -85, "one wild number moves the reading only a little: " + sm.dbm(3100));

        // the signal goes away
        CraftFinder.HotCold gone = new CraftFinder.HotCold();
        for (long k = 0; k <= 5000; k += 100) gone.update(k, link(-80, Double.NaN, Double.NaN, 1, 100));
        check(gone.hasSignal(7900), "a short gap is still a signal");
        check(!gone.hasSignal(8200) && gone.trend(8200) == CraftFinder.Trend.NONE && gone.level(8200) == 0 && Double.isNaN(gone.dbm(8200)), "after three seconds without a number there is no signal");
        for (long k = 8300; k <= 9000; k += 100) gone.update(k, link(-80, Double.NaN, Double.NaN, 0, 100));        // telemetry says lost: nothing counts
        check(!gone.hasSignal(9000), "numbers that the link state does not trust do not bring it back");
        gone.update(10000, link(-60, Double.NaN, Double.NaN, 1, 100));
        check(gone.hasSignal(10000) && near(gone.dbm(10000), -60, 0.01) && gone.trend(10000) == CraftFinder.Trend.NONE, "when the link returns it starts again from the new number, with no trend yet");
        gone.reset();
        check(!gone.hasSignal(10000), "reset forgets everything");

        // ---------- which position ----------
        LinkLoss.Fix last = new LinkLoss.Fix(36.8000, 34.6000, 120, 62, 70, 213, 18, 100000);
        Map<String, Double> live = gps(36.8002, 34.6001, 14);
        CraftFinder.Choice c = CraftFinder.choose(110000, live, last, null);
        double apart = GeoMath.distanceM(36.8002, 34.6001, 36.8000, 34.6000);
        check(c.primary != null && c.primary.kind == CraftFinder.Kind.LIVE && near(c.primary.fix.lat, 36.8002, 1e-9) && c.primary.ageMs == 0, "while the aircraft still sends a fix, that is the position");
        check(c.secondary != null && c.secondary.kind == CraftFinder.Kind.LAST_FLIGHT && near(c.apartM, apart, 0.01) && c.apartM > 20 && c.secondary.ageMs == 10000,
            "and the last position in flight is given too when it is more than a few metres away: " + c.apartM);
        c = CraftFinder.choose(110000, gps(36.80001, 34.60001, 14), last, null);
        check(c.primary.kind == CraftFinder.Kind.LIVE && c.secondary == null && c.apartM < CraftFinder.SAME_PLACE_M, "close to it: one position is enough");
        c = CraftFinder.choose(110000, gps(36.8002, 34.6001, 3), last, null);
        check(c.primary.kind == CraftFinder.Kind.LAST_FLIGHT && c.primary.ageMs == 10000 && c.secondary == null, "with too few satellites the fix is not trusted: the last one in flight is shown, 10 s old");
        c = CraftFinder.choose(110000, gps(0, 0, 14), last, null);
        check(c.primary.kind == CraftFinder.Kind.LAST_FLIGHT, "the 0, 0 of a receiver without a fix is not a position");
        c = CraftFinder.choose(110000, new HashMap<String, Double>(), last, null);
        check(c.primary.kind == CraftFinder.Kind.LAST_FLIGHT && near(c.primary.fix.lon, 34.6, 1e-9), "no live numbers: the last position in flight");
        Map<String, Double> noSats = new HashMap<String, Double>();
        noSats.put("gps_lat", 36.9); noSats.put("gps_lon", 34.7);
        c = CraftFinder.choose(5, noSats, null, null);
        check(c.primary != null && c.primary.kind == CraftFinder.Kind.LIVE && c.primary.fix.sats == -1, "a fix without a satellite count is taken as it is");

        String note = PositionNote.build("in flight", "2026-12-18 16:43:01", "AKB7CUSTOM001", last, true, 36.79, 34.59);
        c = CraftFinder.choose(1000, new HashMap<String, Double>(), null, note);
        check(c.primary != null && c.primary.kind == CraftFinder.Kind.SAVED && c.primary.ageMs == -1 && "2026-12-18 16:43:01".equals(c.primary.savedAt), "after a restart, the saved note");
        check(near(c.primary.fix.lat, 36.8, 1e-6) && near(c.primary.fix.lon, 34.6, 1e-6) && near(c.primary.fix.height, 62, 0.01) && near(c.primary.fix.speedKmh, 70, 0.01) && c.primary.fix.sats == 18, "with what it knew: height, speed and satellites");
        c = CraftFinder.choose(1000, live, null, note);
        check(c.primary.kind == CraftFinder.Kind.LIVE && c.secondary == null, "a live position beats an old note");
        c = CraftFinder.choose(1000, new HashMap<String, Double>(), last, note);
        check(c.primary.kind == CraftFinder.Kind.LAST_FLIGHT, "and so does a position from this flight");
        c = CraftFinder.choose(1000, new HashMap<String, Double>(), null, null);
        check(c.primary == null && c.secondary == null, "nothing known: nothing shown");
        c = CraftFinder.choose(1000, null, null, PositionNote.build("in flight", "x", "", null, false, 0, 0));
        check(c.primary == null, "a note that holds no position is no position");
        c = CraftFinder.choose(1000, null, null, "lat: abc\nlon: 34.6\n");
        check(c.primary == null && CraftFinder.noteFix("lat: 91\nlon: 34.6\n") == null && CraftFinder.noteFix("lat: 36.8\n") == null && CraftFinder.noteFix(null) == null, "a damaged note is ignored");

        // ---------- the wiring of the screen (the Kotlin cannot run on a PC, so its source is read) ----------
        String dir = "app/src/main/java/dev/ax12/announcer/";
        String fc = read(dir + "FindCraft.kt");
        String menu = read(dir + "MainMenu.kt");
        String main = read(dir + "MainActivity.kt");
        String extras = read(dir + "FlightExtras.kt");
        check(fc.contains("CraftFinder.choose") && fc.contains("CraftFinder.HotCold") && fc.contains("CraftFinder.beepIntervalMs") && fc.contains("CraftFinder.temperature"), "the screen uses the tested logic");
        check(fc.contains("CraftMapView(activity)") && fc.contains("mapView.show(f.lat, f.lon"), "the page has the map under the coordinates");
        String cmv = read(dir + "CraftMapView.kt");
        check(cmv.contains("MapTiles.SATELLITE") && cmv.contains("cachePath") && !cmv.contains("HttpURLConnection") && !cmv.contains("URL("), "the map reads the saved satellite tiles only and never goes to the network");
        check(fc.contains("ACTION_VIEW") && fc.contains("geo:") && fc.contains("ClipData.newPlainText"), "it can copy the position and open it in a maps app");
        check(!fc.contains("speaker") && !fc.contains("Speaker"), "it never speaks by itself");
        check(fc.contains("\"findBeep\"") && fc.contains("ToneGenerator") && fc.contains("release()"), "the beep is a switch that is remembered, and the tone generator is let go");
        check(fc.contains("if (!panel.isShowing)"), "nothing is drawn or beeped while the screen is closed");
        check(menu.contains("findTile") && menu.contains("tr(\"Find craft\")") && menu.contains("onFindCraft") && menu.contains("listOf(findTile, speechTile, sunlightTile, exitTile)"), "the menu has a Find craft tile, first in the third row");
        check(menu.contains("listOf(rulesTile, warningsTile, batteryTile, aircraftTile),") && menu.contains("listOf(dashboardTile, mapTile, logsTile, settingsTile),"), "the first two rows of the menu");
        check(main.contains("extras.findCraft.panel.root") && main.contains("extras.findCraft.panel.isShowing") && main.contains("extras.findCraft.panel.hide()") && main.contains("extras.findCraft.panel.show()"), "the screen is in the frame, in the back key and in the overlay check, and the tile opens it");
        check(extras.contains("val findCraft = FindCraft(") && extras.contains("findCraft.update(now, numbers)"), "the flight extras feed it every tick");
        check(read("app/src/main/assets/icons.txt").contains("icon find"), "the tile has an icon");
        String docs = read("docs/screens-and-pages.md");
        check(docs.contains("Find craft") && docs.contains("hot") && docs.contains("cold"), "the manual describes the screen");

        System.out.println("CraftFinderTests: " + checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
