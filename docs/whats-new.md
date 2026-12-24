# What's new in AX-HUD

[Back to the README](../README.md) · What changed in each release. The full list is in [CHANGELOG.md](../CHANGELOG.md).

## What's new

**1.17.8 (23 December 2026): colour themes and night mode, Sleek as the default look, a Find craft map you can drag and zoom, and a hardening pass (data watchdog, rules, speech, home, last position)**

* **More per aircraft.** Each aircraft now also keeps its kind (Quad, Plane or VTOL), its 3D model, FPV tilt, horizon and reticle, the return reserve, and which cards are on with their opacity. A new aircraft can start as a Quad, a Plane or a VTOL, and with more than one aircraft its name shows on the video screen: tap it to switch (not while armed).
* **Colour themes and night mode.** Five accent colours and a picker, five box and button background colours and a picker, and a dim-red night mode for the panels, the cards and the video. Sleek is the default look, the MENU button is three dashes, and the Find craft map can be dragged and zoomed.
* **Layout fixes.** Settings and rule panels are more solid, the pre-flight card is opaque, the window chip no longer covers a card, and the Map page buttons line up.
* **Hardening.** A watchdog says NO DATA FROM THE RADIO when the feed stops; rules cope with missing values (and the `cell` value stays below 2.5 V per cell); the rule editor warns about unknown variable names; speech tells you when it is dead and restarts; home improves while you stand at the launch point and a re-arm in the air keeps it; the last-position note is saved at disarm, synced, and carries the age of the fix.
* **Sleek look.** *Settings > Display > Shape > Sleek, lit edges* gives every card, tile, row and button rounded corners, a lit top edge and a soft lift: a quiet 3D look. The default look is unchanged.

**1.17.7 (22 December 2026): Find craft, a full-screen menu, replay on the map page, and no freezes without video**

* **Find craft.** A new MENU tile shows the position to look at (copy it, or open it in a maps app) on a map of the satellite tiles you have saved, and a hot-or-cold bar of the radio signal, with an optional beep. The MENU is now full screen and see-through: twelve tiles in four columns and three rows, with a new *Warning rules* tile. See [Find craft](screens-and-pages.md#find-craft-where-it-was-and-hot-or-cold).
* **Replay on the Map + video page.** Start a replay while that page is showing and it plays there: the map shows the replayed aircraft with its track, the replay bar controls it as usual, and the footage window plays your recording. Other pages still open the 3D view. See [Map + video](screens-and-pages.md#map--video-a-third-page).
* **No freeze without a video signal.** Opening, listing and closing the camera now run on the camera thread, so the sticks and cards keep working when no HDMI signal comes (camera error 2).
* **Telemetry you can trust.** Impossible CRSF values are dropped and counted, the age of each kind of data and the link state are variables, and the default warnings say NO BATTERY DATA or NO GPS DATA when it stops while armed.
* **Better flight logs and verifiable releases.** Logs count rows with old data and the time the link was lost; releases carry a bill of materials, the certificate fingerprint and an attestation.
* **Disarming no longer holds the screen up** (the log writer is woken at once), and **the replay starts at once**: the search for the recording runs in the background.

**1.17.6: video recording and the Map + video page**

* **Setup wizard.** The first start opens eight short, skippable pages instead of text: language, picture (turn and fit while you look), radio link, aircraft and battery (the cell count can be read from the battery), arm switch (flip it and the app finds the channel and thresholds), and the voice. Run it again from Settings > About. See [Setup wizard](settings-and-setup.md#setup-wizard).
* **Map + video, a third page.** The MENU tile *Map + video* opens a page with a live map and the video together: one fills the screen and the other is a small window, and a tap on the small window swaps them (the choice is remembered). No cards, sticks, warning bar or approval chip sit over the picture on this page. See [Map + video](screens-and-pages.md#map--video-a-third-page).
* **Video recording (test).** Settings > Expert > Video recording: Off, While armed, or a Record button on the video screen. The file is the clean camera picture (MP4) and plays in a small window in the 3D replay, in step with the flight. See [Video recording](screens-and-pages.md#video-recording-test).

**1.17: hills under the 3D replay (1.17.0 to 1.17.3)**

* **Ribbon off and the FPV camera angle (1.17.3).** The trail button in the replay has a third choice, Off, which draws no ribbon (and no colour legend): a clean view for video. The FPV camera of a quad looks up from the nose by an angle you set in Settings > Display > FPV camera angle (default 25 degrees), or by dragging up or down in the FPV view; the value is remembered. Planes look along the nose.
* **Hills fitted to the flight (1.17.2).** The log height and the elevation data differ by some metres, so the ribbon could dip under the ground. The aircraft cannot be under the ground, so the hills are lowered (by up to 60 m, never raised) until the lowest point of the flight is a metre above them. Settings > Display > Fit the hills to the flight turns it off.
* **An FPV camera in the replay (1.17.1).** The camera button has a fifth view, FPV: the eye sits on the aircraft and looks along its nose, tilted up 25 degrees for a quad (none for a plane), and the horizon turns with the roll, like the video of the flight. It goes well with the satellite map and Hills in 3D: choose Satellite as the map type and leave Hills in 3D on.
* **The ground rises and falls.** The map in the 3D replay now lies on hills: a rough shape of the real land, to look at, with no contour lines and no labels. The heights are not exact and the flight line keeps the heights that were logged, so the ribbon can show through a hill. Settings > Display > Hills in 3D: Off, Real size, Twice as high, Three times as high (twice or three times shows flat land better). The heights come from the public AWS Terrain Tiles (a few small files per flight, kept on the radio); without them the ground stays flat. The camera never goes below the ground.

**1.16: a map under the 3D replay (1.16.0 and 1.16.1)**

* **A real map on the ground of the 3D replay.** Map tiles are laid on the ground under the ribbon, in perspective, as a **street map** (OpenStreetMap), a **terrain map** with contour lines and shading (OpenTopoMap), **satellite pictures** (Esri World Imagery) or tiles from a tile address of your own, so you see where the flight went: the field, the road, the trees. The tiles of a flight are loaded once, when you open its replay, and kept on the radio, so the map also shows at the field without a network. The Map button in the replay opens a short menu (Off, Street map, Satellite, Terrain); Settings > Display has the switch, the map type and the custom address. If no tile can be had, the corner of the view says why (no network, or the answer of the server). The grid comes back when there is no map.

**1.15: flight tools (1.15.0)**

* **Return reserve.** A card on the HUD compares what is left in the pack with what the flight home needs, with a voice call before the margin is gone. The numbers belong to each pack (Settings > Packs).
* **Manoeuvres and a dive report** in the replay (dives, rolls, flips, with marks on the scrub bar), a **flight summary** page, and **export** as GPX, KML, CSV or report text, with an option to take the GPS positions out.
* **Backup and restore** with a choice of what goes in, the date of the last backup and a 30-day reminder.
* **A layout for each aircraft**, with a switch to turn it off.

**1.14: the replay player (1.14.0)**

* **A video-player bar.** A full-width scrub bar with a mark for every event, Stop, previous and next event, 10 seconds back and forward, Play or Pause, the
  speed (0.5x to 8x) and Loop.
* **A rail on the right** with Close, the camera (Chase, Orbit, Pilot, Top), the aircraft, the trail colour (speed or height), Cards on or off and a snapshot.

**1.13: the 3D flight replay (1.13.0 to 1.13.4)**

* **3D replay.** A replayed flight is drawn in 3D behind your cards: a speed-coloured ribbon over a flat ground with a horizon and a grid, the
  aircraft, a green HOME ring and flags at take-off, every flight-mode change, the end of the approval window, the farthest point, the highest
  point, the top speed and the landing. See [3D replay](flight-logs-and-replay.md#3d-replay).
* **Smooth motion.** The log holds a position and an attitude about once a second; the aircraft moves on a smooth curve through those points
  (frame-rate independent), so there are no steps and no corners.
* **Four cameras, two models.** Chase, Orbit (drag to turn, pinch to zoom), Pilot and Top; the aircraft can be drawn as a quad or as a plane.
* **The replay bar hides itself** after four seconds and comes back on any touch, so it does not cover the sticks and the bottom cards.
* **Fixed (1.13.2):** the 3D model showed the pitch the wrong way (the log holds pitch positive with the nose down).
* **Easier to read (1.13.3, 1.13.4):** an arrow along the heading at the aircraft's own height, a triangle on the ground, a plane and a quad made of
  filled shapes, slightly bigger models and a higher chase camera.

**1.12: tabbed settings and honest logs (1.12.0 and 1.12.1)**

* **Settings in tabs with a search field** (1.12.0); the two Diagnostics groups were merged into one.
* **Fixed (1.12.1):** the three RSSI columns of a flight log were written as unsigned bytes (-201 instead of -55 dBm); the real log rate is
  reported; `win_left` is in minutes and negative after the window ends; the column descriptions were corrected. New: [Reading a flight log](flight-logs-and-replay.md#reading-a-flight-log).
* Community files: issue templates and `SECURITY.md`.

The full list is in [CHANGELOG.md](../CHANGELOG.md).
