// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

/**
 * The state of the radio link as one word: STOPPED (the SDK is not running), STARTING (running, the radio's configuration is not loaded yet),
 * CONNECTED, TELEMETRY_LOST (the SDK says telemetry is gone, or the link statistics stopped arriving) and RECOVERING (telemetry is back but has
 * not been steady for a second yet). It only describes; nothing is switched off by it. A loss counts after a second and a return after a second,
 * so one dropped frame does not flip it. Plain Java, so it is tested on a PC.
 */
public final class LinkState {
    public enum State { STOPPED, STARTING, CONNECTED, TELEMETRY_LOST, RECOVERING }

    public static final long LOST_AFTER_MS = 1000;
    public static final long BACK_AFTER_MS = 1000;
    /** Link statistics come from the radio's own module several times a second; this long without one means the link to the module is broken. */
    public static final double LINK_STALE_S = 3.0;

    private State state = State.STOPPED;
    private boolean configured;
    private long badSince = -1, goodSince = -1;

    public synchronized State state() { return state; }

    /** The number the rules see as link_state: 0 stopped, 1 starting, 2 connected, 3 telemetry lost, 4 recovering. */
    public synchronized int code() { return state.ordinal(); }

    public static String label(State s) {
        switch (s) {
            case STOPPED: return "STOPPED";
            case STARTING: return "STARTING";
            case CONNECTED: return "CONNECTED";
            case TELEMETRY_LOST: return "TELEMETRY LOST";
            default: return "RECOVERING";
        }
    }

    public synchronized void reset() {
        state = State.STOPPED;
        configured = false;
        badSince = goodSince = -1;
    }

    /**
     * @param started   the SDK is running
     * @param cfgReady  the radio's configuration has been loaded
     * @param tlm       the SDK's "telemetry present" flag (1 or 0), or null if unknown
     * @param linkAgeS  seconds since the last link statistics frame, or null if none has arrived yet
     * @return the state after this reading
     */
    public synchronized State update(long nowMs, boolean started, boolean cfgReady, Double tlm, Double linkAgeS) {
        if (!started) {
            reset();
            return state;
        }
        if (state == State.STOPPED) state = State.STARTING;
        if (cfgReady) configured = true;
        if (!configured) return state;                          // still starting: the radio has not answered yet

        boolean bad = (tlm != null && tlm < 0.5) || (linkAgeS != null && linkAgeS > LINK_STALE_S);
        if (bad) {
            goodSince = -1;
            if (badSince < 0) badSince = nowMs;
            if (nowMs - badSince >= LOST_AFTER_MS) state = State.TELEMETRY_LOST;
            return state;
        }
        badSince = -1;
        switch (state) {
            case STARTING:
                state = State.CONNECTED;
                break;
            case TELEMETRY_LOST:
                state = State.RECOVERING;
                goodSince = nowMs;
                break;
            case RECOVERING:
                if (goodSince < 0) goodSince = nowMs;           // a dip restarted the second
                else if (nowMs - goodSince >= BACK_AFTER_MS) { state = State.CONNECTED; goodSince = -1; }
                break;
            default:
                break;
        }
        return state;
    }
}
