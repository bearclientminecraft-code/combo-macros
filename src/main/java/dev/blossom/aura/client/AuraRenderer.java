package dev.blossom.aura.client;

import dev.blossom.aura.rotation.*;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.util.shape.VoxelShapes;

public final class AuraRenderer {
  public static void hud(DrawContext d, BlossomAura app) {
    var mc = MinecraftClient.getInstance();
    if (!app.aura.enabled || mc.options.hudHidden) return;
    var f = app.aura.frame();
    d.fill(7, 7, 235, 94, 0xD9171522);
    d.drawText(
        mc.textRenderer, "BlossomAura / " + app.config().algorithm, 13, 13, 0xFFF2A8CE, false);
    if (f == null) {
      d.drawText(
          mc.textRenderer, "Нет цели в радиусе " + app.config().range, 13, 29, 0xFFF7ECF4, false);
      return;
    }
    d.drawText(
        mc.textRenderer,
        String.format(
            java.util.Locale.ROOT,
            "Yaw %.2f   Pitch %.2f",
            f.rotation().yaw(),
            f.rotation().pitch()),
        13,
        28,
        0xFFF7ECF4,
        false);
    d.drawText(
        mc.textRenderer,
        String.format(
            java.util.Locale.ROOT,
            "ΔY %+.2f  ΔP %+.2f   pts %d",
            f.deltaYaw(),
            f.deltaPitch(),
            f.points().size()),
        13,
        40,
        0xFFF7ECF4,
        false);
    d.fill(13, 72, 228, 73, 0xFF64536F);
    var trail = f.trail();
    int n = trail.size();
    for (int i = 0; i < n; i++) {
      int x = 14 + i * 212 / Math.max(1, n - 1);
      int y = 72 - (int) (trail.get(i).yaw() / 180 * 17),
          p = 72 - (int) (trail.get(i).pitch() / 90 * 17);
      d.fill(x, y, x + 2, y + 2, 0xFFF2A8CE);
      d.fill(x, p, x + 2, p + 2, 0xFF75E6BD);
    }
  }

  public static void world(WorldRenderContext context, BlossomAura app) {
    var f = app.aura.frame();
    if (!app.aura.enabled || f == null || !app.config().multipoint.preview) return;
    var camera = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
    var matrices = context.matrices();
    var vertices = context.consumers().getBuffer(RenderLayers.lines());
    for (var point : f.points()) {
      Vec3 p = point.position();
      double x = p.x() - camera.x, y = p.y() - camera.y, z = p.z() - camera.z;
      double radius = point.selected() ? .045 : .025;
      VertexRendering.drawOutline(
          matrices,
          vertices,
          VoxelShapes.cuboid(
              x - radius, y - radius, z - radius, x + radius, y + radius, z + radius),
          0,
          0,
          0,
          point.selected() ? 0xFF75E6BD : 0xFFF2A8CE,
          point.selected() ? 3 : 1.5f);
    }
    Vec3 a = f.eye(), b = f.selected();
    double dx = b.x() - a.x(),
        dy = b.y() - a.y(),
        dz = b.z() - a.z(),
        len = Math.max(.0001, Math.sqrt(dx * dx + dy * dy + dz * dz));
    var m = matrices.peek();
    vertices
        .vertex(
            m, (float) (a.x() - camera.x), (float) (a.y() - camera.y), (float) (a.z() - camera.z))
        .color(0xFF75E6BD)
        .normal(m, (float) (dx / len), (float) (dy / len), (float) (dz / len))
        .lineWidth(2);
    vertices
        .vertex(
            m, (float) (b.x() - camera.x), (float) (b.y() - camera.y), (float) (b.z() - camera.z))
        .color(0xFF75E6BD)
        .normal(m, (float) (dx / len), (float) (dy / len), (float) (dz / len))
        .lineWidth(2);
  }
}
