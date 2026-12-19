package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.commands.*;
import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import dev.blossom.aura.profiles.*;
import dev.blossom.aura.rotation.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.*;
import org.junit.jupiter.params.provider.*;

class LaboratoryTest {
  @TempDir Path temp;

  private RotationConfig free(Algorithm algorithm) {
    var c = new RotationConfig();
    c.algorithm = algorithm;
    for (var m : c.models.values())
      for (var s : List.of(m.yaw, m.pitch)) {
        s.speed = 360;
        s.smoothFactor = 0;
        s.factor = 20;
        s.maxStep = 180;
      }
    return c;
  }

  @ParameterizedTest
  @CsvSource({"0,0", "180,-180", "-180,-180", "540,-180", "-540,-180", "361,1", "-361,-1", "720,0"})
  void normalize(double input, double expected) {
    assertEquals(expected, Angles.wrap(input), 1e-10);
  }

  @ParameterizedTest
  @CsvSource({"-179,179,2", "179,-179,-2", "10,350,20", "350,10,-20"})
  void shortestPath(double target, double current, double expected) {
    assertEquals(expected, Angles.error(target, current), 1e-10);
  }

  @ParameterizedTest
  @CsvSource({"-100,-90", "100,90", "30,30"})
  void pitchClamp(double input, double expected) {
    assertEquals(expected, Angles.pitch(input));
  }

  @Test
  void targetAngles() {
    var a = Angles.look(new Vec3(0, 0, 0), new Vec3(0, 1, 1));
    assertEquals(0, a.yaw(), 1e-10);
    assertEquals(-45, a.pitch(), 1e-10);
  }

  @ParameterizedTest
  @EnumSource(Algorithm.class)
  void converges(Algorithm algorithm) {
    var c = new RotationConfig();
    c.algorithm = algorithm;
    var e = new RotationEngine();
    double y = 170, p = -40;
    for (int i = 0; i < 1500; i++) {
      var r = e.step(RotationContext.simple(y, p, -175, 25, i, 1), c);
      assertTrue(Double.isFinite(r.yaw()) && Double.isFinite(r.pitch()));
      assertTrue(r.pitch() >= -90 && r.pitch() <= 90);
      y = r.yaw();
      p = r.pitch();
    }
    assertEquals(0, Angles.error(-175, y), 1e-6);
    assertEquals(25, p, 1e-6);
  }

  @ParameterizedTest
  @EnumSource(Algorithm.class)
  void speedAndMaxStepLimits(Algorithm algorithm) {
    var c = free(algorithm);
    c.active().yaw.speed = 2;
    c.active().yaw.factor = 1;
    c.active().yaw.maxStep = .5;
    c.active().pitch.speed = .2;
    c.active().pitch.factor = 1;
    c.active().pitch.maxStep = 5;
    var e = new RotationEngine();
    double y = 0, p = 0;
    for (int i = 0; i < 40; i++) {
      var r = e.step(RotationContext.simple(y, p, 160, 85, i, .5), c);
      assertTrue(Math.abs(Angles.error(r.yaw(), y)) <= .25 + 1e-10);
      assertTrue(Math.abs(r.pitch() - p) <= .1 + 1e-10);
      y = r.yaw();
      p = r.pitch();
    }
  }

  @Test
  void smoothFormula() {
    var c = free(Algorithm.SMOOTH);
    var r = new RotationEngine().step(RotationContext.simple(0, 0, 90, 30, 0, 1), c);
    assertEquals(90 * (1 - Math.exp(-.25)), r.yaw(), 1e-9);
  }

  @Test
  void smoothSubdivisionInvariant() {
    var c = free(Algorithm.SMOOTH);
    var e = new RotationEngine();
    double y = 0;
    for (int i = 0; i < 10; i++) y = e.step(RotationContext.simple(y, 0, 60, 0, i, .1), c).yaw();
    double single = new RotationEngine().step(RotationContext.simple(0, 0, 60, 0, 0, 1), c).yaw();
    assertEquals(single, y, 1e-9);
  }

  @Test
  void adaptiveAcceleration() {
    var c = free(Algorithm.ADAPTIVE);
    var r = new RotationEngine().step(RotationContext.simple(0, 0, 90, 30, 0, 1), c);
    assertEquals(2, r.yaw(), 1e-9);
    assertEquals(2, r.pitch(), 1e-9);
  }

  @Test
  void commonSettingsInfluenceCap() {
    var s = new AxisSettings();
    assertEquals(3.7, RotationEngine.cap(s, 1), 1e-9);
    s.factor = 2;
    assertEquals(7.4, RotationEngine.cap(s, 1), 1e-9);
    s.speed = 20;
    assertEquals(14.8, RotationEngine.cap(s, 1), 1e-9);
    s.smoothFactor = 0;
    assertEquals(40, RotationEngine.cap(s, 1), 1e-9);
    s.maxStep = 3;
    assertEquals(3, RotationEngine.cap(s, 1), 1e-9);
  }

  @Test
  void independentAxes() {
    var c = free(Algorithm.SMOOTH);
    c.active().yaw.parameters.put("response", .01);
    c.active().pitch.parameters.put("response", 2.0);
    var r = new RotationEngine().step(RotationContext.simple(0, 0, 30, 30, 0, 1), c);
    assertTrue(r.pitch() > r.yaw() * 10);
  }

  @ParameterizedTest
  @ValueSource(doubles = {0, 1})
  void bezierEndpoints(double t) {
    assertEquals(t == 0 ? 10 : 70, BezierRotation.cubic(10, 100, -20, 70, t), 1e-10);
  }

  @Test
  void bezierMidpoint() {
    assertEquals(45, BezierRotation.cubic(0, 22.5, 67.5, 90, .5), 1e-10);
  }

  @Test
  void bezierGenuineCurvature() {
    var c = free(Algorithm.BEZIER);
    var r = new RotationEngine().step(RotationContext.simple(0, 0, 90, 30, 0, 5), c);
    assertNotEquals(r.yaw() / 3, r.pitch(), 1e-6);
  }

  @Test
  void resetDeterministic() {
    var c = free(Algorithm.BEZIER);
    var e = new RotationEngine();
    var ctx = RotationContext.simple(0, 0, 90, 30, 0, 1);
    var first = e.step(ctx, c);
    e.step(ctx, c);
    e.reset();
    assertEquals(first, e.step(ctx, c));
  }

  static Stream<Arguments> modelParameters() {
    return Arrays.stream(Algorithm.values())
        .flatMap(a -> ModelSpec.parameters(a).keySet().stream().map(k -> Arguments.of(a, k)));
  }

  @ParameterizedTest(name = "{0}.{1} affects output")
  @MethodSource("modelParameters")
  void everyModelParameterAffectsResult(Algorithm algorithm, String key) {
    var a = free(algorithm);
    var b = free(algorithm);
    if (algorithm == Algorithm.ADAPTIVE && !key.equals("acceleration")) {
      a.active().yaw.parameters.put("acceleration", 180.0);
      b.active().yaw.parameters.put("acceleration", 180.0);
    }
    double old = b.active().yaw.get(key);
    b.active().yaw.parameters.put(key, old == 0 ? .3 : old * 1.25);
    var ctx = RotationContext.simple(0, 0, 90, 30, 0, 1);
    var ra = new RotationEngine().step(ctx, a);
    var rb = new RotationEngine().step(ctx, b);
    assertNotEquals(ra.yaw(), rb.yaw(), 1e-8);
  }

  static Stream<Arguments> counts() {
    return Arrays.stream(PointDistribution.values())
        .flatMap(d -> Stream.of(8, 12, 16, 27).map(n -> Arguments.of(d, n)));
  }

  @ParameterizedTest
  @MethodSource("counts")
  void pointCountsAndBounds(PointDistribution distribution, int count) {
    var s = new MultiPointSettings();
    s.count = count;
    s.distribution = distribution;
    var points = new MultiPointGenerator().generate(s, 0);
    assertEquals(count, points.size());
    assertEquals(count, new HashSet<>(points).size());
    for (var p : points) {
      assertTrue(p.x() >= 0 && p.x() <= 1);
      assertTrue(p.y() >= 0 && p.y() <= 1);
      assertTrue(p.z() >= 0 && p.z() <= 1);
    }
  }

  @ParameterizedTest
  @ValueSource(ints = {5, 10, 17, 20})
  void regenerationInterval(int interval) {
    var s = new MultiPointSettings();
    s.distribution = PointDistribution.CUSTOM;
    s.regenerationInterval = interval;
    var m = new MultiPointManager();
    var box = new Bounds(0, 0, 0, 1, 1, 1);
    var eye = new Vec3(0, 0, 0);
    var p = m.update(box, eye, 0, 0, 0, s);
    assertEquals(p, m.update(box, eye, 0, 0, interval - 1, s));
    assertNotEquals(p, m.update(box, eye, 0, 0, interval, s));
  }

  @Test
  void movingHitboxAndSelection() {
    var s = new MultiPointSettings();
    s.selection = PointSelection.CYCLE;
    var m = new MultiPointManager();
    var eye = new Vec3(0, 0, 0);
    var a = m.update(new Bounds(0, 0, 0, 1, 1, 1), eye, 0, 0, 0, s);
    var b = m.update(new Bounds(1, 0, 0, 2, 1, 1), eye, 0, 0, 1, s);
    assertEquals(a.getFirst().position().x() + 1, b.getFirst().position().x(), 1e-10);
    assertEquals(1, a.stream().filter(PointData::selected).count());
    var c = m.update(new Bounds(1, 0, 0, 2, 1, 1), eye, 0, 0, 10, s);
    assertTrue(c.get(1).selected());
  }

  @Test
  void configInvalidatesPointCache() {
    var s = new MultiPointSettings();
    var m = new MultiPointManager();
    var box = new Bounds(0, 0, 0, 1, 1, 1);
    m.update(box, new Vec3(0, 0, 0), 0, 0, 0, s);
    s.count = 27;
    assertEquals(27, m.update(box, new Vec3(0, 0, 0), 0, 0, 1, s).size());
  }

  @Test
  void customParametersAffectPoints() {
    var g = new MultiPointGenerator();
    var s = new MultiPointSettings();
    s.distribution = PointDistribution.CUSTOM;
    var a = g.generate(s, 0);
    s.bias = 2;
    assertNotEquals(a, g.generate(s, 0));
    s.bias = 1;
    s.seed++;
    assertNotEquals(a, g.generate(s, 0));
    s.seed--;
    s.horizontal = 3;
    assertNotEquals(a, g.generate(s, 0));
    s.horizontal = 2;
    s.vertical = 3;
    assertNotEquals(a, g.generate(s, 0));
  }

  @Test
  void roundTripAcrossManagerRestart() throws Exception {
    var c = new RotationConfig();
    c.name = "Мой \\\"профиль\\\" / test";
    c.algorithm = Algorithm.SINUSOIDAL;
    c.active().pitch.parameters.put("phase", 1.2);
    c.multipoint.count = 27;
    c.multipoint.regenerationInterval = 17;
    c.multipoint.seed = 456;
    c.models.get(Algorithm.BEZIER).yaw.parameters.put("bend", -12.0);
    var json = new JsonConfigSerializer();
    var files = new ConfigManager(temp);
    files.save(c.name, c);
    var restarted = new ConfigManager(temp);
    assertEquals(json.write(c), json.write(restarted.load(c.name)));
    assertEquals(List.of(c.name), restarted.list());
    restarted.saveSession(c, 71);
    var session = new ConfigManager(temp).loadSession();
    assertEquals(71, session.keyCode());
    assertEquals(json.write(c), json.write(session.config()));
    restarted.delete(c.name);
    assertTrue(restarted.list().isEmpty());
    assertThrows(IllegalArgumentException.class, () -> restarted.load(c.name));
  }

  @Test
  void profilePathSafe() throws Exception {
    var f = new ConfigManager(temp);
    f.save("../../outside", new RotationConfig());
    try (var paths = Files.list(temp)) {
      assertEquals(1, paths.count());
    }
    assertEquals("../../outside", f.load("../../outside").name);
  }

  @Test
  void invalidJsonRejected() {
    var j = new JsonConfigSerializer();
    assertThrows(IllegalArgumentException.class, () -> j.read("{"));
    assertThrows(IllegalArgumentException.class, () -> j.read("{\"schemaVersion\":99}"));
    assertThrows(IllegalArgumentException.class, () -> j.read("{\"range\":-1}"));
  }

  @Test
  void badNumbersAndConfig() {
    assertThrows(IllegalArgumentException.class, () -> CommandSystem.number("NaN"));
    assertThrows(IllegalArgumentException.class, () -> CommandSystem.number("Infinity"));
    var c = new RotationConfig();
    c.active().yaw.speed = -1;
    assertThrows(IllegalArgumentException.class, c::validate);
  }

  @Test
  void lexerQuotesAndEscapes() {
    assertEquals(
        List.of(".save", "Smooth Rotation"), CommandLexer.parse(".save \"Smooth Rotation\""));
    String name = "My \\\"quote\\\" \\ path";
    assertEquals(List.of(name), CommandLexer.parse(CommandLexer.quote(name)));
    assertThrows(IllegalArgumentException.class, () -> CommandLexer.parse(".save \"open"));
  }

  @Test
  void pureCoreHasNoGameDependencies() throws Exception {
    for (String directory :
        List.of("rotation", "profiles", "multipoint", "config", "commands", "combat"))
      try (var files = Files.walk(Path.of("src/main/java/dev/blossom/aura", directory))) {
        for (Path p : files.filter(x -> x.toString().endsWith(".java")).toList()) {
          String text = Files.readString(p);
          assertFalse(text.contains("net.minecraft"), p.toString());
          assertFalse(text.contains("net.fabricmc"), p.toString());
          assertFalse(text.contains("org.lwjgl"), p.toString());
        }
      }
  }

  @Test
  void zeroDeltaTimeRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new RotationEngine()
                .step(RotationContext.simple(0, 0, 0, 0, 0, 0), new RotationConfig()));
  }

  @Test
  void longUnicodeNameAndCorruptProfile() throws Exception {
    var f = new ConfigManager(temp);
    String name = "花".repeat(80);
    f.save(name, new RotationConfig());
    assertEquals(name, f.load(name).name);
    assertEquals(List.of(name), f.list());
    try (var paths = Files.list(temp)) {
      Path p = paths.findFirst().orElseThrow();
      assertTrue(p.getFileName().toString().length() < 100);
      Files.writeString(p, "{");
    }
    assertThrows(java.io.IOException.class, f::list);
  }
}
