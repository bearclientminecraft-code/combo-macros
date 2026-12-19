package dev.blossom.aura.gui;

import dev.blossom.aura.compat.LegacyText;
import dev.blossom.aura.compat.LegacyUi;
import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

abstract class LabScreen extends Screen {
  protected final BlossomAura app;
  protected String status = "";
  protected int left, span;

  LabScreen(BlossomAura app, String title) {
    super(LegacyText.of(title));
    this.app = app;
  }

  protected void layout() {
    span = Math.min(440, width - 20);
    left = (width - span) / 2;
  }

  protected ButtonWidget button(String text, int x, int y, int w, Runnable action) {
    return addDrawableChild(
        LegacyUi.button(x, y, w, LegacyText.of(text), b -> action.run()));
  }

  @Override
  public boolean shouldPause() {
    return false;
  }

  protected void rebuild() {
    clearChildren();
    init();
  }

  @Override
  public void render(MatrixStack d, int mx, int my, float dt) {
    fill(d, 0, 0, width, height, 0xE8171522);
    fill(d, left, 8, left + span, 10, 0xFFF2A8CE);
    drawTextWithShadow(d, textRenderer, title, left, 18, 0xFFF2A8CE);
    super.render(d, mx, my, dt);
    if (!status.isEmpty())
      drawTextWithShadow(
          d,
          textRenderer,
          LegacyText.of(textRenderer.trimToWidth(status, span)),
          left,
          height - 40,
          0xFF75E6BD);
  }
}
