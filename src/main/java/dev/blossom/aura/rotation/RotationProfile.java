package dev.blossom.aura.rotation;

import dev.blossom.aura.config.RotationConfig;

public interface RotationProfile {
  RotationResult calculate(RotationContext context, RotationConfig config);

  default void reset() {}
}
