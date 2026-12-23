<p align="center"><img src="docs/logo.png" width="160" alt="AX-HUD logo"></p>

<p align="center"><b>English</b> · <a href="README.tr.md">Türkçe</a> · <a href="README.de.md">Deutsch</a> · <a href="README.zh.md">中文</a></p>

# AX-HUD: AX12 video monitor, HUD and announcer (v1.17.8)
> **Disclaimer:** AX-HUD is an independent open-source project and is NOT officially affiliated with, endorsed, or supported by RadioMaster. Use it at your own risk. The app only reads telemetry data and does not write to the radio's settings, but you are solely responsible for your equipment, configuration, and flight safety.
> **The RadioMaster SDK:** the release APK contains RadioMaster's AX SDK libraries. The SDK's repository now has a licence file (RadioMaster, Nov 2026) that permits using, copying and redistributing the SDK binaries and headers for commercial and non-commercial applications; the SDK developer had also said in a public issue that RadioMaster does not impose any restrictions on its use or redistribution. Read [the notice](#the-radiomaster-sdk-what-is-settled-and-what-is-not) before you use or share the APK.

**AX-HUD** is an Android app for the RadioMaster AX12. It only **reads** from the radio and never writes a setting.

* **Full-screen video** from the HDMI input, with a "No video" screen and automatic reconnect.
* **HUD overlays**: battery per cell, link quality, flight mode, radar, flight statistics, sticks and a warning bar.
* **Spoken announcements** from rules you type, for example `ch5 >= 1500 -> drone armed`.
* **Three pages**: the video, a cards-only **dashboard**, and **Map + video**.
* **Flight logs and 3D replay** (logging is off by default).
* A skippable **setup wizard** on the first start.

![AX-HUD in flight on the RadioMaster AX12: live charts, radar map, flight statistics and stick view over the video](docs/screenshots/hud-flight-annotated.jpg)

*In flight on the AX12 (the video and the OSD are the flight controller's; the cards on top are AX-HUD). More pictures: [Screens and pages](docs/screens-and-pages.md#screenshots).*

## Screenshots

Taken on the AX12 (1280 x 720). Coordinates in the screenshots are hidden.

<table>
<tr><td align="center"><img src="docs/images/menu.jpg" width="400" alt="The MENU: twelve tiles, with the Sleek look"><br><sub>The MENU: twelve tiles, with the Sleek look</sub></td><td align="center"><img src="docs/images/menu-night.jpg" width="400" alt="The same menu in night mode (everything dim red)"><br><sub>The same menu in night mode (everything dim red)</sub></td></tr>
<tr><td align="center"><img src="docs/images/menu-custom-colors.jpg" width="400" alt="An accent color and a background color picked by you"><br><sub>An accent color and a background color picked by you</sub></td><td align="center"><img src="docs/images/color-picker.jpg" width="400" alt="The color picker (hue, saturation, brightness)"><br><sub>The color picker (hue, saturation, brightness)</sub></td></tr>
<tr><td align="center"><img src="docs/images/map-page.jpg" width="400" alt="The Map + video page: live map, home point and the video window"><br><sub>The Map + video page: live map, home point and the video window</sub></td><td align="center"><img src="docs/images/flight-logs.jpg" width="400" alt="Flight logs with replay and summary"><br><sub>Flight logs with replay and summary</sub></td></tr>
<tr><td align="center"><img src="docs/images/find-craft.jpg" width="400" alt="Find craft: the position to look at (coordinates hidden here)"><br><sub>Find craft: the position to look at (coordinates hidden here)</sub></td><td align="center"><img src="docs/images/find-craft-signal.jpg" width="400" alt="Find craft: the signal bar for the last few meters"><br><sub>Find craft: the signal bar for the last few meters</sub></td></tr>
</table>

## Install and first start

1. Download **`ax-hud.apk`** from the [latest release](../../releases/latest). (`ax-hud-plain.apk` is the same app without the serial-lock
   patch; it is for tests only. `SHA256SUMS` lets you check the download.)
2. Install it on the AX12 (allow installs from unknown sources when Android asks) and open it.
3. Allow the **camera** permission: the HDMI input reaches Android as a camera.
4. A short **welcome guide** explains the first steps. It can be shown again under *Settings > About > Show the welcome guide*.
5. The video starts at once. The radio data (sticks, link quality, telemetry) appears **at once** (after about **12 seconds** if the serial link is
   set to Automatic; see [Start-up time of the radio link](docs/troubleshooting.md#start-up-time-of-the-radio-link)), and a banner counts the seconds.
6. Choose your aircraft and battery pack first (MENU > Aircraft, Battery): their limits drive the warnings.

The app looks for updates on the **Stable** channel by default (the tested releases). The Nightly channel is for people who want every build.

Nothing shows, or no radio data? See [Troubleshooting](docs/troubleshooting.md) (serial lock, start-up time, bug report).

## Documentation

| I want to... | Read |
| --- | --- |
| See what the screens look like and what the overlays show | [Screens and pages](docs/screens-and-pages.md) |
| Change settings, set up my aircraft and battery, or change how the app looks | [Settings and setup](docs/settings-and-setup.md) |
| Record a flight, replay it in 3D or read a log | [Flight logs and replay](docs/flight-logs-and-replay.md) |
| Make the app say something (battery, link, switches) | [Rules and spoken announcements](docs/rules.md) |
| Fix "no radio data", file a bug report, or understand updates | [Troubleshooting](docs/troubleshooting.md) |
| Use the antenna tracker (experimental) | [Antenna tracker](docs/antenna-tracker.md) |
| Know what the app uses and saves | [Privacy](docs/privacy.md) |
| Build the app or run the tests | [Build, tests and logo](docs/build-and-tests.md) |
| Understand or change the code (data flow) | [How the data flows](docs/architecture.md) |
| Test on a real AX12 (bench checklist) | [Hardware test checklist](docs/hardware-test-checklist.md) |
| See what is new | [What's new](docs/whats-new.md) and [CHANGELOG.md](CHANGELOG.md) |
| Translate or fix a text | [TRANSLATING.md](TRANSLATING.md) |

## Status

Built and tested by its author on one setup: **RadioMaster AX12 (Android 9, October 2026 system update), INAV 9.1, ExpressLRS**.
It works there: video, spoken announcements, warning bar, overlays, updates from GitHub. It has been checked that the
control link stays clean while the app starts, runs and is force-stopped. Other radios, firmware versions and flight
controllers are **untested**. The APK `ax-hud.apk` (with the serial-lock patch, see [Serial lock workaround](docs/troubleshooting.md#serial-lock-workaround)) is the one that works on the AX12.

| Part | State |
| --- | --- |
| Rules, text templates, warnings, CRSF parser, scaler, overlays, files, updater and translations (plain Java) | 2,513 automated checks pass |
| Native bridge core (C++, fake SDK, also under thread and address sanitizers) | 87 checks pass |
| Camera, layout, speech, JNI glue, Gradle/NDK build | built by CI, used on the radio |

## Languages

English, Turkish, German and Simplified Chinese: *Settings > Language* (Automatic follows Android). The voice can speak a
different language than the screen. German and Chinese have not been checked by native speakers yet; see
**[TRANSLATING.md](TRANSLATING.md)** to improve a text. A test estimates whether the translated texts fit their places (menu tiles,
the welcome guide, buttons); it is a safety net, not a measurement on the radio. Chinese uses a font that comes with the app (see [Chinese](docs/settings-and-setup.md#chinese)), so it shows on every radio, even one with no Chinese system font (only if that
font cannot be loaded is the Chinese screen language skipped, because every text would show as empty boxes); if there is no voice for a
speech language, Settings says so.

## Privacy

The app needs the **camera** (the HDMI input reaches Android as a camera) and the **internet** (update check and map tiles of the 3D replay). It sends no flight data anywhere. Flight logs, screenshots and the last position stay on the radio. Details: [Privacy](docs/privacy.md).

## The RadioMaster SDK: what is settled and what is not

AX-HUD reads the radio's channels and telemetry through the **AX SDK that RadioMaster publishes**
(<https://github.com/flyshark2024/rmAxSdk>; the older copy is <https://github.com/Radiomaster-RC/RadiomasterAX_SDK>). The release APK contains the SDK's libraries, unchanged, from the commit pinned in
`.github/workflows/build.yml`; the SDK files are not stored in this repository.

* **What points to permission.** The SDK is published for app developers, and its manual tells integrators to put the libraries into their
  app's `jniLibs` folder.
* **What the licence file says.** Since November 2026 the SDK repository (`flyshark2024/rmAxSdk`) has a licence file, "SDK License, Copyright (c) RadioMaster": permission to use, copy, distribute and redistribute the SDK binaries and headers for both commercial and non-commercial applications. Its text is in the app (About). The older repository (`Radiomaster-RC/RadiomasterAX_SDK`) has no licence file. The licence names the SDK binaries and headers; the Qt libraries inside the SDK are LGPL, and their licence text is in the app (About) too.
* **What RadioMaster has said.** I asked RadioMaster in November 2026, first through their support (the ticket was closed without a reply) and then in an issue on the SDK repository (<https://github.com/Radiomaster-RC/RadiomasterAX_SDK/issues>). The SDK developer answered there: "we do not impose any restrictions on the use or redistribution of the sdk." That was a statement in a public issue, before the licence file was added.
* **What I will do if that changes.** If RadioMaster or the authors of the SDK state different terms or ask me to stop, I will remove the libraries
  from the releases promptly and offer a way to build the app without them (you would add the SDK yourself, as described in [Build](docs/build-and-tests.md#build)).
* **The licence of AX-HUD's own code.** GPL-3.0-or-later, with an added permission in [LICENSE](LICENSE). That permission is mine to give
  for my own code; it gives you no rights in RadioMaster's files.

This is not legal advice. If you want to redistribute the APK, decide for yourself, and ask RadioMaster if you need certainty.

## Acknowledgments

Thanks to **RadioMaster** for publishing the AX SDK that makes this app possible. AX-HUD is an independent project and is not
affiliated with RadioMaster. The app also includes the Qt libraries that come with the SDK (LGPL).

## License

AX-HUD is free software under the **GNU General Public License, version 3 or later** (GPL-3.0-or-later), with an **additional permission**
that allows it to be combined with RadioMaster's AX SDK (see [LICENSE](LICENSE)). In short: you may use, study, change and share it;
if you share a changed version, or a program built on it, you must share the source code under the same license.

* **Other terms.** The copyright holder can grant a separate written license on other terms to a particular party. Nobody else can: without
  such an agreement, the GPL applies to everyone.
* **Components.** The RadioMaster SDK, the Qt libraries and the other components that are inside the APK keep their own licenses; they are
  listed, with links and the full texts, in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and in the app under *Settings > About > About
  AX-HUD, licenses and thanks*.
* **Contributions.** See [CONTRIBUTING.md](CONTRIBUTING.md): a contribution needs a short contributor agreement, so that the project can
  keep licensing consistent.
* **Name.** "AX-HUD" and the logo are the maintainer's; a changed version should use another name.
