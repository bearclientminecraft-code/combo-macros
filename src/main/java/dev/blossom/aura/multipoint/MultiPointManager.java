package dev.blossom.aura.multipoint;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;
import java.util.*;

public final class MultiPointManager {
  private final MultiPointGenerator generator = new MultiPointGenerator();
  private List<Vec3> normalized = List.of();
  private long generated = Long.MIN_VALUE, generation;
  private String signature = "";
  private List<Vec3> destination = List.of();
  private int sticky = -1;
  private long lastTick = Long.MIN_VALUE;

  public void reset() {
    normalized = List.of();
    generated = Long.MIN_VALUE;
    generation = 0;
    signature = "";
    destination = List.of();
    sticky = -1;
    lastTick = Long.MIN_VALUE;
  }

  public List<PointData> update(
      Bounds box, Vec3 eye, double yaw, double pitch, long tick, MultiPointSettings s) {
    String key =
        s.count
            + ":"
            + s.horizontal
            + ":"
            + s.vertical
            + ":"
            + s.regenerationInterval
            + ":"
            + s.distribution
            + ":"
            + s.bias
            + ":"
            + s.seed
            + ":"
            + s.selection;
    if (normalized.isEmpty()
        || !key.equals(signature)
        || tick < generated
        || tick - generated >= s.regenerationInterval) {
      destination = generator.generate(s, generation++);
      if (normalized.size() != destination.size() || !key.equals(signature)) {
        normalized = destination;
        sticky = -1;
      }
      generated = tick;
      signature = key;
    }
    if (tick != lastTick) {
      double alpha =
          lastTick == Long.MIN_VALUE ? 1 : 1 - Math.pow(.75, Math.max(1, tick - lastTick));
      var blended = new ArrayList<Vec3>();
      for (int i = 0; i < normalized.size(); i++) {
        Vec3 a = normalized.get(i), b = destination.get(i);
        blended.add(
            a.add(
                new Vec3(
                    (b.x() - a.x()) * alpha, (b.y() - a.y()) * alpha, (b.z() - a.z()) * alpha)));
      }
      normalized = List.copyOf(blended);
      lastTick = tick;
    }
    List<Vec3> points = normalized.stream().map(box::at).toList();
    int selected =
        s.selection == PointSelection.CYCLE ? (int) ((generation - 1) % points.size()) : 0;
    if (s.selection != PointSelection.CYCLE) {
      selected = sticky >= 0 && sticky < points.size() ? sticky : 0;
      double best = score(points.get(selected), eye, yaw, pitch, s.selection);
      for (int i = 0; i < points.size(); i++) {
        var p = points.get(i);
        var a = Angles.look(eye, p);
        double score =
            s.selection == PointSelection.NEAREST
                ? eye.distance(p)
                : Math.hypot(Angles.error(a.yaw(), yaw), a.pitch() - pitch);
        double hysteresis = sticky < 0 ? 0 : (s.selection == PointSelection.NEAREST ? .1 : 3.0);
        if (score + hysteresis < best) {
          best = score;
          selected = i;
        }
      }
    }
    sticky = selected;
    var out = new ArrayList<PointData>();
    for (int i = 0; i < points.size(); i++) out.add(new PointData(i, points.get(i), i == selected));
    return List.copyOf(out);
  }

  private static double score(Vec3 p, Vec3 eye, double yaw, double pitch, PointSelection mode) {
    var a = Angles.look(eye, p);
    return mode == PointSelection.NEAREST
        ? eye.distance(p)
        : Math.hypot(Angles.error(a.yaw(), yaw), a.pitch() - pitch);
  }
}
