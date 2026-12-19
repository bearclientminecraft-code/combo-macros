package dev.blossom.aura.rotation;

/** Shortest-arc render interpolation; yaw deliberately stays unwrapped across the seam. */
public final class RotationInterpolation {
  private RotationInterpolation() {}

  public static RotationResult between(RotationResult from, RotationResult to, double partialTick) {
    double t = Angles.clamp(partialTick, 0, 1);
    return new RotationResult(
        from.yaw() + Angles.error(to.yaw(), from.yaw()) * t,
        Angles.pitch(from.pitch() + (to.pitch() - from.pitch()) * t));
  }
}
