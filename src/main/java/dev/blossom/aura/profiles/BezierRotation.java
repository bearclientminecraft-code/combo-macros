package dev.blossom.aura.profiles;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;

public final class BezierRotation implements RotationProfile {
  private double elapsed, lastYaw, lastPitch;
  private boolean started;
  private final double[][] points = new double[2][4];

  public void reset() {
    started = false;
    elapsed = 0;
  }

  public static double cubic(double p0, double p1, double p2, double p3, double t) {
    double u = 1 - t;
    return u * u * u * p0 + 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t * p3;
  }

  public RotationResult calculate(RotationContext c, RotationConfig config) {
    var s = config.models.get(Algorithm.BEZIER);
    if (!started) {
      elapsed = 0;
      started = true;
      lastYaw = c.targetYaw();
      lastPitch = c.targetPitch();
      double ey = c.errorYaw(), ep = c.errorPitch(), len = Math.max(1, Math.hypot(ey, ep));
      setup(0, c.currentYaw(), ey, -ep / len, s.yaw);
      setup(1, c.currentPitch(), ep, ey / len, s.pitch);
    }
    // Move the endpoint and its adjacent control point, preserving phase/start tangent.
    // Rebuilding on every 0.1 degree movement starved moving targets at t=1/duration.
    double dy = Angles.error(c.targetYaw(), lastYaw), dp = c.targetPitch() - lastPitch;
    points[0][2] += dy;
    points[0][3] += dy;
    points[1][2] += dp;
    points[1][3] += dp;
    lastYaw = c.targetYaw();
    lastPitch = c.targetPitch();
    elapsed += c.deltaTime();
    return new RotationResult(value(0, s.yaw), value(1, s.pitch));
  }

  private void setup(int i, double c, double e, double n, AxisSettings s) {
    points[i] =
        new double[] {
          c,
          c + s.get("control1") * e + s.get("bend") * n,
          c + s.get("control2") * e - s.get("bend") * n,
          c + e
        };
  }

  private double value(int i, AxisSettings s) {
    double[] p = points[i];
    return cubic(p[0], p[1], p[2], p[3], Angles.clamp(elapsed / s.get("duration"), 0, 1));
  }
}
