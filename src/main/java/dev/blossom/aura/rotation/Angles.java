package dev.blossom.aura.rotation;

public final class Angles {
  private Angles() {}

  public static double clamp(double x, double lo, double hi) {
    return Math.max(lo, Math.min(hi, x));
  }

  public static double wrap(double a) {
    return ((a + 180) % 360 + 360) % 360 - 180;
  }

  public static double error(double target, double current) {
    return Math.toDegrees(
        Math.atan2(
            Math.sin(Math.toRadians(target - current)),
            Math.cos(Math.toRadians(target - current))));
  }

  public static double pitch(double a) {
    return clamp(a, -90, 90);
  }

  public static RotationResult look(Vec3 eye, Vec3 point) {
    Vec3 d = point.subtract(eye);
    return new RotationResult(
        wrap(Math.toDegrees(Math.atan2(d.z(), d.x())) - 90),
        pitch(-Math.toDegrees(Math.atan2(d.y(), Math.hypot(d.x(), d.z())))));
  }
}
