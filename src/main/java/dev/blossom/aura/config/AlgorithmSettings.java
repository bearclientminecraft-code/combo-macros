package dev.blossom.aura.config;

public final class AlgorithmSettings {
  public AxisSettings yaw, pitch;

  public AlgorithmSettings() {}

  public AlgorithmSettings(Algorithm a) {
    yaw = AxisSettings.defaults(a, false);
    pitch = AxisSettings.defaults(a, true);
  }

  public void validate(Algorithm a) {
    if (yaw == null || pitch == null) throw new IllegalArgumentException("Нет настроек осей");
    yaw.validate(a);
    pitch.validate(a);
  }
}
