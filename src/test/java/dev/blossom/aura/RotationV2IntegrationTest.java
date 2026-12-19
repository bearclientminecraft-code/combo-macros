package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import dev.blossom.aura.rotation.Vec3;
import org.junit.jupiter.api.Test;

class RotationV2IntegrationTest {
  private final Bounds box = new Bounds(-.3, 0, -.3, .3, 1.8, .3);
  private final Vec3 eye = new Vec3(0, 1.6, 3);

  @Test void allAimModesStayInsideTargetBounds() {
    var settings = new MultiPointSettings();
    var resolver = new AimPointResolver();
    for (var mode : MultiPointSettings.AimTargetMode.values()) {
      settings.targetMode = mode;
      resolver.reset();
      Vec3 point = resolver.resolve(eye, box, 1.62, 3.5, "target", settings);
      assertTrue(point.x() >= box.minX() && point.x() <= box.maxX());
      assertTrue(point.y() >= box.minY() && point.y() <= box.maxY());
      assertTrue(point.z() >= box.minZ() && point.z() <= box.maxZ());
    }
  }

  @Test void oldDefaultsAndNewSettingsValidateTogether() {
    var config = new RotationConfig();
    assertDoesNotThrow(config::validate);
    config.rotationV2.speedModel = RotationV2Settings.SpeedModel.DUAL_SPOOKY;
    config.rotationV2.jitterMode = RotationV2Settings.JitterMode.COMBINED;
    config.multipoint.targetMode = MultiPointSettings.AimTargetMode.ADAPTIVE;
    assertDoesNotThrow(config::validate);
  }
}
