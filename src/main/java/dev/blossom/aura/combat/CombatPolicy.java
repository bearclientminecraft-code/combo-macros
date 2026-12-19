package dev.blossom.aura.combat;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;

/** Pure policy. The adapter supplies real item tags, collision checks and player state. */
public final class CombatPolicy {
  private CombatPolicy() {}

  public record CriticalState(
      double fallDistance,
      boolean onGround,
      boolean climbing,
      boolean water,
      boolean lava,
      boolean blind,
      boolean vehicle,
      boolean sprinting) {
    public boolean valid() {
      return fallDistance > 0
          && !onGround
          && !climbing
          && !water
          && !lava
          && !blind
          && !vehicle
          && !sprinting;
    }
  }

  public static boolean ready(
      RotationConfig c,
      double distance,
      double cooldown,
      RotationResult actual,
      RotationResult desired,
      boolean supportedWeapon) {
    return c.attackEnabled
        && supportedWeapon
        && Double.isFinite(distance)
        && distance >= 0
        && distance <= c.attackRange
        && Double.isFinite(cooldown)
        && cooldown >= (double) (float) c.cooldownThreshold
        && Math.hypot(Angles.error(desired.yaw(), actual.yaw()), desired.pitch() - actual.pitch())
            <= c.aimTolerance + 1e-9;
  }

  public static boolean criticalGate(
      CriticalMode mode, CriticalState state, double cooldown, boolean maceSmash) {
    // Vanilla PlayerEntity.attack uses progress(0.5F) > 0.9F, not >=.
    boolean critical = state.valid() && cooldown > (double) .9f;
    return switch (mode) {
      case OFF -> true;
      case ONLY -> critical || maceSmash;
      case SMART -> state.onGround() || critical || maceSmash;
    };
  }
}
