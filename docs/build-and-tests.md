# Build, tests and logo

[Back to the README](../README.md) · For people who build the app themselves.

## Build

The RadioMaster SDK files are **not stored in this repository** (the SDK repository has its own licence, described in the notice below).
The CI workflow clones <https://github.com/flyshark2024/rmAxSdk>, checks out the commit `873c92b` (pinned in `.github/workflows/build.yml`, so that a change on their side cannot break the build or change what is shipped) and copies the five `.so` files (the SDK library is the dated `librmAxSdk1.20261207.so`, copied under its internal name `librmAxSdk1.so`) into
`app/src/main/jniLibs/arm64-v8a/` and the headers into `app/src/main/cpp/sdk-include/rmAxSdk1/` before building.
Without those files the app still builds and runs on the test sliders.

Locally: JDK 17, Android SDK + NDK, `gradle :app:assembleDebug` (copy the SDK files in first, same folders).

## Tests

```
mkdir -p out
javac -d out app/src/main/java/dev/ax12/announcer/*.java app/src/test/java/dev/ax12/announcer/*.java
for t in RuleEngineTest ExtraTests CraftFinderTests ThemeTests RuleTextTests RulesFileTests TimingStatsTests OverlayTests AuxBarsTests FlightTests UpdateTests BatteryTests SettingsFileTests AircraftTests ChartTests LayoutTests AboutTests StartupTests SdkThreadTests AppVisibilityTests LookTests PolishTests LicenseTests FirstRunTests LanguageFitTests CheckCardTests LogFormatTests FlightLoggerTests LogStoreTests ReplayTests RecordingTests MapPageTests MapDownloadTests WizardTests LogTextTests DashboardTests PositionTests WindowTests PackTests SunlightTests DiagTests FontTests ShapeTests SplashTests ScreenshotTests DocsTests SettingsTabsTests LogReadingTests TrackerProtocolTests I18nTests Flight3DTests TelemetryTrustTests LinkStateTests LogQualityTests CrsfEdgeTests LogReliabilityTests ReplayAccuracyTests AuditTests; do
  java -cp out dev.ax12.announcer.$t
done
# native core (needs the SDK headers in sdk-src/include/rmAxSdk1):
g++ -std=c++20 -pthread -Iapp/src/main/cpp -Isdk-src/include/rmAxSdk1 app/src/test/cpp/bridge_core_test.cpp app/src/main/cpp/bridge_core.cpp -o bridge_test && ./bridge_test
# the same under the sanitizers (the CI runs the address and undefined-behaviour one; the thread one is worth running by hand):
g++ -std=c++20 -pthread -fsanitize=address,undefined -g -Iapp/src/main/cpp -Isdk-src/include/rmAxSdk1 app/src/test/cpp/bridge_core_test.cpp app/src/main/cpp/bridge_core.cpp -o bridge_test_san && ./bridge_test_san
# the serial lock patch fits the SDK's Qt serial library, and the SDK files are the checked ones:
python3 tools/check_serial_patch.py sdk-src/lib/arm64-v8a/libQt6SerialPort_arm64-v8a.so
(cd sdk-src/lib/arm64-v8a && grep -v '^#' ../../../tools/sdk-files.sha256 | sha256sum -c -)
```

The tests also cover start/stop cycles, shutdown while messages arrive and two threads calling start and stop at once (native), a log writer on a storage that refuses writes, a logging process that is killed with `kill -9`, the round trip of a flight through the log and the replay (positions, altitude, vertical speed, gaps in the GPS, a two hour flight), and the CRSF state with valid, invalid and repeated frames. A checklist for what only the radio can show is in [Hardware test checklist](hardware-test-checklist.md).

What the tests do not cover: the Kotlin screens, the camera, the speech and the JNI glue are compiled and used by the CI build and on the radio only. A change there needs a check on a real AX12 (bench first, propellers off).

## Logo

`docs/logo.png` (512 px) and `docs/logo-768.png` are the AX-HUD logo: a flat navy rounded square with the radio, the
drone, the gauge and the name. The launcher icons are built from it. Android 8 and newer (the AX12 runs Android 9) use
an adaptive icon: navy background and the artwork as the foreground, kept inside the safe zone so every launcher shape
shows it whole. Older Android versions get the full design. The logo has no third-party logos in it, and every edge is
pure navy (no light fringe).

## Supported versions

| Part | Version |
| --- | --- |
| Radio | RadioMaster AX12, Android 9, system update of October 2026 |
| Flight controller firmware used by the author | INAV 9.1, ExpressLRS |
| RadioMaster SDK | repository `flyshark2024/rmAxSdk`, commit `873c92b` (library `librmAxSdk1.20261207.so`), pinned in `.github/workflows/build.yml` |
| Serial lock patch | fits exactly the Qt library of that commit (checked by the CI) |

Other radios, firmware versions and flight controllers are untested. Every release says which SDK commit and which files it contains (see below).

## Verify a download

Every release (and the nightly build) lists, under *Build information*, the source commit, the SDK commit and the SHA-256 of each SDK file, and the SHA-256 of the signing certificate. Attached are `SHA256SUMS`, `BUILD-INFO.md` and `ax-hud.sbom.cdx.json` (a CycloneDX software bill of materials: the SDK and Qt files with their hashes, the Kotlin library and the fonts).

* **The file.** `sha256sum -c SHA256SUMS` next to the downloaded APK.
* **The signer.** `apksigner verify --print-certs ax-hud.apk` (a tool of the Android SDK) prints the certificate; its SHA-256 must be the one in *Build information*. Every build is signed with the same key, which is also what lets one build install over the last.
* **The build.** The APKs and the bill of materials carry a GitHub build attestation: `gh attestation verify ax-hud.apk --repo eminesrefakbay/AXHUD` checks that the file was made by this repository's workflow.

## Why the release APK is not shrunk (R8)

The release build does not use R8 (`isMinifyEnabled = false`). The app has no dependencies beyond the Kotlin library, so shrinking would save little, and it can break the JNI names the native bridge looks up (`Java_dev_ax12_announcer_AxSdkJni_...`) and anything found by name. If you try it, keep `AxSdkJni` and its `external` functions, and test on the radio before you publish.
