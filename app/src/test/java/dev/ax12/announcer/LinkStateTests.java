// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import dev.ax12.announcer.LinkState.State;

/** Tests of the link state: the order of the states, the one-second debounce, and a start, a loss and a recovery. */
public class LinkStateTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }

    public static void main(String[] args) {
        LinkState s = new LinkState();
        check(s.state() == State.STOPPED && s.code() == 0, "a new state is STOPPED");
        check(s.update(0, false, false, null, null) == State.STOPPED, "not started stays STOPPED");
        check(s.update(100, true, false, 0.0, null) == State.STARTING && s.code() == 1, "started without the radio's configuration: STARTING, even with telemetry reported lost");
        check(s.update(15000, true, false, 0.0, null) == State.STARTING, "STARTING does not turn into a loss, however long the radio takes to answer");
        check(s.update(15100, true, true, 1.0, 0.2) == State.CONNECTED && s.code() == 2, "configuration loaded and telemetry present: CONNECTED");

        // one dropped reading does not flip it
        check(s.update(16000, true, true, 0.0, 0.2) == State.CONNECTED, "telemetry lost for an instant: still CONNECTED");
        check(s.update(16500, true, true, 1.0, 0.2) == State.CONNECTED, "and back: no change");
        // a real loss
        s.update(20000, true, true, 0.0, 0.2);
        check(s.update(20999, true, true, 0.0, 0.2) == State.CONNECTED, "just under a second of loss: CONNECTED");
        check(s.update(21000, true, true, 0.0, 0.2) == State.TELEMETRY_LOST && s.code() == 3, "a second of loss: TELEMETRY_LOST");
        // recovery
        check(s.update(25000, true, true, 1.0, 0.2) == State.RECOVERING && s.code() == 4, "telemetry back: RECOVERING");
        check(s.update(25500, true, true, 0.0, 0.2) == State.RECOVERING, "a dip while recovering does not leave RECOVERING at once");
        check(s.update(25600, true, true, 1.0, 0.2) == State.RECOVERING, "back again: the second starts over");
        check(s.update(26599, true, true, 1.0, 0.2) == State.RECOVERING, "just under a second of good telemetry: RECOVERING");
        check(s.update(26600, true, true, 1.0, 0.2) == State.CONNECTED, "a steady second: CONNECTED");

        // the link statistics going silent counts as a loss even if the SDK still says telemetry is present
        s.update(30000, true, true, 1.0, 3.5);
        check(s.update(31000, true, true, 1.0, 4.5) == State.TELEMETRY_LOST, "link statistics older than 3 s for a second: TELEMETRY_LOST");
        check(s.update(31100, true, true, 1.0, null) == State.RECOVERING, "no age given and telemetry flagged present: not judged bad");

        // a recovery that fails again
        s.update(32000, true, true, 0.0, 0.1);
        check(s.update(33000, true, true, 0.0, 0.1) == State.TELEMETRY_LOST, "lost again while RECOVERING: TELEMETRY_LOST");

        // stopping
        check(s.update(40000, false, true, 1.0, 0.1) == State.STOPPED, "stopping the SDK: STOPPED");
        check(s.update(40100, true, false, 1.0, 0.1) == State.STARTING, "starting again begins with STARTING, not the old state");
        s.update(40200, true, true, 1.0, 0.1);
        s.reset();
        check(s.state() == State.STOPPED, "reset");
        // a start where the aircraft is off: configured, telemetry never present
        LinkState b = new LinkState();
        b.update(0, true, true, 0.0, null);
        check(b.update(1000, true, true, 0.0, null) == State.TELEMETRY_LOST, "configured with no telemetry from the start: TELEMETRY_LOST after a second");
        check(LinkState.label(State.TELEMETRY_LOST).equals("TELEMETRY LOST") && LinkState.label(State.CONNECTED).equals("CONNECTED"), "labels");

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
