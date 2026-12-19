package dev.blossom.aura.multipoint;

import dev.blossom.aura.rotation.Vec3;

public record Bounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
  public Vec3 at(Vec3 p) {
    return new Vec3(
        minX + (maxX - minX) * p.x(), minY + (maxY - minY) * p.y(), minZ + (maxZ - minZ) * p.z());
  }
}
