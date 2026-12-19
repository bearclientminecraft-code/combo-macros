package dev.blossom.aura.gui;

import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

abstract class LabScreen extends Screen {
  protected final BlossomAura app;
  protected String status = "";
  protected int left, span;

  LabScreen(BlossomAura app, String title) {
    super(Text.literal(title));
    this.app = app;
  }

  protected void layout() {
    span = Math.min(440, width - 20);
    left = (width - span) / 2;
  }

  protected ButtonWidget button(String text, int x, int y, int w, Runnable action) {
    return addDrawableChild(
        ButtonWidget.builder(Text.literal(text), b -> action.run())
            .dimensions(x, y, w, 20)
            .build());
  }

  @Override
  public boolean shouldPause() {
    return false;
  }

  @Override
  public void close() {
    client.setScreen(null);
  }

  @Override
  public void render(DrawContext d, int mx, int my, float dt) {
    d.fill(0, 0, width, height, 0xE8171522);
    d.fill(left, 8, left + span, 10, 0xFFF2A8CE);
    d.drawTextWithShadow(textRenderer, title, left, 18, 0xFFF2A8CE);
    super.render(d, mx, my, dt);
    if (!status.isEmpty())
      d.drawTextWithShadow(
          textRenderer, textRenderer.trimToWidth(status, span), left, height - 40, 0xFF75E6BD);
  }
}
