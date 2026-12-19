package dev.blossom.aura.gui;

import dev.blossom.aura.compat.LegacyText;
import dev.blossom.aura.client.BlossomAura;
import java.util.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

abstract class FormScreen extends LabScreen {
  protected final LinkedHashMap<String, String> values = new LinkedHashMap<>();
  private final Map<String, TextFieldWidget> fields = new LinkedHashMap<>();
  private int page, rows;

  FormScreen(BlossomAura app, String title) {
    super(app, title);
  }

  protected abstract void applyValues(Map<String, String> values);

  private void collect() {
    fields.forEach((k, v) -> values.put(k, v.getText()));
  }

  @Override
  protected void init() {
    layout();
    fields.clear();
    rows = Math.max(1, (height - 130) / 27);
    int pages = (values.size() + rows - 1) / rows;
    page = Math.min(page, Math.max(0, pages - 1));
    int index = 0, visible = 0;
    for (var entry : values.entrySet()) {
      if (index++ < page * rows) continue;
      if (visible >= rows) break;
      int y = 48 + visible++ * 27;
      var field =
          addDrawableChild(
              new TextFieldWidget(
                  textRenderer, left + span / 2, y, span / 2, 20, LegacyText.of(entry.getKey())));
      field.setMaxLength(80);
      field.setText(entry.getValue());
      fields.put(entry.getKey(), field);
    }
    button(
        "<",
        left,
        height - 73,
        30,
        () -> {
          collect();
          page = Math.floorMod(page - 1, Math.max(1, pages));
          rebuild();
        });
    button((page + 1) + " / " + Math.max(1, pages), left + 33, height - 73, span - 66, () -> {});
    button(
        ">",
        left + span - 30,
        height - 73,
        30,
        () -> {
          collect();
          page = (page + 1) % Math.max(1, pages);
          rebuild();
        });
    button(
        "Apply",
        left,
        height - 27,
        (span - 3) / 2,
        () -> {
          collect();
          try {
            applyValues(values);
            status = "Настройки применены";
          } catch (Exception e) {
            status = "Ошибка: " + e.getMessage();
          }
        });
    button(
        "Back",
        left + (span + 3) / 2,
        height - 27,
        (span - 3) / 2,
        () -> client.setScreen(new BlossomAuraScreen(app)));
  }

  @Override
  public void render(MatrixStack d, int mx, int my, float dt) {
    super.render(d, mx, my, dt);
    int row = 0;
    for (String key : fields.keySet())
      drawTextWithShadow(d, 
          textRenderer,
          LegacyText.of(textRenderer.trimToWidth(key, span / 2 - 4)),
          left,
          54 + row++ * 27,
          0xFFF7ECF4);
  }
}
