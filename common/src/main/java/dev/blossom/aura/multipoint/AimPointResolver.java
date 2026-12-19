package dev.blossom.aura.multipoint;

import dev.blossom.aura.config.MultiPointSettings;
import dev.blossom.aura.rotation.Vec3;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Time-based aim-point selector. The selected point is always derived from the generated
 * multipoint set; the temporary distraction point is the only intentional off-set sample.
 */
public final class AimPointResolver {
  private final Random random = new Random(System.nanoTime());
  private Vec3 cached;
  private long nextChangeNs;
  private Object targetKey;

  private long nextDistractionNs;
  private long distractionUntilNs;
  private Vec3 distractionPoint;

  public Vec3 resolveFromPoints(
      Vec3 eye,
      Bounds box,
      double standingEyeHeight,
      double distance,
      Object targetIdentity,
      List<PointData> points,
      MultiPointSettings settings) {
    if (points == null || points.isEmpty()) {
      return resolve(eye, box, standingEyeHeight, distance, targetIdentity, settings);
    }

    long now = System.nanoTime();
    if (!Objects.equals(targetKey, targetIdentity)) {
      reset();
      targetKey = targetIdentity;
      scheduleRetarget(now, settings);
      scheduleDistraction(now);
    }

    if (cached == null || now >= nextChangeNs) {
      cached = choosePoint(eye, box, standingEyeHeight, distance, points, settings);
      scheduleRetarget(now, settings);
    }

    if (settings.distractionEnabled) {
      if (distractionUntilNs > now) return distractionPoint;
      if (now >= nextDistractionNs) {
        int duration = between(settings.distractionMinMs, settings.distractionMaxMs);
        distractionUntilNs = now + duration * 1_000_000L;
        distractionPoint = randomNearbyPoint(box);
        scheduleDistraction(now);
        return distractionPoint;
      }
    }
    return cached;
  }

  /** Backward-compatible resolver used by older integrations and tests. */
  public Vec3 resolve(
      Vec3 eye,
      Bounds box,
      double standingEyeHeight,
      double distance,
      Object targetIdentity,
      MultiPointSettings settings) {
    long now = System.nanoTime();
    if (cached == null || !Objects.equals(targetKey, targetIdentity) || now >= nextChangeNs) {
      targetKey = targetIdentity;
      cached = targetPoint(eye, box, standingEyeHeight, distance, settings);
      scheduleRetarget(now, settings);
    }
    return cached;
  }

  private Vec3 choosePoint(
      Vec3 eye,
      Bounds box,
      double eyeHeight,
      double distance,
      List<PointData> points,
      MultiPointSettings settings) {
    MultiPointSettings.AimTargetMode mode = effectiveMode(distance, settings);
    if (mode == MultiPointSettings.AimTargetMode.RANDOM_BOX) {
      Vec3 p = points.get(random.nextInt(points.size())).position();
      return offsetXZ(box, p, settings.xzOffsetLimit);
    }

    double targetY = targetY(box, eyeHeight, mode);
    double bestVerticalError = Double.POSITIVE_INFINITY;
    for (PointData point : points)
      bestVerticalError = Math.min(bestVerticalError, Math.abs(point.position().y() - targetY));
    // Randomly rotate among equally suitable points so the same hitbox coordinate is not reused.
    final double verticalThreshold = bestVerticalError + .08;
    List<Vec3> candidates = points.stream()
        .map(PointData::position)
        .filter(p -> Math.abs(p.y() - targetY) <= verticalThreshold)
        .toList();
    Vec3 chosen = candidates.isEmpty()
        ? points.get(random.nextInt(points.size())).position()
        : candidates.get(random.nextInt(candidates.size()));
    return offsetXZ(box, chosen, settings.xzOffsetLimit);
  }

  private Vec3 targetPoint(
      Vec3 eye, Bounds box, double eyeHeight, double distance, MultiPointSettings settings) {
    MultiPointSettings.AimTargetMode mode = effectiveMode(distance, settings);
    double minY = box.minY(), maxY = box.maxY();
    double y = mode == MultiPointSettings.AimTargetMode.RANDOM_BOX
        ? between(minY, maxY)
        : targetY(box, eyeHeight, mode);
    double cx = (box.minX() + box.maxX()) * .5;
    double cz = (box.minZ() + box.maxZ()) * .5;
    double offset = Math.min(.15, Math.max(0, settings.xzOffsetLimit));
    return new Vec3(
        clamp(cx + between(-offset, offset), box.minX(), box.maxX()),
        clamp(y, minY, maxY),
        clamp(cz + between(-offset, offset), box.minZ(), box.maxZ()));
  }

  private MultiPointSettings.AimTargetMode effectiveMode(
      double distance, MultiPointSettings settings) {
    MultiPointSettings.AimTargetMode mode = settings.targetMode;
    if (mode == MultiPointSettings.AimTargetMode.ADAPTIVE) {
      if (distance <= settings.closeRangeDistance) return MultiPointSettings.AimTargetMode.CHEST;
      if (distance >= settings.farRangeDistance) return MultiPointSettings.AimTargetMode.EYES;
      return MultiPointSettings.AimTargetMode.NECK;
    }
    return mode;
  }

  private double targetY(Bounds box, double eyeHeight, MultiPointSettings.AimTargetMode mode) {
    double minY = box.minY(), maxY = box.maxY(), height = maxY - minY;
    return switch (mode) {
      case EYES -> clamp(minY + eyeHeight, minY + .05, maxY - .05);
      case NECK -> clamp(minY + eyeHeight - .3, minY + .05, maxY - .05);
      case CHEST -> clamp(minY + height * .75, minY + .05, maxY - .05);
      case RANDOM_BOX, ADAPTIVE -> minY + height * .5;
    };
  }

  private Vec3 offsetXZ(Bounds box, Vec3 point, double limit) {
    double offset = Math.min(.15, Math.max(0, limit));
    // Keep the generated multipoint's own X/Z coordinate, then apply a bounded local offset.
    // The old implementation re-sampled around the hitbox center and discarded the point.
    double x = clamp(point.x() + between(-offset, offset), box.minX(), box.maxX());
    double z = clamp(point.z() + between(-offset, offset), box.minZ(), box.maxZ());
    return new Vec3(x, point.y(), z);
  }

  private Vec3 randomNearbyPoint(Bounds box) {
    double cx = (box.minX() + box.maxX()) * .5;
    double cz = (box.minZ() + box.maxZ()) * .5;
    double y = between(box.minY() + .2, box.maxY() - .2);
    return new Vec3(cx + between(-.3, .3), clamp(y, box.minY(), box.maxY()),
        cz + between(-.3, .3));
  }

  private void scheduleRetarget(long now, MultiPointSettings settings) {
    int min = Math.max(100, Math.min(settings.retargetMinMs, settings.retargetMaxMs));
    int max = Math.max(min, settings.retargetMaxMs);
    nextChangeNs = now + between(min, max) * 1_000_000L;
  }

  private void scheduleDistraction(long now) {
    int interval = between(200, 800);
    nextDistractionNs = now + interval * 1_000_000L;
  }

  public void reset() {
    cached = null;
    targetKey = null;
    nextChangeNs = 0;
    nextDistractionNs = 0;
    distractionUntilNs = 0;
    distractionPoint = null;
  }

  private int between(int min, int max) {
    int lo = Math.min(min, max), hi = Math.max(min, max);
    return lo + random.nextInt(hi - lo + 1);
  }

  private double between(double min, double max) {
    return min + random.nextDouble() * (max - min);
  }

  private static double clamp(double value, double min, double max) {
    if (max < min) return (min + max) * .5;
    return Math.max(min, Math.min(max, value));
  }
}
