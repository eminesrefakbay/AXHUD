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
 * The logger under bad conditions: a storage that refuses writes (the device /dev/full answers every write with "no space left"),
 * a process that is killed in the middle of a flight, and the rate really written against the rate asked for.
 * The kill test starts a second Java process (the same classpath) that logs in real time, and ends it with kill -9.
 */
public class LogReliabilityTests {
    static int checks = 0, failures = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static File tmp() throws Exception { return Files.createTempDirectory("axrel").toFile(); }
    static void rm(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) f.delete(); d.delete(); }

    static final FlightLogger.MetaSource META = new FlightLogger.MetaSource() {
        public Map<String, String> get() {
            Map<String, String> m = new LinkedHashMap<String, String>();
            m.put("app", "AX-HUD test"); m.put("aircraft", "A"); m.put("pack", "P"); m.put("cells", "6");
            m.put("arm_ch", "5"); m.put("arm_high", "1750"); m.put("arm_low", "1650");
            return m;
        }
    };
    static final FlightLogger.Wall REAL = new FlightLogger.Wall() { public long now() { return System.currentTimeMillis(); } };

    static Map<String, Double> nums(int i) {
        Map<String, Double> m = new HashMap<String, Double>();
        m.put("ch1", 1500.0 + (i % 100)); m.put("ch5", 2000.0); m.put("vbat", 24.5); m.put("gps_lat", 36.8); m.put("gps_lon", 34.6);
        return m;
    }

    /** The second process: logs in real time at 20 ticks a second for up to 30 s, until it is killed. */
    static void child(String dir) throws Exception {
        FlightLogger lg = new FlightLogger(new File(dir), REAL, META);
        lg.configure(true, 3, null, 3);                  // index 3 = 10 rows a second
        Map<String, String> texts = new HashMap<String, String>();
        texts.put("fm", "ANGL");
        long t0 = System.nanoTime();
        for (int i = 0; i < 600; i++) {
            lg.update((System.nanoTime() - t0) / 1_000_000L, true, nums(i), texts);
            Thread.sleep(50);
        }
        lg.close();
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("child")) { child(args[1]); return; }

        // ---- a storage that refuses every write
        File full = new File("/dev/full");
        if (full.exists()) {
            FlightLogger.Sink sink = new FlightLogger.Sink(full, 4096, true);
            StringBuilder row = new StringBuilder();
            for (int i = 0; i < 200; i++) row.append("1234567890");
            for (int i = 0; i < 100; i++) sink.offer(row.toString());          // 200 kB: more than the 32 kB buffer
            long t0 = System.currentTimeMillis();
            while (!sink.failed() && System.currentTimeMillis() - t0 < 3000) Thread.sleep(10);
            check(sink.failed(), "a write that fails is noticed by the writer");
            check(sink.failure().length() > 0, "and it says why: " + sink.failure());
            long c0 = System.currentTimeMillis();
            sink.close("# end");
            check(System.currentTimeMillis() - c0 < 1500, "closing a failed sink does not hang");
            check(sink.offer("more") || true, "offering after the failure does not throw");
        } else {
            System.out.println("note: /dev/full not available, the write-failure check is skipped");
        }

        // ---- a sync that fails after a flush that worked is not lost: fsync on /dev/null is refused by the system
        File nul = new File("/dev/null");
        if (nul.exists()) {
            FlightLogger.Sink s2 = new FlightLogger.Sink(nul, 16, true);
            s2.offer("a row");
            s2.close("# end");
            long w0 = System.currentTimeMillis();
            while (!s2.failed() && System.currentTimeMillis() - w0 < 2000) Thread.sleep(10);
            check(s2.failed() && s2.failure().length() > 0, "a failed sync is recorded as a problem: " + s2.failure());
        }

        // ---- the same through FlightLogger: it stops logging, says so, and the screen thread is never blocked
        // (an unwritable directory is the closest thing a test can make of a file that cannot be created)
        File d0 = tmp();
        File ro = new File(d0, "logs");
        ro.mkdirs();
        if (ro.setWritable(false) && !ro.canWrite()) {
            FlightLogger lg = new FlightLogger(ro, REAL, META);
            lg.configure(true, 3, null, 1);
            Map<String, String> texts = new HashMap<String, String>();
            long t0 = System.nanoTime();
            for (int i = 0; i < 100; i++) lg.update(i * 50L, true, nums(i), texts);
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            check(!lg.isLogging() && lg.problem().length() > 0, "a directory that cannot be written: no log, and a problem text: " + lg.problem());
            check(ms < 1000, "and 100 ticks of the screen thread took " + ms + " ms");
            ro.setWritable(true);
        } else {
            System.out.println("note: running as a user who can write anywhere, the unwritable-directory check is skipped");
        }
        // a log folder that cannot be made at all (its parent is a file): works for every user, root included
        File blocker = new File(d0, "blocker");
        new FileOutputStream(blocker).close();
        FlightLogger lgB = new FlightLogger(new File(blocker, "sub"), REAL, META);
        lgB.configure(true, 3, null, 1);
        long tb = System.nanoTime();
        for (int i = 0; i < 100; i++) lgB.update(i * 50L, true, nums(i), new HashMap<String, String>());
        long msB = (System.nanoTime() - tb) / 1_000_000L;
        check(!lgB.isLogging() && lgB.problem().length() > 0, "a log folder that cannot be made: no log and a problem text (" + lgB.problem() + ")");
        check(msB < 1000, "and 100 ticks took " + msB + " ms (no retry storm on the screen thread)");
        blocker.delete();
        rm(new File(d0, "logs")); rm(d0);

        // ---- a storage so slow that the writer is still busy when the flight ends, and then fails: the problem must still reach the screen
        File ds = tmp();
        FlightLogger slow = new FlightLogger(ds, REAL, META);
        slow.setOpenerForTest(new FlightLogger.Opener() {
            public FileOutputStream open(File f) throws java.io.IOException {
                return new FileOutputStream(f) {
                    @Override public void write(byte[] b, int off, int len) throws java.io.IOException {
                        try { Thread.sleep(1200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                        throw new java.io.IOException("no space left on device");
                    }
                };
            }
        });
        slow.configure(true, 3, null, 3);
        Map<String, String> st = new HashMap<String, String>();
        for (int i = 0; i < 30; i++) slow.update(i * 50L, true, nums(i), st);
        long c0 = System.nanoTime();
        slow.update(2000, false, nums(0), st);                // disarm: the log is closed; the writer is stuck in the slow write
        long closeMs = (System.nanoTime() - c0) / 1_000_000L;
        check(closeMs < 1100, "closing waits for the writer a moment only: " + closeMs + " ms");
        check(slow.problem().isEmpty(), "right after closing nothing has failed yet");
        long w1 = System.currentTimeMillis();
        long worstTick = 0;
        while (slow.problem().isEmpty() && System.currentTimeMillis() - w1 < 8000) {
            long q0 = System.nanoTime();
            slow.update(3000, false, nums(0), st);            // the screen keeps ticking meanwhile
            worstTick = Math.max(worstTick, (System.nanoTime() - q0) / 1_000_000L);
            Thread.sleep(20);
        }
        check(!slow.problem().isEmpty(), "the late failure reaches the problem text: " + slow.problem());
        check(worstTick < 100, "and no tick of the screen waited for it (worst " + worstTick + " ms)");
        rm(ds);

        // ---- a process killed in the middle of a flight
        File d = tmp();
        String cp = System.getProperty("java.class.path");
        String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process p = new ProcessBuilder(java, "-cp", cp, "dev.ax12.announcer.LogReliabilityTests", "child", d.getAbsolutePath()).redirectErrorStream(true).start();
        Thread.sleep(4500);
        p.destroyForcibly();                              // kill -9: no close(), no flush, no footer
        p.waitFor();
        List<File> files = LogStore.files(d);
        check(files.size() == 1, "the killed process left one log file (" + files.size() + ")");
        if (files.size() == 1) {
            File f = files.get(0);
            LogStore.Entry e = LogStore.summary(f);
            check(!e.clean, "a log without its end line is reported as not clean");
            check(e.rows >= 20, "the rows flushed before the kill are there (" + e.rows + " rows after 4.5 s at 10 a second)");
            check(e.rows <= 50, "and not more than were recorded (" + e.rows + ")");
            FlightLog log = LogFormat.readFile(f, 5_000_000);
            check(log.rows == e.rows, "the replay reads the same number of rows as the list shows");
            check(log.value(log.rows - 1, 0) > 0, "the last row is a whole row with a time");
            // the whole file is whole lines except possibly the last
            byte[] all = Files.readAllBytes(f.toPath());
            int lastNl = -1;
            for (int i = all.length - 1; i >= 0; i--) if (all[i] == '\n') { lastNl = i; break; }
            check(lastNl > 0, "the file has whole lines");
        }
        rm(d);

        // ---- the rate really written against the rate asked for (a clean run in real time)
        File d2 = tmp();
        FlightLogger lg = new FlightLogger(d2, REAL, META);
        lg.configure(true, 3, null, 3);                   // 10 rows a second
        Map<String, String> texts = new HashMap<String, String>();
        long t0 = System.nanoTime();
        for (int i = 0; i < 100; i++) { lg.update((System.nanoTime() - t0) / 1_000_000L, true, nums(i), texts); Thread.sleep(50); }
        lg.close();
        List<File> f2 = LogStore.files(d2);
        check(f2.size() == 1, "a clean run: one file");
        if (f2.size() == 1) {
            LogStore.Entry e = LogStore.summary(f2.get(0));
            check(e.clean, "a clean run ends with its end line");
            check(e.rows >= 45 && e.rows <= 55, "5 s at 10 rows a second gave " + e.rows + " rows");
            check(e.dropped == 0, "no row was dropped");
            check(Math.abs(e.actualRateHz - 10.0) < 1.5, "the end line says the rate was " + e.actualRateHz + " rows a second");
        }
        rm(d2);

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
