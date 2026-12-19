package dev.blossom.aura.gui;

import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;

public final class BindScreen extends LabScreen {
  public BindScreen(BlossomAura app) {
    super(app, "Bind Aura / press a key");
  }

  @Override
  protected void init() {
    layout();
    button("Cancel", left, height - 30, span, this::close);
  }

  @Override
  public boolean keyPressed(KeyInput key) {
    if (key.key() == 256) {
      close();
      return true;
    }
    app.setKey(key.key() == 259 ? -1 : key.key());
    close();
    return true;
  }

  @Override
  public void render(DrawContext d, int mx, int my, float dt) {
    super.render(d, mx, my, dt);
    d.drawTextWithShadow(textRenderer, "Esc: cancel / Backspace: unbind", left, 50, 0xFFF7ECF4);
    d.drawTextWithShadow(textRenderer, app.binding(), left, 68, 0xFF75E6BD);
  }
}
