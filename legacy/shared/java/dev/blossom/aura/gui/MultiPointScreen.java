package dev.blossom.aura.gui;

import dev.blossom.aura.client.BlossomAura;
import dev.blossom.aura.commands.CommandSystem;
import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import java.util.*;

public final class MultiPointScreen extends FormScreen {
  public MultiPointScreen(BlossomAura app) {
    super(app, "MultiPoint / GRID | UNIFORM | CUSTOM");
    var m = app.config().multipoint;
    values.put("count", Integer.toString(m.count));
    values.put("horizontal", Integer.toString(m.horizontal));
    values.put("vertical", Integer.toString(m.vertical));
    values.put("interval (ticks)", Integer.toString(m.regenerationInterval));
    values.put("distribution", m.distribution.name());
    values.put("selection", m.selection.name());
    values.put("preview (true/false)", Boolean.toString(m.preview));
    values.put("bias (custom)", Double.toString(m.bias));
    values.put("seed (custom)", Long.toString(m.seed));
    values.put("target range", Double.toString(app.config().range));
    values.put("targetMode (EYES/NECK/CHEST/RANDOM_BOX/ADAPTIVE)", m.targetMode.name());
    values.put("closeRangeDistance", Double.toString(m.closeRangeDistance));
    values.put("farRangeDistance", Double.toString(m.farRangeDistance));
    values.put("retargetMinMs", Integer.toString(m.retargetMinMs));
    values.put("retargetMaxMs", Integer.toString(m.retargetMaxMs));
    values.put("xzOffsetLimit", Double.toString(m.xzOffsetLimit));
    values.put("distractionEnabled", Boolean.toString(m.distractionEnabled));
    values.put("distractionMinMs", Integer.toString(m.distractionMinMs));
    values.put("distractionMaxMs", Integer.toString(m.distractionMaxMs));
    
  }

  protected void applyValues(Map<String, String> values) {
    var c = new JsonConfigSerializer().copy(app.config());
    var m = c.multipoint;
    m.count = CommandSystem.integer(values.get("count"));
    m.horizontal = CommandSystem.integer(values.get("horizontal"));
    m.vertical = CommandSystem.integer(values.get("vertical"));
    m.regenerationInterval = CommandSystem.integer(values.get("interval (ticks)"));
    m.distribution = PointDistribution.valueOf(values.get("distribution").toUpperCase(Locale.ROOT));
    m.selection = PointSelection.valueOf(values.get("selection").toUpperCase(Locale.ROOT));
    String preview = values.get("preview (true/false)");
    if (!preview.equalsIgnoreCase("true") && !preview.equalsIgnoreCase("false"))
      throw new IllegalArgumentException("preview: true/false");
    m.preview = Boolean.parseBoolean(preview);
    m.bias = CommandSystem.number(values.get("bias (custom)"));
    m.seed = Long.parseLong(values.get("seed (custom)"));
    c.range = CommandSystem.number(values.get("target range"));
    m.targetMode = MultiPointSettings.AimTargetMode.valueOf(values.get("targetMode (EYES/NECK/CHEST/RANDOM_BOX/ADAPTIVE)").toUpperCase(Locale.ROOT));
    m.closeRangeDistance = CommandSystem.number(values.get("closeRangeDistance"));
    m.farRangeDistance = CommandSystem.number(values.get("farRangeDistance"));
    m.retargetMinMs = CommandSystem.integer(values.get("retargetMinMs"));
    m.retargetMaxMs = CommandSystem.integer(values.get("retargetMaxMs"));
    m.xzOffsetLimit = CommandSystem.number(values.get("xzOffsetLimit"));
    m.distractionEnabled = parseBoolean(values.get("distractionEnabled"));
    m.distractionMinMs = CommandSystem.integer(values.get("distractionMinMs"));
    m.distractionMaxMs = CommandSystem.integer(values.get("distractionMaxMs"));
    c.validate();
    app.apply(c);
    app.persist();
  }
  private static boolean parseBoolean(String value) {
    if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value))
      throw new IllegalArgumentException("distractionEnabled: true/false");
    return Boolean.parseBoolean(value);
  }
}
