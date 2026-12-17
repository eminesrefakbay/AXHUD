// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Edge cases of the CRSF state: valid, invalid and valid again; repeats; frames out of order; unknown types; keys shared between kinds; zeros. */
public class CrsfEdgeTests {
    static int checks = 0, failures = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }

    static byte[] frame(int addr, int type, int... payload) {
        byte[] f = new byte[payload.length + 4];
        f[0] = (byte) addr;
        f[1] = (byte) (payload.length + 2);
        f[2] = (byte) type;
        for (int i = 0; i < payload.length; i++) f[3 + i] = (byte) payload[i];
        f[f.length - 1] = (byte) CrsfParser.crc8(f, 2, f.length - 3);
        return f;
    }

    static int[] be32(int v) { return new int[] {(v >>> 24) & 255, (v >>> 16) & 255, (v >>> 8) & 255, v & 255}; }
    static int[] cat(int[]... parts) { int n = 0; for (int[] p : parts) n += p.length; int[] r = new int[n]; int i = 0; for (int[] p : parts) for (int x : p) r[i++] = x; return r; }

    static byte[] gps(double lat, double lon, int sats) {
        return frame(0xC8, 0x02, cat(be32((int) Math.round(lat * 1e7)), be32((int) Math.round(lon * 1e7)), new int[] {0, 1050, 0x6A, 0xA4, 0x04, 0x1A, sats}));
    }
    static byte[] battery(int decivolts, int deciamps, int mah, int pct) {
        return frame(0xC8, 0x08, decivolts >> 8, decivolts & 255, deciamps >> 8, deciamps & 255, (mah >> 16) & 255, (mah >> 8) & 255, mah & 255, pct);
    }
    static byte[] link(int upLq, int dnLq) {
        return frame(0xEE, 0x14, 0x37, 0x3C, upLq, 8, 0, 2, 3, 0x32, dnLq, 0x63);
    }
    static byte[] mode(String s) {
        int[] p = new int[s.length() + 1];
        for (int i = 0; i < s.length(); i++) p[i] = s.charAt(i);
        return frame(0xC8, 0x21, p);
    }
    static byte[] attitude(int p, int r, int y) { return frame(0xC8, 0x1E, p >> 8, p & 255, r >> 8, r & 255, y >> 8, y & 255); }
    static byte[] vario(int cms) { return frame(0xC8, 0x07, (cms >> 8) & 255, cms & 255); }

    public static void main(String[] args) {
        CrsfState st = new CrsfState();

        // 1. valid -> invalid -> valid
        st.feed(gps(36.8, 34.6, 14), 1000);
        check(st.numbers().get("gps_lat") != null && Math.abs(st.numbers().get("gps_lat") - 36.8) < 1e-6, "valid GPS gives the position");
        st.feed(gps(200.0, 34.6, 12), 2000);
        check(!st.numbers().containsKey("gps_lat") && st.numbers().get("sats") == 12.0, "invalid latitude: the position is gone, the satellites are the new ones");
        st.feed(gps(36.9, 34.7, 13), 3000);
        check(Math.abs(st.numbers().get("gps_lat") - 36.9) < 1e-6 && st.numbers().get("sats") == 13.0, "valid again: the new position replaces everything");

        // 2. a bad frame (impossible main value) does not refresh and does not erase
        st.feed(battery(252, 105, 300, 87), 3000);
        check(st.numbers().get("vbat") == 25.2, "battery: 25.2 V");
        check(!st.feed(battery(0xF000, 105, 300, 87), 4000), "battery frame with 6144 V is refused");
        check(st.numbers().get("vbat") == 25.2 && st.ages(4000).get("bat_age") == 1.0, "refused frame: old value stays, age keeps counting");
        st.expire(9000, 5000);
        check(!st.numbers().containsKey("vbat") && st.ages(9000).get("bat_age") == 6.0, "old value expires after 5 s, the age goes on");
        st.feed(battery(250, 100, 310, 86), 9500);
        check(st.numbers().get("vbat") == 25.0 && st.ages(9500).get("bat_age") == 0.0, "valid again after a gap: value back, age 0");

        // 3. duplicates change nothing
        Map<String, Double> before = new HashMap<String, Double>(st.numbers());
        byte[] b = battery(250, 100, 310, 86);
        for (int i = 0; i < 5; i++) st.feed(b, 9500);
        check(before.equals(st.numbers()), "the same frame five times: the same state");

        // 4. out of order: a time that goes backwards never gives a negative age or an early expiry
        st.feed(link(97, 99), 20000);
        st.feed(link(90, 95), 19000);
        check(st.ages(20000).get("link_age") == 0.5 || st.ages(20000).get("link_age") >= 0.0, "time going backwards: the age is not negative");
        st.expire(19500, 5000);
        check(st.numbers().containsKey("up_lq"), "time going backwards: nothing expires early");
        check(st.ages(10000).get("link_age") == 0.0, "an age asked for a time before the frame is 0, not negative");

        // 5. unknown and unsupported types
        CrsfState u = new CrsfState();
        check(!u.feed(frame(0xC8, 0x3A, 1, 2, 3), 1000), "unknown type 0x3A is not understood");
        check(!u.feed(frame(0xC8, 0x2D, 9, 9), 1000), "unknown type 0x2D is not understood");
        check(u.numbers().isEmpty() && u.texts().isEmpty() && u.ages(1000).isEmpty(), "unknown types leave no values and no ages");
        check(!u.feed(frame(0xC8, 0x02, 1, 2), 1000), "a GPS frame that is too short is refused");
        check(!u.feed(frame(0xC8, 0x08, 1), 1000), "a battery frame that is too short is refused");
        check(u.ages(1000).isEmpty(), "short frames give no age");
        check(!u.feed(null, 1000) && !u.feed(new byte[2], 1000), "null and tiny arrays are no crash");

        // 6. no kind refreshes another: feed every kind, then only one of them
        CrsfState s = new CrsfState();
        s.feed(gps(36.8, 34.6, 14), 1000);
        s.feed(battery(252, 105, 300, 87), 1000);
        s.feed(link(97, 99), 1000);
        s.feed(mode("ANGL"), 1000);
        s.feed(attitude(100, 200, 300), 1000);
        s.feed(vario(150), 1000);
        s.feed(battery(251, 105, 301, 86), 7000);
        s.expire(7000, 5000);
        check(s.numbers().containsKey("vbat"), "the battery that kept coming stays");
        check(!s.numbers().containsKey("gps_lat") && !s.numbers().containsKey("sats"), "GPS expires although the battery came");
        check(!s.numbers().containsKey("up_lq") && !s.texts().containsKey("fm"), "link and mode expire although the battery came");
        check(!s.numbers().containsKey("pitch") && !s.numbers().containsKey("vspeed"), "attitude and vertical speed expire although the battery came");
        Map<String, Double> ag = s.ages(7000);
        check(ag.get("bat_age") == 0.0 && ag.get("gps_age") == 6.0 && ag.get("link_age") == 6.0 && ag.get("att_age") == 6.0 && ag.get("fm_age") == 6.0,
                "the ages say the same: battery 0, the others 6 s");

        // 7. no variable name is written by two kinds of frame (the state replaces and expires by kind)
        int[] types = {0x02, 0x07, 0x08, 0x14, 0x1E, 0x21};
        byte[][] frames = {gps(36.8, 34.6, 14), vario(150), battery(252, 105, 300, 87), link(97, 99), attitude(100, 200, 300), mode("ANGL")};
        Map<String, Integer> owner = new HashMap<String, Integer>();
        boolean shared = false;
        for (int i = 0; i < types.length; i++) {
            CrsfState one = new CrsfState();
            check(one.feed(frames[i], 1000), "test frame of type 0x" + Integer.toHexString(types[i]) + " is understood");
            Set<String> keys = new HashSet<String>(one.numbers().keySet());
            keys.addAll(one.texts().keySet());
            for (String k : keys) {
                if (owner.containsKey(k)) { shared = true; System.out.println("shared key " + k); }
                owner.put(k, types[i]);
            }
        }
        check(!shared, "no variable name is written by two kinds of frame");
        check(owner.size() >= 20, "all kinds together give " + owner.size() + " variables");

        // 8. zero values
        CrsfState z = new CrsfState();
        z.feed(gps(0, 0, 0), 1000);
        check(!z.numbers().containsKey("gps_lat") && !z.numbers().containsKey("gps_lon"), "GPS 0,0 is no position");
        check(z.numbers().get("sats") != null && z.numbers().get("sats") == 0.0, "GPS 0 satellites is a real value, the GPS group is there");
        z.feed(battery(0, 0, 0, 0), 1000);
        check(z.numbers().containsKey("vbat") && z.numbers().get("vbat") == 0.0, "battery 0 V is a value (a pack just connected or a dead one), not a missing one");
        check(z.numbers().get("batpct") == 0.0 && z.numbers().get("capa") == 0.0, "0 percent and 0 mAh stay zeros");
        z.feed(link(0, 0), 1000);
        check(z.numbers().get("up_lq") == 0.0 && z.numbers().get("dn_lq") == 0.0, "link quality 0 is a value");
        check(z.ages(1000).get("gps_age") == 0.0 && z.ages(1000).get("bat_age") == 0.0 && z.ages(1000).get("link_age") == 0.0, "zero values still count as fresh frames");
        z.feed(vario(0), 1000);
        check(z.numbers().get("vspeed") == 0.0, "vertical speed 0 is a value");

        // 9. an empty flight-mode text is not a mode
        CrsfState m = new CrsfState();
        m.feed(mode("ANGL"), 1000);
        check("ANGL".equals(m.texts().get("fm")), "flight mode text");
        check(!m.feed(mode(""), 2000), "an empty mode text is refused as a whole frame");
        check("ANGL".equals(m.texts().get("fm")) && m.ages(2000).get("fm_age") == 1.0, "the old mode stays and its age keeps counting");

        // 10. the largest frame CRSF allows: 64 bytes in all, the length byte (type + payload + crc) is 62
        int[] big = new int[60];
        big[0] = 100; big[1] = 0; big[2] = 200; big[3] = 0; big[4] = 50; big[5] = 0;      // an attitude payload followed by padding
        byte[] max = frame(0xC8, 0x1E, big);
        check(max.length == 64 && (max[1] & 0xFF) == 62, "the test frame is the largest one: 64 bytes, length byte 62");
        CrsfState mx = new CrsfState();
        check(mx.feed(max, 1000) && mx.numbers().containsKey("pitch"), "a complete frame with length byte 62 is accepted");
        int[] over = new int[61];
        byte[] tooBig = frame(0xC8, 0x1E, over);
        check(tooBig.length == 65 && (tooBig[1] & 0xFF) == 63, "the test frame one byte too long: 65 bytes, length byte 63");
        CrsfParser cp = new CrsfParser();
        check(!cp.feed(tooBig, new HashMap<String, Double>(), new HashMap<String, String>()) && cp.framesIgnored == 1, "length byte 63 is refused and counted");
        byte[] cut = java.util.Arrays.copyOf(max, 63);
        check(!new CrsfParser().feed(cut, new HashMap<String, Double>(), new HashMap<String, String>()), "a frame cut one byte short of its length byte is refused");
        byte[] extra = java.util.Arrays.copyOf(max, 70);
        check(new CrsfParser().feed(extra, new HashMap<String, Double>(), new HashMap<String, String>()), "bytes after a complete frame do not matter");

        // 11. frames one after the other in the same buffer (a serial read does not stop at the end of a frame)
        byte[] fb = battery(252, 105, 300, 87), fg = gps(36.8, 34.6, 14), fl = link(97, 99), fm = mode("ANGL");
        byte[] glued = new byte[fb.length + fg.length + fl.length + fm.length];
        System.arraycopy(fb, 0, glued, 0, fb.length);
        System.arraycopy(fg, 0, glued, fb.length, fg.length);
        System.arraycopy(fl, 0, glued, fb.length + fg.length, fl.length);
        System.arraycopy(fm, 0, glued, fb.length + fg.length + fl.length, fm.length);
        CrsfState bb = new CrsfState();
        check(bb.feed(glued, 5000), "four frames in one buffer: understood");
        check(bb.numbers().get("vbat") == 25.2 && bb.numbers().containsKey("gps_lat") && bb.numbers().get("up_lq") == 97.0 && "ANGL".equals(bb.texts().get("fm")), "all four frames are used, not only the first");
        Map<String, Double> bag = bb.ages(5000);
        check(bag.get("bat_age") == 0.0 && bag.get("gps_age") == 0.0 && bag.get("link_age") == 0.0 && bag.get("fm_age") == 0.0, "and each of their groups is fresh");
        // the same frames one at a time give the same state
        CrsfState one = new CrsfState();
        one.feed(fb, 5000); one.feed(fg, 5000); one.feed(fl, 5000); one.feed(fm, 5000);
        check(one.numbers().equals(bb.numbers()) && one.texts().equals(bb.texts()), "the state is the same as with the frames one at a time");
        // a good frame, an impossible one, a good one: the middle one does not spoil its neighbours
        byte[] bad = battery(0xF000, 105, 300, 87);
        byte[] three = new byte[fg.length + bad.length + fl.length];
        System.arraycopy(fg, 0, three, 0, fg.length);
        System.arraycopy(bad, 0, three, fg.length, bad.length);
        System.arraycopy(fl, 0, three, fg.length + bad.length, fl.length);
        CrsfState tt = new CrsfState();
        tt.feed(three, 1000);
        check(tt.numbers().containsKey("gps_lat") && tt.numbers().get("up_lq") == 97.0 && !tt.numbers().containsKey("vbat"), "a frame with an impossible value between two good ones: the good ones are used, the bad one is not");
        // a frame that is cut off at the end of the buffer is left alone and not counted as a broken frame
        byte[] cutEnd = new byte[fb.length + 5];
        System.arraycopy(fb, 0, cutEnd, 0, fb.length);
        System.arraycopy(fg, 0, cutEnd, fb.length, 5);
        CrsfState ce = new CrsfState();
        check(ce.feed(cutEnd, 1000) && ce.numbers().get("vbat") == 25.2 && ce.framesIgnored() == 0, "a cut-off frame after a whole one: the whole one is used, nothing is counted");
        byte[] padded = java.util.Arrays.copyOf(fb, fb.length + 10);
        CrsfState pd = new CrsfState();
        check(pd.feed(padded, 1000) && pd.framesIgnored() == 0, "zero padding after a frame is not counted as a broken frame");
        // a bad first frame: its length cannot be trusted, so nothing after it is read
        byte[] badFirst = fb.clone();
        badFirst[badFirst.length - 1] ^= 0x55;
        byte[] bf = new byte[badFirst.length + fg.length];
        System.arraycopy(badFirst, 0, bf, 0, badFirst.length);
        System.arraycopy(fg, 0, bf, badFirst.length, fg.length);
        CrsfState bfs = new CrsfState();
        check(!bfs.feed(bf, 1000) && bfs.numbers().isEmpty() && bfs.framesBadCrc() == 1, "a first frame with a bad CRC: nothing in that buffer is used");

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
