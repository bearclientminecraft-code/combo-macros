package dev.blossom.aura.compat;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class LegacyUi {
  private LegacyUi() {}

  public static ButtonWidget button(int x, int y, int w, Text text, ButtonWidget.PressAction action) {
    return ButtonWidget.builder(text, action).dimensions(x, y, w, 20).build();
  }

  public static int x(TextFieldWidget field) {
    return field.getX();
  }
}
