package moe.vespera.augmentbrawl.core;

/** Immutable positions are safe to store in delayed effects and rewind frames. */
public record Vec(double x, double y, double z) {
    public static final Vec ZERO = new Vec(0, 0, 0);

    public Vec add(Vec v) {
        return new Vec(x + v.x, y + v.y, z + v.z);
    }

    public Vec add(double a, double b, double c) {
        return new Vec(x + a, y + b, z + c);
    }

    public Vec minus(Vec v) {
        return new Vec(x - v.x, y - v.y, z - v.z);
    }

    public Vec times(double scale) {
        return new Vec(x * scale, y * scale, z * scale);
    }

    public Vec up(double height) {
        return new Vec(x, y + height, z);
    }

    public double dot(Vec v) {
        return x * v.x + y * v.y + z * v.z;
    }

    public double distanceSq(Vec v) {
        double i = x - v.x, j = y - v.y, k = z - v.z;
        return i * i + j * j + k * k;
    }

    public double distance(Vec v) {
        return Math.sqrt(distanceSq(v));
    }

    public double length() {
        return Math.sqrt(dot(this));
    }

    public Vec unit() {
        double len = length();
        return len < 1e-8 ? ZERO : times(1 / len);
    }

    public Vec horizontal() {
        return new Vec(x, 0, z);
    }

    public Vec rotate(double rad) {
        double s = Math.sin(rad), c = Math.cos(rad);
        return new Vec(x * c - z * s, y, x * s + z * c);
    }

    public boolean inside(double half) {
        return Math.abs(x) <= half && Math.abs(z) <= half;
    }

    public Vec clamp(double half) {
        return new Vec(Math.clamp(x, -half, half), y, Math.clamp(z, -half, half));
    }
}
