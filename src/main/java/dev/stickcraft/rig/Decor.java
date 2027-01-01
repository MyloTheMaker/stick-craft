package dev.stickcraft.rig;

/**
 * Everything a stick figure can wear, each described once: as strokes, balls and sheets. The game draws them round, the desktop flat.
 */
public final class Decor {
    /** Whoever draws. Sizes are in blocks. */
    public interface Pen {
        void color(int rgb);
        /** Round, from one thickness to the other. */
        void tube(double r0, double r1, V3... along);
        /** A ball pulled along three directions. */
        void oval(V3 c, V3 a, V3 b, V3 d);
        void sheet(V3 a, V3 b, V3 c, V3 d);
        /** Turned round an axis: height, radius, height, radius... */
        void lathe(V3 c, V3 up, V3 side, double size, double... v);
        /** Always behind the head, for those who draw flat. */
        void under(boolean on);
    }

    private final Pen g; private final StickProfile p; private final StickRig r; private final double time, w, R; private final V3 hc, hu, hf, hx, n, bu, bf, bx;
    private double k = 1;

    private Decor(Pen g, StickProfile p, StickRig r, double time) {
        this.g = g; this.p = p; this.r = r; this.time = time; w = p.limbR(); R = p.headR(); hc = r.head; hu = r.up; hf = r.face.sub(hu.mul(r.face.dot(hu))).norm(); hx = hu.cross(hf).norm();
        n = r.neck; bu = r.neck.sub(r.hip).norm(); V3 x = r.follow > 0.5 && r.other != null ? r.other.left : new V3(1, 0, 0); x = x.sub(bu.mul(x.dot(bu))); bx = x.len() < 0.1 ? hx : x.norm(); bf = bx.cross(bu).norm();
    }

    /** head, hat, body: which of them show. */
    public static void draw(Pen g, StickProfile p, StickRig r, double time, boolean head, boolean hat, boolean body) {
        Decor d = new Decor(g, p, r, time);
        if (body) { d.back(); d.wear(); d.ends(); }
        if (head) { if (hat || p.hair != 9) d.hair(); d.eyes(); d.mouth(); d.face(); if (hat) d.hat(); }
    }

    private void paint(int part) { g.color(p.paint(part, time)); }
    /** In head sizes: to its left, up, ahead. */
    private V3 h(double x, double y, double z) { return hc.add(hx.mul(x * k * R)).add(hu.mul((k == 1 ? y : 0.45 + (y - 0.45) * k) * R)).add(hf.mul(z * k * R)); }
    /** On the face, wherever the surface is. */
    private V3 s(double x, double y) { double z = Math.sqrt(Math.max(0.02, 1 - x * x - y * y)), l = StickProfile.shape(p.headShape, x, y, z); return hc.add(hx.mul(x * l * R)).add(hu.mul(y * l * R)).add(hf.mul(z * l * R)); }
    private void dot(V3 c, double q) { g.oval(c, new V3(q, 0, 0), new V3(0, q, 0), new V3(0, 0, q)); }
    private void flat(V3 c, double a, double b) { g.oval(c, hx.mul(a * R), hu.mul(b * R), hf.mul(Math.min(a, b) * 0.45 * R)); }
    private void line(double q, V3... v) { g.tube(q * R, q * R, v); }
    /** From the top of the back: to the left, up, ahead, in blocks. */
    private V3 b(double x, double y, double z) { return n.add(bx.mul(x)).add(bu.mul(y)).add(bf.mul(z)); }
    private V3[] loop(V3 c, V3 a, V3 b, double ra, double rb) { V3[] v = new V3[15]; for (int i = 0; i < 15; i++) { double t = i * Math.PI / 7; v[i] = c.add(a.mul(Math.cos(t) * ra)).add(b.mul(Math.sin(t) * rb)); } return v; }
    /** Hangs from there like cloth does. */
    private V3[] hang(V3 from, double length, double wave) {
        V3[] c = r.cloth(), v = new V3[7]; v[0] = from; if (c == null) c = new V3[]{n, n, n, n, n, n, n};
        for (int i = 1; i < 7; i++) { V3 d = c[i].sub(i == 1 ? n : c[i - 1]); d = d.len() < 1e-4 ? new V3(0, -1, 0) : d.norm(); d = d.lerp(new V3(0, -1, 0), 0.35).norm(); v[i] = v[i - 1].add(d.mul(length / 6)).add(hx.mul(wave * Math.sin(time * 2.4 + i * 0.9) * i * 0.004)); }
        return v;
    }

    // ---- the face

    private void eyes() {
        g.color(p.accent); double e = p.eyeSize / 100.0; if (p.eyes == 0) return;
        boolean shut = p.blink && p.eyes != 13 && p.eyes != 4 && (time + p.color % 7) % 4.7 < 0.13;
        if (shut) { if (p.eyes != 5) for (int i = -1; i <= 1; i += 2) line(0.06, s(i * (0.36 - 0.13 * e), 0.05), s(i * (0.36 + 0.13 * e), 0.05)); else line(0.07, s(-0.25, 0.05), s(0.25, 0.05)); return; }
        for (int i = -1; i <= 1; i += 2) {
            V3 c = s(i * 0.36, 0.06);
            switch (p.eyes) {
                case 1 -> flat(c, 0.14 * e, 0.22 * e);
                case 2 -> line(0.09 * Math.min(1.5, e), s(i * (0.36 - 0.19 * e), 0.09 - 0.13 * e), s(i * (0.36 + 0.19 * e), 0.09 + 0.13 * e));
                case 3 -> line(0.07 * Math.min(1.5, e), s(i * (0.37 - 0.17 * e), 0.02), s(i * (0.37 - 0.09 * e), 0.02 + 0.12 * e), s(i * 0.38, 0.02 + 0.15 * e), s(i * (0.37 + 0.1 * e), 0.02 + 0.11 * e), s(i * (0.37 + 0.18 * e), 0.01));
                case 6 -> { g.color(0xFFFFFF); flat(c, 0.25 * e, 0.3 * e); g.color(p.accent == 0xFFFFFF ? 0x1B1B22 : p.accent); flat(c.add(hf.mul(0.07 * R * e)).add(hx.mul(-i * 0.03 * R)), 0.13 * e, 0.17 * e); g.color(0xFFFFFF); flat(c.add(hf.mul(0.13 * R * e)).add(hx.mul(0.05 * e * R)).add(hu.mul(0.08 * e * R)), 0.045 * e, 0.045 * e); g.color(p.accent); }
                case 7 -> { flat(c.add(hu.mul(-0.05 * R)), 0.14 * e, 0.09 * e); line(0.055, s(i * (0.36 - 0.19 * e), 0.07), s(i * (0.36 + 0.19 * e), 0.05)); }
                case 8 -> { for (int q = -1; q <= 1; q += 2) { flat(c.add(hx.mul(q * 0.08 * e * R)).add(hu.mul(0.06 * e * R)), 0.1 * e, 0.1 * e); line(0.07 * e, c.add(hx.mul(q * 0.1 * e * R)).add(hu.mul(0.01 * R)), c.add(hu.mul(-0.16 * e * R))); } }
                case 9 -> { for (int q = 0; q < 5; q++) { double a = q * 1.2566 + Math.PI / 2; g.tube(0.1 * e * R, 0.02 * R, c, c.add(hx.mul(Math.cos(a) * 0.26 * e * R)).add(hu.mul(Math.sin(a) * 0.26 * e * R))); } }
                case 10 -> { double q = 0.15 * e * R; line(0.065, c.add(hx.mul(q)).add(hu.mul(q)), c.add(hx.mul(-q)).add(hu.mul(-q))); line(0.065, c.add(hx.mul(-q)).add(hu.mul(q)), c.add(hx.mul(q)).add(hu.mul(-q))); }
                case 11 -> { if (i < 0) flat(c, 0.14 * e, 0.22 * e); else line(0.07, s(0.18, 0.02), s(0.3, 0.12), s(0.42, 0.12), s(0.54, 0.02)); }
                case 12 -> flat(c, 0.11 * e, 0.34 * e);
                default -> {}
            }
        }
        if (p.eyes == 4) { V3[] v = new V3[9]; for (int i = 0; i < 9; i++) v[i] = s(Math.sin((i - 4) * 0.22) * 0.97, 0.1); line(0.19 * e, v); }
        if (p.eyes == 5) flat(s(0, 0.06), 0.3 * e, 0.3 * e);
        if (p.eyes == 13) { double q = 0.13; for (int y = 0; y < 12; y++) for (int x = 0; x < 12; x++) if ((p.drawn[y] >> 11 - x & 1) != 0) { int to = x; while (to < 11 && (p.drawn[y] >> 10 - to & 1) != 0) to++; double x0 = (6 - x) * q, x1 = (5 - to) * q, y0 = (6 - y) * q, y1 = y0 - q; for (int a = x; a <= to; a++) { double l = (6 - a) * q, m = l - q; g.sheet(o(l, y0), o(m, y0), o(m, y1), o(l, y1)); } x = to; } }
    }
    private V3 o(double x, double y) { double l = Math.hypot(x, y); if (l > 0.96) { x *= 0.96 / l; y *= 0.96 / l; } V3 v = s(x, y); return v.add(v.sub(hc).norm().mul(R * 0.02)); }

    private void mouth() {
        g.color(p.accent);
        switch (p.mouth) {
            case 1 -> line(0.05, s(-0.3, -0.3), s(-0.17, -0.42), s(0, -0.46), s(0.17, -0.42), s(0.3, -0.3));
            case 2 -> { for (int i = -3; i < 3; i++) { double a = i * 0.115, b = a + 0.115; g.sheet(t(a, -0.3), t(b, -0.3), t(b, -0.3 - 0.28 * Math.sqrt(1 - b * b / 0.1191)), t(a, -0.3 - 0.28 * Math.sqrt(1 - a * a / 0.1191))); } }
            case 3 -> line(0.05, s(-0.28, -0.5), s(-0.15, -0.39), s(0, -0.35), s(0.15, -0.39), s(0.28, -0.5));
            case 4 -> flat(s(0, -0.42), 0.13, 0.17);
            case 5 -> line(0.05, s(-0.24, -0.4), s(0.24, -0.4));
            case 6 -> { line(0.05, s(-0.3, -0.3), s(-0.15, -0.38), s(0, -0.4), s(0.15, -0.38), s(0.3, -0.3)); g.color(0xF2708A); flat(s(0.08, -0.5), 0.11, 0.15); }
            case 7 -> { line(0.045, s(-0.26, -0.32), s(-0.2, -0.42), s(-0.08, -0.42), s(0, -0.31)); line(0.045, s(0, -0.31), s(0.08, -0.42), s(0.2, -0.42), s(0.26, -0.32)); }
            case 8 -> { line(0.05, s(-0.3, -0.36), s(0, -0.4), s(0.3, -0.36)); for (int i = -1; i <= 1; i += 2) { V3 c = s(i * 0.17, -0.4); g.tube(0.06 * R, 0.01 * R, c, c.add(hu.mul(-0.2 * R))); } }
            case 9 -> { paint(4); for (int i = -1; i <= 1; i += 2) g.tube(0.11 * R, 0.03 * R, s(i * 0.05, -0.27), s(i * 0.22, -0.33), s(i * 0.4, -0.27), h(i * 0.55, -0.12, 0.88)); }
            case 10 -> { paint(4); for (int i = -3; i <= 3; i++) { double a = i * 0.36; V3 c = h(Math.sin(a) * 0.9, -0.45 - 0.12 * Math.cos(a), Math.cos(a) * 0.82); g.tube(0.22 * R, 0.06 * R, c, c.add(hu.mul(-(0.5 - Math.abs(i) * 0.07) * R)).add(hf.mul(-0.05 * R))); } for (int i = -1; i <= 1; i += 2) g.tube(0.1 * R, 0.05 * R, s(i * 0.05, -0.25), s(i * 0.35, -0.34)); }
            default -> {}
        }
    }
    private V3 t(double x, double y) { V3 v = s(x, y); return v.add(hf.mul(R * 0.03)); }

    private void face() {
        paint(8);
        switch (p.face) {
            case 1, 3 -> { for (int i = -1; i <= 1; i += 2) { if (p.face == 3 && i < 0) continue; V3 c = h(i * 0.38, 0.06, 1.02); g.tube(0.05 * R, 0.05 * R, loop(c, hx, hu, 0.28 * R, 0.28 * R)); if (p.face == 1) line(0.045, h(i * 0.66, 0.1, 1), h(i * 0.95, 0.12, 0.5), h(i * 1.03, 0.1, 0)); else line(0.02, h(0.6, -0.1, 0.98), h(0.72, -0.5, 0.75), h(0.6, -1, 0.5)); } if (p.face == 1) line(0.05, h(-0.1, 0.1, 1.04), h(0.1, 0.1, 1.04)); }
            case 2 -> { if (p.paint[8] < 0) g.color(0x17171D); for (int i = -1; i <= 1; i += 2) { g.oval(h(i * 0.38, 0.04, 0.96), hx.mul(0.31 * R), hu.mul(0.22 * R), hf.mul(0.12 * R)); line(0.05, h(i * 0.62, 0.14, 0.98), h(i * 0.95, 0.14, 0.5), h(i * 1.03, 0.1, 0)); } line(0.06, h(-0.2, 0.16, 1.06), h(0.2, 0.16, 1.06)); }
            case 4 -> { if (p.paint[8] < 0) g.color(0x17171D); flat(h(0.38, 0.06, 0.95), 0.27, 0.28); V3 a = hx.add(hu.mul(0.35)).norm(); g.tube(0.04 * R, 0.04 * R, loop(hc.add(hu.mul(0.2 * R)), a, hf, 1.03 * R, 1.02 * R)); }
            case 5 -> { if (p.paint[8] < 0) g.color(0xE9F1F4); g.oval(h(0, -0.38, 0.5), hx.mul(0.78 * R), hu.mul(0.36 * R), hf.mul(0.56 * R)); for (int i = -1; i <= 1; i += 2) line(0.03, h(i * 0.7, -0.25, 0.7), h(i * 1.02, 0.1, 0)); }
            case 6 -> { g.lathe(hc, hu, hx, R, -0.62, 0.84, -0.5, 0.94, -0.1, 1.04, -0.04, 1.0); for (int i = -1; i <= 1; i += 2) g.tube(0.09 * R, 0.05 * R, h(0, -0.25, -1), h(i * 0.15, -0.45, -1.3 - 0.05 * Math.sin(time * 5)), h(i * 0.3, -0.7, -1.45)); }
            case 7 -> { if (p.paint[8] < 0) g.color(0xF58FA0); for (int i = -1; i <= 1; i += 2) flat(s(i * 0.58, -0.2), 0.16, 0.1); }
            case 8 -> { if (p.paint[8] < 0) g.color(0x8E3B3B); line(0.05, s(0.5, 0.45), s(0.34, -0.15)); for (int i = 0; i < 3; i++) line(0.035, s(0.36 + i * 0.05, 0.02 + i * 0.16), s(0.52 + i * 0.04, -0.03 + i * 0.16)); }
            case 9 -> { g.tube(0.08 * R, 0.08 * R, loop(hc.add(hu.mul(0.42 * R)), hx, hf, 0.95 * R, 0.95 * R)); for (int i = -1; i <= 1; i += 2) { V3 c = h(i * 0.34, 0.5, 0.88); g.tube(0.22 * R, 0.24 * R, c, c.add(hf.mul(0.16 * R))); } g.color(0xBFE6F2); for (int i = -1; i <= 1; i += 2) flat(h(i * 0.34, 0.5, 1.24), 0.17, 0.17); }
            case 10 -> { if (p.paint[8] < 0) g.color(0xE0302C); dot(s(0, -0.12), 0.2 * R); }
            case 11 -> { for (int i = -1; i <= 1; i += 2) for (int q = 0; q < 2; q++) line(0.045, s(i * 0.38, -0.16 - q * 0.17), s(i * 0.66, -0.1 - q * 0.17)); }
            default -> {}
        }
    }

    // ---- on the head

    private void cap(double q) { g.under(true); g.oval(h(0, 0.13, -0.13), hx.mul(q * R), hu.mul(q * R), hf.mul(q * R)); g.under(false); }
    private void hair() {
        paint(4); double wind = 0.05 * Math.sin(time * 2.2);
        switch (p.hair) {
            case 1 -> { cap(1.02); for (int row = 0; row < 3; row++) for (int i = -2; i <= 2; i++) { double a = i * 0.5, t = 0.5 - row * 0.75; V3 d = new V3(Math.sin(a), Math.cos(a) * Math.cos(t), Math.cos(a) * Math.sin(t)); g.tube(0.24 * R, 0.02 * R, h(d.x * 0.85, d.y * 0.85, d.z * 0.85), h(d.x * 1.45, d.y * 1.5 + 0.1, d.z * 1.3 - 0.25)); } }
            case 2 -> { for (int i = -2; i <= 5; i++) { double a = i * 0.38 - 0.1, l = 1.75 - Math.abs(i - 1) * 0.09; g.tube(0.2 * R, 0.07 * R, h(0, Math.cos(a) * 0.9, -Math.sin(a) * 0.9), h(0, Math.cos(a) * l, -Math.sin(a) * l)); } }
            case 3 -> { cap(1.04); g.tube(0.25 * R, 0.07 * R, hang(h(0, 0.55, -1.02), 2.6 * R, 1)); }
            case 4 -> { cap(1.05); for (int i = -4; i <= 4; i++) { double a = i * 0.42; g.tube(0.24 * R, 0.12 * R, hang(h(Math.sin(a) * 0.9, 0.1, -Math.cos(a) * 0.85), 2.1 * R, 1)); } }
            case 5 -> { cap(1.06); for (int i = -5; i <= 5; i++) { double a = i * 0.37; g.tube(0.25 * R, 0.2 * R, h(Math.sin(a) * 0.95, 0.15, -Math.cos(a) * 0.9), h(Math.sin(a) * 1.05, -0.45, -Math.cos(a) * 0.95), h(Math.sin(a) * 0.92, -0.8, -Math.cos(a) * 0.82)); } }
            case 6 -> { cap(1.02); for (int i = 0; i < 22; i++) { double y = 1 - i / 21.0 * 1.15, q = Math.sqrt(Math.max(0, 1 - y * y)), a = i * 2.4; double z = Math.sin(a) * q; if (z > 0.45 && y < 0.7) continue; dot(h(Math.cos(a) * q * 1.02, y * 1.05 + 0.05, z * 1.02 - 0.06), 0.29 * R); } }
            case 7 -> { cap(1.04); dot(h(0, 1.22, -0.45), 0.42 * R); }
            case 8 -> { cap(1.04); for (int i = -2; i <= 2; i++) g.tube(0.2 * R, 0.07 * R, h(i * 0.18, 0.95, 0.35), h(i * 0.27, 0.78, 0.72), s(i * 0.28 + 0.07, 0.36)); }
            case 9 -> cap(1.01);
            case 10 -> { cap(1.04); for (int i = -1; i <= 1; i += 2) g.tube(0.22 * R, 0.08 * R, hang(h(i * 1.0, 0.45, -0.3), 2.0 * R, i)); }
            case 11 -> { cap(1.04); for (int i = -1; i <= 1; i++) g.tube(0.32 * R, 0.08 * R, h(i * 0.25, 0.75, 0.45), h(i * 0.28 + 0.05, 1.2, 0.75), h(i * 0.22 + 0.15, 1.45 + wind, 0.35), h(i * 0.2 + 0.2, 1.35 + wind, -0.1)); }
            default -> {}
        }
    }

    private void hat() {
        k = p.hatSize / 100.0; paint(5); int c = p.paint(5, time);
        switch (p.hat) {
            case 11 -> { top(0.3, 1.04, 0.62, 0.98, 0.95, 0.72, 1.15, 0.4, 1.22, 0); g.color(StickProfile.mix(c, 0xFFFFFF, 0.3)); top(0.22, 1.02, 0.24, 1.12, 0.46, 1.12, 0.48, 0.95); dot(h(0, 1.34, 0), 0.22 * R * k); }
            case 12 -> { double q = 0.06 * Math.sin(time * 3); g.tube(0.8 * R * k, 0.1 * R, h(0, 0.72, 0), h(0.1, 1.25, -0.12), h(0.45, 1.55, -0.35), h(0.95, 1.2 + q, -0.5)); g.color(0xFFFFFF); top(0.28, 1.0, 0.26, 1.13, 0.5, 1.13, 0.52, 0.9); dot(h(1.02, 1.05 + q, -0.52), 0.24 * R * k); }
            case 13 -> { for (int i = -4; i < 4; i++) { double a = i * 0.25, b = a + 0.25; for (int q = -1; q <= 1; q += 2) g.sheet(h(a, 0.42 + a * a * 0.25, q * (1.02 - Math.abs(a) * 0.5)), h(b, 0.42 + b * b * 0.25, q * (1.02 - Math.abs(b) * 0.5)), h(b * 1.45, 1.5 - b * b * 0.85, q * 0.3), h(a * 1.45, 1.5 - a * a * 0.85, q * 0.3)); } top(0.4, 1.0, 0.7, 0.9, 1.1, 0.4, 1.2, 0); g.color(0xFFFFFF); flat(h(0, 0.95, 0.72), 0.17, 0.17); line(0.05, h(-0.2, 0.68, 0.9), h(0.2, 0.84, 0.82)); line(0.05, h(0.2, 0.68, 0.9), h(-0.2, 0.84, 0.82)); }
            case 14 -> { top(0.3, 1.05, 0.6, 1.0, 0.95, 0.7, 1.15, 0.3, 1.2, 0); g.color(StickProfile.mix(c, 0, 0.35)); top(0.25, 1.02, 0.26, 1.1, 0.42, 1.1, 0.44, 0.95); g.color(0xF1E8D2); for (int i = -1; i <= 1; i += 2) g.tube(0.2 * R * k, 0.02 * R, h(i * 0.95, 0.5, 0), h(i * 1.4, 0.62, 0), h(i * 1.62, 1.0, 0), h(i * 1.55, 1.45, 0.05)); }
            case 15 -> { top(0.5, 0.95, 0.62, 0.84, 1.05, 0.74, 1.28, 0.6, 1.2, 0.25, 1.12, 0); top(0.44, 0.7, 0.42, 1.4, 0.6, 1.78, 0.56, 1.4, 0.5, 0.7); g.color(StickProfile.mix(c, 0, 0.4)); top(0.58, 0.87, 0.74, 0.85); }
            case 16 -> { top(0.4, 0.96, 0.95, 0.9); for (int i = 0; i < 7; i++) { double a = i * 0.9; dot(h(Math.cos(a) * 0.55, 1.25, Math.sin(a) * 0.55), 0.48 * R * k); } dot(h(0, 1.45, 0), 0.55 * R * k); }
            case 17 -> { top(0.25, 1.05, 0.6, 0.98, 0.95, 0.66, 1.1, 0); g.color(0x3A3A44); line(0.05, h(0, 1.05, 0), h(0, 1.42, 0)); g.color(0xE2502B); double a = time * 9; for (int i = 0; i < 2; i++) { double q = a + i * Math.PI; g.sheet(h(0, 1.42, 0), h(Math.cos(q - 0.2) * 0.75, 1.48, Math.sin(q - 0.2) * 0.75), h(Math.cos(q) * 0.85, 1.42, Math.sin(q) * 0.85), h(Math.cos(q + 0.2) * 0.75, 1.36, Math.sin(q + 0.2) * 0.75)); } }
            case 18 -> { for (int i = -1; i <= 1; i += 2) { paint(5); g.tube(0.34 * R * k, 0.05 * R, h(i * 0.52, 0.72, 0), h(i * 0.78, 1.5, 0)); g.color(0xF2A0B0); g.tube(0.19 * R * k, 0.03 * R, h(i * 0.53, 0.82, 0.2), h(i * 0.74, 1.3, 0.06)); } }
            case 19 -> { double q = 0.06 * Math.sin(time * 1.7); for (int i = -1; i <= 1; i += 2) { paint(5); g.tube(0.24 * R * k, 0.14 * R * k, h(i * 0.35, 0.85, 0), h(i * 0.42, 1.6, -0.05), h(i * (0.5 + q), 2.3, -0.2)); g.color(0xF2A0B0); g.tube(0.11 * R * k, 0.07 * R * k, h(i * 0.36, 1.1, 0.17), h(i * 0.42, 1.6, 0.12), h(i * (0.49 + q), 2.15, -0.06)); } }
            case 20 -> { V3 m = h(0.55, 0.8, 0.35); for (int i = 0; i < 5; i++) { double a = i * 1.2566; V3 q = m.add(hx.mul(Math.cos(a) * 0.2 * R * k)).add(hu.mul(Math.sin(a) * 0.2 * R * k)); g.oval(q, hx.mul(0.16 * R * k), hu.mul(0.16 * R * k), hf.mul(0.08 * R)); } g.color(0xFFD23F); dot(m.add(hf.mul(0.07 * R)), 0.12 * R * k); }
            case 21 -> { top(0.4, 0.98, 0.95, 0.75, 1.0, 0); g.sheet(h(-1.15, 1.05, 0), h(0, 1.05, 1.15), h(1.15, 1.05, 0), h(0, 1.05, -1.15)); g.tube(0.06 * R, 0.06 * R, h(-1.15, 1.05, 0), h(0, 1.05, 1.15), h(1.15, 1.05, 0), h(0, 1.05, -1.15), h(-1.15, 1.05, 0)); g.color(0xFFD23F); double q = 0.1 * Math.sin(time * 2.5); line(0.04, h(0, 1.1, 0), h(0.95, 1.08, 0.2), h(1.0 + q, 0.5, 0.2)); g.tube(0.06 * R, 0.1 * R, h(1.0 + q, 0.55, 0.2), h(1.02 + q * 1.3, 0.25, 0.2)); }
            case 22 -> { for (int i = -1; i <= 1; i += 2) g.tube(0.07 * R, 0.3 * R * k, h(0.35 * 0, 1.05, 0.25), h(i * 0.55, 1.2, 0.2)); dot(h(0, 1.05, 0.3), 0.17 * R * k); }
            case 23 -> { g.tube(0.62 * R * k, 0.03 * R, h(0, 0.8, 0), h(0, 2.0, 0)); g.color(StickProfile.mix(c, 0xFFFFFF, 0.75)); dot(h(0, 2.02, 0), 0.18 * R * k); for (int i = 0; i < 6; i++) { double a = i * 1.05, y = 1.05 + (i % 3) * 0.24, q = (2.05 - y) * 0.5; dot(h(Math.cos(a) * q, y, Math.sin(a) * q), 0.085 * R * k); } }
            default -> {}
        }
        k = 1;
        if (p.headShape == 10) { g.color(0x8A8A98); for (int i = -1; i <= 1; i += 2) { V3 e = h(i * 0.55, 1.6, -0.1); line(0.045, h(i * 0.1, 0.9, -0.1), e); dot(e, 0.09 * R); } }
    }
    private void top(double... v) { double[] o = v.clone(); for (int i = 0; i < o.length; i += 2) { o[i] = k == 1 ? o[i] : 0.45 + (o[i] - 0.45) * k; o[i + 1] *= k; } g.lathe(hc, hu, hx, R, o); }

    // ---- on the body

    private void back() {
        paint(6); int c = p.paint(6, time); double z = -w * 1.3;
        switch (p.back) {
            case 6 -> { g.color(0xDCE3EA); g.tube(0.032, 0.014, b(0.13, -0.05, z - 0.02), b(-0.2, -0.62, z - 0.02)); g.color(StickProfile.mix(c, 0, 0.2)); g.tube(0.02, 0.02, b(0.06, 0.0, z - 0.02), b(0.2, -0.1, z - 0.02)); paint(6); g.tube(0.018, 0.018, b(0.13, -0.05, z - 0.02), b(0.22, 0.11, z - 0.02)); dot(b(0.23, 0.13, z - 0.02), 0.028); }
            case 7 -> { double f = 0.1 * Math.sin(time * 5); for (int i = -1; i <= 1; i += 2) { V3 a = b(i * 0.02, -0.04, z), e = b(i * 0.42, 0.26 + f, z - 0.16), m = b(i * 0.86, 0.1 + f * 1.5, z - 0.22), q = b(i * 0.6, -0.1 + f, z - 0.15), u = b(i * 0.32, -0.2 + f * 0.5, z - 0.08), lo = b(i * 0.04, -0.32, z); g.sheet(a, e, q, u); g.sheet(e, m, q, e); g.sheet(a, u, lo, a); g.tube(0.022, 0.012, a, e, m); g.tube(0.012, 0.008, e, q); g.tube(0.012, 0.008, e, u); } }
            case 8 -> { if (p.paint[6] < 0) g.color(0xF6F8FF); double f = 0.1 * Math.sin(time * 3.2); for (int i = -1; i <= 1; i += 2) { V3 a = b(i * 0.03, -0.06, z); g.tube(0.045, 0.03, a, b(i * 0.28, 0.2 + f, z - 0.12), b(i * 0.55, 0.3 + f * 1.4, z - 0.18)); for (int q = 0; q < 6; q++) { double t = q / 5.0; V3 st = b(i * (0.1 + 0.45 * t), 0.04 + 0.26 * t + f * (0.4 + t), z - 0.05 - 0.13 * t); g.tube(0.045, 0.018, st, st.add(bx.mul(i * (0.05 + 0.22 * t))).add(bu.mul(-0.38 + 0.08 * t)).add(bf.mul(-0.04))); } } }
            case 9 -> { double s = Math.sin(time * 2.6); V3 a = r.hip, m = a.add(bf.mul(-0.22)).add(0, -0.04, 0).add(bx.mul(0.04 * s)), e = a.add(bf.mul(-0.46)).add(0, 0.12, 0).add(bx.mul(0.12 * s)), t = a.add(bf.mul(-0.56)).add(0, 0.36, 0).add(bx.mul(0.18 * s)); g.tube(0.05, 0.12, a, m, e); g.color(c); g.tube(0.12, 0.09, e, e.lerp(t, 0.5)); g.color(0xFFFFFF); g.tube(0.09, 0.01, e.lerp(t, 0.5), t); }
            case 10 -> { for (int i = -1; i <= 1; i += 2) { paint(6); g.tube(0.075, 0.075, b(i * 0.085, -0.08, z - 0.08), b(i * 0.085, -0.34, z - 0.08)); g.color(0x4A4A55); g.tube(0.03, 0.055, b(i * 0.085, -0.42, z - 0.08), b(i * 0.085, -0.47, z - 0.08)); double l = 0.1 + 0.03 * Math.sin(time * 31 + i); g.color(0xFF9A2E); g.tube(0.04, 0.004, b(i * 0.085, -0.49, z - 0.08), b(i * 0.085, -0.5 - l, z - 0.08)); } }
            case 11 -> { g.tube(0.055, 0.048, b(0.1, 0.02, z - 0.05), b(-0.06, -0.36, z - 0.05)); for (int i = -1; i <= 1; i++) { V3 a = b(0.1 + i * 0.03, 0.02, z - 0.05 + i * 0.012), e = b(0.16 + i * 0.045, 0.17, z - 0.05 + i * 0.012); g.color(0x9A7A4A); g.tube(0.008, 0.008, a, e); g.color(0xF2F2F2); g.tube(0.02, 0.012, a.lerp(e, 0.72), e); } }
            case 12 -> { g.oval(b(0, -0.22, z - 0.02), bx.mul(0.2), bu.mul(0.26), bf.mul(0.12)); g.color(StickProfile.mix(c, 0, 0.3)); for (int i = -1; i <= 1; i++) g.oval(b(0, -0.22 + i * 0.14, z - 0.1 - (i == 0 ? 0.03 : 0)), bx.mul(0.06), bu.mul(0.05), bf.mul(0.02)); g.tube(0.02, 0.02, loop(b(0, -0.22, z), bx, bu, 0.2, 0.26)); }
            case 13 -> { g.oval(b(-0.1, -0.4, z - 0.03), bx.mul(0.15), bu.mul(0.14), bf.mul(0.045)); g.oval(b(-0.03, -0.24, z - 0.03), bx.mul(0.11), bu.mul(0.11), bf.mul(0.045)); g.color(StickProfile.mix(c, 0, 0.55)); g.tube(0.02, 0.018, b(-0.06, -0.3, z - 0.05), b(0.17, 0.18, z - 0.03)); g.oval(b(-0.07, -0.33, z - 0.075), bx.mul(0.04), bu.mul(0.04), bf.mul(0.01)); g.tube(0.03, 0.022, b(0.17, 0.18, z - 0.03), b(0.205, 0.26, z - 0.03)); }
            default -> {}
        }
    }

    private void wear() {
        paint(7); int c = p.paint(7, time); double t = r.neck.sub(r.hip).len(), z = w * 1.05;
        switch (p.wear) {
            case 1 -> { V3 a = b(0, -0.03, z + 0.012); double s = 0.02 * Math.sin(time * 2.5); dot(a, 0.03); g.sheet(b(-0.015, -0.05, z + 0.015), b(0.015, -0.05, z + 0.015), b(0.045 + s, -t * 0.72, z + 0.03), b(-0.045 + s, -t * 0.72, z + 0.03)); g.sheet(b(-0.045 + s, -t * 0.72, z + 0.03), b(0.045 + s, -t * 0.72, z + 0.03), b(s, -t * 0.85, z + 0.03), b(s, -t * 0.85, z + 0.03)); }
            case 2 -> { for (int i = -1; i <= 1; i += 2) g.tube(0.012, 0.045, b(0, -0.03, z + 0.02), b(i * 0.085, -0.03, z + 0.01)); dot(b(0, -0.03, z + 0.025), 0.022); }
            case 3 -> { V3 h = r.hip.add(bu.mul(0.03)); g.tube(0.034, 0.034, loop(h, bx, bf, w * 1.25, w * 1.25)); g.color(0xFFD23F); g.oval(h.add(bf.mul(w * 1.25 + 0.025)), bx.mul(0.034), bu.mul(0.03), bf.mul(0.014)); }
            case 4 -> { V3[] v = new V3[16]; for (int i = 0; i < 16; i++) { double q = i / 15.0, a = -2.2 + q * 5.2; v[i] = n.lerp(r.hip, 0.05 + q * 0.8).add(bx.mul(Math.cos(a) * w * 1.25)).add(bf.mul(Math.sin(a) * w * 1.25)); } g.tube(0.026, 0.026, v); }
            case 5 -> { V3 m = b(0, -0.06, 0.02); g.tube(0.011, 0.011, loop(m, bx, bf.mul(0.8).add(bu.mul(-0.6)), w * 1.5, w * 2)); g.oval(b(0, -0.06 - w * 1.2 - 0.02, 0.03 + w * 1.6), bx.mul(0.026), bu.mul(0.034), bf.mul(0.014)); }
            case 6 -> { for (int i = 0; i < 3; i++) dot(b(0, -t * (0.2 + i * 0.25), z), 0.021); }
            case 7 -> { double s = 0.02 * Math.sin(time * 3); g.lathe(r.hip, bu, bx, 1, 0.07, w * 1.2, 0.0, w * 1.9, -0.13, 0.19 + s, -0.22, 0.25 + s); }
            case 8 -> { g.tube(0.012, 0.012, b(-0.05, -0.02, z), b(0, -0.15, z + 0.015), b(0.05, -0.02, z)); g.color(0xFFD23F); g.oval(b(0, -0.19, z + 0.02), bx.mul(0.045), bu.mul(0.045), bf.mul(0.014)); }
            case 9 -> { double s = 0.015 * Math.sin(time * 2.6); g.lathe(n, bu, bx, 1, 0.03, w * 1.1, -0.06, w * 2.1, -0.22, 0.2 + s, -0.36, 0.25 + s); g.color(StickProfile.mix(c, 0xFFFFFF, 0.55)); g.lathe(n, bu, bx, 1.01, -0.27, 0.216 + s, -0.31, 0.232 + s); }
            case 10 -> { g.tube(w * 1.45, w * 1.5, n.add(bu.mul(-0.03)), r.chest, r.hip.add(bu.mul(0.05))); for (int i = 0; i < 2; i++) g.tube(w * 1.35, w * 1.4, r.shoulder[i].lerp(n, 0.5), r.shoulder[i].lerp(r.elbow[i], 0.55)); }
            default -> {}
        }
    }

    private void ends() {
        for (int i = 0; i < 2; i++) {
            V3 h = r.hand[i], d = h.sub(r.elbow[i]).norm(), a = (Math.abs(d.dot(bx)) < 0.8 ? bx : bf).sub(d.mul(d.dot(Math.abs(d.dot(bx)) < 0.8 ? bx : bf))).norm(), q = d.cross(a); double k = p.hands / 100.0;
            paint(3);
            switch (p.gloves) {
                case 1 -> { dot(h, w * 1.45 * k); g.tube(w * 1.3, w * 1.3, h.sub(d.mul(w * 2.4)), h); }
                case 2 -> { g.oval(h.add(d.mul(w * 0.6)), a.mul(w * 1.7 * k), q.mul(w * 1.3 * k), d.mul(w * 2.1 * k)); dot(h.add(a.mul(w * 1.6 * k)), w * 0.8 * k); }
                case 3 -> { for (int e = 0; e < 2; e++) g.tube(0.012, 0.012, loop(h.sub(d.mul(w * (1.8 + e * 1.1))), a, q, w * 1.25, w * 1.25)); }
                case 4 -> { g.oval(h.add(d.mul(w)), a.mul(w * 2.3 * k), q.mul(w * 2.1 * k), d.mul(w * 2.7 * k)); g.color(0xFFFFFF); g.tube(w * 1.5, w * 1.5, h.sub(d.mul(w * 2.6)), h.sub(d.mul(w * 1.4))); }
                case 5 -> { for (int e = -1; e <= 1; e++) { V3 o = h.add(a.mul(e * w * 0.6)); g.tube(w * 0.4, w * 0.05, o, o.add(d.mul(w * 2.6 * k)).add(q.mul(w * 0.5))); } }
                default -> { if (k > 1.02) { g.color(p.paint(1, time)); dot(h, w * k); } }
            }
            V3 f = r.foot[i], l = f.sub(r.knee[i]).norm(), to = new V3(bf.x, 0, bf.z); to = Math.abs(l.y) < 0.35 ? bf.sub(l.mul(bf.dot(l))) : to; to = to.len() < 0.1 ? bf : to.norm(); V3 x = l.mul(-1).cross(to).norm(), u = to.cross(x).norm(); double m = p.feet / 100.0;
            paint(3); int c = p.paint(3, time);
            switch (p.shoes) {
                case 1 -> { g.oval(f.add(to.mul(w * 0.9 * m)), x.mul(w * 1.3 * m), u.mul(w * 1.15 * m), to.mul(w * 2.3 * m)); g.color(0xFFFFFF); g.oval(f.add(to.mul(w * 0.9 * m)).add(u.mul(-w * 0.75 * m)), x.mul(w * 1.35 * m), u.mul(w * 0.4 * m), to.mul(w * 2.4 * m)); }
                case 2 -> { g.tube(w * 1.55, w * 1.4, f.lerp(r.knee[i], 0.5), f); g.oval(f.add(to.mul(w * 0.9 * m)), x.mul(w * 1.45 * m), u.mul(w * 1.2 * m), to.mul(w * 2.3 * m)); g.color(StickProfile.mix(c, 0, 0.45)); g.oval(f.add(to.mul(w * 0.9 * m)).add(u.mul(-w * 0.9 * m)), x.mul(w * 1.5 * m), u.mul(w * 0.35 * m), to.mul(w * 2.4 * m)); }
                case 3 -> { g.oval(f.add(to.mul(w * 2.3 * m)), x.mul(w * 1.9 * m), u.mul(w * 1.3 * m), to.mul(w * 3.9 * m)); g.color(0xFFD23F); dot(f.add(to.mul(w * 1.5 * m)).add(u.mul(w * 1.3 * m)), w * 0.6 * m); }
                case 4 -> { for (int e = 0; e < 4; e++) { g.color(e % 2 == 0 ? c : 0xFFFFFF); g.tube(w * 1.18, w * 1.18, f.lerp(r.knee[i], 0.56 - e * 0.14), f.lerp(r.knee[i], 0.46 - e * 0.14)); } paint(3); g.oval(f.add(to.mul(w * 0.5 * m)), x.mul(w * 1.25 * m), u.mul(w * 1.2 * m), to.mul(w * 1.9 * m)); }
                case 5 -> { V3 o = f.add(u.mul(w * 1.1)); g.tube(w * 1.45, w * 1.35, f.lerp(r.knee[i], 0.4), o); g.oval(o.add(to.mul(w * 0.9 * m)), x.mul(w * 1.3 * m), u.mul(w * 1.1 * m), to.mul(w * 2.2 * m)); g.color(0x3A3A44); for (int e = 0; e < 3; e++) g.oval(o.add(to.mul(w * (-0.7 + e * 1.6) * m)).add(u.mul(-w * 1.4)), x.mul(w * 0.45), u.mul(w * 0.7), to.mul(w * 0.7)); }
                case 6 -> { g.oval(f.add(to.mul(w * 0.8 * m)), x.mul(w * 1.6 * m), u.mul(w * 1.15 * m), to.mul(w * 1.9 * m)); g.color(StickProfile.mix(c, 0xFFFFFF, 0.6)); for (int e = -1; e <= 1; e++) dot(f.add(to.mul(w * (2.4 - Math.abs(e) * 0.4) * m)).add(x.mul(e * w * 0.9 * m)), w * 0.55 * m); }
                default -> { if (m > 1.02) { g.color(p.paint(2, time)); dot(f.add(0, w * 0.1, 0), w * 1.25 * m); } }
            }
        }
    }
}
