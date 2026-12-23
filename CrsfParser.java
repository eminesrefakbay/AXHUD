// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.Map;

/**
 * Reads CRSF telemetry frames from the receiver (battery, link quality, flight mode, GPS, attitude).
 * A frame is  [address][length][type][payload ...][crc8]   where length counts type + payload + crc.
 * Plain Java, no Android classes, so it is unit tested on a PC.
 */
public final class CrsfParser {

    /**
     * A signal strength byte as dBm. The CRSF specification sends the magnitude (55 means -55 dBm), but the AX12's own module sends the signed
     * byte (201 means -55 dBm). A magnitude never exceeds 128, so a bigger value is a signed byte.
     */
    public static double rssiDbm(byte b) {
        int v = b & 0xFF;
        return v > 128 ? v - 256 : -v;
    }

    public static final int TYPE_GPS = 0x02;
    public static final int TYPE_VARIO = 0x07;
    public static final int TYPE_BATTERY = 0x08;
    public static final int TYPE_LINK_STATS = 0x14;
    public static final int TYPE_ATTITUDE = 0x1E;
    public static final int TYPE_FLIGHT_MODE = 0x21;

    /** TX power index in the link-statistics frame, in milliwatts. */
    private static final int[] TX_POWER_MW = {0, 10, 25, 100, 500, 1000, 2000, 250, 50};

    public int framesOk = 0;
    public int framesBadCrc = 0;
    public int framesIgnored = 0;
    /** Frames whose every value was out of range, so nothing was stored (they do not count as fresh data). */
    public int framesImplausible = 0;
    /** Single values dropped because they were out of range (the rest of their frame was kept). */
    public int fieldsInvalid = 0;
    /** Frames from an address the CRSF specification does not list. Only counted: the frame is still read. */
    public int framesOddAddress = 0;

    /** The longest frame the CRSF specification allows is 64 bytes: address, length, and the length byte counts at most 62. */
    public static final int MAX_LEN = 62;

    private static final int[] KNOWN_ADDRESSES = {0x00, 0x80, 0x8E, 0xC0, 0xC2, 0xC8, 0xCA, 0xCC, 0xCE, 0xEA, 0xEB, 0xEC, 0xEE};

    /** True for the device addresses of the CRSF specification (broadcast, flight controller, receiver, transmitter ...). */
    public static boolean knownAddress(int a) {
        for (int k : KNOWN_ADDRESSES) if (k == a) return true;
        return false;
    }

    /** CRC-8, polynomial 0xD5, over the given bytes. */
    public static int crc8(byte[] data, int off, int len) {
        int crc = 0;
        for (int i = off; i < off + len; i++) {
            crc ^= (data[i] & 0xFF);
            for (int b = 0; b < 8; b++) {
                crc = ((crc & 0x80) != 0) ? ((crc << 1) ^ 0xD5) & 0xFF : (crc << 1) & 0xFF;
            }
        }
        return crc;
    }

    /** Build a frame (used by the tests, and handy for a replay tool). */
    public static byte[] makeFrame(int address, int type, byte[] payload) {
        byte[] f = new byte[payload.length + 4];
        f[0] = (byte) address;
        f[1] = (byte) (payload.length + 2);
        f[2] = (byte) type;
        System.arraycopy(payload, 0, f, 3, payload.length);
        f[f.length - 1] = (byte) crc8(f, 2, payload.length + 1);
        return f;
    }

    /**
     * Parse one frame and store its values.
     * @return true if the frame was understood and stored
     */
    public boolean feed(byte[] f, Map<String, Double> num, Map<String, String> txt) {
        if (f == null || f.length < 4) { framesIgnored++; return false; }
        int len = f[1] & 0xFF;
        if (len < 2 || len > MAX_LEN || f.length < len + 2) { framesIgnored++; return false; }
        int type = f[2] & 0xFF;
        int payloadLen = len - 2;
        int expectedCrc = f[len + 1] & 0xFF;
        if (crc8(f, 2, len - 1) != expectedCrc) { framesBadCrc++; return false; }
        if (!knownAddress(f[0] & 0xFF)) framesOddAddress++;
        int p = 3;   // payload start
        Map<String, Double> outNum = num;                 // the caller's maps are filled only when the frame passes the checks below
        Map<String, String> outTxt = txt;
        num = new java.util.HashMap<String, Double>();
        txt = new java.util.HashMap<String, String>();
        boolean used = true;
        switch (type) {
            case TYPE_BATTERY:
                if (payloadLen < 8) { used = false; break; }
                num.put("vbat", be16(f, p) / 10.0);
                num.put("curr", be16(f, p + 2) / 10.0);
                num.put("capa", (double) (((f[p + 4] & 0xFF) << 16) | ((f[p + 5] & 0xFF) << 8) | (f[p + 6] & 0xFF)));
                num.put("batpct", (double) (f[p + 7] & 0xFF));
                break;
            case TYPE_LINK_STATS:
                if (payloadLen < 10) { used = false; break; }
                num.put("up_rssi1", rssiDbm(f[p]));
                num.put("up_rssi2", rssiDbm(f[p + 1]));
                num.put("up_lq", (double) (f[p + 2] & 0xFF));
                num.put("up_snr", (double) f[p + 3]);
                num.put("rf_mode", (double) (f[p + 5] & 0xFF));
                int tp = f[p + 6] & 0xFF;
                num.put("tx_power", (double) (tp < TX_POWER_MW.length ? TX_POWER_MW[tp] : -1));
                num.put("dn_rssi", rssiDbm(f[p + 7]));
                num.put("dn_lq", (double) (f[p + 8] & 0xFF));
                num.put("dn_snr", (double) f[p + 9]);
                break;
            case TYPE_FLIGHT_MODE: {
                int end = p;
                while (end < p + payloadLen && f[end] != 0) end++;
                txt.put("fm", new String(f, p, end - p, java.nio.charset.StandardCharsets.US_ASCII));
                break;
            }
            case TYPE_GPS:
                if (payloadLen < 15) { used = false; break; }
                num.put("gps_lat", be32(f, p) / 1e7);
                num.put("gps_lon", be32(f, p + 4) / 1e7);
                num.put("gps_speed", (be16(f, p + 8) & 0xFFFF) / 10.0);      // km/h
                num.put("gps_heading", (be16(f, p + 10) & 0xFFFF) / 100.0);  // degrees
                num.put("gps_alt", (double) ((be16(f, p + 12) & 0xFFFF) - 1000));  // metres
                num.put("sats", (double) (f[p + 14] & 0xFF));
                break;
            case TYPE_ATTITUDE:
                if (payloadLen < 6) { used = false; break; }
                num.put("pitch", Math.toDegrees(be16(f, p) / 10000.0));
                num.put("roll", Math.toDegrees(be16(f, p + 2) / 10000.0));
                num.put("yaw", Math.toDegrees(be16(f, p + 4) / 10000.0));
                break;
            case TYPE_VARIO:
                if (payloadLen < 2) { used = false; break; }
                num.put("vspeed", be16(f, p) / 100.0);                          // m/s
                break;
            default:
                used = false;
        }
        if (used) {
            sanitize(num, txt);
            if (!mainValueKept(type, num, txt)) { framesImplausible++; return false; }
            outNum.putAll(num);
            outTxt.putAll(txt);
            framesOk++;
        } else {
            framesIgnored++;
        }
        return used;
    }

    /**
     * Removes the values that cannot be true (a link quality of 180 percent, a latitude of 200 degrees, the 0,0 a GPS reports without a fix), one by
     * one, and counts them. A removed value is "unavailable" for the rules and the HUD, which is not the same as a real zero; the other values of the
     * frame stay.
     */
    private void sanitize(Map<String, Double> num, Map<String, String> txt) {
        drop(num, "vbat", 0, 1000);
        drop(num, "curr", 0, 3000);
        drop(num, "batpct", 0, 100);
        drop(num, "up_lq", 0, 100);
        drop(num, "dn_lq", 0, 100);
        for (String k : new String[]{"up_rssi1", "up_rssi2", "dn_rssi"}) drop(num, k, -150, 0);
        drop(num, "tx_power", 0, 100000);
        Double lat = num.get("gps_lat"), lon = num.get("gps_lon");
        if (lat != null && lon != null && !GeoMath.validFix(lat, lon)) {
            num.remove("gps_lat");
            num.remove("gps_lon");
            fieldsInvalid += 2;
        }
        drop(num, "sats", 0, 99);
        drop(num, "gps_speed", 0, 1000);
        drop(num, "gps_heading", 0, 360);
        drop(num, "gps_alt", -500, 20000);
        drop(num, "vspeed", -300, 300);
        String fm = txt.get("fm");
        if (fm != null && fm.trim().isEmpty()) { txt.remove("fm"); fieldsInvalid++; }
    }

    /** A frame whose main value was impossible is rejected whole, so its leftovers (a capacity of zero, say) do not make the group look fresh. */
    private static boolean mainValueKept(int type, Map<String, Double> num, Map<String, String> txt) {
        switch (type) {
            case TYPE_BATTERY: return num.containsKey("vbat");
            case TYPE_LINK_STATS: return num.containsKey("up_lq") || num.containsKey("dn_lq");
            case TYPE_GPS: return num.containsKey("sats");
            case TYPE_FLIGHT_MODE: return txt.containsKey("fm");
            default: return !num.isEmpty() || !txt.isEmpty();
        }
    }

    private void drop(Map<String, Double> num, String key, double min, double max) {
        Double v = num.get(key);
        if (v != null && (v.isNaN() || v < min || v > max)) {
            num.remove(key);
            fieldsInvalid++;
        }
    }

    private static int be16(byte[] f, int i) {            // signed
        return (short) (((f[i] & 0xFF) << 8) | (f[i + 1] & 0xFF));
    }

    private static int be32(byte[] f, int i) {            // signed
        return ((f[i] & 0xFF) << 24) | ((f[i + 1] & 0xFF) << 16) | ((f[i + 2] & 0xFF) << 8) | (f[i + 3] & 0xFF);
    }
}
