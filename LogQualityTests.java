// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tests of what a flight log says about its own quality: rows with old telemetry, time with the link lost, rows lost by a slow disk, a rate below
 * the one asked for; and that a log without these facts, or one that was cut off, says nothing wrong about them.
 */
public class LogQualityTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }

    static final FlightLogger.Wall WALL = new FlightLogger.Wall() { public long now() { return 1794000000000L; } };
    static final FlightLogger.MetaSource META = new FlightLogger.MetaSource() {
        public Map<String, String> get() { Map<String, String> m = new LinkedHashMap<String, String>(); m.put("aircraft", "Test"); return m; }
    };

    static File tmp() throws Exception { return Files.createTempDirectory("axq").toFile(); }
    static void rm(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) f.delete(); d.delete(); }

    /** A flight of ten seconds at 10 Hz; between 4 s and 8 s the GPS group is old, between 5 s and 7 s the link is reported lost. */
    static File flight(File d, boolean withAges) throws Exception {
        FlightLogger lg = new FlightLogger(d, WALL, META);
        lg.configure(true, 3, java.util.Arrays.asList("ch1", "vbat"), 1);
        Map<String, String> texts = new HashMap<String, String>();
        for (long t = 1000; t < 11000; t += 100) {
            Map<String, Double> n = new HashMap<String, Double>();
            n.put("ch1", 1500.0);
            n.put("ch5", 2000.0);
            n.put("vbat", 24.5);
            if (withAges) {
                long s = (t - 1000) / 1000;
                n.put("gps_age", s >= 4 && s < 8 ? 3.5 + (s - 4) : 0.4);
                n.put("bat_age", 0.5);
                n.put("link_age", 0.2);
                n.put("link_state", s >= 5 && s < 7 ? 3.0 : 2.0);
            }
            lg.update(t, true, n, texts);
        }
        lg.update(11000, false, new HashMap<String, Double>(), texts);
        List<File> files = LogStore.files(d);
        return files.get(0);
    }

    static LogStore.Entry entry(String log) throws Exception {
        File d = tmp();
        File f = new File(d, "AX-HUD_2026-12-17_10-00-00_x.csv");
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(log.getBytes("UTF-8")); }
        LogStore.Entry e = LogStore.summary(f);
        rm(d);
        return e;
    }

    public static void main(String[] args) throws Exception {
        // ---------- a flight with old telemetry and a lost link ----------
        File d = tmp();
        File f = flight(d, true);
        LogStore.Entry e = LogStore.summary(f);
        check(e.clean && e.rows >= 99 && e.rows <= 101, "the flight was written (" + e.rows + " rows)");
        check(e.staleGps >= 39 && e.staleGps <= 41, "about 4 seconds at 10 Hz had old GPS data (" + e.staleGps + " rows)");
        check(e.staleBat == 0 && e.staleLink == 0, "battery and link data were fresh in every row");
        check(e.lostMs >= 1800 && e.lostMs <= 2200, "about 2 seconds of lost link (" + e.lostMs + " ms)");
        check(e.dropped == 0 && e.rateHz == 10 && e.actualRateHz > 9.0 && e.actualRateHz < 11.0, "no rows lost, the rate was 10 Hz (" + e.actualRateHz + ")");
        String q = LogText.quality(e);
        check(q.contains("GPS data older than 3 s in " + e.staleGps + " rows") && q.contains("Telemetry reported lost for 2 s"), "the quality line names both: " + q);
        check(!q.contains("Battery") && !q.contains("Link data") && !q.contains("rows were lost") && !q.contains("asked for"), "and nothing that was fine");
        check(LogText.summary(e).endsWith(q), "the list shows the quality under the numbers");
        // the end line really carries the counters
        String text = new String(Files.readAllBytes(f.toPath()), "UTF-8");
        check(text.contains("stale_gps=" + e.staleGps) && text.contains("stale_bat=0") && text.contains("stale_link=0") && text.contains("lost_ms="), "the end line has the counters");
        rm(d);

        // ---------- a flight with no ages at all (an app before this change, or no telemetry) ----------
        d = tmp();
        f = flight(d, false);
        e = LogStore.summary(f);
        check(e.staleGps == 0 && e.staleBat == 0 && e.staleLink == 0 && e.lostMs == 0, "no ages: nothing is counted as old");
        check(LogText.quality(e).isEmpty(), "and the quality line is empty");
        rm(d);

        // ---------- a log from before this change: no counters in the end line ----------
        String head = "# AX-HUD flight log\n# format: 1\n# started: 2026-12-17 10:00:00\n# rate_hz: 10\nt_ms,ch1\n0,1500\n100,1500\n";
        e = entry(head + "# end: duration_ms=100, rows=2, actual_rate_hz=10.0, dropped=0, max_height=, mah=\n");
        check(e.clean && e.dropped == 0 && e.staleGps == -1 && e.staleBat == -1 && e.lostMs == -1, "an older end line: unknown counters stay unknown");
        check(LogText.quality(e).isEmpty(), "an older log shows no quality line");

        // ---------- rows lost and a rate below the one asked for ----------
        e = entry(head + "# end: duration_ms=10000, rows=80, actual_rate_hz=8.0, dropped=20, stale_gps=0, stale_bat=0, stale_link=0, lost_ms=0\n");
        q = LogText.quality(e);
        check(q.contains("20 rows were lost (20 percent): the storage was too slow"), "rows lost: " + q);
        check(q.contains("Recorded at 8.0 Hz, not the 10 Hz asked for"), "rate below the one asked for: " + q);
        e = entry(head + "# end: duration_ms=10000, rows=99, actual_rate_hz=9.9, dropped=0, stale_gps=0, stale_bat=0, stale_link=0, lost_ms=0\n");
        check(LogText.quality(e).isEmpty(), "9.9 Hz of 10 Hz is not worth a line");

        // ---------- a log that was cut off ----------
        e = entry(head + "300,1500\n400,15");
        check(!e.clean && e.rows == 3 && e.durationMs == 300 && e.dropped == -1 && e.staleGps == -1, "cut off in the middle of a number: three whole rows, no counters (" + e.rows + " rows, " + e.durationMs + " ms)");
        check(LogText.quality(e).isEmpty() && LogText.summary(e).contains("cut off"), "no invented quality line; the cut-off note stays");
        e = entry("# AX-HUD flight log\n# format: 1\n");
        check(!e.clean && e.rows == 0 && LogText.quality(e).isEmpty(), "only the first lines: zero rows and no error");
        e = entry("");
        check(!e.clean && e.rows == 0 && LogText.quality(e).isEmpty(), "an empty file: zero rows and no error");
        e = entry("\u0000\u0000\u0000garbage\n,,,\n");
        check(!e.clean && LogText.quality(e).isEmpty(), "garbage: no crash");

        // ---------- the replay reader on a cut-off file ----------
        FlightLog log = LogFormat.read(new java.io.BufferedReader(new java.io.StringReader(head + "300,1500\n400,15")), 1_000_000);
        check(log.rows >= 3 && log.rows <= 4, "the replay reads the whole rows of a cut-off log (" + log.rows + ")");
        boolean refused = false;
        try { LogFormat.read(new java.io.BufferedReader(new java.io.StringReader("# AX-HUD flight log\n")), 1_000_000); } catch (java.io.IOException ex) { refused = true; }
        check(refused, "a file with no header row is refused with a message, not read as a flight");
        File d2 = tmp();
        File cut = new File(d2, "AX-HUD_cut.csv");
        try (FileOutputStream o = new FileOutputStream(cut)) { o.write((head + "300,1500\n400,15").getBytes("UTF-8")); }
        FlightLog fromFile = LogFormat.readFile(cut, 1_000_000);
        check(fromFile.rows == 3 && fromFile.value(2, 0) == 1500.0, "readFile stops at the last whole line: the half row 400,15 is not a value (" + fromFile.rows + " rows)");
        try (FileOutputStream o = new FileOutputStream(cut)) { o.write((head + "300,1500\n400,1500\n").getBytes("UTF-8")); }
        check(LogFormat.readFile(cut, 1_000_000).rows == 4, "a file that ends with a line break is read whole");
        try (FileOutputStream o = new FileOutputStream(cut)) { o.write("t_ms,ch1".getBytes("UTF-8")); }
        boolean noRows = false;
        try { noRows = LogFormat.readFile(cut, 1_000_000).rows == 0; } catch (java.io.IOException ex) { noRows = true; }
        check(noRows, "a header without a line break is no crash");
        rm(d2);

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
