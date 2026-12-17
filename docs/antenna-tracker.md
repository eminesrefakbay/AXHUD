# Antenna tracker (experimental)

[Back to the README](../README.md) · A Bluetooth LE antenna tracker that follows the aircraft. Experimental.

## Antenna tracker

> **Experimental.** The antenna tracker is new. Its packets and geometry are tested on a PC, but the Bluetooth, servo, GPS and compass parts have
> had little testing on real hardware. Build it, try it away from people and with the antennas off first, and tell me what you see. Its
> Bluetooth link has no pairing or encryption (see [SECURITY.md](../SECURITY.md)).

AX-HUD can drive an **antenna tracker**: an ESP32 with two servos (pan and tilt), its own GPS and a compass, that points your antennas (wide patch
antennas are forgiving) at the aircraft. The firmware, the wiring and the build instructions are in **[tracker/README.md](../tracker/README.md)**.

* **How it works.** The radio sends the aircraft's state over **Bluetooth LE** five times a second: position, speed, course, height above the
  launch point and how old the position is. The tracker knows its own position (GPS) and the direction its base faces (compass), works out the
  bearing and elevation, moves the position forward with the aircraft's speed and course (the telemetry of ExpressLRS can be seconds old), and points
  the servos. With a tilt that goes past vertical, two ordinary 180-degree servos cover every direction.
* **In the app:** *Settings > Antenna tracker*: use it, find the tracker (a search, once; Android asks for the location permission for it, AX-HUD does
  not read the location), follow or hold, centre, a 30-second test sweep, compass calibration, the magnetic declination and the antenna height.
  A chosen tracker is connected by its address and reconnected if the link drops.
* **Tested on a PC:** the packets (the app and the firmware read the same file of packets, `tracker/test/vectors.txt`) and the geometry. **Not yet
  tested on hardware:** the Bluetooth, servo, GPS and compass parts; please report what you see in the diagnostics events named "tracker".
