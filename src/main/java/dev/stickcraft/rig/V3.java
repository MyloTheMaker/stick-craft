package dev.stickcraft.rig;

/** A point in body space: x = the figure's left, y = up, z = forwards. In blocks. */
public final class V3 {
    public static final V3 ZERO = new V3(0, 0, 0);
    public final double x, y, z;
    public V3(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }
    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
    public V3 add(double a, double b, double c) { return new V3(x + a, y + b, z + c); }
    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
    public V3 mul(double s) { return new V3(x * s, y * s, z * s); }
    public double dot(V3 o) { return x * o.x + y * o.y + z * o.z; }
    public V3 cross(V3 o) { return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x); }
    public double len() { return Math.sqrt(x * x + y * y + z * z); }
    public V3 norm() { double l = len(); return l < 1e-6 ? new V3(0, 1, 0) : mul(1 / l); }
    public V3 lerp(V3 o, double t) { return new V3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t); }
    /** Round the left-right axis; positive tips forwards. */
    public V3 pitch(double a) { double c = Math.cos(a), s = Math.sin(a); return new V3(x, y * c - z * s, y * s + z * c); }
    /** Round the forward axis; positive tips to the left. */
    public V3 roll(double a) { double c = Math.cos(a), s = Math.sin(a); return new V3(x * c + y * s, y * c - x * s, z); }
    /** Round the vertical axis; positive turns to the left. */
    public V3 yaw(double a) { double c = Math.cos(a), s = Math.sin(a); return new V3(x * c + z * s, y, z * c - x * s); }
}
