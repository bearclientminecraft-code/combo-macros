package dev.blossom.aura.rotation;

public record Vec3(double x, double y, double z) {
  public Vec3 add(Vec3 p) {
    return new Vec3(x + p.x, y + p.y, z + p.z);
  }

  public Vec3 subtract(Vec3 p) {
    return new Vec3(x - p.x, y - p.y, z - p.z);
  }

  public double length() {
    return Math.sqrt(x * x + y * y + z * z);
  }

  public double distance(Vec3 p) {
    return subtract(p).length();
  }
}
