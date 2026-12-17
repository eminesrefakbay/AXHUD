# Privacy

[Back to the README](../README.md) · What the app uses and what leaves the radio.

## Privacy

Permissions: the **camera** (the HDMI input reaches Android as a camera), **internet** and **install packages** (the update check and the update you ask for, and the map tiles of the 3D replay), and, on Android 9 and older, **storage read and write**, used only to save a screenshot (triple tap on the top edge)
to `Pictures/AX-HUD`; Android 9 lists them as two switches and the app asks for both. For the **antenna tracker**: Bluetooth, and the location permission,
asked once and only to search for the tracker (Android requires it for Bluetooth searches; the app does not read the location). If a screenshot cannot be saved, *Settings > Diagnostics*
shows why in the events.

**Map tiles.** When you open a 3D replay, the app asks the tile server of the chosen map type (OpenStreetMap, OpenTopoMap, Esri, or your own address) for the map tiles that cover the flight. The server sees your IP address and which area you look at, which is where you fly. The Map + video page asks the same servers for the tiles around your position while it is open, also before arming. A video recording (a test option, off by default) is saved on the radio and shows where you fly. The built-in map types use public tile servers without a key; check the terms of the one you use, and use the custom address for a provider you have an account with. Switch it off in *Settings > Display > Map under the 3D replay* (or with the Map button in the replay) and nothing is requested; tiles already in the cache stay on the radio. **Hills in 3D** also asks AWS Terrain Tiles (public elevation tiles on Amazon S3) for a few small files that cover the flight; that server also sees your IP address and the area. The documentation of that data says the bucket is meant for use from AWS cloud machines, so check its terms for your use, and set Hills in 3D to Off to stop the requests. A key you put into a tile address is saved in the settings backup.

GPS coordinates are shown on screen. When a GPS fix is available, the app also saves the last known position to `last_position.txt` in its app folder, including during flight and when the link is lost; this is independent of flight logging. If you enable flight logs (off by default), those CSV files can also contain GPS positions. Three taps on the top edge (away from MENU) save a full-screen PNG, including any visible coordinates, to `Pictures/AX-HUD`. These files stay on the radio unless you copy them elsewhere. Do not commit flight logs or screenshots that show where you fly.
