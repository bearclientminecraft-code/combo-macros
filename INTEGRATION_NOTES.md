# Rotation v2 integration — 1.2.2

The v2 patch was integrated additively into the existing BlossomAura 1.2.0 API. The old profile/configuration structure remains in place.

## 1.2.2 fixes
- AimPointResolver now consumes the actual generated multipoint list; the old independent aim point is no longer used by AuraModule.
- The resolver reselects a generated point on a randomized 100–500 ms timer, with randomized X/Z offsets.
- Added a temporary nearby distraction point with a randomized 200–800 ms interval and 10–200 ms duration.
- Increased default multipoints to 12 and enforce a minimum of five; old configs are migrated on load.
- Return anchor is updated from the latest calculated aim rotation and smoothly approached after target loss.
- Rotation engine now varies speed each tick, applies a slower pitch ratio, and supports all five speed models.
- GCD quantization is enabled by default and has occasional bypass / extra-step variation.
- Combined yaw-dominant jitter is enabled by default.
- Algorithm pattern changes to a different profile on randomized 10–20 second intervals.
- Added GUI controls for pitch ratio, pattern switching and distraction timing.

## Validation
The dependency-free Java core compiled successfully with Java 21 and `javac -Xlint:all`. A smoke test passed configuration validation, all five aim modes, all five speed models, 5,000 rotation steps, finite outputs and pitch bounds.

A full Gradle/JUnit/Fabric build could not be completed because the Gradle wrapper distribution download failed with `UnknownHostException: services.gradle.org`. The Minecraft-mapped `AuraModule` and GUI therefore still require a full Gradle build and in-game verification on Minecraft 1.21.11 / Fabric / Java 21.
