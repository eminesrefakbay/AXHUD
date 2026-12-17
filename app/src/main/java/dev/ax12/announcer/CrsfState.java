// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Newest CRSF telemetry values, each group expiring on its own clock.
 *
 * Why per group: the radio's own transmitter module keeps sending link statistics even when the
 * aircraft is off, while battery, flight mode and GPS come from the aircraft. With one shared clock
 * the last flight mode ("RTH") would stay alive forever. Here a group is dropped when ITS frames
 * stop arriving for maxAgeMs, so a rule never acts on a stale reading.
 */
public final class CrsfState {

    private final CrsfParser parser = new CrsfParser();
    private final Map<String, Double> nums = new HashMap<String, Double>();
    private final Map<String, String> texts = new HashMap<String, String>();
    private final Map<Integer, Long> lastSeen = new HashMap<Integer, Long>();
    /** When each group last arrived. Unlike lastSeen this is never cleared, so the age keeps growing after the values expire. */
    private final Map<Integer, Long> lastEver = new HashMap<Integer, Long>();
    private final Map<Integer, Set<String>> keysByType = new HashMap<Integer, Set<String>>();

    /**
     * Takes one CRSF frame, or several frames one after the other in the same buffer (a serial read can end in the middle of the next
     * frame's neighbour). Anything after the last whole frame that is not a frame (padding, a cut-off frame) is left alone.
     * @return true if at least one frame was understood
     */
    public boolean feed(byte[] frame, long nowMs) {
        boolean any = feedOne(frame, nowMs);
        if (frame == null || frame.length < 4) return any;
        int len = frame[1] & 0xFF;
        if (len < 2 || len > CrsfParser.MAX_LEN || !any) return any;     // only after a good first frame is its length trusted
        int off = len + 2;
        while (frame.length - off >= 4) {
            int l = frame[off + 1] & 0xFF;
            if (l < 2 || l > CrsfParser.MAX_LEN || off + l + 2 > frame.length) break;
            any |= feedOne(java.util.Arrays.copyOfRange(frame, off, off + l + 2), nowMs);
            off += l + 2;
        }
        return any;
    }

    private boolean feedOne(byte[] frame, long nowMs) {
        Map<String, Double> n = new HashMap<String, Double>();
        Map<String, String> t = new HashMap<String, String>();
        if (!parser.feed(frame, n, t)) return false;
        int type = frame[2] & 0xFF;
        Set<String> keys = keysByType.get(type);
        if (keys == null) {
            keys = new HashSet<String>();
            keysByType.put(type, keys);
        }
        // A frame replaces everything its kind said before: a field the parser dropped as impossible must not
        // leave the previous frame's value standing next to a fresh timestamp.
        for (String k : keys) {
            nums.remove(k);
            texts.remove(k);
        }
        nums.putAll(n);
        texts.putAll(t);
        keys.addAll(n.keySet());
        keys.addAll(t.keySet());
        lastSeen.put(type, nowMs);
        lastEver.put(type, nowMs);
        return true;
    }

    /** Remove every group whose frames have not arrived for maxAgeMs. */
    public void expire(long nowMs, long maxAgeMs) {
        for (Map.Entry<Integer, Long> e : new HashMap<Integer, Long>(lastSeen).entrySet()) {
            if (nowMs - e.getValue() > maxAgeMs) {
                Set<String> keys = keysByType.get(e.getKey());
                if (keys != null) {
                    for (String k : keys) {
                        nums.remove(k);
                        texts.remove(k);
                    }
                }
                lastSeen.remove(e.getKey());
            }
        }
    }

    /** The age shown for a group that has never arrived is not given at all; a very old group is capped at this many seconds. */
    public static final double MAX_AGE_S = 999.0;

    /**
     * Seconds since each group last arrived: link_age (link statistics), bat_age (battery), gps_age (GPS), att_age (attitude) and fm_age (flight
     * mode). A group that has not arrived once in this run has no age: an aircraft without GPS must not show "no GPS data". After the values
     * expire the age keeps growing, so a rule such as  bat_age > 5 and ch5 >= 1950  can say that the data was lost.
     */
    public Map<String, Double> ages(long nowMs) {
        Map<String, Double> m = new HashMap<String, Double>();
        putAge(m, "link_age", CrsfParser.TYPE_LINK_STATS, nowMs);
        putAge(m, "bat_age", CrsfParser.TYPE_BATTERY, nowMs);
        putAge(m, "gps_age", CrsfParser.TYPE_GPS, nowMs);
        putAge(m, "att_age", CrsfParser.TYPE_ATTITUDE, nowMs);
        putAge(m, "fm_age", CrsfParser.TYPE_FLIGHT_MODE, nowMs);
        return m;
    }

    private void putAge(Map<String, Double> m, String name, int type, long nowMs) {
        Long at = lastEver.get(type);
        if (at == null) return;
        m.put(name, Math.min(MAX_AGE_S, Math.max(0, nowMs - at) / 1000.0));
    }

    public Map<String, Double> numbers() { return nums; }
    public Map<String, String> texts() { return texts; }
    public int framesOk() { return parser.framesOk; }
    public int framesBadCrc() { return parser.framesBadCrc; }
    public int framesIgnored() { return parser.framesIgnored; }
    public int framesImplausible() { return parser.framesImplausible; }
    public int fieldsInvalid() { return parser.fieldsInvalid; }
    public int framesOddAddress() { return parser.framesOddAddress; }
}
