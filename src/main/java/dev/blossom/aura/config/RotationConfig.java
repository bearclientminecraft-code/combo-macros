package dev.blossom.aura.config;

import java.util.*;

public final class RotationConfig {
  public int schemaVersion = 1;
  public String name = "Default";
  public Algorithm algorithm = Algorithm.SMOOTH;
  public double range = 6;
  public boolean attackEnabled = true, autoJump = false, silentAim = false;
  public double attackRange = 3.0, cooldownThreshold = .9, aimTolerance = 3.0;
  public WeaponFilter weaponFilter = WeaponFilter.ANY;
  public CriticalMode criticalMode = CriticalMode.OFF;
  public Map<Algorithm, AlgorithmSettings> models = new EnumMap<>(Algorithm.class);
  public MultiPointSettings multipoint = new MultiPointSettings();
  public RotationV2Settings rotationV2 = new RotationV2Settings();
  /** Runtime visibility hint; deliberately excluded from JSON. */
  public transient boolean targetVisible = true;

  public RotationConfig() {
    for (var a : Algorithm.values()) models.put(a, new AlgorithmSettings(a));
  }

  public AlgorithmSettings active() {
    return models.get(algorithm);
  }

  public void validate() {
    if (schemaVersion != 1) throw new IllegalArgumentException("Неподдерживаемая версия JSON");
    validName(name);
    if (algorithm == null || models == null || multipoint == null || rotationV2 == null)
      throw new IllegalArgumentException("Неполная конфигурация");
    ModelSpec.number("range", range, 1, 64);
    ModelSpec.number("attackRange", attackRange, .1, 6);
    ModelSpec.number("cooldownThreshold", cooldownThreshold, 0, 1);
    ModelSpec.number("aimTolerance", aimTolerance, .1, 45);
    if (weaponFilter == null || criticalMode == null)
      throw new IllegalArgumentException("Нет режима боя");
    for (var a : Algorithm.values()) {
      models.putIfAbsent(a, new AlgorithmSettings(a));
      if (models.get(a) == null) throw new IllegalArgumentException("Пустая модель " + a);
      models.get(a).validate(a);
    }
    multipoint.validate();
    rotationV2.validate();
  }

  public static void validName(String name) {
    if (name == null
        || name.isBlank()
        || name.length() > 80
        || name.chars().anyMatch(Character::isISOControl))
      throw new IllegalArgumentException("Имя: 1–80 видимых символов");
  }
}
