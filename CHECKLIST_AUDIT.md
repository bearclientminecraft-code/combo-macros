# BlossomAura 1.2.3 — source audit

This document reports what is present in source. It does not claim that the mod is undetectable or suitable for use on public servers.

## Implemented in source

- [x] Aim-point modes: EYES, NECK (`eyeHeight - 0.3`), CHEST (`height * 0.75`), RANDOM_BOX, ADAPTIVE.
- [x] Generated multipoint set; configuration validation requires at least five points (default 12).
- [x] Retarget interval configurable from 100 to 500 ms.
- [x] X/Z offset is bounded by the configured limit (maximum 0.15) and is applied relative to the selected multipoint, not re-centered on the hitbox.
- [x] Speed models are represented in settings: PROFILE, SIMPLE, CLAMP, ACCEL, DUAL_SPOOKY. SIMPLE uses the configured fixed per-tick rate (defaults 30° yaw / 12° pitch); CLAMP caps the step to the remaining angular delta so a smaller delta completes immediately.
- [x] Jitter modes: NONE, SINUSOIDAL, RANDOM, COMBINED.
- [x] Yaw/Pitch speed ratio is configurable and validated to 0.2–0.5.
- [x] GCD quantization has controlled variation. Quantization now happens after the speed cap so the final cap no longer silently destroys the quantized step; occasional raw steps are intentionally permitted by the variation setting.
- [x] Yaw wrapping and pitch clamping are applied.
- [x] Temporary distraction interval/duration are configurable within 200–800 ms and 10–200 ms respectively.
- [x] Return anchor follows the latest calculated aim rotation. Disabling the module now preserves that anchor and runs a bounded return instead of immediately resetting it.
- [x] Algorithm pattern switching uses a randomized interval configured between 10 and 20 seconds by default.
- [x] Random generator seeds and high-resolution timers use `System.nanoTime()`.
- [x] `.export "name"` writes a portable JSON copy of the current full configuration to `BlossomAura/exports/name.json`. Exports are separate from local save profiles.

## Export command

```text
.export "Rotation name"
```

The output is a pretty-printed JSON document using the `RotationConfig` schema. It contains algorithm/model settings, Rotation v2 settings, multipoint settings, and the other current configuration fields. Copy this JSON into the target client's resources/configs and map the fields to that client's own settings model.

## Validation performed

- [x] Dependency-free Java rotation/config/multipoint core compiled with Java 21 and `javac -Xlint:all`.
- [x] Manual core smoke test passed: selected multipoint X/Z coordinates remain intact with zero offset; 5,000 engine steps produced finite angles with pitch in [-90, 90].
- [x] ZIP archive integrity checked after packaging.
- [ ] JUnit tests not run: Gradle 9.2.1 distribution is not cached and `services.gradle.org` could not resolve in this environment.
- [ ] Full Fabric/Minecraft compilation and in-game verification not completed. The `AuraModule` and GUI integration must still be built and tested in Minecraft 1.21.11.
