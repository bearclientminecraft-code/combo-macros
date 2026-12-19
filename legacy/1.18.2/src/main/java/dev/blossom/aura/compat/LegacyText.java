package dev.blossom.aura.compat;

import net.minecraft.text.Text;

public final class LegacyText {
  private LegacyText() {}

  public static Text of(String value) {
    return Text.of(value);
  }
}
