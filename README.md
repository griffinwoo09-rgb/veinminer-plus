# Veinminer Plus

Client-side Fabric 26.4.1 addon for `veinminer-client` 2.14.1:
- Hides the crosshair icon and shows top-right toast notifications on toggle, preset switch, and server updates.
- Always-On veinmining for natural logs/nether stems (excluding stripped logs & wood), whole giant mushrooms (stem + cap), and all ores (`#c:ores` + Ancient Debris) — no toggle needed, respects Require Crouch.
- Cleaner 3-tab settings GUI with 7 default-OFF presets (`2x2 Wall`, `3x3 Tunnel`, `1x2 Strip Mine`, `Staircase Down/Up`, `Flatten 3x3`, `Same-Block Vein`) and one-click `/veinminer` server controls.

## Building

Requires Java 25. Copy `core`, `veinminer-common`, and `veinminer-client-common` (2.14.1) into `libs/`, then run `./gradlew build`.
