package dev.blossom.aura.multipoint;

import dev.blossom.aura.config.*;
import dev.blossom.aura.rotation.*;
import java.util.*;

public final class MultiPointGenerator {
  public List<Vec3> generate(MultiPointSettings s, long generation) {
    s.validate();
    var out = new ArrayList<Vec3>(s.count);
    int h = s.horizontal, v = s.vertical;
    if (s.distribution == PointDistribution.GRID) {
      while (h * h * v < s.count) {
        if (v < h) v++;
        else h++;
      }
      int capacity = h * h * v;
      for (int i = 0; i < s.count; i++) {
        int k = (int) ((long) i * capacity / s.count);
        out.add(new Vec3(cell(k % h, h), cell(k / (h * h), v), cell((k / h) % h, h)));
      }
    } else
      for (int i = 0; i < s.count; i++) {
        double offset =
            s.distribution == PointDistribution.CUSTOM
                ? fract((s.seed % 1000003) * .000001 + generation * .137)
                : 0;
        double x = fract((i + .5) * .618033988749895 + offset),
            z = fract((i + .5) * .414213562373095 + offset),
            y = fract((i + .5) * .732050807568877 + offset);
        x = (i % s.horizontal + x) / s.horizontal;
        z = ((i / s.horizontal) % s.horizontal + z) / s.horizontal;
        y = (i % s.vertical + y) / s.vertical;
        if (s.distribution == PointDistribution.CUSTOM) {
          x = bias(x, s.bias);
          y = bias(y, s.bias);
          z = bias(z, s.bias);
        }
        out.add(new Vec3(x, y, z));
      }
    return List.copyOf(out);
  }

  private double cell(int i, int n) {
    return (i + .5) / n;
  }

  private double fract(double x) {
    return x - Math.floor(x);
  }

  private double bias(double x, double b) {
    return .5 + Math.copySign(.5 * Math.pow(2 * Math.abs(x - .5), b), x - .5);
  }
}
