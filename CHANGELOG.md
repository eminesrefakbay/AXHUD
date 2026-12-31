# Changelog

## 1.17.8

Video page styles: press and hold the Dashboard, Map + video or Video tile in the MENU (or Settings, Video, *Video page style*) to choose how the video page looks. *Classic* is the page as it was; *Minimal* and *Dashboard bars* make AX-HUD draw speed, altitude, home distance, heading, battery and the link from the telemetry (a top and a bottom bar, or big numbers over the video). The colours follow the theme and the corners follow the card shape. Switch the same items off in the flight controller's OSD so they are not shown twice.
Stick view redesigned: a card in the shape style of the other cards, with two pads (dot, short trail, the numbers under each pad), the stick mode in a chip, and the aux switches as tiles beside the pads (two by two on each side, channels 5 to 8 and 9 to 12) that say what each switch does. Each switch has States (ranges of the channel value with a name and colour: ACRO / HORIZON / ANGLE, OFF / ARMED, ...) with two presets, and one switch can be the flight mode switch: the card then compares it with the flight mode the flight controller reports (check mark when they agree, amber ! when not). The channel bar editor lost the Reverse column (the ranges use the real channel values); a stored reverse flag is kept.
Each video page style keeps its own cards (charts, radar, statistics, checklist, sticks, warning bar, return reserve): on or off, size, opacity and place are set per style, so changing one style no longer changes the others. A style chosen for the first time starts as a copy of Classic. The layout editor has a new + button (*Add or remove cards...*) that switches cards on and off; it changes the same settings as Settings, so both agree.
Welcome voice: the app says "Welcome to AX-HUD" once when it starts (in the speech language; not again when the screen is rebuilt). Settings, Speech has a switch ("Say a welcome when the app starts", on by default); it follows the Speech on switch, so a muted app stays silent.
Sound rules follow the voice language: the starting rules (and only those) are spoken in the language of the voice, also when they were saved in another one, and the change applies at once when you cycle the speech language. The saved text is not changed, and words you wrote or edited yourself are spoken exactly as written.
Per aircraft: the kind (Quad, Plane, VTOL), the 3D model, FPV tilt, horizon inversion, reticle, return reserve and the cards (on or off, opacity, bar position) now belong to the aircraft; a new aircraft starts from a kind; the aircraft name shows on the video screen with a one-tap switch (not while armed). Aircraft saved before keep what they have and take the new settings the first time you switch away from them.
Disarming no longer waits for the slow sync of the log to the disk: the last rows and the end line are written to the file first, then the screen goes on while the sync finishes behind (a failure is still reported afterwards).
Video latency lab: a new "Camera session mode (experimental)" row in Settings, Expert. It asks the camera for another session operation mode (the constrained high-speed mode or the first maker modes) to try for a shorter pipeline; a mode the camera refuses falls back to the normal session and the result is written to the diagnostics.
Docs: the README has a Screenshots section (8 pictures in `docs/images/`, coordinates hidden).
Hardening (second pass): a flight log that stops writing in flight (card pulled or full) now shows LOG STOPPED on the warning bar and is spoken once; the log is synced to the card every 5 seconds, not only at the end; Find craft says how old a saved position already was when its note was written; a video file whose end failed is kept and reported (Diagnostics) instead of deleted.
Night mode and dialogs (from photos): dialogs get a dim red window and buttons at night; the switches in the rule lists use the accent colour (they were always light blue); the approval-window chip is dim red at night; the column titles of the Packs and Battery profiles dialogs stand over their fields. The rule editor warns when a text test (contains, is) is used on a number, such as `cell contains "$low"`, which can never fire.
Layout fixes (from photos): the backdrop of Settings, About and the rules is much more solid (the dashboard behind it was readable through it); the pre-flight check card is opaque by default (the "No video" text showed through it); the approval-window chip moved to the top strip, left of the MENU button, so it no longer covers the first dashboard card; the Map page buttons shrink a long label to fit ("Save this area for offline" was cut off and its button came out shorter); the button rows of the Map page are no longer baseline aligned, which had moved the button with the shrunk label down.
Hardening (audit): **radio feed watchdog**: when no sample arrives for 2 s (the SDK or its thread hung) the warning bar shows NO DATA FROM THE RADIO and the pilot hears it once, and again when the data is back; the queue of waiting samples is limited to 200 (a long UI stall no longer replays a backlog of old samples).
Hardening: **rules** use three-valued logic: a missing variable only makes its own part unknown, so `cell < 3.3 or bat_age > 5` still fires when the battery value is gone and an AND with one known false part is off; the `cell` value now exists down to 1 V per cell (it used to vanish below 2.5 V, so a critical battery rule went silent at the worst moment); the rule editor says when a name is not a known variable (a typo such as `cel` never fired and gave no error); the channel-name check no longer uses a regular expression 20 times a second.
Hardening: **speech**: the speaker is locked against the threads of the text-to-speech engine, words that wait for the engine are limited to the newest 5 and dropped after 10 s, the engine is started again up to 3 times, a dead engine is restarted, and when it cannot start the pilot gets a message and a diagnostics entry (before, speech stayed silent without a word).
Hardening: **home and flight state**: home moves to a better fix (more satellites) while the aircraft is still at the launch point (within 15 m and 3 m); arming again within 2 minutes of a disarm while away from home (over 30 m) or above 5 m keeps home, the track and the maximums instead of wiping them.
Hardening: **last position note**: saved at the moment of disarm too, written to the card (`fsync`) before the rename, and it says how old the position was (`fix_age_s`). The link check counts more than 3 s without link statistics as a bad link (the expired values used to read as a good link); the link state is safe to reset from another thread.
Sleek look: a new choice in Settings > Display > Shape, *Sleek, lit edges*, a quiet 3D style for every card, tile, row and button: rounded corners, a fine edge with a light line along the top and a dark one along the bottom, a body a little lighter at the top and darker at the bottom, and a soft lift shadow. The default is unchanged.
Colour theme: Settings > Display has five preset accent colours (sky blue, green, amber, violet, coral) and a colour picker (hue, saturation, brightness), and a night mode that turns the panels, the cards and the video into a dim red, with warnings told apart by brightness. The sunlight theme and the night mode exclude each other.
Sleek is now the default look for a new install (a shape you chose yourself stays); its edge is one fine line that is lit at the top and fades toward the bottom (no second line inside it), and the tiles are drawn at their full opacity (a fill that was only a third as strong let the video show through and hid the lit look).
Colour theme: a second row of swatches sets the background colour of boxes, buttons and tiles (five presets and a picker for any dark colour); the video still shows through as before.
The MENU button is three dashes, one above the other.
Find craft: the map can be dragged and pinched, with + and - buttons and a crosshair button that goes back to the craft.

## 1.17.7

Find craft: a new MENU tile (the third row) for an aircraft that is down. It shows the position to look at as coordinates to copy or to open in a maps app (the live position while the aircraft still sends a GPS fix, else the last one received in the flight, else the saved note of an earlier flight; both when they are more than 5 m apart), and a hot-or-cold bar of the radio signal in dBm with a trend (warmer, colder, steady) and an optional beep that speeds up as the signal rises. Under the coordinates a small map shows the craft on the satellite tiles that are already saved on the radio (no network). It never speaks or opens by itself. The MENU is now a full-screen see-through grid of twelve tiles, four columns by three rows (Sound rules, Warning rules, Battery, Aircraft; Dashboard or Video, Map + video, Flight logs, Settings; Find craft, Speech, Sunlight, Exit); the new Warning rules tile opens the warning rules editor, which was only in Settings. The welcome text counts twelve tiles. New test: `CraftFinderTests`.
Replay on the Map + video page: a flight replay started while the Map + video page is showing now plays on that page, on the live map and with the footage window, instead of switching to the 3D view. The map shows the replayed aircraft and the track flown up to the replay position (the page keeps its clean look: no cards or sticks), the replay bar at the bottom plays, pauses, changes the speed and seeks as usual, the live camera window is hidden for the length of the replay, and the page returns as it was when the replay ends. A replay started from any other page is unchanged (3D view). A video recording made at the same time plays in its small window as before; it is now searched for in the background, so the replay starts at once and the footage window appears a moment later (the search opened up to eight video files on the SD card on the screen's thread).
Fix: with no video signal (no HDMI), the camera service can hold a call for seconds, and opening, listing and closing the camera ran on the main thread, so the sticks, the cards, the clock and the buttons froze until the signal came back (camera error 2). Opening, retrying and closing the camera now run on the camera thread, and the camera list for *Choose the HDMI camera* is asked on a thread of its own. The SurfaceView test mode keeps the main thread, as it must touch its view. The fields the two threads share are now volatile.
Fix: disarming (or leaving the screen) held the screen up for 40 to 300 ms: closing the log waited for the log writer, which slept up to 300 ms before it noticed the end. Closing now queues an end marker that wakes the writer at once (0 to 1 ms in a test on a PC, against 37 to 300 ms before), and the file still gets every row and its end line (a test checks both).
Telemetry trust: CRSF frames are checked for length, CRC and plausible values (impossible values are dropped and counted); `link_age`, `bat_age`, `gps_age`, `att_age` and `fm_age` give the seconds since the last frame of each kind; `link_state` (stopped, starting, connected, telemetry lost, recovering) has a one second debounce; the default warnings and rules gain NO BATTERY DATA and NO GPS DATA while armed; a position of 0,0 is "unavailable".
Fix: two overlapping starts of the radio link could end the app (`std::terminate`); a second start is now refused while the first is running.
Flight logs: the last line also counts rows with old GPS, battery or link data and the time the link was lost, the log list shows them, and a log cut off in the middle of a row is read up to its last whole line.
Serial lock patch: it reports whether it was applied (Diagnostics), the CI checks it against the SDK's Qt library (`tools/check_serial_patch.py`), and the docs say what RadioMaster's demo does.
Release hardening: the CI checks the SDK files against `tools/sdk-files.sha256`, runs the native test under the address and undefined-behaviour sanitizers, and releases carry a software bill of materials, build information with the signing certificate fingerprint and a build attestation. See "Verify a download" in the build docs.
Fix: a stop of the radio link while it was still starting was lost and the SDK kept running; the start now undoes itself (result code 5). A start that came while a stop was still shutting the SDK down could end the app (`std::terminate`) or be shut down by that stop; it now waits for the stop to finish.
Flight logs: the finished log is synced to the disk, and a failure of that sync is reported; so is a failure that comes after the screen stopped waiting for a slow storage. Several CRSF frames in one buffer are all read. New automated tests: CRSF edge cases, native start/stop stress, a writer on a storage that refuses writes, a killed logging process, replay accuracy; and a hardware test checklist.
Docs: the README's test list matches the CI's, its check counts are the ones measured for this version, and it describes the replay on the Map + video page.

## 1.17.6

The app now uses the new RadioMaster SDK (Flyshark's `rmAxSdk`, commit of 27 Nov 2026), whose `initialize()` takes the serial port and the baud rate. The app now starts it with the named port (`ttyS0` at 921600, the radio's own link rate), so the radio data arrives at once instead of after about 12 s. With the first library of that API (27 Nov 2026) the named port connected on the first start after a boot but not on later starts (traces: the SDK wrote nothing and every request was refused with `conflict 6`, while the stock app wrote its keep-alive 1.5 ms after opening the port and the radio answered within about 140 ms, so the radio was fine); with the library rebuilt on 7 Dec 2026 it connected directly in a test on the radio, so it is the default. Automatic (the SDK scans for the port, about 12 s) stays available in Settings > Expert settings > Radio serial link, and a stored choice of Automatic is kept. The baud setting in RadioMaster's app is for the ELRS module, not for the radio's own link.
The SDK now comes with a licence file (RadioMaster: use, copy, distribute and redistribute the binaries and headers, commercial or not); the README, the third-party notices and the About page say so,
and the About page shows its text. The build takes the SDK from `flyshark2024/rmAxSdk` and uses its dated library `librmAxSdk1.20261207.so` under the name `librmAxSdk1.so`; the build fails if
that library lacks the new `initialize()`.
New last tab in Settings, Expert settings, with a warning: the radio serial link (port), the video latency lab (recording preset, picture processing off, a 1280x720 stream, a SurfaceView), the variables panel and the test channels, plus one button that switches them all back to normal. The variables panel and the test channels moved there from System > Diagnostics. All lab switches are off by default. With the SurfaceView on, screenshots now include the video.
Video recording, a test option in Expert settings (off by default): Recording is Off, While armed (a file from arming to disarming) or Record button (a round button on the video screen, with or without arming).
The recorder is a second stream of the camera, so measure the video delay with it on and off before relying on it in flight. The video is the clean camera picture (H.264, MP4) saved next to the flight logs,
the eight newest are kept, and it stops before the storage is full. A log now also stores its wall-clock start (started_ms); in the replay of a flight that has a recording made at the same time, a small
window plays the footage in step with the 3D view (play, pause, seek and speed), can be dragged, resized and nudged 0.1 s earlier or later.
New third page, Map + video (menu tile Map + video): a live north-up map with the home point, the track flown, the aircraft and range rings, together with the video. One fills the screen and the other
is a small window; a tap on the small window swaps them, and the choice is remembered. With the map large there are buttons for the kind of map (street, satellite, terrain), Save this area for offline
(fetches the tiles around the view into the cache the replay map also uses), Follow aircraft, Show home, Range rings and zoom; the map can be dragged and pinched. With the video large the map is a small window
that follows the aircraft. The camera is not restarted by a swap. Without a network only tiles already in the cache are shown, so save the area at home or at the field first.
Map + video page: no cards, sticks, warning bar or approval chip over the picture; the small window can be dragged, resized by its corner or with two fingers (place and size are remembered); the buttons are smaller and fade away after five seconds, a touch of the map brings them back.
Map + video page: the map starts as soon as the telemetry has a GPS fix (5 or more satellites), before arming, with the aircraft on it; the home point, range rings and track begin when the flight starts.
Video recording: the file's orientation tag was a quarter turn off for the AX12 camera (portrait, turned 90 degrees clockwise). New Expert setting Recording turn (0, 90, 180, 270 degrees, default 270) is added to Rotate video; if a player still shows the file sideways, change it and record again.
Setup wizard: the first start (and Settings, About, Run the setup wizard) opens eight short, skippable pages: welcome, language, picture (turn and fit while you look), radio link (live link quality, battery and GPS), aircraft and battery (name, Li-ion or LiPo, cells read from the battery voltage, capacity; makes the profile and pack), arm switch (flip it in both positions; the app finds the channel 5 to 16 that moved and sets the thresholds at 75 and 65 percent of its travel), and the voice. The page is remembered across the restart a language change makes. The welcome guide text now counts ten MENU tiles. Logic in WizardLogic.java with WizardTests.
Map page: *Download area...* (and Settings > Display) fetches a map area before the flight from a typed centre (`36.8121, 34.6415`), a radius of 0.2 to 10 km and a sharpest zoom, with a tile count and size estimate first, progress and Cancel; at most 3000 tiles, widest zoom first, tiles already cached are skipped.
The map page works without a GPS position: after a download (or *Show on the map* in the download dialog) it shows that area, remembers it, and shows it at the next start until a fix arrives; the first fix then takes the view over. Without a position there is no aircraft, home or track.
Fixes from a code review: the maps wrap at the 180th meridian (tile columns, the download plan, the flight path and the live map no longer break there); every tile fetch uses its own temporary file, so two fetches of the same tile cannot share one; and when the system cannot make the native worker thread, the start returns "thread failed" (2) instead of ending the app.
Fix: a named-port start whose worker thread could not be made locked the state twice and hung; the thread is now started outside the lock and the start returns "thread failed" (2).
SDK update of 7 Dec 2026: the build now pins commit `873c92b` of `flyshark2024/rmAxSdk`, whose library was rebuilt on 7 Dec 2026 (`librmAxSdk1.20261207.so`, replacing the 27 Nov one). The headers and the API notes are unchanged, the exported functions and their sizes are the same, and the library keeps the internal name `librmAxSdk1.so`; comparing the two binaries, the only code change is one added instruction in an internal function (it sets two 32-bit fields to zero). In a test on the radio the named port connected directly with this library, so the named port is now the default (see above).

## 1.17.5

The return reserve card can be sized and tamed: Settings > Aircraft > Return reserve has Reserve card size (small, medium, large), position (top centre, left or right),
opacity (50, 75 or 100 %) and Hide the reserve card after (never, 5, 10 or 30 seconds). The card now starts smaller and hides after 10 seconds by default, so it no longer
covers the OSD; it comes back when the reserve changes state, so a warning is not missed.

## 1.17.4

The notice about RadioMaster's SDK now says what RadioMaster answered in the SDK issue: the SDK developer stated that they do not impose any restrictions on the
use or redistribution of the SDK (a statement in a public issue, not a licence text). The README, the About page and the third-party notices are updated, and the start-up
section records the answer about the 12 second delay: it comes from the automatic serial-port discovery, and an API that takes the port and baud rate is under consideration.

## 1.17.3

The trail button of the replay has a third choice, Off: no ribbon and no colour legend. The FPV camera angle (how far a quad's camera looks up from the nose) is a
setting, 25 degrees by default, and can be changed by dragging up or down in the FPV view.

## 1.17.2

Hills fitted to the flight: the ground is lowered, by up to 60 m and never raised, until the lowest point of the log is a metre above it, so the ribbon does not
dip under the hills when the log height and the elevation data disagree. A switch in Settings > Display turns it off.

## 1.17.1

A fifth camera in the 3D replay: FPV. The view is from the aircraft, along its nose (a quad camera tilted up 25 degrees), with the horizon turning with the roll.
Satellite pictures on the hills work with Hills in 3D left on.

## 1.17.0

Hills under the 3D replay. The map now lies on a rough 3D shape of the land (no contour lines, no labels), made from public elevation tiles (AWS Terrain Tiles)
that are fetched once per flight and kept on the radio. Settings > Display > Hills in 3D: Off, Real size, Twice as high, Three times as high. The aircraft,
drop lines, flags and the HOME ring stand on the ground, the camera stays above it, and the credit line names the elevation data. The heights are for looking
and not exact; the flight ribbon keeps the logged heights. Without elevation data the ground stays flat.

## 1.16.1

Choose the kind of map under the 3D replay: a street map (OpenStreetMap), a terrain map with contour lines (OpenTopoMap), satellite pictures (Esri World
Imagery), or the address of your own tile server. The Map button of the replay opens a menu (Off, Street map, Satellite, Terrain), and Settings has the map
type and the custom address. Terrain and satellite maps stop at zoom 17. When no tile can be had, the corner of the view says why. Each kind has its own cache.

## 1.16.0

A map under the 3D replay. The ground of the replay is now a map: the tiles of OpenStreetMap by default, or the tile address of your own, laid on the ground in
perspective under the ribbon. The tiles that cover a flight are fetched once when you open its replay and kept on the radio, so the map also shows
without a network at the field. A Map button in the replay and a switch in Settings (Display) turn it on and off; without a map the grid stays. The credit of the map
shows in the corner. The settings backup holds the switch and the tile address, and only takes an https address with the tile placeholders.

## 1.15.4

The replay: the buttons on the right no longer reach down onto the player bar (they use two columns when the screen is too short for one), and the red
REPLAY tag at the top fades out together with the bar and the buttons, so it no longer covers the cards. The still logo screen that Android showed before the
animated splash is gone: the app now opens on plain navy and goes straight into the splash.

## 1.15.3

The flight summary page fits on one screen without scrolling. The figures are a little smaller, the voltage and current chart and the track share the height
that is left, and the buttons (replay, export, copy the text, close) sit in one row at the bottom.

## 1.15.0

Flight tools. A return reserve card on the HUD compares what is left in the pack with what the flight home needs and calls out before the margin is gone; its
numbers are kept for each pack. The replay lists the dives, rolls and flips of the flight (marks on the scrub bar, a tap jumps there) and shows a report for a
dive. Every log has a summary page, and can be exported as GPX, KML, CSV or report text, with an option to take the GPS positions out. Backup and restore lets
you choose what goes in, shows the date of the last backup and reminds you after 30 days. The layout can now change with the aircraft, with a switch to turn it
off.

## 1.14.0

A new player for the 3D replay. The scrub bar now runs over the whole width at the bottom, like a video player's, with a mark for every event of the flight
(take-off, mode changes, the highest point, landing). Under it: Stop, the previous and next event, 10 seconds back and forward, Play or Pause, the time, the
speed (0.5x, 1x, 2x, 4x, 8x) and Loop. On the right side a rail holds Close, the camera (Chase, Orbit, Pilot and a new Top view), the aircraft (quad or
plane), the colour of the trail (by speed or by height), a button that hides the cards, and a snapshot. The bar and the rail fade out after four seconds and
come back with a touch.

## 1.13.4

The quad of the 3D replay is drawn with filled shapes like the plane: a long body plate, battery, camera pod, arms with orange front ones, prop discs and
red and green lights. Both models are a little bigger.

## 1.13.3

The aircraft of the 3D replay is easier to read: an arrow along its heading at its own height and a triangle on the ground, a plane made of filled shapes, a
little bigger models and a higher chase camera. In a fast run the aircraft is pitched 30 degrees down, which could look like flying tail first.

## 1.13.2

The 3D replay showed the pitch the wrong way: the log holds pitch positive with the nose down, so the nose rose in a straight run. Fixed.

## 1.13.1

The replay bar along the bottom fades out after four seconds and comes back on any touch, so it does not cover the sticks and the bottom cards. The
3D replay can draw the aircraft as a quad or as a plane (a button on the replay bar; the choice is remembered).

## 1.13.0

The 3D flight replay, first version. A flight log now replays in 3D behind the cards: a speed-coloured ribbon over a flat ground with a horizon, the
aircraft, a home ring and flags at the events. The motion is smooth (a curve through the logged points for position and attitude, a view clock that
runs on every screen frame, a camera that follows with a half-life) and there are three cameras: chase, orbit and pilot.

## 1.12.1

Fixes found in the first real AX-HUD flight log. The signal strength (RSSI) was shown and logged wrongly (-201 for -55 dBm): it is read correctly
now. The log rate no longer offers 25 rows per second (the radio is polled 20 times a second) and the log's last line states the rate the
flight really got. `win_left` goes negative after the approval window has ended instead of going empty. The descriptions of the `dbm`, `lost`
and `tx_power` values say what they really are. The README has a new section, "Reading a flight log".

## 1.12.0

Settings are tabs now, with a search. A rail on the left holds eight tabs (General, Aircraft and flight, Video and overlays, Dashboard, Antenna
tracker, Flight logs, Rules and backup, System); the 14 collapsible groups of earlier versions are folded into them, and the two Diagnostics
groups are one section. A search field in the title bar finds a setting in every tab by its words. The rows themselves are unchanged.

## 1.11.2

The magnetic declination dialog of the antenna tracker no longer names a place: it asks for degrees, east positive. The tracker firmware's
stored default is now 0 (it was a value for one town), and the tracker README no longer names a place either.

## 1.11.1

A notice about the RadioMaster SDK, in the README (all four languages) and in the app's About page: the release APK contains RadioMaster's SDK
libraries, the SDK repository states no licence, RadioMaster has not answered the questions about redistribution, and what will happen if
someone objects. The README title shows the current version again, and a new test keeps the notice and the version in step.

## 1.11.0

**Antenna tracker.** AX-HUD can drive an antenna tracker: an ESP32 with two servos, its own GPS and a compass, reached over Bluetooth LE. The radio
sends the aircraft's position, speed, course and height five times a second; the tracker works out where the aircraft is (with dead reckoning
between the slow telemetry updates) and points the antennas, with a flip so that two 180-degree servos cover every direction. Settings >
Antenna tracker: choose the tracker, follow or hold, centre, test sweep, compass calibration, declination, antenna height. The firmware, the
wiring and the build instructions are in the new `tracker/` folder; its geometry and packets are tested on a PC against the same packets as the
app. Not yet tested on hardware.

## 1.10.3

Screenshots now work on the AX12's Android 9: the app declares and asks for both storage permissions (the radio lists read and write as two
switches, and granting write alone left the save failing), the folder check no longer depends on read access, and any failure is caught and
written to the diagnostics events.

## 1.10.2

A fix release. The first screenshot no longer pauses the radio link (its storage permission dialog is now protected like the camera's, and is
never asked for while the aircraft is armed). The README, the Settings label of the splash and the serial-lock section now match the app
(shapes, the animated splash, the bundled Chinese font, the real APK names). Two small clean-ups: the horizon's expiry timer leaves with its
view, and a stale code comment is corrected. New tests keep the README and these fixes honest.

## 1.10.1

Added a triple-tap gesture along the top edge of the screen to save a full-screen PNG to `Pictures/AX-HUD`. The capture includes the video or dashboard and is available without tapping the MENU button. Screenshot messages and instructions are translated into Turkish, German and Chinese.

## 1.10.0

Dashboard layouts can now be saved, loaded and deleted by name, with Full flight, Minimal flight and Channel bench presets. Saved layouts are included in settings backup and restore, and the new controls are translated into Turkish, German and Chinese. Radio polling and parsing now run off the UI thread, and dashboard instruments avoid redraws when their visible data has not changed.

## 1.8.0

A new animated splash screen (the split design). Chinese can be chosen on every radio: the app carries its own small Chinese font. Buttons
and tappable rows follow the shape style (no more plain squares in Settings and the rules). Toasts use the app's fonts.

## 1.7.0

Shapes: cards, tiles, rows and the warning bar can have two cut corners (the new default), four cut corners, corner brackets, soft corners or
plain rectangles, chosen in Settings > Display > Shape. Warnings keep a solid fill.

## 1.6.0

New fonts: Manrope for text, Teko (a narrow techno face) for titles and the big numbers, with a typography scale (card titles in capitals,
semi-bold headings, medium labels) and digit slots so that numbers never shift sideways. Both fonts are open (SIL OFL) and credited in About.

## 1.5.0

Diagnostics and a bug-report button: a page with the versions, the device, the radio link and its start-up timing, a digest of the settings,
the last events and the record of a crash, as a report to copy, share or save, with no positions and nothing personal in it.

## 1.4.0

Sunlight theme: dark text on light backgrounds for the menu, the settings and the other screens, the dashboard page and the dialogs, with
stronger warnings (saturated colours, a thick outline, bigger text, thicker marks). A Sunlight tile in the MENU is the quick switch, and
there is a setting. The MENU now has nine tiles.

## 1.3.0

Around the flight: the last known position when the link is lost (card, voice, saved note), an approval window with a time-left chip and
spoken warnings, distance, energy and efficiency of every flight (cards, rules, logs and the flight list), a pack book with totals per pack,
and a voice debrief after landing. The build now pins the SDK commit.

## 1.2.4

Editing the layout starts only when you hold one spot of the dashboard or of the video for 5 seconds: a swipe, a drag or a second finger
cancels it, so swiping no longer opens the editor by accident.

## 1.2.3

Editing the layout starts with a long press, on the dashboard and on the video (as well as from Settings), and the tick returns straight to
the page you were on.

## 1.2.2

The layout editor strip can be folded to one small arrow button and unfolded again (remembered), and steps aside while a card is dragged.

## 1.2.1

The layout editor: no explanatory text and no wide bar over the top of the screen, only a small see-through strip of icon buttons
(+ add, - remove, pencil edit, grid, reverse arrow reset, tick done), and a grid with snapping for moving and resizing cards.

## 1.2.0

A dashboard page (cards only, no video): horizon, compass, value cards, statistics, radar, charts and sticks, with its own editable layout
and a Dashboard / Video tile in the MENU, which now has eight tiles.

## 1.1.0

Flight logs and replay: a CSV log of every flight from arming to disarming (off by default; chosen values, rate and number of flights),
a flight list with a summary of each, and a replay on the radio of the radar, sticks, channel bars, charts and statistics.

## 1.0.0

First stable release. Since 0.15: a welcome guide on the first start; an X on the pre-flight card; Stable is the default update channel; GPL v3 or later with an
additional permission for the RadioMaster AX SDK, a contributor agreement, and a license header in every source file; a check that skips
the Chinese screen language on a device without a Chinese font; a test that estimates whether translated texts fit; screenshots.

## 0.15

A plainer look: rectangles everywhere, see-through panels, a tile MENU, a warning bar with shapes and a pulse, a "No video" screen,
a banner that counts the wait for the radio, label-and-value Settings rows, one motion rule.

## 0.10 to 0.14

Aircraft profiles and packs, live charts, drag-and-drop cards, grouped Settings, an About page with every license, start-up diagnostics
and fixes (keyboard in dialogs, the radio link kept alive while a screen of the app is shown).

Earlier versions: see the commit history and the Releases page.
