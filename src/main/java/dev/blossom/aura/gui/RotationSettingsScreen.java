package dev.blossom.aura.gui;

import dev.blossom.aura.client.BlossomAura;
import dev.blossom.aura.commands.CommandSystem;
import dev.blossom.aura.config.*;
import java.util.*;

public final class RotationSettingsScreen extends FormScreen {
  private final boolean pitch;

  public RotationSettingsScreen(BlossomAura app, boolean pitch) {
    super(app, app.config().algorithm + " / " + (pitch ? "Pitch" : "Yaw"));
    this.pitch = pitch;
    var a = pitch ? app.config().active().pitch : app.config().active().yaw;
    values.put("speed", Double.toString(a.speed));
    values.put("smooth", Double.toString(a.smoothFactor));
    values.put("factor", Double.toString(a.factor));
    values.put("maxStep", Double.toString(a.maxStep));
    a.parameters.forEach((k, v) -> values.put(k, v.toString()));
  }

  protected void applyValues(Map<String, String> values) {
    var c = new JsonConfigSerializer().copy(app.config());
    var a = pitch ? c.active().pitch : c.active().yaw;
    // Validate the complete form atomically (hybrid weights may be changed together).
    for (var entry : values.entrySet()) {
      double x = CommandSystem.number(entry.getValue());
      switch (entry.getKey()) {
        case "speed" -> a.speed = x;
        case "smooth" -> a.smoothFactor = x;
        case "factor" -> a.factor = x;
        case "maxStep" -> a.maxStep = x;
        default -> a.parameters.put(entry.getKey(), x);
      }
    }
    c.validate();
    app.apply(c);
    app.persist();
  }
}
