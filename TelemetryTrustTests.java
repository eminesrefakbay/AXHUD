// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tests of how far the telemetry can be trusted: frames whose CRC and layout were computed by an independent program (not by the parser under
 * test), values that cannot be true, the age of each group after its values have expired, and the default warnings that use the ages.
 */
public class TelemetryTrustTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }

    static byte[] hex(String s) {
        String[] p = s.trim().split("\\s+");
        byte[] b = new byte[p.length];
        for (int i = 0; i < p.length; i++) b[i] = (byte) Integer.parseInt(p[i], 16);
        return b;
    }

    // frames built and checked with a separate CRC-8 (polynomial 0xD5) implementation
    static final byte[] BAT_OK = hex("C8 0A 08 00 FC 00 69 00 01 2C 57 88");              // 25.2 V, 10.5 A, 300 mAh, 87 %
    static final byte[] LINK_OK = hex("EE 0C 14 37 3C 61 08 00 02 03 32 63 09 CD");        // rssi -55 / -60, lq 97, tx 100 mW, down lq 99
    static final byte[] GPS_OK = hex("C8 11 02 15 F1 1E 3A 14 A1 6C BA 04 1A 69 78 04 63 0E E3");  // 36.812345 34.612345, 105 km/h, 270 deg, 123 m, 14 sats
    static final byte[] ATT_OK = hex("C8 08 1E 03 E8 F8 30 3A 98 B7");
    static final byte[] LINK_LQ180 = hex("EE 0C 14 37 3C B4 08 00 02 03 32 63 09 FA");     // uplink quality 180 percent: impossible
    static final byte[] GPS_NOFIX = hex("C8 11 02 00 00 00 00 00 00 00 00 00 00 00 00 03 E8 00 07");   // 0,0 and no satellites
    static final byte[] GPS_LAT200 = hex("C8 11 02 77 35 94 00 14 A1 6C BA 00 00 00 00 03 E8 09 78");  // latitude 200 degrees
    static final byte[] BAT_NEG = hex("C8 0A 08 FF FB FF FF 00 00 00 C8 D5");             // negative volts and amps, 200 percent

    static Map<String, Double> parse(CrsfParser p, byte[] f) {
        Map<String, Double> n = new HashMap<String, Double>();
        p.feed(f, n, new HashMap<String, String>());
        return n;
    }

    static String read(String f) throws Exception { return new String(Files.readAllBytes(new File(f).toPath()), "UTF-8"); }

    public static void main(String[] args) throws Exception {
        // ---------- known-good frames from an independent encoder ----------
        CrsfParser p = new CrsfParser();
        Map<String, Double> b = parse(p, BAT_OK);
        check(b.get("vbat") == 25.2 && b.get("curr") == 10.5 && b.get("capa") == 300 && b.get("batpct") == 87, "a battery frame from the independent encoder is read exactly");
        Map<String, Double> l = parse(p, LINK_OK);
        check(l.get("up_rssi1") == -55 && l.get("up_rssi2") == -60 && l.get("up_lq") == 97 && l.get("tx_power") == 100 && l.get("dn_lq") == 99, "a link statistics frame is read exactly");
        Map<String, Double> g = parse(p, GPS_OK);
        check(Math.abs(g.get("gps_lat") - 36.812345) < 1e-9 && Math.abs(g.get("gps_lon") - 34.612345) < 1e-9 && g.get("gps_speed") == 105.0
            && g.get("gps_heading") == 270.0 && g.get("gps_alt") == 123 && g.get("sats") == 14, "a GPS frame is read exactly");
        Map<String, Double> a = parse(p, ATT_OK);
        check(Math.abs(a.get("pitch") - Math.toDegrees(0.1)) < 1e-9 && Math.abs(a.get("roll") - Math.toDegrees(-0.2)) < 1e-9, "an attitude frame is read exactly");
        check(p.framesOk == 4 && p.framesBadCrc == 0 && p.fieldsInvalid == 0 && p.framesImplausible == 0, "good frames leave the counters of bad frames at zero");
        check(p.framesOddAddress == 0, "the addresses 0xC8 and 0xEE are in the list");

        // ---------- the CRC is really checked, a bit at a time ----------
        int detected = 0, total = 0;
        for (int i = 2; i < BAT_OK.length; i++) {
            for (int bit = 0; bit < 8; bit++) {
                byte[] bad = BAT_OK.clone();
                bad[i] ^= (byte) (1 << bit);
                CrsfParser q = new CrsfParser();
                total++;
                if (!q.feed(bad, new HashMap<String, Double>(), new HashMap<String, String>()) && q.framesBadCrc == 1) detected++;
            }
        }
        check(detected == total && total == 80, "every single flipped bit in type, payload or CRC is caught (" + detected + " of " + total + ")");

        // ---------- malformed frames ----------
        CrsfParser m = new CrsfParser();
        Map<String, Double> none = new HashMap<String, Double>();
        Map<String, String> noneT = new HashMap<String, String>();
        check(!m.feed(null, none, noneT) && !m.feed(new byte[0], none, noneT) && !m.feed(new byte[]{(byte) 0xC8, 5}, none, noneT), "null, empty and too short frames are ignored");
        byte[] truncated = java.util.Arrays.copyOf(BAT_OK, BAT_OK.length - 3);
        check(!m.feed(truncated, none, noneT), "a truncated frame is ignored");
        byte[] zeroLen = BAT_OK.clone();
        zeroLen[1] = 0;
        check(!m.feed(zeroLen, none, noneT), "a length of zero is ignored");
        byte[] hugeLen = new byte[80];
        hugeLen[0] = (byte) 0xC8;
        hugeLen[1] = 70;
        hugeLen[2] = 0x08;
        check(!m.feed(hugeLen, none, noneT) && m.framesBadCrc == 0 && m.framesIgnored >= 4, "a length above 62 is ignored before the CRC");
        check(none.isEmpty() && noneT.isEmpty(), "nothing was stored by any malformed frame");
        byte[] oddAddr = CrsfParser.makeFrame(0x55, CrsfParser.TYPE_ATTITUDE, new byte[]{0, 10, 0, 20, 0, 30});
        Map<String, Double> oa = new HashMap<String, Double>();
        check(m.feed(oddAddr, oa, noneT) && !oa.isEmpty() && m.framesOddAddress == 1, "an unlisted address is counted, and the frame is still read");
        check(CrsfParser.knownAddress(0xC8) && CrsfParser.knownAddress(0xEE) && CrsfParser.knownAddress(0xEA) && !CrsfParser.knownAddress(0x55), "the address list");

        // ---------- values that cannot be true ----------
        CrsfParser q = new CrsfParser();
        Map<String, Double> lq = parse(q, LINK_LQ180);
        check(!lq.containsKey("up_lq") && lq.get("up_rssi1") == -55 && lq.get("dn_lq") == 99 && q.fieldsInvalid == 1, "a link quality of 180 percent is dropped and the rest of the frame stays");
        Map<String, Double> nf = parse(q, GPS_NOFIX);
        check(!nf.containsKey("gps_lat") && !nf.containsKey("gps_lon") && nf.get("sats") == 0.0, "0,0 without a fix is unavailable, not a position; the zero satellites stay");
        Map<String, Double> bad = parse(q, GPS_LAT200);
        check(!bad.containsKey("gps_lat") && !bad.containsKey("gps_lon") && bad.get("sats") == 9.0, "a latitude of 200 degrees is dropped");
        CrsfParser r = new CrsfParser();
        Map<String, Double> bn = parse(r, BAT_NEG);
        check(bn.isEmpty() && r.framesImplausible == 1 && r.framesOk == 0, "a frame of only impossible values stores nothing and is not counted as good");
        check(r.fieldsInvalid >= 3, "the dropped values are counted (" + r.fieldsInvalid + ")");

        // ---------- ages, and the difference between zero, unavailable and old ----------
        CrsfState cs = new CrsfState();
        check(cs.ages(0).isEmpty(), "before any frame there is no age at all (an aircraft with no GPS must not say 'no GPS data')");
        cs.feed(BAT_OK, 1000);
        cs.feed(GPS_OK, 1000);
        cs.feed(LINK_OK, 1000);
        Map<String, Double> ages = cs.ages(1500);
        check(ages.get("bat_age") == 0.5 && ages.get("gps_age") == 0.5 && ages.get("link_age") == 0.5 && !ages.containsKey("att_age") && !ages.containsKey("fm_age"), "ages of the groups that arrived; none for the others");
        for (long t = 2000; t <= 9000; t += 1000) { cs.feed(LINK_OK, t); cs.expire(t, 5000); }
        check(!cs.numbers().containsKey("vbat") && !cs.numbers().containsKey("gps_lat"), "battery and GPS values expired after 5 s");
        Map<String, Double> later = cs.ages(9000);
        check(later.get("bat_age") == 8.0 && later.get("gps_age") == 8.0 && later.get("link_age") == 0.0, "after the values expire the age keeps growing, so a rule can say the data was lost");
        cs.feed(BAT_OK, 9500);
        check(cs.ages(9500).get("bat_age") == 0.0 && cs.numbers().containsKey("vbat"), "a returning frame resets its age");
        cs.feed(LINK_LQ180, 9600);
        cs.feed(BAT_NEG, 9700);
        check(cs.ages(9700).get("bat_age") == 0.2, "a frame of impossible values does not make its group look fresh");
        check(cs.ages(9999999).get("bat_age") == 999.0, "the age is capped at 999 seconds");
        check(cs.framesImplausible() == 1 && cs.fieldsInvalid() >= 3 && cs.framesOddAddress() == 0, "the counters are passed on");

        // ---------- the default warnings and spoken rules use the ages ----------
        for (String lang : new String[]{"en", "tr", "de", "zh"}) {
            String w = read("app/src/main/assets/i18n/warnings." + lang + ".txt");
            String s = read("app/src/main/assets/i18n/rules." + lang + ".txt");
            check(RuleParser.parse(w).errors.isEmpty() && RuleParser.parse(s).errors.isEmpty(), lang + ": the default warnings and rules still parse");
            check(w.contains("bat_age > 5 and ch5 >= 1950 ->") && w.contains("gps_age > 5 and ch5 >= 1950 ->"), lang + ": a warning for lost battery and GPS data");
            check(s.contains("bat_age > 5 and ch5 >= 1950 ->") && s.contains("gps_age > 5 and ch5 >= 1950 ->"), lang + ": a spoken rule for lost battery and GPS data");
        }
        RuleParser.Result pr = RuleParser.parse("hold = 0\nvar_hysteresis = 0\nbat_age > 5 and ch5 >= 1950 -> !NO BATTERY DATA");
        final List<Boolean> events = new ArrayList<Boolean>();
        RuleEngine eng = new RuleEngine(pr, null, new RuleEngine.StateListener() {
            @Override public void changed(int index, Rule rule, boolean active) { events.add(active); }
        });
        Map<String, Double> v = new HashMap<String, Double>();
        v.put("ch5", 2000.0);
        eng.update(v, 0);                                                     // armed, no battery frame ever: the rule cannot be judged
        check(events.isEmpty(), "armed with no battery frame ever seen: no false alarm");
        v.put("bat_age", 0.4);
        eng.update(v, 100);
        check(events.size() == 1 && !events.get(0), "battery data arriving: the warning is off");
        v.put("bat_age", 6.0);
        eng.update(v, 200);
        check(events.size() == 2 && events.get(1), "battery data older than 5 s while armed: the warning comes on");
        v.put("ch5", 1000.0);
        eng.update(v, 300);
        check(events.size() == 3 && !events.get(2), "disarmed: the warning goes off");

        // a later frame with one impossible field must not leave the earlier frame's value standing next to a fresh timestamp
        CrsfState st = new CrsfState();
        st.feed(GPS_OK, 1000);
        check(st.numbers().containsKey("gps_lat") && st.numbers().get("sats") == 14.0, "state: a good GPS frame gives the position and 14 satellites");
        st.feed(GPS_LAT200, 2000);
        check(!st.numbers().containsKey("gps_lat") && !st.numbers().containsKey("gps_lon"), "state: a GPS frame with an impossible latitude removes the old position");
        check(st.numbers().get("sats") == 9.0, "state: the valid satellite count of that frame is kept");
        st.feed(LINK_OK, 2000);
        st.feed(LINK_LQ180, 3000);
        check(!st.numbers().containsKey("up_lq") && st.numbers().get("dn_lq") == 99.0, "state: a link frame with an impossible uplink quality removes the old one and keeps the valid downlink quality");
        st.feed(BAT_OK, 3000);
        st.feed(BAT_NEG, 4000);
        check(!st.numbers().containsKey("vbat") || st.numbers().get("vbat") >= 0, "state: no negative volts reach the state");
        check(st.ages(4500).get("bat_age") == 1.5, "state: a battery frame rejected whole does not refresh the age");

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
