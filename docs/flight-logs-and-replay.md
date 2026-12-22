# Flight logs and replay

[Back to the README](../README.md) · Recording a flight, replaying it in 3D, reading a log and the checks around the flight.

**On this page**

- [Flight logs and replay](#flight-logs-and-replay)
  - [3D replay](#3d-replay)
  - [Reading a flight log](#reading-a-flight-log)
- [Around the flight: last position, approval window, packs and debrief](#around-the-flight-last-position-approval-window-packs-and-debrief)

## Flight logs and replay

**Settings > Flight logs** (off by default) writes a log of every flight, from arming to disarming (the arm switch you set under
*Arm detection*). One CSV file per flight, named like `AX-HUD_2026-11-07_14-55-33_Akb7custom001.csv`, in the app's own folder
`Android/data/dev.ax12.announcer/files/flights/` on the radio (no storage permission needed; copy it out over USB, or open it in a
spreadsheet). The top of the file lists the app, the aircraft, the pack, the cells and the arm switch; the last line is a summary.

* **Values.** *Values in the log* lists every channel and telemetry value the radio publishes (the same list as the rule editor), each with a
  tick box. Presets: *Replay set* (every standard value, the starting choice), *Everything* (adds the advanced ones) and *None*. The list
  warns when a replay would miss something (the arm channel, the sticks, position, speed, current, link, volts or a heading).
* **Rate.** 1, 2, 5, 10 (default) or 25 rows per second. About 10 MB an hour at 10 rows a second with the replay set.
* **Safe by design.** The log is written on its own thread. If the storage is slow the rows are dropped and counted (the last line says
  how many); if it fails, or less than 20 MB is free, logging stops and Settings says why. Nothing a log meets can reach the radio link or
  the screen. The file is flushed every second and closed when you disarm or leave the screen, and a file that was cut off is still
  readable. Only the newest 20, 50, 100 or 200 flights are kept (*Flights to keep*).
* **Flight list.** *Flight logs: list, replay and delete* shows each flight: date, aircraft, length, pack, highest point, farthest
  distance, top speed, peak current, lowest cell, mAh used. Each can be replayed or deleted; the flight being recorded is marked.
* **Replay.** The statistics, radar (with the track), stick view, channel bars and charts are drawn from the log by the same code that
  draws the live flight, over a dark backdrop with a red REPLAY tag (the video is not part of the log; a recording made at the same time plays in a small window, see Video recording). A bar at the bottom has Close, Play or
  Pause, the speed (1x, 2x, 4x, 8x), the camera and model buttons of the 3D view, a scrub bar and the time; it fades out after four seconds and
  comes back when you touch the screen. Seeking rebuilds the statistics and the chart from the start of the log, so
  they are right at any position. There is no voice and no warning bar in a replay, and arming the aircraft ends it at once.
  A card shows only what the log holds: with fewer values chosen, some cards stay empty (a toast names what is missing).
* **Privacy.** A log contains GPS positions. It stays on the radio unless you copy it. Do not publish a log that shows where you fly.


### 3D replay

When the log holds a position (a GPS fix with at least 6 satellites), the replay shows the flight in 3D behind the cards. The cards, charts and
scrub bar work as before; a log without a position shows a short note and the old replay.

* **A map under the flight.** The ground is a map: a street map (OpenStreetMap, the default), a terrain map (OpenTopoMap), satellite pictures (Esri World Imagery) or the address of your own tile server (Settings > Display > Map type, and Custom tile address). The terrain and satellite maps stop at zoom 17, because those servers have no sharper tiles. The tiles that cover the flight (up to 144, a few MB) are fetched once, with an identifying User-Agent and two connections at most, and kept in the app's cache folder (trimmed at 120 MB, oldest first), so a flight you opened at home shows its map at the field. Without a network and without cached tiles the ground is plain, with the grid. The credit of the map shows at the bottom left. With **Hills in 3D** (Settings > Display, on by default) the ground is also a rough 3D shape of the land, with no contour lines or labels: elevation tiles (AWS Terrain Tiles, zoom 13 or lower, up to 16 files) are fetched once per flight and kept in the cache, the camera stays above the ground, and the aircraft, drop lines, flags and the HOME ring stand on it. The heights are for looking and not exact, the ribbon keeps the logged heights and can show through a hill (there is no depth buffer), and without the elevation tiles the ground is flat. Choose real size, twice or three times as high.
* **What you see.** A ribbon coloured by speed (blue when slow, then green, yellow, orange, red above 110 km/h), a flat ground with a grid and a
  horizon, a green HOME ring where the log starts, thin drop lines to the ground (height at a glance), the aircraft, and flags: take-off, each
  flight-mode change, the end of the approval window, the farthest point, the highest point, the top speed and the landing. Flags never cover each
  other. An orange arrow at the aircraft's height and a triangle on the ground show which way the nose points.
* **Cameras.** One button on the replay bar: **Chase** (behind and above, follows with a delay; shows the last minute and the next 20 seconds),
  **Orbit** (drag to turn, pinch to zoom; the whole flight) and **Pilot** (fixed at home, the lens closes in as the aircraft goes away). A seek
  puts the camera at the new place at once.
* **Model.** Another button switches the aircraft between a **Quad** (long body, battery, camera, orange front arms, props) and a **Plane**
  (fuselage, wing with a red left and a green right tip, tail plane, fin, orange nose). The choice is remembered and is part of the settings backup.
* **Smooth motion.** The log changes about once a second, so the aircraft is moved on a smooth curve through the logged points (a cubic Hermite
  curve for the position, a quaternion curve for the attitude) and the view runs its own clock on every screen frame. It looks the same at 30 and
  60 frames a second. It cannot show what the log does not hold: a flip or a sharp turn shorter than a second is smoothed, and attitude and position
  come in separate packets up to a second apart. A faster telemetry ratio (1:16 or 1:8) gives a sharper replay.
* **Angles.** The log holds pitch positive with the **nose down** (fast flight reads +30 to +47 degrees), and the 3D view turns it. Yaw is the
  heading from the flight controller; roll is taken as positive with the right side down.
* **Limits.** Drawn with the canvas, not OpenGL (it is fast on the AX12); no event markers on the scrub bar yet; flag texts are in English.

### Reading a flight log

* **Rows.** Up to 20 per second, because the radio is polled every 50 ms. `rate_hz` in the header is the setting; `actual_rate_hz` in the
  last line is what the flight really got. The log ends with a line of totals that the app computed from the rows themselves.
* **How fresh the values are.** The channels (sticks and switches) change about 18 times a second. Everything the aircraft sends back (battery,
  current, GPS, attitude, vertical speed) changes only when the link sends it. With ExpressLRS at 150 Hz and a telemetry ratio of 1:32 that is
  about once a second, so most rows repeat the last value, and the battery voltage moves in steps of 0.1 V. Choosing more rows per second adds
  nothing; a faster telemetry ratio (1:16 or 1:8) gives a sharper log.
* **How good the recording is.** The last line also has `dropped` (rows lost because the storage was too slow), `stale_gps`, `stale_bat` and
  `stale_link` (rows written while that kind of telemetry was older than 3 s) and `lost_ms` (how long the link was reported lost). The log list
  shows a line under the numbers when something was wrong: rows lost, a rate below the one asked for (the app skips rows when it cannot keep up),
  old telemetry or lost time. A log from an older version, or one that was cut off, has no such counters and shows no such line.
* **When the data reaches the disk.** Rows are written by their own thread and pushed to the storage about once a second, and the file is synced to the disk when the flight ends. If the app is killed in the middle of a flight, at most the last second is missing. If the storage refuses a write (full or removed) or the final sync fails, logging stops with a message and the flight and the screen go on; what was already written stays readable. The replay holds the last row between two rows and does not invent positions in between; a flight longer than about 70 minutes at 20 rows a second is thinned (every second row) to keep the memory small.
* **A log that was cut off** (the app was stopped while writing) is read up to its last whole line: a half-written last row is not used, so it
  cannot put a wrong value into the replay or the totals. `t_ms` is the app's own clock in milliseconds from the start of the flight and never jumps;
  the wall-clock time of the start is in `started` and `started_ms` in the header, and that is what a video recording is lined up with.
* **Signal.** `up_rssi1`, `up_rssi2` and `dn_rssi` are dBm (negative: -55 is strong, -90 is weak). `dbm` is the radio's own signal figure: a small
  positive number, not dBm, higher is stronger. `lost` is the radio's heartbeat: 0 means the receiver is lost, a steady number such as 5 means
  the link is alive. `tx_power` is in mW and drops by itself with dynamic power.
* **Logs from versions before 1.12.1** show the three RSSI columns wrongly, for example -201 for -55 dBm. The true value is the absolute value
  minus 256 (|-201| - 256 = -55 dBm).
* **`win_left`** is the minutes left in the approval window, negative once it has ended (minutes over), and empty before it opens or when it is
  off.
* **`pitch`, `roll`, `yaw`** are degrees from the flight controller's attitude. Pitch is positive with the nose down, yaw is the heading (-180 to 180).
* **`fm`** is the flight-mode text of the flight controller: `ANGL`, `ACRO`, `HOR`, `RTH` and so on. `OK` means disarmed and ready; `!ERR` means
  disarmed with arming disabled (for example the arm switch is still on after an automatic disarm).

## Around the flight: last position, approval window, packs and debrief

* **Last known position.** When the link is lost in flight (telemetry stops or the uplink quality is zero for 1.5 seconds, after the link had
  been good with a GPS fix), a card appears in the middle of the screen, on the video and on the dashboard: how long ago, the coordinates,
  the distance and bearing from home, height and speed. The voice says *Link lost, last position 412 meters south west of home, height 80
  meters*. The position is saved at once in `last_position.txt` in the app's folder on the radio (the folder of the flight logs, one level
  up), and refreshed every 5 seconds in flight, so it survives a restart. It stays on the screen until the link is back or you close it,
  also after you disarmed. *Settings > Landing, link loss and packs > Last known position* shows the file, copies the coordinates and opens
  them in a maps app when the radio has one. The MENU tile *Find craft* shows the same position, and the live one when the aircraft still sends it, with a hot-or-cold bar of the radio signal (see [Find craft](screens-and-pages.md#find-craft-where-it-was-and-hot-or-cold)).
* **Approval window.** *Settings > Approval window*: opens at, closes at (or *Two hours from now*), and the minutes at which to warn
  (default 30, 15, 10, 5, 2, 1). It repeats every day, may cross midnight and uses the clock of the radio (shown in the settings, so you can
  check it). A small chip under the MENU button shows the time left (yellow under 15 minutes, red under 5 and after the end). While the
  aircraft is armed the voice speaks each mark, speaks the end and repeats it every minute, and warns when you arm outside the window. The
  value `win_left` (minutes left) is available to value cards, charts, rules and logs.
* **Totals of a flight.** Distance flown (ground speed over time), energy (volts times amps over time) and capacity are added up from arming
  on and kept after landing. The values `flown_km`, `energy_wh`, `wh_km` and `mah_km` can be used in value cards, charts, rules and logs. The
  flight log footer holds `distance_km` and `energy_wh`, and the flight list shows distance, energy, Wh/km and mAh/km (for logs written
  before, they are worked out from the rows when the list opens).
* **Pack book.** Every flight of 20 seconds or more is added, when you land, to the pack that is selected: flights, flying time, mAh, Wh, km,
  efficiency, full charges (when the pack has a capacity), lowest cell and the last ten flights with the voltage the pack rested at four
  seconds after landing. *Settings > Landing, link loss and packs > Packs*. The book is part of the settings backup and does not depend on the
  flight logs.
* **Voice debrief.** Four seconds after landing: *Flight time 12 minutes 14 seconds. Distance 11.8 kilometers. Used 2918 milliamp hours.
  Efficiency 21.1 watt hours per kilometer. Lowest cell 3.40 volts. Resting cell 3.81 volts. Pack Li-ion 1, flight 4.* What is not known is
  left out. It has its own switch.
