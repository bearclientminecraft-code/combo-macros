package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import dev.blossom.aura.rotation.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class RotationV2ChecklistTest {
  private final Bounds box = new Bounds(-.3, 0, -.3, .3, 1.8, .3);
  private final Vec3 eye = new Vec3(0, 1.6, 3);

  @Test void multipointAlwaysProvidesAtLeastFivePoints() {
    var settings = new MultiPointSettings();
    settings.count = 5;
    var points = new MultiPointGenerator().generate(settings, 0);
    assertTrue(points.size() >= 5);
    assertThrows(IllegalArgumentException.class, () -> {
      settings.count = 4;
      settings.validate();
    });
  }

  @Test void resolverSelectsFromGeneratedMultipointsAndStaysInsideBounds() {
    var settings = new MultiPointSettings();
    settings.distractionEnabled = false;
    var generated = new MultiPointGenerator().generate(settings, 0);
    var points = java.util.stream.IntStream.range(0, generated.size())
        .mapToObj(i -> new PointData(i, box.at(generated.get(i)), false)).toList();
    var resolver = new AimPointResolver();
    Vec3 selected = resolver.resolveFromPoints(eye, box, 1.62, 3.5, "target", points, settings);
    assertTrue(selected.x() >= box.minX() && selected.x() <= box.maxX());
    assertTrue(selected.y() >= box.minY() && selected.y() <= box.maxY());
    assertTrue(selected.z() >= box.minZ() && selected.z() <= box.maxZ());
  }


  @Test void xzOffsetIsAppliedToTheSelectedMultipointRatherThanHitboxCenter() {
    var settings = new MultiPointSettings();
    settings.distractionEnabled = false;
    settings.targetMode = MultiPointSettings.AimTargetMode.RANDOM_BOX;
    settings.xzOffsetLimit = 0;
    var point = new Vec3(.22, .9, -.21);
    var resolver = new AimPointResolver();
    Vec3 selected = resolver.resolveFromPoints(eye, box, 1.62, 3.5, "fixed", 
        List.of(new PointData(0, point, true)), settings);
    assertEquals(point.x(), selected.x(), 1.0e-9);
    assertEquals(point.z(), selected.z(), 1.0e-9);
  }

  @Test void allAimModesRemainBounded() {
    var settings = new MultiPointSettings();
    var resolver = new AimPointResolver();
    settings.distractionEnabled = false;
    for (var mode : MultiPointSettings.AimTargetMode.values()) {
      settings.targetMode = mode;
      resolver.reset();
      var generated = new MultiPointGenerator().generate(settings, 0);
      var points = java.util.stream.IntStream.range(0, generated.size())
          .mapToObj(i -> new PointData(i, box.at(generated.get(i)), false)).toList();
      Vec3 selected = resolver.resolveFromPoints(eye, box, 1.62, 3.5, "target", points, settings);
      assertTrue(selected.x() >= box.minX() && selected.x() <= box.maxX());
      assertTrue(selected.y() >= box.minY() && selected.y() <= box.maxY());
      assertTrue(selected.z() >= box.minZ() && selected.z() <= box.maxZ());
    }
  }

  @Test void simpleSpeedUsesConfiguredRateAndClampCompletesSmallDelta() {
    var config = new RotationConfig();
    config.rotationV2.speedModel = RotationV2Settings.SpeedModel.SIMPLE;
    config.rotationV2.jitterMode = RotationV2Settings.JitterMode.NONE;
    config.rotationV2.gcdEnabled = false;
    config.rotationV2.patternSwitchEnabled = false;
    var engine = new RotationEngine();
    RotationResult simple = engine.step(RotationContext.simple(0, 0, 100, 50, 1, 1), config);
    assertEquals(30, simple.yaw(), 1.0e-9);
    assertEquals(12, simple.pitch(), 1.0e-9);

    config.rotationV2.speedModel = RotationV2Settings.SpeedModel.CLAMP;
    engine.reset();
    RotationResult clamped = engine.step(RotationContext.simple(0, 0, 5, 1, 1, 1), config);
    assertEquals(5, clamped.yaw(), 1.0e-9);
    assertEquals(1, clamped.pitch(), 1.0e-9);
  }

  @Test void anglesWrapYawAndClampPitch() {
    assertEquals(-179, Angles.wrap(181), 1.0e-9);
    assertEquals(90, Angles.pitch(120), 1.0e-9);
    assertEquals(-90, Angles.pitch(-120), 1.0e-9);
  }

  @Test void newSettingsValidateWithLegacyConfig() {
    var config = new RotationConfig();
    config.rotationV2.gcdEnabled = true;
    config.rotationV2.patternSwitchEnabled = true;
    config.rotationV2.pitchSpeedRatio = .4;
    config.multipoint.distractionEnabled = true;
    assertDoesNotThrow(config::validate);
  }
}
