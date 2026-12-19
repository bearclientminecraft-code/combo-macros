package dev.blossom.aura.profiles;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;

public final class SinusoidalRotation implements RotationProfile {
  private double elapsed;
  private boolean started;

  public void reset() {
    started = false;
    elapsed = 0;
  }

  public RotationResult calculate(RotationContext c, RotationConfig config) {
    if (!started) elapsed = 0;
    started = true;
    elapsed += c.deltaTime();
    var s = config.models.get(Algorithm.SINUSOIDAL);
    return new RotationResult(
        c.currentYaw() + c.errorYaw() * alpha(s.yaw, c.deltaTime()),
        c.currentPitch() + c.errorPitch() * alpha(s.pitch, c.deltaTime()));
  }

  private double alpha(AxisSettings s, double dt) {
    return Angles.clamp(
        -Math.expm1(-s.get("response") * dt)
            * (1
                + s.get("amplitude")
                    * Math.exp(-s.get("decay") * elapsed)
                    * Math.sin(2 * Math.PI * s.get("frequency") * elapsed + s.get("phase"))),
        0,
        1);
  }
}
