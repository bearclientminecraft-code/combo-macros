package dev.blossom.aura.profiles;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;

public final class AdaptiveRotation implements RotationProfile {
  private final double[] velocity = new double[2];

  public void reset() {
    velocity[0] = velocity[1] = 0;
  }

  public RotationResult calculate(RotationContext c, RotationConfig config) {
    var s = config.models.get(Algorithm.ADAPTIVE);
    return new RotationResult(
        c.currentYaw() + step(c.errorYaw(), s.yaw, c, 0),
        c.currentPitch() + step(c.errorPitch(), s.pitch, c, 1));
  }

  private double step(double e, AxisSettings s, RotationContext c, int i) {
    double dt = c.deltaTime(),
        g =
            s.get("gain")
                * (1
                    + s.get("angleGain") * Math.abs(e) / 180
                    + s.get("distanceGain") * c.distance());
    double desired = e * (-Math.expm1(-g * dt)) / dt, a = s.get("acceleration") * dt;
    velocity[i] = Angles.clamp(desired, velocity[i] - a, velocity[i] + a);
    if (velocity[i] * e <= 0) return 0;
    double move = Math.copySign(Math.min(Math.abs(e), Math.abs(velocity[i] * dt)), e);
    return move;
  }
}
