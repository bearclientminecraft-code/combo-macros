package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.combat.*;
import dev.blossom.aura.commands.*;
import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import dev.blossom.aura.rotation.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class CombatAndContinuityTest {
  @TempDir Path temp;
  static final RotationResult ZERO = new RotationResult(0, 0);

  static CombatPolicy.CriticalState falling() {
    return new CombatPolicy.CriticalState(1, false, false, false, false, false, false, false);
  }

  @Test
  void defaultsAndLegacyJson() {
    var c = new JsonConfigSerializer().read("{\"schemaVersion\":1}");
    assertEquals(3, c.attackRange);
    assertEquals(.9, c.cooldownThreshold);
    assertEquals(3, c.aimTolerance);
    assertTrue(c.attackEnabled);
    assertEquals(WeaponFilter.ANY, c.weaponFilter);
    assertEquals(CriticalMode.OFF, c.criticalMode);
    assertFalse(c.autoJump);
    assertFalse(c.silentAim);
  }

  @Test
  void combatGatesAndInclusiveEdges() {
    var c = new RotationConfig();
    assertTrue(CombatPolicy.ready(c, 3, (double) .9f, ZERO, new RotationResult(3, 0), true));
    assertFalse(CombatPolicy.ready(c, 3.001, 1, ZERO, ZERO, true));
    assertFalse(CombatPolicy.ready(c, 2, .89, ZERO, ZERO, true));
    assertFalse(CombatPolicy.ready(c, 2, 1, ZERO, new RotationResult(2.5, 2.5), true));
    assertFalse(CombatPolicy.ready(c, 2, 1, ZERO, ZERO, false));
    assertFalse(CombatPolicy.ready(c, Double.NaN, 1, ZERO, ZERO, true));
    assertFalse(CombatPolicy.ready(c, 2, Double.NaN, ZERO, ZERO, true));
    c.attackEnabled = false;
    assertFalse(CombatPolicy.ready(c, 2, 1, ZERO, ZERO, true));
  }

  @Test
  void aimToleranceWrapsYaw() {
    var c = new RotationConfig();
    assertTrue(
        CombatPolicy.ready(c, 2, 1, new RotationResult(179, 0), new RotationResult(-179, 0), true));
    assertFalse(
        CombatPolicy.ready(c, 2, 1, new RotationResult(175, 0), new RotationResult(-179, 0), true));
  }

  @ParameterizedTest
  @EnumSource(WeaponFilter.class)
  void supportedWeaponsOnly(WeaponFilter filter) {
    assertFalse(filter.accepts(false, false, false));
    assertEquals(
        filter == WeaponFilter.ANY || filter == WeaponFilter.SWORD,
        filter.accepts(true, false, false));
    assertEquals(
        filter == WeaponFilter.ANY || filter == WeaponFilter.AXE,
        filter.accepts(false, true, false));
    assertEquals(
        filter == WeaponFilter.ANY || filter == WeaponFilter.MACE,
        filter.accepts(false, false, true));
  }

  @Test
  void vanillaCriticalConditions() {
    assertTrue(falling().valid());
    assertFalse(
        new CombatPolicy.CriticalState(0, false, false, false, false, false, false, false).valid());
    for (int excluded = 0; excluded < 7; excluded++) {
      boolean[] f = new boolean[7];
      f[excluded] = true;
      assertFalse(
          new CombatPolicy.CriticalState(1, f[0], f[1], f[2], f[3], f[4], f[5], f[6]).valid());
    }
    assertFalse(CombatPolicy.criticalGate(CriticalMode.ONLY, falling(), (double) .9f, false));
    assertTrue(CombatPolicy.criticalGate(CriticalMode.ONLY, falling(), .95, false));
  }

  @ParameterizedTest
  @EnumSource(CriticalMode.class)
  void groundRisingFallingAndMace(CriticalMode mode) {
    var ground = new CombatPolicy.CriticalState(0, true, false, false, false, false, false, false);
    var rising = new CombatPolicy.CriticalState(0, false, false, false, false, false, false, false);
    assertEquals(mode != CriticalMode.ONLY, CombatPolicy.criticalGate(mode, ground, 1, false));
    assertEquals(mode == CriticalMode.OFF, CombatPolicy.criticalGate(mode, rising, 1, false));
    assertTrue(CombatPolicy.criticalGate(mode, falling(), 1, false));
    // A real MaceItem.shouldDealAdditionalDamage result bypasses ordinary crit restrictions.
    var sprinting =
        new CombatPolicy.CriticalState(2, false, false, false, false, false, false, true);
    assertTrue(CombatPolicy.criticalGate(mode, sprinting, 1, true));
    assertEquals(mode == CriticalMode.OFF, CombatPolicy.criticalGate(mode, sprinting, 1, false));
  }

  @Test
  void commandsRoundTripAllCombatFieldsAndComplete() throws Exception {
    var h = new CommandSystemTest.Host();
    var files = new ConfigManager(temp);
    var cmd = new CommandSystem(h, files);
    for (String input :
        List.of(
            ".aura attack off",
            ".combat range 3.2",
            ".combat cooldown 0.95",
            ".combat tolerance 2.5",
            ".combat weapon mace",
            ".crit only",
            ".crit autojump on",
            ".silent on")) cmd.execute(input);
    assertFalse(h.c.attackEnabled);
    assertEquals(3.2, h.c.attackRange);
    assertEquals(.95, h.c.cooldownThreshold);
    assertEquals(2.5, h.c.aimTolerance);
    assertEquals(WeaponFilter.MACE, h.c.weaponFilter);
    assertEquals(CriticalMode.ONLY, h.c.criticalMode);
    assertTrue(h.c.autoJump);
    assertTrue(h.c.silentAim);
    var json = new JsonConfigSerializer();
    String before = json.write(h.c);
    cmd.execute(".save Combat");
    cmd.execute(".silent off");
    cmd.execute(".crit smart");
    cmd.execute(".aura attack on");
    cmd.execute(".load Combat");
    var expected = json.read(before);
    expected.name = "Combat";
    assertEquals(json.write(expected), json.write(h.c));
    files.saveSession(h.c, 82);
    assertEquals(json.write(h.c), json.write(new ConfigManager(temp).loadSession().config()));
    for (String input :
        List.of(
            ".aura attack on",
            ".combat weapon any",
            ".combat weapon sword",
            ".combat weapon axe",
            ".combat weapon mace",
            ".crit only",
            ".crit smart",
            ".crit off",
            ".crit autojump off",
            ".silent on")) assertTrue(cmd.complete(input).contains(input), input);
    assertTrue(cmd.complete(".com").contains(".combat"));
    assertTrue(cmd.complete(".combat ").contains(".combat tolerance"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        ".aura attack yes",
        ".aura on",
        ".combat range 0",
        ".combat range 7",
        ".combat cooldown 1.1",
        ".combat cooldown NaN",
        ".combat tolerance 0",
        ".combat tolerance 46",
        ".combat weapon stick",
        ".crit missing",
        ".crit autojump maybe",
        ".silent maybe",
        ".silent on extra",
        ".combat range"
      })
  void badCombatCommandsAreAtomic(String bad) throws Exception {
    var h = new CommandSystemTest.Host();
    var c = new CommandSystem(h, new ConfigManager(temp));
    var j = new JsonConfigSerializer();
    String before = j.write(h.c);
    c.execute(bad);
    assertTrue(h.last.startsWith("Ошибка:"), bad);
    assertEquals(before, j.write(h.c));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"weaponFilter\":null}",
        "{\"criticalMode\":null}",
        "{\"attackRange\":-1}",
        "{\"cooldownThreshold\":2}",
        "{\"aimTolerance\":90}"
      })
  void invalidCombatProfilesRejected(String json) {
    assertThrows(IllegalArgumentException.class, () -> new JsonConfigSerializer().read(json));
  }

  @Test
  void interpolationIsContinuousAtWrapAndClamped() {
    var from = new RotationResult(179, -20);
    var to = new RotationResult(-179, 20);
    assertEquals(new RotationResult(180, 0), RotationInterpolation.between(from, to, .5));
    assertEquals(from, RotationInterpolation.between(from, to, -1));
    assertEquals(181, RotationInterpolation.between(from, to, 2).yaw(), 1e-10);
    double last = 179;
    for (int i = 0; i <= 100; i++) {
      var r = RotationInterpolation.between(from, to, i / 100.0);
      assertTrue(Math.abs(r.yaw() - last) < .021);
      last = r.yaw();
    }
  }

  @Test
  void customRegenerationBlendsRatherThanTeleports() {
    var s = new MultiPointSettings();
    s.distribution = PointDistribution.CUSTOM;
    s.regenerationInterval = 10;
    var m = new MultiPointManager();
    var box = new Bounds(0, 0, 0, 1, 1, 1);
    var eye = new Vec3(0, 0, -3);
    var first = m.update(box, eye, 0, 0, 0, s);
    var next = m.update(box, eye, 0, 0, 9, s);
    var blend = m.update(box, eye, 0, 0, 10, s);
    var raw = new MultiPointGenerator().generate(s, 1);
    for (int i = 0; i < s.count; i++) {
      double jump = first.get(i).position().distance(raw.get(i));
      assertEquals(jump * .25, next.get(i).position().distance(blend.get(i).position()), 1e-10);
    }
  }

  @Test
  void pointSelectionHasHysteresis() {
    var s = new MultiPointSettings();
    s.count = 2;
    s.horizontal = 2;
    s.vertical = 1;
    s.selection = PointSelection.NEAREST;
    var m = new MultiPointManager();
    var box = new Bounds(0, 0, 0, 1, 1, 1);
    var a = m.update(box, new Vec3(.49, .5, -2), 0, 0, 0, s);
    var b = m.update(box, new Vec3(.51, .5, -2), 0, 0, 1, s);
    assertEquals(
        a.stream().filter(PointData::selected).findFirst().orElseThrow().index(),
        b.stream().filter(PointData::selected).findFirst().orElseThrow().index());
  }
}
