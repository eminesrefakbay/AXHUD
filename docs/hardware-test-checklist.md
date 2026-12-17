# Hardware test checklist (AX12)

[Back to the README](../README.md) · What the automated tests cannot check. Do it on the bench first: **propellers off and the flight battery disconnected**. A flight test comes last, with your own approval for the flight and in daylight.

Tick what passes. Where a step fails, file a bug report from *Settings > Diagnostics > Bug report* right afterwards, see [Troubleshooting](troubleshooting.md#diagnostics-and-bug-report).

## Telemetry (bench)

| Step | Expected | Where to look |
| --- | --- | --- |
| Power the aircraft and the radio link, open the app | `link state: CONNECTED` within about 12 s of the app start | *Show variables* |
| Switch the arm switch on with the aircraft powered | The values move; `bat_age`, `gps_age`, `link_age` stay under 2 s | *Show variables* |
| Switch the aircraft off (receiver off), leave the radio on | After 1 s `TELEMETRY LOST`; after 5 s the values disappear; with the arm switch on, NO BATTERY DATA and NO GPS DATA | Warnings, *Show variables* |
| Switch the aircraft on again | `RECOVERING`, then `CONNECTED` after 1 s; the values return | *Show variables* |
| Indoors, no GPS fix | No position, no `0,0`; `sats` low or 0; `gps_age` keeps small as long as frames come | *Show variables* |
| Compare battery voltage, GPS and mode with the flight controller's OSD | Same figures (voltage within 0.1 V) | OSD |
| Look at `CRSF checks:` after 10 minutes | The counters of impossible values stay at 0 or very small | *Show variables* |
| Look at `CRSF frames dropped in the queue` after 10 minutes | 0 | *Show variables* |

## Connection and lifecycle

| Step | Expected |
| --- | --- |
| Leave the app with the Home button and come back within a minute | The link keeps running (no new start), values continue |
| Leave the app, wait until the link has been stopped, come back | A new start, `STARTING` then `CONNECTED` |
| Open and close the app quickly five times in a row | No crash; at the end the link is `CONNECTED` or starts again |
| Let the AX12 go to sleep (screen off) for one minute and wake it | The link recovers by itself; if not, note what the *Show variables* page says (`link state`, `radio config`) |
| Pull the radio's serial link or restart the radio while the app runs | `TELEMETRY LOST` and a warning, no crash; after the radio is back the link recovers or the app says so |
| Start the app with the radio switched off | A clear message that the radio link did not open, no crash |

## Video (HDMI) and camera

| Step | Expected |
| --- | --- |
| Start with no HDMI signal | The sticks and cards work, a message about the missing video; no freeze |
| Unplug HDMI while it shows video, then plug it in again | The picture comes back without restarting the app |
| Plug the camera in after the app started | The picture appears (or the message says what is wrong) |
| Camera that does not start (another app holds it) | A message, the HUD keeps running |

## Logs and replay

| Step | Expected |
| --- | --- |
| Arm, move the sticks for 2 minutes, disarm | One new log; the list shows rows, no "rows lost" line |
| Arm and, while armed, force-close the app (Android *Force stop*) | The next start shows the log as not clean; the replay plays it up to the last second |
| Fill the storage to under 20 MB free and arm | No log and a message "Storage is almost full"; the radio link and the screen stay normal |
| Replay a flight and compare the track and the battery curve with the OSD or the video | The same track and the same voltages |

## Long session

| Step | Expected |
| --- | --- |
| Leave the app running for 2 hours with the radio and the aircraft on (props off) | No restart, `CRSF frames dropped in the queue` still 0, the app still responds, the memory shown in Android's app info did not grow without limit |
| One flight of 20 minutes with the log on | A clean log, `actual_rate_hz` close to the chosen rate, `dropped` 0 |

## What to send if something fails

The bug report (Settings > Diagnostics), the failing step above, and the time it happened.
