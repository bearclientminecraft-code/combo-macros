package dev.blossom.aura.profiles;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;

public final class HybridRotation implements RotationProfile {
  private final RotationProfile smooth = new SmoothRotation(),
      adaptive = new AdaptiveRotation(),
      sine = new SinusoidalRotation();

  public void reset() {
    smooth.reset();
    adaptive.reset();
    sine.reset();
  }

  public RotationResult calculate(RotationContext c, RotationConfig config) {
    RotationResult s = limited(c, smooth.calculate(c, config), config.models.get(Algorithm.SMOOTH)),
        a = limited(c, adaptive.calculate(c, config), config.models.get(Algorithm.ADAPTIVE)),
        n = limited(c, sine.calculate(c, config), config.models.get(Algorithm.SINUSOIDAL));
    var h = config.models.get(Algorithm.HYBRID);
    return new RotationResult(
        c.currentYaw()
            + blend(
                Angles.error(s.yaw(), c.currentYaw()),
                Angles.error(a.yaw(), c.currentYaw()),
                Angles.error(n.yaw(), c.currentYaw()),
                h.yaw),
        c.currentPitch()
            + blend(
                s.pitch() - c.currentPitch(),
                a.pitch() - c.currentPitch(),
                n.pitch() - c.currentPitch(),
                h.pitch));
  }

  private RotationResult limited(RotationContext c, RotationResult r, AlgorithmSettings s) {
    return RotationEngine.limit(c, r, s);
  }

  private double blend(double s, double a, double n, AxisSettings h) {
    double ws = h.get("weightSmooth"), wa = h.get("weightAdaptive"), wn = h.get("weightSinusoidal");
    return (s * ws + a * wa + n * wn) / (ws + wa + wn);
  }
}
