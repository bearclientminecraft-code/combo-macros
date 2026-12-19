package dev.blossom.aura.gui;

import dev.blossom.aura.compat.LegacyText;
import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

public final class BindScreen extends LabScreen {
  public BindScreen(BlossomAura app) {
    super(app, "Bind Aura / press a key");
  }

  @Override
  protected void init() {
    layout();
    button("Cancel", left, height - 30, span, () -> client.setScreen(null));
  }

  @Override
  public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
    if (keyCode == 256) {
      client.setScreen(null);
      return true;
    }
    if (keyCode >= 0) app.setKey(keyCode == 259 ? -1 : keyCode);
    client.setScreen(null);
    return true;
  }

  @Override
  public void render(MatrixStack d, int mx, int my, float dt) {
    super.render(d, mx, my, dt);
    drawTextWithShadow(
        d, textRenderer, LegacyText.of("Esc: cancel / Backspace: unbind"), left, 50, 0xFFF7ECF4);
    drawTextWithShadow(
        d, textRenderer, LegacyText.of(app.binding()), left, 68, 0xFF75E6BD);
  }
}
