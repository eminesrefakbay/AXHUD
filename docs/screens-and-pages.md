# The screens and pages

[Back to the README](../README.md) · What you see on the radio: the flight screen and its overlays, the dashboard, the Map + video page and video recording.

**On this page**

- [Screenshots](#screenshots)
- [Flight overlays: statistics, radar and pre-flight checklist](#flight-overlays-statistics-radar-and-pre-flight-checklist)
- [OSD overlays: sticks, channel bars and the warning status bar](#osd-overlays-sticks-channel-bars-and-the-warning-status-bar)
- [How the video is drawn, and measuring lag](#how-the-video-is-drawn-and-measuring-lag)
- [Moving and resizing the cards](#moving-and-resizing-the-cards)
- [Live charts](#live-charts)
- [Dashboard: a second page with cards only](#dashboard-a-second-page-with-cards-only)
- [Map + video: a third page](#map--video-a-third-page)
- [Video recording (test)](#video-recording-test)
- [Sunlight theme](#sunlight-theme)
- [Splash screen](#splash-screen)

## Screenshots

![AX-HUD in flight on the RadioMaster AX12: live charts, radar map, flight statistics and stick view over the video](screenshots/hud-flight-annotated.jpg)

*In flight on the AX12 (the video and the OSD are the flight controller's; the cards on top are AX-HUD):*
**1** live charts of link quality, cell volts and current, **2** radar map with home, your track and range rings, **3** flight statistics,
**4** stick view with the aux channel bars, **5** the MENU button.

![The AX-HUD menu: large tiles over the live video, and the amber warning bar](screenshots/hud-menu.jpg)

*The MENU (a photo of an earlier version, with six of the tiles of today's twelve): large tiles with their state: speech on, the pack in use and the aircraft in use. The video
stays visible behind it. The amber bar along the top is the warning bar; each level has its own shape, here the diamond of a warning.*

![The pre-flight check card, all items ticked and READY](screenshots/hud-preflight.jpg)

*The pre-flight check (a photo of the radio's screen): the aircraft and the pack are named under the title, and every item must be ticked
before it says READY.*

![AX-HUD on the ground, waiting for a GPS fix](screenshots/hud-ground.jpg)

*On the ground: the same screen before take-off, waiting for a GPS fix.*

## Flight overlays: statistics, radar and pre-flight checklist

**Settings > Overlays on the video > Flight overlays** switches each card on or off and sets its size, position (four corners or the
centre) and opacity.

* **Arm detection:** the arm switch (default channel 5, armed at 1750 us or more, disarmed below 1650, held 0.3 s)
  starts and stops a flight. The statistics start over when you arm and stay readable after you land. The cell count
  of the pack is set here too (for the lowest volts per cell).
* **Flight statistics card:** speed, **height above the arming point**, **current with a limit line**
  (the bar turns red above the limit; default 50 A) as *now / maximum*, plus optional rows: distance from home,
  lowest link quality, lowest volts per cell. A timer in the title shows the flight time; after landing it says
  LAST FLIGHT. Height comes from the GPS altitude relative to where you armed, so expect a few meters of error.
* **Radar:** home in the center, north up, three range rings, the track of the flight and the aircraft with its
  heading. It shows only positions relative to home, no coordinates. The scale grows as you fly farther and does not
  shrink during the flight.
* **Pre-flight checklist:** a card shown while disarmed with one row per check: green tick, red cross, or a gray dash
  when there is no value yet; READY or NOT READY at the bottom. The checks are **rules**, edited like the warnings
  (Settings > Overlays on the video > Flight overlays > *Edit the checks*): condition, thresholds, `and`/`or`, and a label that can hold live
  values such as `{sats}`. Defaults: battery connected, battery full (4.15 V per cell or more), 10 or more satellites,
  link quality 95 % or more, airmode switch on, arm switch off. The card is hidden when nothing is known yet.
  A small **X** in its top right corner closes it without arming; it comes back for the next flight (after you arm), or when you change
  the aircraft, the pack or the checks.

## OSD overlays: sticks, channel bars and the warning status bar

**Settings > Overlays on the video > OSD overlays** controls what is drawn over the video.

* **Stick view:** a card in the same shape style as the other cards. Two pads show roll, pitch, yaw and throttle from the channel
  values the radio sends (a dot, a short trail, and the numbers under each pad: ROL, PIT, THR, YAW), with the stick mode in a
  small chip at the top. Size, position (five places) and opacity are settings. *Stick mode, channels and direction* sets the
  stick mode (1 to 4), which channel is roll/pitch/throttle/yaw (default 1, 2, 3, 4) and lets you reverse any stick axis.
* **Channel bars:** up to eight switch **tiles** beside the pads, two by two on each side (default channels 5 to 8 on the left, 9 to 12 on the right). Each tile has an on/off switch, a
  channel number and a name (defaults ARM, MODE, RTH, PREARM, AIRMODE, HOLD, OSD, BEEP; names up to 12 characters), and it says
  **what the switch is doing**: its **States** are ranges of the channel value with a name and a colour, for example a three
  position switch at 1000 / 1500 / 2000 reading ACRO / HORIZON / ANGLE, or OFF and ARMED. Press *States...* next to a bar to set
  them (up to six ranges; *Preset: two positions* gives OFF and the name of the switch, *Preset: acro, horizon, angle* the usual
  three). A range takes its From value up to, but not including, its To value, in microseconds (1000 to 2000). The ranges
  describe the radio's real values; match them to the modes of your flight controller (AX-HUD reads the radio, not the controller).
  A switch without ranges reads OFF and ON. A small row of dots on each tile shows the positions and lights the one the
  switch is in; an off switch fades back.
* **Flight mode line:** tick *This switch picks the flight mode* on one switch (the starting MODE bar has it) and the card
  shows that switch's state in the line above the pads, next to **FC** and the flight mode the flight controller sends in its
  telemetry (for example ACRO, ANGL, HRZN; the long and short names count as the same mode). A check mark means the two agree; an amber **!** means the
  switch asks for one mode and the controller reports another, for example a mode that did not engage. Without the telemetry
  mode the card shows only the switch. Edit the tiles in *Channel bars...* or **press and hold the stick view** on the video.
  One switch shows or hides the whole group. Settings saved before keep their names and channels and read OFF / ON until you set States.
* **Warning status bar:** one line at the top (or bottom) that lists every active warning, coloured by the worst:
  **critical = red and blinking, warning = amber, info = blue**. Warnings are **rules**, edited like the sound
  rules (Settings > Overlays on the video > OSD overlays > *Edit the warning rules*): pick variables from the list, thresholds, `and` / `or`,
  *Detect switch*, text. A warning is shown **while its condition is true** (a sound rule speaks once when it becomes
  true). Severity is part of the rule text: `!text` critical, `*text` info, `text` warning. A **timeout** (`@5` after the text, or
  the *Hide after* box in the editor) hides a warning N seconds after it turned on even if its condition stays true, for
  example `ch5 >= 1950 -> *ARMED @5`; it shows again the next time the condition turns on. A warning whose input
  disappears (for example the battery value when the aircraft is switched off) is removed instead of staying on
  screen. *Preview the warning bar* shows a sample for four seconds; each rule has a *Test* button.
* **Live values in texts**, for warnings and for spoken rules: `{vbat/6:2}` is volts per cell with two decimals,
  `{up_lq}`, `{sats}`, `{fm}`. A spoken rule such as `vbat / 6 < 3.6 -> battery {vbat/6:2} per cell` says the number.

## How the video is drawn, and measuring lag

The HDMI input is read with Camera2 into a `TextureView`: the frames go from the camera straight into a GPU texture
(hardware accelerated, no copies to the CPU, no bitmap or colour conversion). Rotation and stretch are a GPU matrix.
`TextureView` needs the app's main thread to put each new frame on screen and adds about one frame compared with a
`SurfaceView`, so main-thread work shows up as stutter. Most of the delay is in the radio's HDMI capture, before the app.
Settings > Diagnostics > Show variables prints the frame rate, the gaps between frames and how late the app's own
50 ms loop runs, so constant delay and stutter can be told apart.

## Moving and resizing the cards

**Touch one spot of the video and hold it for 5 seconds** (a swipe, or any movement of the finger, cancels it; nothing happens while the aircraft is armed, over a panel or on the MENU button), or use *Settings > Overlays on the video > Layout of the cards > Move and resize the cards with your finger*, to open an edit mode over the video. The tick, or the back key, returns straight to the video. **Drag a card to
move it; drag the square handle at its bottom right corner to resize it.** The cards you can edit are the stick view, the flight
statistics, the radar, the pre-flight checklist and the live charts (switched-on ones; cards that are only shown at certain moments,
like the radar before a flight or the checklist while armed, are shown while you edit). A card snaps lightly to the screen edges and
can never leave the screen or grow bigger than it. A small see-through strip of icon buttons at the top centre (it hides as little as possible)
holds the **grid** button (a grid is drawn and a card's corner and size snap to 16 dp cells; on by default, the screen edges still win when a
card is close), the **reverse arrow** (*Reset the layout*: every card back in its corner) and the **tick** (done). On the dashboard the strip also has
**+** (add a card), **-** (remove a card) and a **pencil** (edit a value card). The **arrow at the right end** folds the strip to that one small
button and unfolds it again (the choice is remembered), and the strip steps aside by itself while you drag or resize a card. The back key also
finishes editing.

A card's place is stored as a fraction of the free space on the screen, so it stays where you meant it on any screen size; its size is
a factor on top of its *Size* setting (50 % to 250 %, as far as it fits the screen). A card you never touch stays in the corner chosen in
Settings. The layout is shared by all aircraft and is part of the full settings backup. The warning bar keeps its top/bottom setting.

## Live charts

*Settings > Overlays on the video > Flight overlays > Live charts* shows **up to four small graphs**, one per value, of the **last 30, 60 or 120 seconds**.
Each graph has its own scale, its name and unit, the value now, and the ends of its axis. Pick the values from the same list the rule
editor uses (*Charts: choose the values and the time window*); the default is link quality, volts per cell and current. Values with a
natural range keep a fixed scale (link quality is always 0 to 100, a channel 1000 to 2000), so a small wobble stays small; current, speed
and distance start at zero so the height of a punch means something; volts and the rest get a scale that never zooms in closer than a
sensible span. A missing value shows as a gap. Size, place and opacity work like the other cards. The charts start off (switch them on in
Settings) and fill as soon as the app runs.

Two new values come with them, usable in charts **and in rules**: **`height`** (meters above where you armed) and **`dist`** (meters from
home). They exist only while armed, so a rule like `height > 120 -> !above your approved height` (a ceiling warning) is silent on the ground.

## Video page styles

Press and hold the **Dashboard**, **Map + video** or **Video** tile in the MENU (or use Settings > Video > *Video page style*) to choose the look of the video page:

* **Classic**: the page as it was; the numbers in the picture come from the flight controller's OSD.
* **Minimal**: no bars; big speed, altitude and home numbers, the battery and the link float over the video, with a compass strip at the top.
* **Dashboard bars**: a top bar (mode, aircraft, link, satellites, signal; cell and pack volts, percent and current) and a bottom bar (speed, altitude, home, heading, timer).

Minimal and Dashboard bars draw the numbers in AX-HUD from the telemetry, so switch the same items off in the flight controller's OSD. The accent follows the theme and the corners follow the card shape. They show on the video page only, not on the Dashboard or the map page.

**Each style has its own cards.** The cards (charts, radar, statistics, checklist, sticks), the warning bar and the return reserve card are set for each style on its own: whether they are on, their size, opacity, corner or free place. A style that you choose for the first time starts as a copy of what Classic has, then it is yours. What a card shows (the chart values, the statistics rows) is shared. To add or remove cards of the style in use, either switch them on or off in Settings, or open the layout editor (touch one spot of the video and hold it for 5 seconds) and press the **+** button (*Add or remove cards...*): both change the same settings, so they always agree. The cards of every style go with the aircraft, like the rest of the layout.

## Dashboard: a second page with cards only

The **Dashboard** tile in the MENU switches to a second page with no video (and the camera rests); the same tile, now named **Video**,
switches back. The page you left is the page the app starts on. It is meant for pilots in goggles, who do not use the HDMI input, and for a
second pair of eyes beside the pilot. The warnings, the connecting banner and the MENU button stay on top of it, and a replay of a flight log
runs on it too.

* **Cards.** Horizon, compass, flight statistics, radar map, live charts, stick view and any number of **value cards**. The statistics,
  radar, charts and sticks are the same cards as on the video, and take their rows, channels and chart values from the same settings.
* **Horizon.** An artificial horizon from the pitch and roll angles of the flight controller (smoothed a little: telemetry arrives a few times
  a second). INAV counts a nose down pitch as positive, and the horizon follows that. Settings > Dashboard has *Horizon: invert pitch* and
  *invert roll* for a flight controller that does it the other way: tilt the aircraft nose down on the bench; the horizon should show more
  ground. The raw gyro rates are not sent in telemetry (only the blackbox has them), so the horizon shows angles, not rates.
* **Compass.** A rose that turns with the heading (the flight controller's yaw, or the GPS course when there is no yaw), the heading in
  degrees, and a green marker that points the way home, with the distance.
* **Value cards.** Pick any value (the same list as the rule editor), give it a label and a unit, choose the decimals, and set an amber
  and a red limit with the side that is bad (a battery gets worse downwards, a current upwards). A text value such as the flight mode is
  shown as text. The first dashboard has the cell volts, the current, the link quality and the flight mode.
* **Layout.** **Touch one spot of the dashboard and hold it for 5 seconds** (a swipe, or any movement of the finger, cancels it), or use Settings > Dashboard > *Edit the dashboard layout*, to open the same editor as the video cards (the tick, or the back key, returns straight to the dashboard; on the dashboard the hold works even in flight, because it hides no video): drag a card, drag its square
  handle to resize it, and use *Add a card*, *Remove a card* and *Edit a value card* in the bar. *Reset the dashboard layout* brings back the
  first dashboard. The layout is part of the settings backup.

  <img width="750" height="1000" alt="Example dashboard layout for fixed-wing flying" src="https://github.com/user-attachments/assets/b166e994-a24f-42f5-8d2a-b7b36cb59e1a" />

*Example dashboard layout for a fixed-wing aircraft. It can also support instruction when a field monitor displays the HDMI video feed.*

## Map + video: a third page

The app has three main pages: the **video** page, the **Dashboard** and **Map + video**. Switch with the MENU tiles; the page you left is the page the app starts on.

* **One large, one small.** Either the map or the video fills the screen and the other is a small window. **A tap on the small window swaps them.** The camera is never restarted by a swap, so the video does not drop. The choice is remembered.
* **Move and resize the small window.** Drag it to move it; drag the white triangle in its corner, or pinch with two fingers, to make it bigger or smaller. The place and size are remembered and the map and the video share the same slot.
* **The map.** It is the same map as under the 3D replay (street, satellite or terrain, Settings > Display), north up, with your track, the aircraft arrow, home and range rings (circles at fixed distances from home, so you can see how far out the aircraft is). It can be dragged and pinched, and the chips *Home* and *Height* sit at the top.
* **Buttons.** With the map large: the kind of map, *Save this area for offline* (about 1.5 km around the view, from a wide view down to the sharpest zoom, up to 1200 tiles, into the cache the replay map uses), *Follow aircraft*, *Show home*, *Range rings* and zoom. They fade away after five seconds without a touch; touch the map to bring them back.
* **Download a map area before the flight.** *Download area...* on the map page (and Settings > Display > *Download a map area...*) takes a centre typed or pasted as `36.8121, 34.6415` (decimal comma, N/S/E/W letters and `;` also work; *Use the map center* fills it from the map), a radius of 0.2 to 10 km and the sharpest zoom (12 to the most the map type has, 16 by default). It shows the number of tiles and about how many MB before anything is fetched, then downloads one tile at a time from the widest zoom to the sharpest, with a Cancel button; a stopped download still leaves a usable map. At most 3000 tiles at once: the public tile servers ask for no bulk downloading and the cache keeps about 80 MB. Tiles that are already on the radio are skipped. Without a GPS position the map shows the area downloaded last (or the centre typed with *Show on the map*) and remembers it; the first GPS fix then takes the view over. The logic is in `MapDownload.java`, tested by `MapDownloadTests`.
* **Replay here.** Start a replay (Settings > Flight logs > *Flight logs: list, replay and delete*) while this page is showing and it plays on the map: the aircraft and the track flown so far, the replay bar at the bottom (play, pause, speed, scrub), and the footage window if the flight was recorded. The page keeps its clean look (no cards or sticks) and the live camera window is hidden until the replay ends. The 3D view and its camera buttons are not used here.
* **Works before arming.** As soon as the telemetry has a GPS fix (5 or more satellites) the map shows tiles and the aircraft. The home point, range rings and track begin when the flight starts (arming).
* **A clean picture.** On this page the cards, sticks, warning bar and approval-window chip stay away. The spoken warnings go on, and the link-loss and return-reserve cards still appear because they are safety alerts.
* **Limits.** The small map is north up only; the video latency lab's *SurfaceView* option cannot be shown on this page (the video window stays black; the video page works as before); a replay started from another page covers the screen with the 3D view (one started here plays on the map). Without a network only tiles already in the cache are shown, so save the area at home or at the field first. If the page ever fails, it switches itself off, says why (the full error is in Diagnostics), and a crash while it was starting keeps it off at the next start.

## Find craft: where it was, and hot or cold

For an aircraft that is down. The MENU tile *Find craft* opens a page that does nothing by itself: no voice, no pop-up, no crash detection.

* **The position.** The radio has no GPS, so the page shows the numbers to carry to a phone: the coordinates in large type (for example `36.812346, 34.612346`), the distance and bearing from home, height, speed and satellites. *Copy position* puts the coordinates on the clipboard, and *Open in a maps app* hands them to a maps app on the radio, if it has one. The position shown is, in this order: the live position while the aircraft still sends a GPS fix (with 5 or more satellites); else the last position received in this flight, with how long ago it came; else the position saved in `last_position.txt` by an earlier flight. When the live position and the last one in flight are more than 5 metres apart (a receiver that lies upside down can drift 10 metres), the last position in flight is shown as a second line.
* **The map.** Under the coordinates, the craft is drawn in the middle of the satellite tiles that are already saved on the radio (the cache that *Download area...* and the live map fill). It never uses the network: with no saved satellite tile at that place, it says so. It starts at the sharpest saved zoom, can be dragged and pinched (the + and - buttons zoom in steps, the crosshair button goes back to the craft), shows a scale bar and the imagery's credit line, and marks the last position in flight in amber when it differs from the live one.
* **Hot or cold.** A bar and a word (*Cold*, *Cool*, *Warm*, *Hot*) show how strongly the radio hears the aircraft, from -105 dBm (empty) to -45 dBm (full): the downlink signal strength when the aircraft sends it, else the stronger of the two uplink antennas. The number is smoothed over about a second, and *Getting warmer*, *Getting colder* or *Steady* compares it with three seconds ago (a change of 2 dB or more counts). With no telemetry for 3 seconds the page says *No signal*; an aircraft that is switched off, or has no battery left, sends none, and then only the position helps. Walk slowly: trees, hills and the ground weaken a radio signal, so it is a hint and not a direction.
* **Beep.** *Beep: on* beeps from the radio's speaker, slowly when cold and about ten times a second when hot, only while the page is open. It is off until you switch it on, and the choice is remembered.

## Video recording (test)

**Settings > Expert > Video recording (test)**, off by default. **Recording**: *Off*, *While armed* (a file from arming to disarming) or *Record button* (a round button on the video screen, with or without arming; tap to start and again to stop; a REC pill shows the time).

* The recorder is a **second stream of the camera** (H.264, MP4), always running while a mode other than Off is chosen, so starting and stopping never restarts the camera. Measure the video delay with it on and off before you rely on it in flight. If the camera will not accept the second stream, the app records nothing and says so.
* The file is the clean camera picture, without the instruments (they are drawn again from the log in the replay). It is saved next to the flight logs as `AX-HUD-VID_<time>.mp4`; the eight newest are kept, and it stops before the storage is full (500 MB free are kept).
* **Recording turn.** If a player shows the file sideways, change *Recording turn* (0, 90, 180 or 270 degrees; it is added to *Rotate video*; the default 270 is right for the AX12) and record again.
* **In the 3D replay,** a recording made at the same time as a logged flight plays in a small window, in step with the replay (play, pause, seek and speed). The window can be dragged, resized, and the video can be nudged 0.1 s earlier or later (the clocks of the log and the recording differ slightly; the nudge is remembered).
* A recording shows where you fly: do not publish it without thinking.

## Sunlight theme

In direct sun the glare lifts the black of an LCD, and light text on a dark background washes out. The **Sunlight theme** turns the
screens round: dark text on light backgrounds, nearly solid so that the video behind cannot spoil it. Switch it on with the **Sunlight
tile of the MENU** (a quick switch that shows the new look at once) or in *Settings > Display > Sunlight theme*; the choice is kept and is
part of the settings backup.

* **What changes:** the MENU, Settings, the sound, warning and check rules, About, the flight logs, the packs and the position pages, the
  welcome guide, the dialogs (also the clock dialog), and the **dashboard page** with all its cards (the horizon keeps its sky and ground and
  only gets a light frame).
* **Warnings get stronger:** in the status bar, on the video and on the dashboard, a critical warning is a saturated red, a warning a bright
  yellow with black text, information a deep blue; the bar has a thick outline, bigger bold text and thicker marks.
* **What does not change:** the cards over the video (statistics, radar, checklist, charts, sticks), the banners and the layout editor keep
  their look. The colours are checked by tests for contrast (text on its background at least 6 to 12 times as bright or dark as the
  background for the main text, at least 4.5 for the signal colours).

## Splash screen

The start-up splash is drawn and animated in one view (about 2.9 seconds; a tap or Back skips it; *Settings > Display* can switch it off). The
frame around the logo draws itself along its cut-corner outline, two corner brackets close it, the logo grows in under a passing light, a
tag slides in, the title **AX-HUD** appears letter by letter in Teko and catches a light that runs across the letters only, a line draws
under it, the tagline follows, and the version chip draws itself last. The timing is plain Java with tests (`SplashTimeline`); the
animation reads nothing from the radio and the app starts up behind it, so it costs no waiting. Android's own start-up screen already
shows the same navy, so there is no white flash before it.
