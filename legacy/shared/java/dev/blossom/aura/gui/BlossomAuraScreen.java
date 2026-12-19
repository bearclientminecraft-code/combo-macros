package dev.blossom.aura.gui;

import dev.blossom.aura.compat.LegacyText;
import dev.blossom.aura.client.BlossomAura;
import dev.blossom.aura.config.*;
import java.util.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class BlossomAuraScreen extends LabScreen {
  private TextFieldWidget name;
  private List<String> profiles = List.of();
  private int page;

  public BlossomAuraScreen(BlossomAura app) {
    super(app, "BlossomAura / Rotation Laboratory");
  }

  @Override
  protected void init() {
    layout();
    int gap = 3, bw = (span - 4 * gap) / 5;
    for (var a : Algorithm.values()) {
      int index = a.ordinal();
      button(
          (app.config().algorithm == a ? "● " : "")
              + a.name().substring(0, 1)
              + a.name().substring(1).toLowerCase(java.util.Locale.ROOT),
          left + index * (bw + gap),
          40,
          bw,
          () -> {
            var c = new JsonConfigSerializer().copy(app.config());
            c.algorithm = a;
            app.apply(c);
            app.persist();
            rebuild();
          });
    }
    int w = (span - 15) / 6;
    button(
        app.aura.enabled ? "Aura: ON" : "Aura: OFF",
        left,
        66,
        w,
        () -> {
          app.toggle();
          rebuild();
        });
    button(
        "Yaw", left + w + 3, 66, w, () -> client.setScreen(new RotationSettingsScreen(app, false)));
    button(
        "Pitch",
        left + (w + 3) * 2,
        66,
        w,
        () -> client.setScreen(new RotationSettingsScreen(app, true)));
    button(
        "MultiPoint", left + (w + 3) * 3, 66, w, () -> client.setScreen(new MultiPointScreen(app)));
    button("Combat", left + (w + 3) * 4, 66, w, () -> client.setScreen(new CombatScreen(app)));
    button("Rot v2", left + (w + 3) * 5, 66, w, () -> client.setScreen(new RotationV2Screen(app)));
    name =
        addDrawableChild(
            new TextFieldWidget(textRenderer, left, 99, span, 20, LegacyText.of("Profile name")));
    name.setMaxLength(80);
    name.setText(app.config().name);
    int third = (span - 6) / 3;
    button("Save", left, 124, third, () -> operation("save"));
    button("Load", left + third + 3, 124, third, () -> operation("load"));
    button("Delete", left + (third + 3) * 2, 124, third, () -> operation("delete"));
    try {
      profiles = app.files().list();
    } catch (Exception e) {
      status = e.getMessage();
    }
    int rows = Math.max(1, (height - 226) / 22),
        pages = Math.max(1, (profiles.size() + rows - 1) / rows);
    page = Math.floorMod(page, pages);
    for (int i = 0; i < rows && page * rows + i < profiles.size(); i++) {
      String p = profiles.get(page * rows + i);
      button(
          textRenderer.trimToWidth(p, span - 12), left, 155 + i * 22, span, () -> name.setText(p));
    }
    int navY = height - 62;
    button(
        "<",
        left,
        navY,
        28,
        () -> {
          page--;
          rebuild();
        });
    button((page + 1) + " / " + pages, left + 31, navY, span - 62, () -> {});
    button(
        ">",
        left + span - 28,
        navY,
        28,
        () -> {
          page++;
          rebuild();
        });
    button(
        "Bind: " + app.toggleKey.getBoundKeyLocalizedText().getString(),
        left,
        height - 27,
        (span - 3) / 2,
        () -> client.setScreen(new BindScreen(app)));
    button("Close", left + (span + 3) / 2, height - 27, (span - 3) / 2, () -> client.setScreen(null));
  }

  private void operation(String op) {
    try {
      String n = name.getText();
      switch (op) {
        case "save" -> app.files().save(n, app.config());
        case "load" -> {
          app.apply(app.files().load(n));
          app.persist();
        }
        case "delete" -> app.files().delete(n);
      }
      status = "OK: " + op + " " + n;
      rebuild();
    } catch (Exception e) {
      status = "Ошибка: " + e.getMessage();
    }
  }

  @Override
  public void render(MatrixStack d, int mx, int my, float dt) {
    super.render(d, mx, my, dt);
    drawTextWithShadow(
        d,
        textRenderer,
        LegacyText.of("Profile name / click a saved profile below"),
        left,
        89,
        0xFFF7ECF4);
  }
}
