package dev.blossom.aura.config;

import dev.blossom.aura.multipoint.*;

public final class MultiPointSettings {
  public enum AimTargetMode { EYES, NECK, CHEST, RANDOM_BOX, ADAPTIVE }
  public AimTargetMode targetMode = AimTargetMode.ADAPTIVE;
  public double closeRangeDistance = 3.0, farRangeDistance = 6.0;
  public int retargetMinMs = 100, retargetMaxMs = 500;
  public boolean distractionEnabled = true;
  public int distractionMinMs = 10, distractionMaxMs = 200;
  public double xzOffsetLimit = 0.15;
  public int count = 12, horizontal = 2, vertical = 3, regenerationInterval = 10;
  public PointDistribution distribution = PointDistribution.GRID;
  public PointSelection selection = PointSelection.ANGLE;
  public boolean preview = true;
  public double bias = 1;
  public long seed = 42;

  public void validate() {
    ModelSpec.number("count", count, 5, 512);
    ModelSpec.number("horizontal", horizontal, 1, 32);
    ModelSpec.number("vertical", vertical, 1, 32);
    ModelSpec.number("interval", regenerationInterval, 1, 1200);
    ModelSpec.number("bias", bias, .1, 10);
    if (distribution == null || selection == null || targetMode == null)
      throw new IllegalArgumentException("Нет режима MultiPoint");
    ModelSpec.number("closeRangeDistance", closeRangeDistance, 0.1, 64);
    ModelSpec.number("farRangeDistance", farRangeDistance, closeRangeDistance, 64);
    ModelSpec.number("retargetMinMs", retargetMinMs, 100, 5000);
    ModelSpec.number("retargetMaxMs", retargetMaxMs, retargetMinMs, 5000);
    ModelSpec.number("distractionMinMs", distractionMinMs, 10, 200);
    ModelSpec.number("distractionMaxMs", distractionMaxMs, distractionMinMs, 200);
    ModelSpec.number("xzOffsetLimit", xzOffsetLimit, 0, 0.15);
  }
}
