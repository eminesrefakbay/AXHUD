# Troubleshooting, diagnostics and updates

[Back to the README](../README.md) · When the radio data does not appear, how to file a useful bug report, and how updates work.

**On this page**

- [Start-up time of the radio link](#start-up-time-of-the-radio-link)
- [Serial lock workaround](#serial-lock-workaround)
- [Try it without the radio](#try-it-without-the-radio)
- [Diagnostics and bug report](#diagnostics-and-bug-report)
- [Updates from GitHub](#updates-from-github)

## Start-up time of the radio link

**Why the sticks used to take about 12 seconds to move after the app starts, and why they now move at once.** Measured on an AX12 with the logcat of both apps: when the SDK is not told a port, its own
serial-port discovery takes a fixed ~12 s (11 of 12 recorded launches took 11.9 to 12.2 s from the SDK's first port scan to the port
opening), and the first channel data arrives 24 ms after the port opens. RadioMaster's stock app is told its serial ports up front
(`ttyS0` and `ttyS4` at 921600 baud) and opens the port 4.4 s after it starts. The SDK developer confirmed in the SDK issue that the 12 seconds are a design
consequence of the automatic serial-port discovery, which supports several device models, and RadioMaster then added the port and the baud rate to
`initialize(dataFolder, portName, baudRate)` (SDK of 27 Nov 2026). Since AX-HUD 1.17.6 the app names the port (`ttyS0` at 921600, the radio's own link rate), so the radio data
arrives at once. With the first library of that API (27 Nov 2026) the named port connected on the first start after a boot but not on later starts;
with the library rebuilt on 7 Dec 2026 it connected directly in a test on the radio, so it is now the default. If a radio does not connect, set
Settings > Expert settings > Radio serial link to Automatic (scan), close the app from the menu and open it again. (The
"denied" lines in logcat are harmless: this radio runs SELinux in permissive mode.)

**What the app does about it**

* The radio link is started on a **background thread**, as RadioMaster's demo does (the device information is requested first and again
  when the configuration is loaded; the configuration is asked for again only after 6 s), so the screen and the camera are not held up.
  While it starts no data and no pretend data is shown.
* **The link stays up as long as any screen of the app is on show.** That includes the text editor for the sound, warning and check
  rules, which is a separate screen: it no longer stops the link, however long you edit, and nothing has to be started again
  (about 12 s without stick data in Automatic mode) when you come back. The link is released only when the app has left the display (Home, another
  app, screen off, or the app closed), and then at once, so the radio's serial port is free for the stock app.
* **Rebuilds and file pickers.** A rebuild (changing language or aircraft, importing settings) and the screens other apps provide
  (the file pickers, the browser link) take the whole app off the display for a moment. The link is then kept for 10 s after a
  rebuild and 40 s after a picker or the browser, and released only if the app does not come back in that time.

**Timings.** *Settings > Diagnostics > Show the variables panel* starts with a timeline, in milliseconds since the app's process started:
the screen created, the SDK start called, `initialize()` returned, the message callback set, each time the configuration was requested,
the first channel message (mixout), the device information answered, the configuration loaded, the channel list available, and the first
sample in the app that can move the sticks. The same lines go to logcat under the tag `ax12timing` (`adb logcat -s ax12timing`).
*Show the start-up timings of the last launches* keeps one line for each of the last 10 launches
(`start | call took | init done | mixout | config | requests | graph`); `graph` is the time until the first stick value reached the
screen. If you capture logcat with PowerShell's `>`, the file is UTF-16; use `| Out-File -Encoding utf8` to get UTF-8.

## Serial lock workaround

The SDK talks to the radio over a serial link that Qt's `QSerialPort` opens only after creating a lock file. An Android app has no writable lock directory, so the link may never open: then the Show variables panel says `radio config: NOT loaded yet` and `mixout msgs` stays 0.

* The app always points Qt's temp folder (`TMPDIR`) at its own data folder before the SDK starts (as RadioMaster's demo does).
* To bypass the QSerialPort lock file requirement on Android, the app applies a memory patch similar to the official demo. The patch is in **`ax-hud.apk`**, which the CI builds with the Gradle flag `-PaxLockPatch=true`; **`ax-hud-plain.apk`** is the same app without it. It checks both instructions are exactly the expected ones before changing anything.
* Close RadioMaster's own AX app first: two programs must not read the same serial port.
* Look for the cause in `adb logcat`: lines with `qt`, `serial`, `lock` or `ax12bridge` ("Failed to create a lock file").
* The proper fix is an official way from RadioMaster to open the link; please ask them.
* **Is this patch safe?** RadioMaster's own demo app in the SDK repository (`Radiomaster-RC/RadiomasterAX_SDK`, folder `demo/rmAxSdk_Demo`, file `rmAxSdkJni.cpp`) does the same thing: it points `TMPDIR` at the app's folder and, as a fallback, turns the same two branch instructions in the bundled Qt serial library into no-ops. AX-HUD does this too and first checks that both instructions are exactly the expected ones; if they are not, it changes nothing. This is not an endorsement by RadioMaster. It is the workaround their sample code uses, and anyone can compare the two.
* **See what the patch did.** *Settings > Diagnostics > Show variables* has a line `serial lock patch:` (`applied`, `not in this build` for `ax-hud-plain.apk`, or `NOT applied` with the reason), and the same line is in the events of the bug report.
* **After an SDK update.** The CI runs `python3 tools/check_serial_patch.py <libQt6SerialPort_arm64-v8a.so>`, which reads the two instruction words at the patch's offsets (taken from `serial_lock_patch.cpp` itself) and fails the build if the library is not the expected one. A new SDK is therefore noticed before a release, not on the radio. If it fails, the offsets must be found again: look for the two jumps that lead to the "Failed to create a lock file" branch in the library's `open()` code. The CI also checks the SHA-256 of the five SDK files against `tools/sdk-files.sha256`.

## Is the telemetry old, missing or wrong?

The app tells apart four things that are easy to mix up: a value that is **0**, one that is **unavailable**, one that is **impossible**, and one that is **old**.

* **Link state.** *Show variables* has a line `link state:` with one of STOPPED, STARTING (the SDK runs, the radio's configuration is not loaded yet), CONNECTED, TELEMETRY LOST and RECOVERING (telemetry is back but has not been steady for a second). A loss counts after one second and a return after one second, so a single dropped frame does not flip it. Rules can use the number `link_state` (0 to 4); every change is an event in the bug report.
* **Age.** `link_age`, `bat_age`, `gps_age`, `att_age` and `fm_age` are the seconds since the last frame of that kind. They keep counting after the values themselves have been dropped (at 5 s), so a rule can say that data was lost. A group that has never arrived has no age: an aircraft without GPS is not told "no GPS data". *Show variables* lists all ages on the line `data age, seconds:`.
* **Default warnings.** With the arm switch on, `bat_age > 5` shows **NO BATTERY DATA** and `gps_age > 5` shows **NO GPS DATA** (and the default rules say so aloud). Without them a battery warning would simply disappear when the battery frames stopped. Your own saved rules are not changed: copy the two lines from the default rules if you want them.
* **Impossible values.** A frame is checked for its length (at most 62), its CRC and its values. A link quality above 100, a negative battery voltage, a latitude of 200 degrees or the 0,0 a GPS reports without a fix is dropped, and the rest of the frame stays. A frame whose main value is impossible is rejected whole and does not make its group look fresh. *Show variables* counts them on the line `CRSF checks:` (frames out of range, values out of range, frames from an address the CRSF specification does not list; the last is only counted).
* **Frames lost inside the app.** The bridge keeps the latest 128 CRSF frames; `CRSF frames dropped in the queue` counts the ones thrown away because the app read them too slowly. It should stay 0.

## Try it without the radio

Settings > Diagnostics > Test channels shows 16 sliders (1000..2000 us). Move ch5 above 1500 and listen.

## Diagnostics and bug report

*Settings > Diagnostics > Diagnostics and bug report...* collects what a bug report needs, in one place:

* **A summary:** the version and build, the radio, the state of the radio link (connected after how many seconds) and the number of events.
* **The report:** versions, the device (Android, screen, memory, free space), the radio link with its **start-up timeline** and the last
  launches, the state of flight logging, a **digest of the settings** that tell how the app behaves, the **last events** of the session
  (the app started, the link came up or failed, the aircraft armed and disarmed, the link was lost and came back, an update check failed)
  and, after an unexpected stop, the **stack trace** of the crash. *Read the report* shows it before you send it.
* **What it never holds:** no GPS positions, no aircraft or pack names, no rules, no layouts and nothing personal. It is built from facts
  that carry none of these, and every line also passes a filter that takes out position pairs, long decimals, MAC and IP addresses,
  e-mail addresses and long numbers (also from your own note).
* **Buttons:** *Copy the report* (paste it into a GitHub issue), *Share the report...* (the radio's share sheet, when it has one),
  *Save the report to a file* (`bug_report.txt` in the app's folder), *Add a note...* (what you did and what happened), *Open the issue
  page* (or copies its address when the radio has no browser) and *Clear the events*.
* **After a crash** the page says so, shows the first lines of the record and lets you delete it. The record is a small text file; nothing
  is sent anywhere by the app.

## Updates from GitHub

**Settings > Updates > Check for updates now** looks on GitHub for a newer build, downloads it, checks its SHA-256, and
hands it to Android's installer, which asks you to confirm. Two channels: **Nightly** (the newest build, published by CI on every push to `main`, versions like `1.10.1-nightly.45`) and
**Stable**, the default (the latest GitHub release, made with one click from the Actions tab or by pushing a tag such as `v1.10.1`). The app can
also look for news a few seconds after it starts (switchable). Every build is signed with **one permanent key** kept in GitHub
secrets, which is what lets each build install over the last one without uninstalling. The one-time setup, the daily routine and
the error messages are in **[UPDATES.md](../UPDATES.md)**. The only network use is fetching two files from github.com; the app has
the internet permission for that and for the map tiles of the 3D replay (see Privacy).
