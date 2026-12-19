package dev.blossom.aura.gui;

import dev.blossom.aura.client.BlossomAura;
import dev.blossom.aura.commands.CommandSystem;
import dev.blossom.aura.config.*;
import java.util.*;

public final class CombatScreen extends FormScreen {
  public CombatScreen(BlossomAura app) {
    super(app, "Combat / critical / silent aim");
    var c = app.config();
    values.put("attack (on/off)", c.attackEnabled ? "on" : "off");
    values.put("attackRange", Double.toString(c.attackRange));
    values.put("cooldownThreshold", Double.toString(c.cooldownThreshold));
    values.put("aimTolerance (degrees)", Double.toString(c.aimTolerance));
    values.put("weapon: any/sword/axe/mace", c.weaponFilter.name());
    values.put("crit: off/only/smart", c.criticalMode.name());
    values.put("autoJump (on/off)", c.autoJump ? "on" : "off");
    values.put("silentAim (on/off)", c.silentAim ? "on" : "off");
  }

  protected void applyValues(Map<String, String> v) {
    var c = new JsonConfigSerializer().copy(app.config());
    c.attackEnabled = CommandSystem.onOff(v.get("attack (on/off)"));
    c.attackRange = CommandSystem.number(v.get("attackRange"));
    c.cooldownThreshold = CommandSystem.number(v.get("cooldownThreshold"));
    c.aimTolerance = CommandSystem.number(v.get("aimTolerance (degrees)"));
    c.weaponFilter =
        WeaponFilter.valueOf(v.get("weapon: any/sword/axe/mace").toUpperCase(Locale.ROOT));
    c.criticalMode = CriticalMode.valueOf(v.get("crit: off/only/smart").toUpperCase(Locale.ROOT));
    c.autoJump = CommandSystem.onOff(v.get("autoJump (on/off)"));
    c.silentAim = CommandSystem.onOff(v.get("silentAim (on/off)"));
    c.validate();
    app.apply(c);
    app.persist();
  }
}
