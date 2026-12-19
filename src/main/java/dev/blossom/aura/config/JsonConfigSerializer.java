package dev.blossom.aura.config;

import com.google.gson.*;

public final class JsonConfigSerializer {
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

  public String write(RotationConfig config) {
    config.validate();
    return gson.toJson(config);
  }

  public RotationConfig read(String json) {
    try {
      var c = gson.fromJson(json, RotationConfig.class);
      if (c == null) throw new IllegalArgumentException("Пустой JSON");
      // Backward-compatible migration: legacy configs with fewer than five points are upgraded.
      if (c.multipoint == null) c.multipoint = new MultiPointSettings();
      if (c.multipoint.count < 5) c.multipoint.count = 5;
      if (c.rotationV2 == null) c.rotationV2 = new RotationV2Settings();
      c.validate();
      return c;
    } catch (JsonParseException e) {
      throw new IllegalArgumentException("Повреждённый JSON: " + e.getMessage(), e);
    }
  }

  public RotationConfig copy(RotationConfig c) {
    return read(write(c));
  }
}
