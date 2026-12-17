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
for t in RuleEngineTest ExtraTests RuleTextTests RulesFileTests TimingStatsTests OverlayTests AuxBarsTests FlightTests UpdateTests BatteryTests SettingsFileTests AircraftTests ChartTests LayoutTests AboutTests StartupTests SdkThreadTests AppVisibilityTests LookTests PolishTests LicenseTests FirstRunTests LanguageFitTests CheckCardTests LogFormatTests FlightLoggerTests LogStoreTests ReplayTests RecordingTests MapPageTests MapDownloadTests WizardTests LogTextTests DashboardTests PositionTests WindowTests PackTests SunlightTests DiagTests FontTests ShapeTests SplashTests ScreenshotTests DocsTests SettingsTabsTests LogReadingTests TrackerProtocolTests I18nTests Flight3DTests; do
  java -cp out dev.ax12.announcer.$t
done
# native core (needs the SDK headers in sdk-src/include/rmAxSdk1):
g++ -std=c++20 -pthread -Iapp/src/main/cpp -Isdk-src/include/rmAxSdk1 app/src/test/cpp/bridge_core_test.cpp app/src/main/cpp/bridge_core.cpp -o bridge_test && ./bridge_test
```

## Logo

`docs/logo.png` (512 px) and `docs/logo-768.png` are the AX-HUD logo: a flat navy rounded square with the radio, the
drone, the gauge and the name. The launcher icons are built from it. Android 8 and newer (the AX12 runs Android 9) use
an adaptive icon: navy background and the artwork as the foreground, kept inside the safe zone so every launcher shape
shows it whole. Older Android versions get the full design. The logo has no third-party logos in it, and every edge is
pure navy (no light fringe).
