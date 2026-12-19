package dev.blossom.aura.client;

import dev.blossom.aura.compat.LegacyText;
import dev.blossom.aura.rotation.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;

public final class AuraRenderer {
  public static void hud(MatrixStack d, BlossomAura app) {
    var mc = MinecraftClient.getInstance();
    if (!app.aura.enabled || mc.options.hudHidden) return;
    var f = app.aura.frame();
    fill(d, 7, 7, 235, 94, 0xD9171522);
    drawTextWithShadow(
        d, mc.textRenderer, "BlossomAura / " + app.config().algorithm, 13, 13, 0xFFF2A8CE);
    if (f == null) {
      drawTextWithShadow(
          d, mc.textRenderer, "Нет цели в радиусе " + app.config().range, 13, 29, 0xFFF7ECF4);
      return;
    }
    drawTextWithShadow(
        d,
        mc.textRenderer,
        String.format(
            java.util.Locale.ROOT,
            "Yaw %.2f   Pitch %.2f",
            f.rotation().yaw(),
            f.rotation().pitch()),
        13,
        28,
        0xFFF7ECF4);
    drawTextWithShadow(
        d,
        mc.textRenderer,
        String.format(
            java.util.Locale.ROOT,
            "ΔY %+.2f  ΔP %+.2f   pts %d",
            f.deltaYaw(),
            f.deltaPitch(),
            f.points().size()),
        13,
        40,
        0xFFF7ECF4);
    fill(d, 13, 72, 228, 73, 0xFF64536F);
    var trail = f.trail();
    int n = trail.size();
    for (int i = 0; i < n; i++) {
      int x = 14 + i * 212 / Math.max(1, n - 1);
      int y = 72 - (int) (trail.get(i).yaw() / 180 * 17),
          p = 72 - (int) (trail.get(i).pitch() / 90 * 17);
      fill(d, x, y, x + 2, y + 2, 0xFFF2A8CE);
      fill(d, x, p, x + 2, p + 2, 0xFF75E6BD);
    }
  }

  public static void world(WorldRenderContext context, BlossomAura app) {
    var f = app.aura.frame();
    if (!app.aura.enabled || f == null || !app.config().multipoint.preview) return;
    if (context.consumers() == null) return;
    var camera = context.camera().getPos();
    var matrices = context.matrixStack();
    var vertices = context.consumers().getBuffer(RenderLayer.getLines());
    for (var point : f.points()) {
      Vec3 p = point.position();
      double radius = point.selected() ? .045 : .025;
      double minX = p.x() - radius - camera.x, minY = p.y() - radius - camera.y,
          minZ = p.z() - radius - camera.z, maxX = p.x() + radius - camera.x,
          maxY = p.y() + radius - camera.y, maxZ = p.z() + radius - camera.z;
      boolean sel = point.selected();
      WorldRenderer.drawBox(
          matrices, vertices, minX, minY, minZ, maxX, maxY, maxZ,
          sel ? 0.46f : 0.95f, sel ? 0.90f : 0.66f, sel ? 0.74f : 0.81f, 1f);
    }
    Vec3 a = f.eye(), b = f.selected();
    double dx = b.x() - a.x(),
        dy = b.y() - a.y(),
        dz = b.z() - a.z(),
        len = Math.max(.0001, Math.sqrt(dx * dx + dy * dy + dz * dz));
    var m = matrices.peek();
    vertices
        .vertex(
            m.getPositionMatrix(),
            (float) (a.x() - camera.x),
            (float) (a.y() - camera.y),
            (float) (a.z() - camera.z))
        .color(0xFF75E6BD)
        .normal(m.getNormalMatrix(), (float) (dx / len), (float) (dy / len), (float) (dz / len));
    vertices
        .vertex(
            m.getPositionMatrix(),
            (float) (b.x() - camera.x),
            (float) (b.y() - camera.y),
            (float) (b.z() - camera.z))
        .color(0xFF75E6BD)
        .normal(m.getNormalMatrix(), (float) (dx / len), (float) (dy / len), (float) (dz / len));
  }

  private static void fill(MatrixStack d, int x1, int y1, int x2, int y2, int color) {
    net.minecraft.client.gui.DrawableHelper.fill(d, x1, y1, x2, y2, color);
  }

  private static void drawTextWithShadow(
      MatrixStack d,
      net.minecraft.client.font.TextRenderer tr,
      String text,
      int x,
      int y,
      int color) {
    net.minecraft.client.gui.DrawableHelper.drawTextWithShadow(
        d, tr, dev.blossom.aura.compat.LegacyText.of(text), x, y, color);
  }
}
