package dev.blossom.aura.rotation;

import dev.blossom.aura.config.*;
import dev.blossom.aura.profiles.*;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/** Stateful rotation pipeline with per-tick speed variation and optional mouse-step quantization. */
public final class RotationEngine {
  private final Map<Algorithm, RotationProfile> profiles = new EnumMap<>(Algorithm.class);
  private final Random random = new Random(System.nanoTime());
  private Algorithm previous;
  private Algorithm patternAlgorithm;
  private long patternUntilNs;
  private double patternMultiplier = 1.0;

  public RotationEngine() {
    profiles.put(Algorithm.SMOOTH, new SmoothRotation());
    profiles.put(Algorithm.ADAPTIVE, new AdaptiveRotation());
    profiles.put(Algorithm.SINUSOIDAL, new SinusoidalRotation());
    profiles.put(Algorithm.BEZIER, new BezierRotation());
    profiles.put(Algorithm.HYBRID, new HybridRotation());
  }

  public void reset() {
    profiles.values().forEach(RotationProfile::reset);
    previous = null;
    patternAlgorithm = null;
    patternUntilNs = 0;
    patternMultiplier = 1.0;
  }

  public RotationResult step(RotationContext c, RotationConfig config) {
    if (!Double.isFinite(c.deltaTime()) || c.deltaTime() <= 0)
      throw new IllegalArgumentException("deltaTime > 0");
    double[] values = {c.currentYaw(), c.currentPitch(), c.targetYaw(), c.targetPitch(),
        c.horizontalDistance(), c.verticalDistance()};
    for (double x : values)
      if (!Double.isFinite(x)) throw new IllegalArgumentException("Non-finite context");

    RotationV2Settings v = config.rotationV2;
    Algorithm selected = config.algorithm;
    if (v != null && v.enabled && v.patternSwitchEnabled) {
      long now = System.nanoTime();
      if (patternAlgorithm == null || now >= patternUntilNs) {
        Algorithm[] choices = Algorithm.values();
        if (patternAlgorithm == null) {
          patternAlgorithm = choices[random.nextInt(choices.length)];
        } else if (choices.length > 1) {
          Algorithm next;
          do { next = choices[random.nextInt(choices.length)]; }
          while (next == patternAlgorithm);
          patternAlgorithm = next;
        }
        int min = Math.max(10_000, v.patternSwitchMinMs);
        int max = Math.max(min, v.patternSwitchMaxMs);
        patternUntilNs = now + (long) randomBetween(min, max) * 1_000_000L;
        patternMultiplier = randomBetween(.92, 1.08);
      }
      selected = patternAlgorithm;
    } else {
      patternAlgorithm = null;
      patternUntilNs = 0;
      patternMultiplier = 1.0;
    }

    if (previous != selected) {
      profiles.values().forEach(RotationProfile::reset);
      previous = selected;
    }

    AlgorithmSettings activeSettings = config.models.getOrDefault(selected, config.active());
    RotationResult base = limit(c, profiles.get(selected).calculate(c, config), activeSettings);
    return applyV2(c, base, config, activeSettings);
  }

  private RotationResult applyV2(
      RotationContext c, RotationResult base, RotationConfig config, AlgorithmSettings activeSettings) {
    RotationV2Settings v = config.rotationV2;
    if (v == null || !v.enabled) return base;

    boolean customSpeed = v.speedModel != RotationV2Settings.SpeedModel.PROFILE;
    double desiredYaw = customSpeed ? c.targetYaw() : base.yaw();
    double desiredPitch = customSpeed ? c.targetPitch() : base.pitch();
    double dy = Angles.error(desiredYaw, c.currentYaw()) * patternMultiplier;
    double dp = (desiredPitch - c.currentPitch()) * patternMultiplier;
    double dt = Math.max(.001, c.deltaTime());
    double yawCap;
    double pitchCap;

    if (customSpeed) {
      double yawSpeed = v.simpleYawSpeed;
      double pitchSpeed = v.simplePitchSpeed;
      switch (v.speedModel) {
        case CLAMP -> {
          // Clamp to the configured maximum, but never step farther than the remaining delta.
          yawSpeed = Math.min(yawSpeed, Math.abs(dy));
          pitchSpeed = Math.min(pitchSpeed, Math.abs(dp));
        }
        case ACCEL -> {
          yawSpeed *= Angles.clamp(Math.abs(dy) / 90.0, .15, 1.5);
          pitchSpeed *= Angles.clamp(Math.abs(dp) / 45.0, .15, 1.2);
        }
        case DUAL_SPOOKY -> {
          yawSpeed = randomBetween(
              config.targetVisible ? v.visibleYawMin : v.hiddenYawMin,
              config.targetVisible ? v.visibleYawMax : v.hiddenYawMax);
          pitchSpeed = randomBetween(
              config.targetVisible ? v.visiblePitchMin : v.hiddenPitchMin,
              config.targetVisible ? v.visiblePitchMax : v.hiddenPitchMax);
        }
        case PROFILE, SIMPLE -> { }
      }

      // SIMPLE is a fixed configured rate. Dynamic models vary their rate from tick to tick.
      if (v.speedModel != RotationV2Settings.SpeedModel.SIMPLE
          && v.speedModel != RotationV2Settings.SpeedModel.CLAMP) {
        double tickVariation = randomBetween(.88, 1.12);
        yawSpeed *= tickVariation;
        pitchSpeed *= tickVariation;
      }
      pitchSpeed = Math.min(pitchSpeed, yawSpeed * v.pitchSpeedRatio);
      yawCap = yawSpeed * dt;
      pitchCap = pitchSpeed * dt;
      dy = Angles.clamp(dy, -yawCap, yawCap);
      dp = Angles.clamp(dp, -pitchCap, pitchCap);
    } else {
      // PROFILE keeps the selected curve, with a small per-tick response variation.
      double variation = randomBetween(.96, 1.04);
      dy *= variation;
      dp *= variation * v.pitchSpeedRatio;
      yawCap = cap(activeSettings.yaw, dt);
      pitchCap = cap(activeSettings.pitch, dt);
      dy = Angles.clamp(dy, -yawCap, yawCap);
      dp = Angles.clamp(dp, -pitchCap, pitchCap);
    }

    double t = System.nanoTime() / 1_000_000.0 * .01 * v.jitterFreq;
    if (v.jitterMode == RotationV2Settings.JitterMode.SINUSOIDAL
        || v.jitterMode == RotationV2Settings.JitterMode.COMBINED) {
      dy += Math.sin(t) * v.yawJitterAmp;
      dp += Math.cos(t * .85) * v.pitchJitterAmp;
    }
    if (v.jitterMode == RotationV2Settings.JitterMode.RANDOM
        || v.jitterMode == RotationV2Settings.JitterMode.COMBINED) {
      dy += randomBetween(-v.yawJitterAmp, v.yawJitterAmp);
      dp += randomBetween(-v.pitchJitterAmp, v.pitchJitterAmp);
    }

    // Jitter is also bounded by the selected model's per-tick speed limit.
    dy = Angles.clamp(dy, -yawCap, yawCap);
    dp = Angles.clamp(dp, -pitchCap, pitchCap);
    RotationResult limited = new RotationResult(
        Angles.wrap(c.currentYaw() + dy), Angles.pitch(c.currentPitch() + dp));

    if (!v.gcdEnabled) return limited;
    double f = v.mouseSensitivity * .6 + .2;
    double gcd = f * f * f * 8.0 * .15;
    if (gcd <= 0) return limited;

    // Quantize the final speed-limited delta, so later limiting cannot destroy its grid step.
    double finalYaw = quantizeWithinCap(Angles.error(limited.yaw(), c.currentYaw()), gcd, yawCap);
    double finalPitch = quantizeWithinCap(limited.pitch() - c.currentPitch(), gcd, pitchCap);
    return new RotationResult(Angles.wrap(c.currentYaw() + finalYaw),
        Angles.pitch(c.currentPitch() + finalPitch));
  }

  private double quantizeWithinCap(double delta, double gcd, double cap) {
    // An occasional unquantized step remains possible; all outputs still respect the speed cap.
    if (random.nextDouble() < .08) return Angles.clamp(delta, -cap, cap);
    double quantized = Math.rint(delta / gcd) * gcd;
    if (random.nextDouble() < .10) {
      double direction = Math.signum(delta == 0 ? randomBetween(-1, 1) : delta);
      quantized += direction * gcd;
    }
    double maxWholeSteps = Math.floor(Math.max(0, cap) / gcd);
    double maxQuantized = maxWholeSteps * gcd;
    return Angles.clamp(quantized, -maxQuantized, maxQuantized);
  }

  private double randomBetween(double min, double max) {
    return min + random.nextDouble() * Math.max(0, max - min);
  }

  public static double cap(AxisSettings s, double dt) {
    return dt * Math.min(s.maxStep, s.speed * s.factor * (1 - .9 * s.smoothFactor));
  }

  public static RotationResult limit(RotationContext c, RotationResult r, AlgorithmSettings s) {
    double y = cap(s.yaw, c.deltaTime()), p = cap(s.pitch, c.deltaTime());
    return new RotationResult(
        Angles.wrap(c.currentYaw() + Angles.clamp(Angles.error(r.yaw(), c.currentYaw()), -y, y)),
        Angles.pitch(c.currentPitch()
            + Angles.clamp(r.pitch() - c.currentPitch(), -p, p)));
  }
}
