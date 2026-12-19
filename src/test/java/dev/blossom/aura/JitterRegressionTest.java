package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;
import org.junit.jupiter.api.Test;

class JitterRegressionTest {
  @Test
  void sinusoidalCannotOvershoot() {
    var c = new RotationConfig();
    c.algorithm = Algorithm.SINUSOIDAL;
    var s = c.active().yaw;
    s.speed = 360;
    s.factor = 20;
    s.smoothFactor = 0;
    s.maxStep = 180;
    s.parameters.put("response", 10.0);
    s.parameters.put("amplitude", .9);
    s.parameters.put("phase", 1.5);
    s.parameters.put("frequency", .001);
    s.parameters.put("decay", .001);
    var r = new RotationEngine().step(RotationContext.simple(0, 0, 20, 0, 0, 1), c);
    assertTrue(r.yaw() <= 20, "rotation must not overshoot: " + r.yaw());
  }

  @Test
  void bezierTracksMovingTargetWithoutRestartStarvation() {
    var c = new RotationConfig();
    c.algorithm = Algorithm.BEZIER;
    c.active().yaw.parameters.put("duration", 40.0);
    c.active().yaw.parameters.put("bend", 0.0);
    var e = new RotationEngine();
    double y = 0;
    for (int i = 0; i < 120; i++)
      y = e.step(RotationContext.simple(y, 0, 30 + i * .2, 0, i, 1), c).yaw();
    assertTrue(y > 50, "moving endpoint should not keep restarting path: " + y);
  }
}
