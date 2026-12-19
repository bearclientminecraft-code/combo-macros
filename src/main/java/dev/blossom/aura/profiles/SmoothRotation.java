package dev.blossom.aura.profiles;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;

public final class SmoothRotation implements RotationProfile {
  public RotationResult calculate(RotationContext c, RotationConfig config) {
    var s = config.models.get(Algorithm.SMOOTH);
    return new RotationResult(
        c.currentYaw() + c.errorYaw() * alpha(s.yaw, c.deltaTime()),
        c.currentPitch() + c.errorPitch() * alpha(s.pitch, c.deltaTime()));
  }

  private double alpha(AxisSettings s, double dt) {
    return -Math.expm1(-s.get("response") * dt);
  }
}
