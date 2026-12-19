package dev.blossom.aura.config;

import java.util.*;

public final class ModelSpec {
  public record Parameter(double defaultValue, double min, double max) {}

  private static Parameter p(double d, double min, double max) {
    return new Parameter(d, min, max);
  }

  public static Map<String, Parameter> parameters(Algorithm a) {
    var m = new LinkedHashMap<String, Parameter>();
    switch (a) {
      case SMOOTH -> m.put("response", p(.25, .001, 10));
      case ADAPTIVE -> {
        m.put("gain", p(.15, .001, 10));
        m.put("angleGain", p(1, 0, 20));
        m.put("distanceGain", p(.1, 0, 10));
        m.put("acceleration", p(2, .001, 180));
      }
      case SINUSOIDAL -> {
        m.put("response", p(.25, .001, 10));
        m.put("frequency", p(.08, .001, 1));
        m.put("amplitude", p(.4, 0, .9));
        m.put("decay", p(.08, .001, 10));
        m.put("phase", p(0, -6.284, 6.284));
      }
      case BEZIER -> {
        m.put("duration", p(20, 1, 1200));
        m.put("control1", p(.25, 0, 1));
        m.put("control2", p(.75, 0, 1));
        m.put("bend", p(10, -90, 90));
      }
      case HYBRID -> {
        m.put("weightSmooth", p(.4, 0, 1));
        m.put("weightAdaptive", p(.4, 0, 1));
        m.put("weightSinusoidal", p(.2, 0, 1));
      }
    }
    return m;
  }

  public static void number(String name, double x, double min, double max) {
    if (!Double.isFinite(x) || x < min || x > max)
      throw new IllegalArgumentException(name + ": допустимо " + min + ".." + max);
  }
}
