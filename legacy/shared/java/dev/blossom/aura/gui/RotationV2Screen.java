package dev.blossom.aura.gui;

import dev.blossom.aura.client.BlossomAura;
import dev.blossom.aura.commands.CommandSystem;
import dev.blossom.aura.config.*;
import java.util.*;

public final class RotationV2Screen extends FormScreen {
  public RotationV2Screen(BlossomAura app) {
    super(app, "Rotation v2 / Advanced");
    var v = app.config().rotationV2;
    values.put("enabled", Boolean.toString(v.enabled));
    values.put("speedModel (PROFILE/SIMPLE/CLAMP/ACCEL/DUAL_SPOOKY)", v.speedModel.name());
    values.put("simpleYawSpeed", Double.toString(v.simpleYawSpeed));
    values.put("simplePitchSpeed", Double.toString(v.simplePitchSpeed));
    values.put("pitchSpeedRatio", Double.toString(v.pitchSpeedRatio));
    values.put("patternSwitchEnabled", Boolean.toString(v.patternSwitchEnabled));
    values.put("visibleYawMin", Double.toString(v.visibleYawMin));
    values.put("visibleYawMax", Double.toString(v.visibleYawMax));
    values.put("visiblePitchMin", Double.toString(v.visiblePitchMin));
    values.put("visiblePitchMax", Double.toString(v.visiblePitchMax));
    values.put("hiddenYawMin", Double.toString(v.hiddenYawMin));
    values.put("hiddenYawMax", Double.toString(v.hiddenYawMax));
    values.put("hiddenPitchMin", Double.toString(v.hiddenPitchMin));
    values.put("hiddenPitchMax", Double.toString(v.hiddenPitchMax));
    values.put("jitterMode (NONE/SINUSOIDAL/RANDOM/COMBINED)", v.jitterMode.name());
    values.put("yawJitterAmp", Double.toString(v.yawJitterAmp));
    values.put("pitchJitterAmp", Double.toString(v.pitchJitterAmp));
    values.put("jitterFreq", Double.toString(v.jitterFreq));
    values.put("gcdEnabled", Boolean.toString(v.gcdEnabled));
    values.put("mouseSensitivity", Double.toString(v.mouseSensitivity));
    values.put("returnYawSpeed", Double.toString(v.returnYawSpeed));
    values.put("returnPitchSpeed", Double.toString(v.returnPitchSpeed));
    values.put("patternSwitchMinMs", Integer.toString(v.patternSwitchMinMs));
    values.put("patternSwitchMaxMs", Integer.toString(v.patternSwitchMaxMs));
    values.put("distractionEnabled", Boolean.toString(app.config().multipoint.distractionEnabled));
  }

  @Override protected void applyValues(Map<String, String> values) {
    var c = new JsonConfigSerializer().copy(app.config());
    var v = c.rotationV2;
    v.enabled = bool(values.get("enabled"));
    v.speedModel = RotationV2Settings.SpeedModel.valueOf(values.get("speedModel (PROFILE/SIMPLE/CLAMP/ACCEL/DUAL_SPOOKY)").toUpperCase(Locale.ROOT));
    v.simpleYawSpeed = number(values, "simpleYawSpeed"); v.simplePitchSpeed = number(values, "simplePitchSpeed");
    v.pitchSpeedRatio = number(values, "pitchSpeedRatio");
    v.patternSwitchEnabled = bool(values.get("patternSwitchEnabled"));
    v.visibleYawMin = number(values, "visibleYawMin"); v.visibleYawMax = number(values, "visibleYawMax");
    v.visiblePitchMin = number(values, "visiblePitchMin"); v.visiblePitchMax = number(values, "visiblePitchMax");
    v.hiddenYawMin = number(values, "hiddenYawMin"); v.hiddenYawMax = number(values, "hiddenYawMax");
    v.hiddenPitchMin = number(values, "hiddenPitchMin"); v.hiddenPitchMax = number(values, "hiddenPitchMax");
    v.jitterMode = RotationV2Settings.JitterMode.valueOf(values.get("jitterMode (NONE/SINUSOIDAL/RANDOM/COMBINED)").toUpperCase(Locale.ROOT));
    v.yawJitterAmp = number(values, "yawJitterAmp"); v.pitchJitterAmp = number(values, "pitchJitterAmp");
    v.jitterFreq = number(values, "jitterFreq"); v.gcdEnabled = bool(values.get("gcdEnabled"));
    v.mouseSensitivity = number(values, "mouseSensitivity");
    v.returnYawSpeed = number(values, "returnYawSpeed"); v.returnPitchSpeed = number(values, "returnPitchSpeed");
    v.patternSwitchMinMs = CommandSystem.integer(values.get("patternSwitchMinMs"));
    v.patternSwitchMaxMs = CommandSystem.integer(values.get("patternSwitchMaxMs"));
    v.distractionEnabled = bool(values.get("distractionEnabled")); c.multipoint.distractionEnabled = v.distractionEnabled;
    c.validate(); app.apply(c); app.persist();
  }
  private static double number(Map<String,String> m, String k) { return CommandSystem.number(m.get(k)); }
  private static boolean bool(String s) {
    if (!"true".equalsIgnoreCase(s) && !"false".equalsIgnoreCase(s)) throw new IllegalArgumentException("Ожидается true/false");
    return Boolean.parseBoolean(s);
  }
}
