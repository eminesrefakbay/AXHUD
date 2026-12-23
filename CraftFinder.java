// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.ArrayDeque;
import java.util.Map;

/**
 * The logic of the Find craft screen, kept apart from the screen so that it can be tested on a PC. Two jobs:
 * which position to show (the live one while the aircraft still sends, else the last one received in flight, else the saved note), and
 * the hot-or-cold reading of the radio link (the signal strength in dBm, smoothed, as a level from 0 to 100 and a trend: warmer, colder,
 * steady), for walking up to an aircraft that is down but still has a link.
 */
public final class CraftFinder {
    private CraftFinder() {}

    /** The signal that counts as cold (empty bar) and as hot (full bar), in dBm. */
    public static final double COLD_DBM = -105.0;
    public static final double HOT_DBM = -45.0;
    /** Two positions closer than this (metres) are the same place, and the second one is not shown. */
    public static final double SAME_PLACE_M = 5.0;

    private static double nz(Double d) { return d == null ? Double.NaN : d; }

    // ------------------------------------------------------------------ hot and cold

    /** 0 (cold) to 100 (hot) for a signal in dBm; 0 for no number. */
    public static int level(double dbm) {
        if (Double.isNaN(dbm)) return 0;
        double f = (dbm - COLD_DBM) / (HOT_DBM - COLD_DBM);
        return (int) Math.round(100.0 * Math.max(0.0, Math.min(1.0, f)));
    }

    /** The time between two beeps: 1.1 seconds when cold, 0.1 second when hot. */
    public static long beepIntervalMs(int level) {
        int l = Math.max(0, Math.min(100, level));
        return 1100L - 10L * l;
    }

    /** One word for the level, in the language of the screen. */
    public static String temperature(int level) {
        if (level < 25) return I18n.t("Cold");
        if (level < 50) return I18n.t("Cool");
        if (level < 75) return I18n.t("Warm");
        return I18n.t("Hot");
    }

    /**
     * The signal in dBm that the radio hears from the aircraft: the downlink figure when there is one (it is measured on the radio's
     * own side, which is the side you walk with), else the stronger of the two uplink antennas. NaN when the link is not good (no telemetry,
     * or an uplink quality of zero: a number that is left over from before must not look like a signal) or when there is no number.
     */
    public static double rawDbm(Map<String, Double> v) {
        if (v == null || !LinkLoss.linkGood(v)) return Double.NaN;
        Double dn = v.get("dn_rssi");
        if (dn != null && !dn.isNaN() && dn < 0 && dn > -150) return dn;
        double best = Double.NaN;
        for (String k : new String[]{"up_rssi1", "up_rssi2"}) {
            Double x = v.get(k);
            if (x == null || x.isNaN() || x >= 0 || x <= -150) continue;
            if (Double.isNaN(best) || x > best) best = x;
        }
        return best;
    }

    public enum Trend { NONE, WARMER, COLDER, STEADY }

    /** The smoothed signal and its trend over the last three seconds. Feed it every tick; it keeps a short history by itself. */
    public static final class HotCold {
        /** No new number for this long: there is no signal any more. */
        public static final long STALE_MS = 3000;
        public static final double TAU_MS = 1200.0;
        public static final long HISTORY_MS = 3200;
        public static final long MIN_SPAN_MS = 2500;
        public static final double TREND_DB = 2.0;
        private static final long KEEP_EVERY_MS = 250;

        private double smooth = Double.NaN;
        private long lastAt = -1, keptAt = -1;
        private final ArrayDeque<double[]> history = new ArrayDeque<double[]>();

        public void reset() {
            smooth = Double.NaN;
            lastAt = keptAt = -1;
            history.clear();
        }

        public void update(long nowMs, Map<String, Double> numbers) {
            double raw = rawDbm(numbers);
            if (Double.isNaN(raw)) return;                                      // staleness is judged in hasSignal
            if (Double.isNaN(smooth) || lastAt < 0 || nowMs - lastAt > STALE_MS) {
                reset();
                smooth = raw;
            } else {
                double alpha = 1.0 - Math.exp(-(double) Math.max(0, nowMs - lastAt) / TAU_MS);
                smooth += alpha * (raw - smooth);
            }
            lastAt = nowMs;
            if (keptAt < 0 || nowMs - keptAt >= KEEP_EVERY_MS) {
                history.addLast(new double[]{nowMs, smooth});
                keptAt = nowMs;
            }
            while (!history.isEmpty() && nowMs - history.peekFirst()[0] > HISTORY_MS) history.removeFirst();
        }

        public boolean hasSignal(long nowMs) { return !Double.isNaN(smooth) && lastAt >= 0 && nowMs - lastAt <= STALE_MS; }

        /** The smoothed signal in dBm, NaN without a signal. */
        public double dbm(long nowMs) { return hasSignal(nowMs) ? smooth : Double.NaN; }

        public int level(long nowMs) { return hasSignal(nowMs) ? CraftFinder.level(smooth) : 0; }

        public Trend trend(long nowMs) {
            if (!hasSignal(nowMs) || history.isEmpty()) return Trend.NONE;
            double[] ref = history.peekFirst();
            if (nowMs - ref[0] < MIN_SPAN_MS) return Trend.NONE;
            double diff = smooth - ref[1];
            if (diff >= TREND_DB) return Trend.WARMER;
            if (diff <= -TREND_DB) return Trend.COLDER;
            return Trend.STEADY;
        }
    }

    // ------------------------------------------------------------------ which position to show

    public enum Kind { LIVE, LAST_FLIGHT, SAVED }

    /** A position with where it came from. */
    public static final class Spot {
        public final Kind kind;
        public final LinkLoss.Fix fix;
        /** How old the fix is in milliseconds; -1 when it is not known (a note from an earlier session). */
        public final long ageMs;
        /** The time written in the saved note, for a SAVED position. */
        public final String savedAt;
        /** For a SAVED position: how old the fix already was when the note was written (fix_age_s of the note); -1 when the note does not say. */
        public final long ageAtSaveMs;

        Spot(Kind kind, LinkLoss.Fix fix, long ageMs, String savedAt) { this(kind, fix, ageMs, savedAt, -1); }

        Spot(Kind kind, LinkLoss.Fix fix, long ageMs, String savedAt, long ageAtSaveMs) {
            this.kind = kind;
            this.fix = fix;
            this.ageMs = ageMs;
            this.savedAt = savedAt;
            this.ageAtSaveMs = ageAtSaveMs;
        }
    }

    /** What to show: the main position, and the last one in flight when it differs from a live one. */
    public static final class Choice {
        public final Spot primary;
        public final Spot secondary;
        public final double apartM;

        Choice(Spot primary, Spot secondary, double apartM) {
            this.primary = primary;
            this.secondary = secondary;
            this.apartM = apartM;
        }
    }

    /** The position in this tick's numbers, or null: it needs a real fix and enough satellites. */
    public static LinkLoss.Fix liveFix(long nowMs, Map<String, Double> v) {
        if (v == null) return null;
        Double lat = v.get("gps_lat"), lon = v.get("gps_lon"), sats = v.get("sats");
        if (lat == null || lon == null || !GeoMath.validFix(lat, lon)) return null;
        if (sats != null && sats < LinkLoss.MIN_SATS) return null;
        return new LinkLoss.Fix(lat, lon, nz(v.get("gps_alt")), nz(v.get("height")), nz(v.get("gps_speed")), nz(v.get("gps_heading")),
            sats == null ? -1 : (int) Math.round(sats), nowMs);
    }

    /** The position in a saved note (see PositionNote), or null. */
    public static LinkLoss.Fix noteFix(String noteText) {
        if (noteText == null) return null;
        Map<String, String> m = PositionNote.parse(noteText);
        try {
            String la = m.get("lat"), lo = m.get("lon");
            if (la == null || lo == null) return null;
            double lat = Double.parseDouble(la), lon = Double.parseDouble(lo);
            if (!GeoMath.validFix(lat, lon)) return null;
            return new LinkLoss.Fix(lat, lon, num(m.get("gps_alt_m")), num(m.get("height_m")), num(m.get("speed_kmh")), num(m.get("heading_deg")),
                m.get("sats") == null ? -1 : (int) Math.round(num(m.get("sats"))), -1);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double num(String s) {
        if (s == null) return Double.NaN;
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; }
    }

    /**
     * The live position while the aircraft still sends one; else the last one received in this flight; else the saved note. When the
     * live position is shown and the last one in flight is more than a few metres away (a receiver that lies upside down drifts), that one
     * is given too, because it is where the aircraft was when it was still flying.
     */
    public static Choice choose(long nowMs, Map<String, Double> numbers, LinkLoss.Fix lastInFlight, String noteText) {
        LinkLoss.Fix live = liveFix(nowMs, numbers);
        if (live != null) {
            Spot secondary = null;
            double apart = Double.NaN;
            if (lastInFlight != null) {
                apart = GeoMath.distanceM(live.lat, live.lon, lastInFlight.lat, lastInFlight.lon);
                if (apart >= SAME_PLACE_M) secondary = new Spot(Kind.LAST_FLIGHT, lastInFlight, Math.max(0, nowMs - lastInFlight.atMs), null);
            }
            return new Choice(new Spot(Kind.LIVE, live, 0, null), secondary, apart);
        }
        if (lastInFlight != null) return new Choice(new Spot(Kind.LAST_FLIGHT, lastInFlight, Math.max(0, nowMs - lastInFlight.atMs), null), null, Double.NaN);
        LinkLoss.Fix saved = noteFix(noteText);
        if (saved != null) {
            String at = noteText == null ? null : PositionNote.parse(noteText).get("saved");
            long ageAtSave = -1;
            String ageText = noteText == null ? null : PositionNote.parse(noteText).get("fix_age_s");
            if (ageText != null) {
                try { ageAtSave = Math.max(0L, Long.parseLong(ageText.trim())) * 1000L; } catch (NumberFormatException e) { ageAtSave = -1; }
            }
            return new Choice(new Spot(Kind.SAVED, saved, -1, at, ageAtSave), null, Double.NaN);
        }
        return new Choice(null, null, Double.NaN);
    }
}
