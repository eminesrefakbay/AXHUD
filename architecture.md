# How the data flows

[Back to the README](../README.md) · For people who want to read or change the code.

```
radio (AX12) --serial--> RadioMaster SDK (native, Qt) --callback--> bridge_core (queue of the latest 128 CRSF frames)
                                                                          |
                              RadioLink.poll() every 50 ms (reads the snapshot and pops up to 60 frames)
                                                                          |
                    CrsfParser (length, CRC, range checks) --> CrsfState (values and the time of each frame group)
                                                                          |
                           numbers / texts ("variables": channels, vbat, gps_*, link_age, link_state ...)
                                 |                |                  |                 |
                          RuleEngine       WarningModel         screens/cards     FlightLogger
                       (spoken rules)   (on-screen warnings)                      (CSV, from arm to disarm)
```

* **Native side** (`app/src/main/cpp`). `bridge_core.cpp` is plain C++ with no Android types, so it is tested on a PC with a fake SDK
  (`app/src/test/cpp/bridge_core_test.cpp`). `ax12bridge_jni.cpp` is only the JNI glue; it never calls Java from a native thread. `serial_lock_patch.cpp`
  is the optional [serial lock workaround](troubleshooting.md#serial-lock-workaround). Only one `start()` can run at a time; a second one is refused.
* **Start and stop.** `start()` and `stop()` may come from different threads. A `stop()` that arrives while a start is still working
  (the SDK can take about 12 s to start) makes that start undo itself and return 5; a `start()` that arrives while a stop is still shutting
  the SDK down waits for it. Every JNI entry point checks its arguments, returns a code instead of throwing, and calls no Java from a native thread.
* **`RadioLink`** turns the SDK snapshot (channels, link quality, `tlm`, `lost`) and the CRSF frames into one set of variables, and tells the
  [link state](troubleshooting.md#is-the-telemetry-old-missing-or-wrong). Time comes from the monotonic clock of the app, never from the wall clock.
* **`CrsfParser`** accepts a frame only with a good CRC and a length of at most 62; impossible values are dropped and counted. **`CrsfState`** keeps the
  last values and the time each kind of frame arrived, drops values older than 5 s and reports their age.
* **A missing variable is not 0.** A rule that needs a variable that is not there counts as off, and a card shows a dash.
* **`RuleEngine`** (speech) and **`WarningModel`** (on-screen text) read the same variables with the same rule syntax, see [Rules](rules.md).
* **`FlightLogger`** writes from arming to disarming on its own thread, so a slow SD card costs rows, not frames; the lost rows are counted in the
  last line of the log, see [Reading a flight log](flight-logs-and-replay.md#reading-a-flight-log).
* **Texts.** Every user-visible text goes through `I18n`; see [TRANSLATING.md](../TRANSLATING.md).
