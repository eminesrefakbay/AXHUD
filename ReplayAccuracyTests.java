// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Replay against the flight it came from: the log round trip, the units of the telemetry, the geometry, missing GPS, and a very long flight. */
public class ReplayAccuracyTests {
    static int checks = 0, failures = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static File tmp() throws Exception { return Files.createTempDirectory("axrep").toFile(); }
    static void rm(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) f.delete(); d.delete(); }
    static final FlightLogger.MetaSource META = new FlightLogger.MetaSource() {
        public Map<String, String> get() {
            Map<String, String> m = new LinkedHashMap<String, String>();
            m.put("app", "AX-HUD test"); m.put("aircraft", "A"); m.put("pack", "P"); m.put("cells", "6");
            m.put("arm_ch", "5"); m.put("arm_high", "1750"); m.put("arm_low", "1650");
            return m;
        }
    };
    static final FlightLogger.Wall WALL = new FlightLogger.Wall() { public long now() { return 1794000000000L; } };

    public static void main(String[] args) throws Exception {
        // ---- units: what a CRSF frame says, in the numbers the replay will show
        CrsfParser parser = new CrsfParser();
        Map<String, Double> n = new HashMap<String, Double>();
        byte[] gps = CrsfEdgeTests.frame(0xC8, 0x02, CrsfEdgeTests.cat(CrsfEdgeTests.be32(368123450), CrsfEdgeTests.be32(346123450),
                new int[] {0x04, 0x1A, 0x69, 0x78, 0x04, 0x63, 14}));        // 105.0 km/h, 270.00 deg, 1123-1000 = 123 m, 14 sats
        parser.feed(gps, n, new HashMap<String, String>());
        check(Math.abs(n.get("gps_lat") - 36.812345) < 1e-9 && Math.abs(n.get("gps_lon") - 34.612345) < 1e-9, "latitude and longitude are degrees times 1e7");
        check(Math.abs(n.get("gps_speed") - 105.0) < 1e-9, "GPS speed is km/h (tenths on the wire): " + n.get("gps_speed"));
        check(Math.abs(n.get("gps_heading") - 270.0) < 1e-9, "heading is degrees (hundredths on the wire): " + n.get("gps_heading"));
        check(n.get("gps_alt") == 123.0, "GPS altitude is metres with a 1000 m offset on the wire: " + n.get("gps_alt"));
        check(n.get("sats") == 14.0, "satellites");
        n.clear();
        parser.feed(CrsfEdgeTests.vario(150), n, new HashMap<String, String>());
        check(n.get("vspeed") == 1.5, "vertical speed is m/s (centimetres per second on the wire): " + n.get("vspeed"));
        n.clear();
        parser.feed(CrsfEdgeTests.vario(-250), n, new HashMap<String, String>());
        check(n.get("vspeed") == -2.5, "a descent is negative");
        n.clear();
        parser.feed(CrsfEdgeTests.attitude(15708, 0, -15708), n, new HashMap<String, String>());
        check(Math.abs(n.get("pitch") - 90.0) < 0.01 && Math.abs(n.get("yaw") + 90.0) < 0.01, "attitude is degrees (tenths of a milliradian on the wire): pitch " + n.get("pitch") + ", yaw " + n.get("yaw"));
        n.clear();
        parser.feed(CrsfEdgeTests.battery(252, 105, 300, 87), n, new HashMap<String, String>());
        check(Math.abs(n.get("vbat") - 25.2) < 1e-9 && Math.abs(n.get("curr") - 10.5) < 1e-9 && n.get("capa") == 300.0, "battery: 25.2 V, 10.5 A, 300 mAh");

        // ---- geometry
        check(Math.abs(GeoMath.distanceM(36.0, 34.0, 37.0, 34.0) - 111195.0) < 5, "one degree of latitude is 111.2 km: " + GeoMath.distanceM(36.0, 34.0, 37.0, 34.0));
        check(Math.abs(GeoMath.distanceM(0.0, 10.0, 0.0, 11.0) - 111195.0) < 5, "one degree of longitude at the equator is 111.2 km");
        double lonDeg = GeoMath.distanceM(36.8, 34.0, 36.8, 35.0);
        check(Math.abs(lonDeg - 111195.0 * Math.cos(Math.toRadians(36.8))) < 120, "a degree of longitude at 36.8 N is shorter by the cosine of the latitude: " + lonDeg);
        check(GeoMath.distanceM(36.8, 34.6, 36.8, 34.6) == 0.0, "the same point is 0 m away");
        check(Math.abs(GeoMath.distanceM(10, 179.9, 10, -179.9) - GeoMath.distanceM(10, 0, 10, 0.2)) < 5, "across the 180 degree line the short way is taken");
        check(Math.abs(GeoMath.bearingDeg(36, 34, 37, 34)) < 0.01, "north is 0 degrees");
        check(Math.abs(GeoMath.bearingDeg(0, 34, 0, 35) - 90.0) < 0.01, "east is 90 degrees");
        check(Math.abs(GeoMath.bearingDeg(36, 34, 35, 34) - 180.0) < 0.01, "south is 180 degrees");
        check(Math.abs(GeoMath.bearingDeg(0, 35, 0, 34) - 270.0) < 0.01, "west is 270 degrees");
        check(GeoMath.bearingDeg(36, 34, 37, 33) > 270 && GeoMath.bearingDeg(36, 34, 37, 33) < 360, "north west is between 270 and 360");
        check(!GeoMath.validFix(0, 0) && !GeoMath.validFix(91, 0) && !GeoMath.validFix(0, 181) && !GeoMath.validFix(Double.NaN, 1) && GeoMath.validFix(-33.9, -70.7), "valid fixes: south and west are fine, 0,0 and out of range are not");

        // ---- round trip: a flight is written by the logger, read back and replayed; every value must be the one that was recorded
        File d = tmp();
        FlightLogger lg = new FlightLogger(d, WALL, META, 200000, false);
        lg.configure(true, 4, null, 3);                    // 20 rows a second
        Random rnd = new Random(7);
        int ticks = 20 * 120;                              // two minutes
        double[] vbat = new double[ticks], lat = new double[ticks], lon = new double[ticks], alt = new double[ticks], vs = new double[ticks];
        Map<String, String> texts = new HashMap<String, String>();
        texts.put("fm", "ANGL");
        for (int i = 0; i < ticks; i++) {
            Map<String, Double> m = new HashMap<String, Double>();
            vbat[i] = Math.round((25.2 - i * 0.0005) * 10) / 10.0;
            lat[i] = 36.8 + i * 1e-5 + rnd.nextDouble() * 1e-7;
            lon[i] = 34.6 + i * 1.2e-5;
            alt[i] = Math.round(100 + 30 * Math.sin(i / 50.0));
            vs[i] = Math.round(30 * Math.cos(i / 50.0) / 50.0 * 20 * 100) / 100.0;
            m.put("ch5", 2000.0); m.put("ch1", 1500.0 + (i % 400) / 2.0);
            m.put("vbat", vbat[i]); m.put("gps_lat", lat[i]); m.put("gps_lon", lon[i]); m.put("gps_alt", alt[i]); m.put("vspeed", vs[i]); m.put("sats", 14.0);
            lg.update(i * 50L, true, m, texts);
        }
        lg.close();
        File f = LogStore.files(d).get(0);
        FlightLog log = LogFormat.readFile(f, 4_000_000);
        check(log.rows == ticks, "every tick became a row: " + log.rows + " of " + ticks);
        ReplayEngine eng = new ReplayEngine(log);
        check(eng.durationMs() == (ticks - 1) * 50L, "the replay lasts as long as the flight: " + eng.durationMs() + " ms");
        double worstLat = 0, worstLon = 0, worstAlt = 0, worstVs = 0, worstV = 0;
        boolean modeOk = true, timeOk = true;
        Map<String, Double> nums = new HashMap<String, Double>();
        Map<String, String> txt = new HashMap<String, String>();
        for (int i = 0; i < ticks; i++) {
            int row = eng.rowAt(i * 50L);
            if (row != i) timeOk = false;
            eng.fill(row, nums, txt);
            worstLat = Math.max(worstLat, Math.abs(nums.get("gps_lat") - lat[i]));
            worstLon = Math.max(worstLon, Math.abs(nums.get("gps_lon") - lon[i]));
            worstAlt = Math.max(worstAlt, Math.abs(nums.get("gps_alt") - alt[i]));
            worstVs = Math.max(worstVs, Math.abs(nums.get("vspeed") - vs[i]));
            worstV = Math.max(worstV, Math.abs(nums.get("vbat") - vbat[i]));
            if (!"ANGL".equals(txt.get("fm"))) modeOk = false;
        }
        check(timeOk, "the replay row at each recorded time is that very row");
        check(worstLat < 5e-7 && worstLon < 5e-7, "positions come back to within 0.5 microdegrees (5 cm): " + worstLat + ", " + worstLon);
        check(worstAlt < 1e-9 && worstVs < 0.006 && worstV < 1e-9, "altitude, vertical speed and voltage come back: " + worstAlt + ", " + worstVs + ", " + worstV);
        check(modeOk, "the flight mode text comes back");
        // the distance flown from the replayed positions equals the distance flown from the recorded ones
        double dRec = 0, dRep = 0;
        Map<String, Double> a = new HashMap<String, Double>(), b = new HashMap<String, Double>();
        for (int i = 1; i < ticks; i++) {
            dRec += GeoMath.distanceM(lat[i - 1], lon[i - 1], lat[i], lon[i]);
            eng.fill(i - 1, a, txt); eng.fill(i, b, txt);
            dRep += GeoMath.distanceM(a.get("gps_lat"), a.get("gps_lon"), b.get("gps_lat"), b.get("gps_lon"));
        }
        check(Math.abs(dRec - dRep) / dRec < 0.01, "the distance flown from the replay is within 1% of the recorded one: " + Math.round(dRep) + " m against " + Math.round(dRec) + " m");

        // ---- positions between rows: the replay holds the last row, it does not invent a position in between
        check(eng.rowAt(-5) == 0, "a time before the start is the first row");
        check(eng.rowAt(1_000_000_000L) == ticks - 1, "a time after the end is the last row");
        check(eng.rowAt(75) == 1, "75 ms is the row of 50 ms (held, not interpolated)");
        eng.seek(-100); check(eng.positionMs() == 0, "seeking before the start stays at 0");
        eng.seek(Long.MAX_VALUE / 2); check(eng.positionMs() == eng.durationMs(), "seeking past the end stays at the end");
        rm(d);

        // ---- a log written at 1 row a second: 20 replay ticks a second still show the row they belong to
        File d1 = tmp();
        FlightLogger lg1 = new FlightLogger(d1, WALL, META, 10000, false);
        lg1.configure(true, 0, null, 3);                   // 1 row a second
        for (int i = 0; i < 400; i++) {
            Map<String, Double> m = new HashMap<String, Double>();
            m.put("ch5", 2000.0); m.put("gps_lat", 36.8 + (i / 20) * 1e-4); m.put("gps_lon", 34.6); m.put("vbat", 24.0);
            lg1.update(i * 50L, true, m, texts);
        }
        lg1.close();
        FlightLog slow = LogFormat.readFile(LogStore.files(d1).get(0), 4_000_000);
        ReplayEngine e1 = new ReplayEngine(slow);
        check(slow.rows >= 19 && slow.rows <= 21, "1 row a second for 20 s gives about 20 rows: " + slow.rows);
        Map<String, Double> x = new HashMap<String, Double>();
        e1.fill(e1.rowAt(5400), x, txt);
        check(Math.abs(x.get("gps_lat") - (36.8 + 5e-4)) < 2e-4, "at 5.4 s the replay shows the position of the row at 5 s (held)");
        rm(d1);

        // ---- missing GPS: rows without a position give no position, not a position of 0,0
        File dm = tmp();
        FlightLogger lgm = new FlightLogger(dm, WALL, META, 10000, false);
        lgm.configure(true, 4, null, 3);
        for (int i = 0; i < 200; i++) {
            Map<String, Double> m = new HashMap<String, Double>();
            m.put("ch5", 2000.0); m.put("vbat", 24.0);
            if (i < 60 || i >= 120) { m.put("gps_lat", 36.8); m.put("gps_lon", 34.6); m.put("sats", 12.0); }
            lgm.update(i * 50L, true, m, texts);
        }
        lgm.close();
        FlightLog holes = LogFormat.readFile(LogStore.files(dm).get(0), 4_000_000);
        ReplayEngine em = new ReplayEngine(holes);
        Map<String, Double> y = new HashMap<String, Double>();
        em.fill(em.rowAt(3500), y, txt);
        check(!y.containsKey("gps_lat") && !y.containsKey("gps_lon") && y.get("vbat") == 24.0, "in the gap there is no position (the key is absent), the battery is still there");
        em.fill(em.rowAt(500), y, txt);
        check(y.containsKey("gps_lat") && y.get("gps_lat") == 36.8, "before the gap the position is there");
        em.fill(em.rowAt(7000), y, txt);
        check(y.containsKey("gps_lat"), "after the gap the position is there again");
        final int[] fedWithPosition = {0}, fedTotal = {0};
        em.feed(0, holes.rows - 1, new ReplayEngine.Sink() {
            public void accept(long t, Map<String, Double> nn, Map<String, String> tt) { fedTotal[0]++; if (nn.containsKey("gps_lat")) fedWithPosition[0]++; }
        });
        check(fedTotal[0] == holes.rows && fedWithPosition[0] == holes.rows - 60, "feeding the statistics skips the position in the gap only: " + fedWithPosition[0] + " of " + fedTotal[0]);
        em.fill(-1, y, txt);
        check(y.isEmpty() && txt.isEmpty(), "row -1 gives nothing");
        rm(dm);

        // ---- an empty log
        FlightLog empty = new FlightLog();
        ReplayEngine ee = new ReplayEngine(empty);
        check(ee.rowAt(1000) == -1 && ee.durationMs() == 0 && ee.currentRow() == -1, "an empty log: no row, no duration, no crash");
        ee.play(); ee.advance(500);
        check(ee.positionMs() == 0, "playing an empty log stays at 0");

        // ---- a very long flight: the reader thins it out and the memory stays bounded
        File dl = tmp();
        FlightLogger lgl = new FlightLogger(dl, WALL, META, 1_000_000, false);
        lgl.configure(true, 4, null, 3);
        int longTicks = 20 * 3600 * 2;                     // two hours at 20 rows a second: 144000 rows
        for (int i = 0; i < longTicks; i++) {
            Map<String, Double> m = new HashMap<String, Double>();
            m.put("ch5", 2000.0); m.put("ch1", 1500.0); m.put("vbat", 24.0); m.put("gps_lat", 36.8 + i * 1e-7); m.put("gps_lon", 34.6);
            lgl.update(i * 50L, true, m, texts);
        }
        lgl.close();
        File big = LogStore.files(dl).get(0);
        System.gc();
        long usedBefore = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        long t0 = System.nanoTime();
        FlightLog bl = LogFormat.readFile(big, 4_000_000);
        long readMs = (System.nanoTime() - t0) / 1_000_000L;
        System.gc();
        long usedAfter = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        long cells = (long) bl.rows * bl.columnCount();
        check(cells <= 4_000_000L, "a two hour flight is thinned to " + bl.rows + " rows x " + bl.columnCount() + " columns = " + cells + " numbers (at most 4 million)");
        check(bl.rows > 10000, "and still has plenty of rows");
        check(Math.abs(bl.durationMs() - (longTicks - 1) * 50L) < 2000, "the thinned replay lasts about as long as the flight: " + bl.durationMs() + " ms against " + (longTicks - 1) * 50L);
        boolean mono = true;
        for (int i = 1; i < bl.rows; i++) if (bl.time[i] < bl.time[i - 1]) mono = false;
        check(mono, "the times of the thinned log never go backwards");
        check(usedAfter - usedBefore < 80L * 1024 * 1024, "the replay holds " + (usedAfter - usedBefore) / (1024 * 1024) + " MB for it (read took " + readMs + " ms)");
        check(readMs < 20000, "reading it took " + readMs + " ms");
        rm(dl);

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
