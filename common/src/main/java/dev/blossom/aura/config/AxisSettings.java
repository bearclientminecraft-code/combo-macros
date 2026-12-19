package dev.blossom.aura.config;

import java.util.*;

public final class AxisSettings {
  public double speed = 10, smoothFactor = .7, factor = 1, maxStep = 45;
  public Map<String, Double> parameters = new LinkedHashMap<>();

  public double get(String key) {
    Double x = parameters.get(key);
    if (x == null) throw new IllegalArgumentException("Нет параметра " + key);
    return x;
  }

  public void validate(Algorithm type) {
    ModelSpec.number("speed", speed, .001, 360);
    ModelSpec.number("smooth", smoothFactor, 0, 1);
    ModelSpec.number("factor", factor, .001, 20);
    ModelSpec.number("maxStep", maxStep, .001, 180);
    if (parameters == null) throw new IllegalArgumentException("parameters отсутствует");
    var specs = ModelSpec.parameters(type);
    for (String key : parameters.keySet())
      if (!specs.containsKey(key))
        throw new IllegalArgumentException("Неизвестный параметр " + key);
    specs.forEach(
        (key, spec) -> {
          parameters.putIfAbsent(key, spec.defaultValue());
          ModelSpec.number(key, get(key), spec.min(), spec.max());
        });
    if (type == Algorithm.HYBRID
        && get("weightSmooth") + get("weightAdaptive") + get("weightSinusoidal") <= 0)
      throw new IllegalArgumentException("Сумма весов должна быть > 0");
  }

  public void set(String key, double value, Algorithm type) {
    switch (key) {
      case "speed" -> speed = value;
      case "smooth", "smoothFactor" -> smoothFactor = value;
      case "factor" -> factor = value;
      case "maxStep" -> maxStep = value;
      default -> {
        if (!ModelSpec.parameters(type).containsKey(key))
          throw new IllegalArgumentException("Нет параметра " + key);
        parameters.put(key, value);
      }
    }
    validate(type);
  }

  public static AxisSettings defaults(Algorithm type, boolean pitch) {
    var s = new AxisSettings();
    if (pitch) {
      s.speed = 8;
      s.smoothFactor = .6;
    }
    s.validate(type);
    return s;
  }
}
