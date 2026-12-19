package dev.blossom.aura.config;

/** Optional Rotation v2 controls, kept separate from the original profile schema. */
public final class RotationV2Settings {
  public enum SpeedModel { PROFILE, SIMPLE, CLAMP, ACCEL, DUAL_SPOOKY }
  public enum JitterMode { NONE, SINUSOIDAL, RANDOM, COMBINED }

  public boolean enabled = true;
  public SpeedModel speedModel = SpeedModel.PROFILE;
  public double simpleYawSpeed = 30.0, simplePitchSpeed = 12.0;
  public double visibleYawMin = 1.0, visibleYawMax = 4.0;
  public double visiblePitchMin = 0.5, visiblePitchMax = 2.0;
  public double hiddenYawMin = 20.0, hiddenYawMax = 60.0;
  public double hiddenPitchMin = 10.0, hiddenPitchMax = 25.0;
  public JitterMode jitterMode = JitterMode.COMBINED;
  public double yawJitterAmp = 0.15, pitchJitterAmp = 0.05, jitterFreq = 0.35;
  public boolean gcdEnabled = true;
  public double mouseSensitivity = 0.5;
  public double returnYawSpeed = 30.0, returnPitchSpeed = 20.0;
  public int patternSwitchMinMs = 10_000, patternSwitchMaxMs = 20_000;
  public boolean distractionEnabled = true;
  public boolean patternSwitchEnabled = true;
  /** Pitch speed as a fraction of yaw speed; 0.4 means 2.5x slower. */
  public double pitchSpeedRatio = 0.4;

  public void validate() {
    if (speedModel == null || jitterMode == null) throw new IllegalArgumentException("Rotation v2 mode is missing");
    ModelSpec.number("simpleYawSpeed", simpleYawSpeed, 0.01, 180);
    ModelSpec.number("simplePitchSpeed", simplePitchSpeed, 0.01, 90);
    ModelSpec.number("pitchSpeedRatio", pitchSpeedRatio, 0.2, 0.5);
    ModelSpec.number("visibleYawMin", visibleYawMin, 0, 180);
    ModelSpec.number("visibleYawMax", visibleYawMax, visibleYawMin, 180);
    ModelSpec.number("visiblePitchMin", visiblePitchMin, 0, 90);
    ModelSpec.number("visiblePitchMax", visiblePitchMax, visiblePitchMin, 90);
    ModelSpec.number("hiddenYawMin", hiddenYawMin, 0, 180);
    ModelSpec.number("hiddenYawMax", hiddenYawMax, hiddenYawMin, 180);
    ModelSpec.number("hiddenPitchMin", hiddenPitchMin, 0, 90);
    ModelSpec.number("hiddenPitchMax", hiddenPitchMax, hiddenPitchMin, 90);
    ModelSpec.number("yawJitterAmp", yawJitterAmp, 0, 5);
    ModelSpec.number("pitchJitterAmp", pitchJitterAmp, 0, 5);
    if (pitchJitterAmp > yawJitterAmp)
      throw new IllegalArgumentException("Yaw jitter должен быть не меньше Pitch jitter");
    ModelSpec.number("jitterFreq", jitterFreq, 0, 10);
    ModelSpec.number("mouseSensitivity", mouseSensitivity, 0, 1);
    ModelSpec.number("returnYawSpeed", returnYawSpeed, 0.01, 180);
    ModelSpec.number("returnPitchSpeed", returnPitchSpeed, 0.01, 90);
    ModelSpec.number("patternSwitchMinMs", patternSwitchMinMs, 10000, 120000);
    ModelSpec.number("patternSwitchMaxMs", patternSwitchMaxMs, patternSwitchMinMs, 120000);
  }
}
