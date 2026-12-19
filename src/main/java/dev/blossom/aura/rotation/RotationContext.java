package dev.blossom.aura.rotation;

public record RotationContext(
    double currentYaw,
    double currentPitch,
    double targetYaw,
    double targetPitch,
    double previousYaw,
    double previousPitch,
    double deltaYaw,
    double deltaPitch,
    double horizontalDistance,
    double verticalDistance,
    Vec3 targetPosition,
    Vec3 selectedPoint,
    Vec3 previousSelectedPoint,
    long currentTick,
    RotationResult previousRotation,
    double deltaTime) {
  public double errorYaw() {
    return Angles.error(targetYaw, currentYaw);
  }

  public double errorPitch() {
    return Angles.pitch(targetPitch) - Angles.pitch(currentPitch);
  }

  public double distance() {
    return Math.hypot(horizontalDistance, verticalDistance);
  }

  public static RotationContext simple(
      double y, double p, double ty, double tp, long tick, double dt) {
    return new RotationContext(
        y,
        p,
        ty,
        tp,
        y,
        p,
        0,
        0,
        5,
        0,
        new Vec3(0, 0, 5),
        new Vec3(0, 0, 5),
        new Vec3(0, 0, 5),
        tick,
        new RotationResult(y, p),
        dt);
  }
}
