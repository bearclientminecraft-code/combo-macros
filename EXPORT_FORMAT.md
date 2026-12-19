# Rotation profile export format

Command:

```text
.export "Rotation name"
```

File location:

```text
.minecraft/BlossomAura/exports/Rotation name.json
```

The file is a plain UTF-8 JSON object serialized from `dev.blossom.aura.config.RotationConfig`.

Top-level fields:

- `schemaVersion`, `name`, `algorithm`
- `models`: settings for each rotation algorithm, including yaw and pitch axes
- `rotationV2`: speed model, jitter, GCD, return and pattern settings
- `multipoint`: target-point mode, generated point count/distribution, retarget and offset settings
- Remaining combat and module settings from the source configuration

The export is intended as a portable settings source. A different client should parse the JSON and map fields into its own settings classes; it should not assume that Java class names or internal runtime state are part of the format. Transient runtime fields such as the current target visibility are not exported.
