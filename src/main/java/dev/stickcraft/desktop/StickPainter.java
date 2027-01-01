package dev.stickcraft.desktop;

import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import dev.stickcraft.rig.V3;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Draws a solved figure flat, seen from any side. */
public final class StickPainter {
    /** turn: 0 = towards you, half pi = facing right, minus half pi = facing left. x, y = where the feet are. px = pixels per block. */
    public double x, y, px, turn, time;

    /** Helmet, chestplate, leggings, boots: the game's armor textures. */
    public BufferedImage[] armor = new BufferedImage[4];
    private Color tip, flash; private boolean stripes;
    private record Part(double depth, Runnable draw) {}

    double sx(V3 v) { return x + (v.z * Math.sin(turn) + v.x * Math.cos(turn)) * px; }
    double sy(V3 v) { return y - v.y * px; }
    double depth(V3 v) { return v.z * Math.cos(turn) - v.x * Math.sin(turn); }

    public interface Held { void draw(Graphics2D g, double x, double y, double angle); }

    public void paint(Graphics2D g, StickProfile p, StickRig r, Color flash, Held right, Held left) {
        this.flash = flash; stripes = p.finish == 5;
        Color c = flash != null ? flash : new Color(p.colorAt(time));
        if (p.outline) body(g, p, r, new Color(p.accent), px * 0.05, null, null);
        if (p.finish == 1) { Color glow = new Color(c.getRed(), c.getGreen(), c.getBlue(), 40); body(g, p, r, glow, px * 0.13, null, null); body(g, p, r, glow, px * 0.07, null, null); }
        body(g, p, r, c, 0, right, left);
    }

    private void body(Graphics2D g, StickProfile p, StickRig r, Color c, double grow, Held right, Held left) {
        tip = p.finish == 4 || p.finish == 5 && grow == 0 && flash == null ? new Color(p.item) : null;
        boolean main = grow == 0, soft = main && p.finish == 3;
        float w = (float) (p.limbR() * 2 * px + grow * 2);
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final int n = i;
            double back = main && p.finish == 3 ? 1 : 0;
            parts.add(new Part(depth(r.knee[i]), () -> { limb(g, shade(main && flash == null ? new Color(p.paint(2, time)) : c, back * depth(r.knee[n])), w, grow, soft, StickRig.curve(r.hip, r.knee[n], r.foot[n], 12, r.legRound)); if (main) { double q = w * 0.62; g.fill(new Ellipse2D.Double(sx(r.foot[n]) - q, sy(r.foot[n]) - q, q * 2, q * 2)); } }));
            parts.add(new Part(depth(r.elbow[i]) * 1.2, () -> limb(g, shade(main && flash == null ? new Color(p.paint(1, time)) : c, back * depth(r.elbow[n])), w, grow, soft, StickRig.curve(r.shoulder[n].lerp(r.neck, 0.5), r.elbow[n], r.hand[n], 12, 0.8))));
            Held held = i == 1 ? right : left;
            if (held != null) parts.add(new Part(depth(r.hand[i]) * 1.2 + 0.001, () -> {
                double a = Math.atan2(sy(r.hand[n]) - sy(r.elbow[n]), sx(r.hand[n]) - sx(r.elbow[n]));
                held.draw(g, sx(r.hand[n]), sy(r.hand[n]), a);
            }));
        }
        if (main) {
            double lw = p.limbR(); boolean side = Math.abs(Math.sin(turn)) > 0.6; BufferedImage h = armor[0], ch = armor[1], le = armor[2], bo = armor[3]; int u = side ? 0 : 4;
            for (int i = 0; i < 2; i++) { final int n = i;
                if (le != null || bo != null) parts.add(new Part(depth(r.knee[i]) + 0.0005, () -> { plate(g, le, u, 20, 4, 6, r.hip, r.knee[n], lw * 1.5, 0); plate(g, le, u, 26, 4, 6, r.knee[n], r.foot[n], lw * 1.5, 0.01); plate(g, bo, u, 20, 4, 6, r.hip, r.knee[n], lw * 1.75, 0); plate(g, bo, u, 26, 4, 6, r.knee[n], r.foot[n], lw * 1.75, lw); }));
                if (ch != null) parts.add(new Part(depth(r.elbow[i]) * 1.2 + 0.0005, () -> { plate(g, ch, 40 + u, 20, 4, 6, r.shoulder[n], r.elbow[n], lw * 1.75, lw); plate(g, ch, 40 + u, 26, 4, 6, r.elbow[n], r.hand[n], lw * 1.7, 0); }));
            }
            double bw = side ? lw * 1.9 : Math.max(0.17, lw * 2.6); int bu = side ? 16 : 20, bn = side ? 4 : 8;
            parts.add(new Part(0.0005, () -> { plate(g, le, bu, 27, bn, 5, r.hip.lerp(r.neck, 0.35), r.hip, bw * 0.92, lw * 0.6); plate(g, ch, bu, 20, bn, 12, r.neck, r.hip, bw, lw * 0.4); }));
            if (h != null) parts.add(new Part(0.03, () -> { double k = p.headR() * 1.14; V3 t = r.head.add(r.up.mul(k)), b = r.head.sub(r.up.mul(k)); plate(g, h, side ? 0 : 8, 8, 8, 8, t, b, k, 0); plate(g, h, side ? 32 : 40, 8, 8, 8, t, b, k * 1.09, k * 0.09); }));
        }
        parts.add(new Part(0, () -> limb(g, c, w, grow, soft, StickRig.curve(r.hip, r.chest, r.neck, 8, 0.8))));
        if (main) parts.add(new Part(-0.06 * Math.cos(turn), () -> back(g, p, r, c)));
        if (p.neck > 0) parts.add(new Part(0, () -> limb(g, c, w, grow, false, new V3[]{r.neck, r.head})));
        if (main) dev.stickcraft.rig.Decor.draw(new Flat(g, parts, r), p, r, time, true, armor[0] == null, true);
        parts.add(new Part(0.02, () -> head(g, p, r, main && flash == null ? new Color(p.paint(0, time)) : c, grow, main)));
        parts.sort((a, b) -> Double.compare(a.depth, b.depth));
        for (Part q : parts) q.draw.run();
    }

    /** A part of an armor texture along a bone. */
    private void plate(Graphics2D g, BufferedImage im, double u, double v, double w, double h, V3 a, V3 b, double half, double more) {
        if (im == null) return;
        double x0 = sx(a), y0 = sy(a), x1 = sx(b), y1 = sy(b), l = Math.hypot(x1 - x0, y1 - y0);
        Graphics2D q = (Graphics2D) g.create(); q.translate(x0, y0); q.rotate(Math.atan2(y1 - y0, x1 - x0) - Math.PI / 2); if (Math.sin(turn) < 0) q.scale(-1, 1);
        Assets.part(q, im, 64, u, v, w, h, -half * px, -more * px, half * 2 * px, l + more * 2 * px); q.dispose();
    }
    private static Color shade(Color c, double d) {
        double k = Math.max(0.6, Math.min(1, 1 + d * 1.6));
        return new Color((int) (c.getRed() * k), (int) (c.getGreen() * k), (int) (c.getBlue() * k), c.getAlpha());
    }

    /** An even round line; the soft look is slimmer towards the end and has a lighter streak along it. */
    private void limb(Graphics2D g, Color c, float w, double grow, boolean soft, V3[] v) {
        if (tip != null && v.length > 9 && grow == 0) { // fading to the second color
            for (int i = 1; i < v.length; i++) {
                double t = stripes ? (i - 1) / 2 % 2 : Math.max(0, Math.min(1, (i / (v.length - 1.0) - 0.45) / 0.45));
                g.setColor(new Color((int) (c.getRed() + (tip.getRed() - c.getRed()) * t), (int) (c.getGreen() + (tip.getGreen() - c.getGreen()) * t), (int) (c.getBlue() + (tip.getBlue() - c.getBlue()) * t)));
                g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(new Line2D.Double(sx(v[i - 1]), sy(v[i - 1]), sx(v[i]), sy(v[i])));
            }
            return;
        }
        if (!soft) { // one even line, like a marker's
            Path2D path = new Path2D.Double();
            path.moveTo(sx(v[0]), sy(v[0]));
            for (int i = 1; i < v.length; i++) path.lineTo(sx(v[i]), sy(v[i]));
            g.setColor(c); g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(path);
            return;
        }
        for (int layer = 0; layer < (soft ? 2 : 1); layer++) {
            Color k = layer == 0 ? c : new Color(c.getRed() + (255 - c.getRed()) * 32 / 100, c.getGreen() + (255 - c.getGreen()) * 32 / 100, c.getBlue() + (255 - c.getBlue()) * 32 / 100);
            g.setColor(k);
            for (int i = 1; i < v.length; i++) {
                double t = i / (v.length - 1.0), thick = w * (1.1 - 0.28 * t), off = layer == 0 ? 0 : -thick * 0.17;
                g.setStroke(new BasicStroke((float) (layer == 0 ? thick : thick * 0.36), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(sx(v[i - 1]) + off, sy(v[i - 1]) + off, sx(v[i]) + off, sy(v[i]) + off));
            }
        }
        V3 e = v[v.length - 1];
        g.setColor(c); g.fill(new Ellipse2D.Double(sx(e) - w * 0.5, sy(e) - w * 0.5, w, w));
    }

    private void head(Graphics2D g, StickProfile p, StickRig r, Color c, double grow, boolean main) {
        double hr = p.headR() * px, cx = sx(r.head), cy = sy(r.head), ring = Math.max(2, p.limbR() * 2 * px);
        double tilt = Math.atan2(r.up.z * Math.sin(turn) + r.up.x * Math.cos(turn), r.up.y);
        Graphics2D h = (Graphics2D) g.create();
        h.translate(cx, cy); h.rotate(tilt);
        h.setColor(c);
        if (main && p.finish == 3) { Color li = new Color(c.getRed() + (255 - c.getRed()) / 2, c.getGreen() + (255 - c.getGreen()) / 2, c.getBlue() + (255 - c.getBlue()) / 2); h.setPaint(new java.awt.RadialGradientPaint(new java.awt.geom.Point2D.Double(-hr * 0.35, -hr * 0.4), (float) (hr * 1.5), new float[]{0, 0.55f, 1}, new Color[]{li, c, c.darker()})); }
        boolean hollow = p.headShape == 1 || p.headShape == 3;
        java.awt.Shape s;
        double q = hollow ? hr - ring / 2 : hr + grow;
        if (p.headShape > 4) { // whatever the edge looks like from here
            V3 u = r.up, f = r.face.sub(u.mul(r.face.dot(u))).norm(), l = u.cross(f).norm(), a = new V3(Math.cos(turn), 0, Math.sin(turn)); Path2D d = new Path2D.Double();
            for (int i = 0; i < 90; i++) { double t = i * Math.PI / 45; V3 v = a.mul(Math.cos(t)).add(0, Math.sin(t), 0); double m = StickProfile.shape(p.headShape, v.dot(l), v.dot(u), v.dot(f)) * hr + grow; if (i == 0) d.moveTo(Math.cos(t) * m, -Math.sin(t) * m); else d.lineTo(Math.cos(t) * m, -Math.sin(t) * m); }
            d.closePath(); h.rotate(-tilt); h.fill(d); h.rotate(tilt); s = d;
        } else if (p.headShape <= 1) s = new Ellipse2D.Double(-q, -q, q * 2, q * 2);
        else if (p.headShape <= 3) s = new java.awt.geom.RoundRectangle2D.Double(-q * 0.92, -q * 0.92, q * 1.84, q * 1.84, q * 0.75, q * 0.75);
        else { Path2D d = new Path2D.Double(); d.moveTo(0, -q * 1.0); d.lineTo(q * 0.9, 0); d.lineTo(0, q * 0.95); d.lineTo(-q * 0.9, 0); d.closePath(); s = d; }
        if (p.headShape > 4) { /* done */ }
        else if (hollow) { h.setStroke(new BasicStroke((float) (ring + grow * 2), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); h.draw(s); }
        else { h.fill(s); if (p.headShape == 4) { h.setStroke(new BasicStroke((float) (hr * 0.35), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); h.draw(s); } }
        if (main && armor[0] == null) { double hs = p.hatSize / 100.0; h.translate(0, -hr * 0.45); h.scale(hs, hs); h.translate(0, hr * 0.45); hat(h, p, hr); }
        h.dispose();
    }

    /** Everything in Decor, flat: each piece goes to its place in depth. */
    private final class Flat implements dev.stickcraft.rig.Decor.Pen {
        final Graphics2D g; final List<Part> out; final StickRig r; Color c = Color.WHITE; boolean under;
        Flat(Graphics2D g, List<Part> out, StickRig r) { this.g = g; this.out = out; this.r = r; }
        private double at(V3 v) {
            if (under) return 0.015;
            for (int i = 0; i < 2; i++) { if (v.sub(r.foot[i]).len() < 0.27) return depth(r.knee[i]) + 0.0008; if (v.sub(r.hand[i]).len() < 0.2) return depth(r.elbow[i]) * 1.2 + 0.0008; }
            double d = depth(v), hd = v.sub(r.head).len() < v.sub(r.hip.lerp(r.neck, 0.5)).len() ? 0.02 + d - depth(r.head) : d; return hd + 0.012 * (hd < 0.02 && hd > -0.02 ? 1 : Math.signum(hd));
        }
        @Override public void color(int rgb) { c = new Color(rgb); }
        @Override public void under(boolean on) { under = on; }
        @Override public void tube(double r0, double r1, V3... v) {
            Color k = c; V3 mid = v[v.length / 2]; if (v.length == 2) mid = v[0].lerp(v[1], 0.5);
            if (v.length > 9 && v[0].sub(v[v.length - 1]).len() < 0.01) { // round something: half of it is behind
                for (int i = 1; i < v.length; i++) { V3 a = v[i - 1], b = v[i]; out.add(new Part(at(a.lerp(b, 0.5)), () -> stroke(k, r0, a, b))); } return;
            }
            out.add(new Part(at(mid), () -> { if (Math.abs(r0 - r1) < 0.002) stroke(k, r0, v); else { V3[] q = v.length == 2 ? new V3[]{v[0], v[0].lerp(v[1], 0.25), v[0].lerp(v[1], 0.5), v[0].lerp(v[1], 0.75), v[1]} : v; for (int i = 1; i < q.length; i++) wedge(k, r0 + (r1 - r0) * (i - 1) / (q.length - 1), r0 + (r1 - r0) * i / (q.length - 1), q[i - 1], q[i]); } }));
        }
        private void stroke(Color k, double w, V3... v) { Path2D d = new Path2D.Double(); d.moveTo(sx(v[0]), sy(v[0])); for (int i = 1; i < v.length; i++) d.lineTo(sx(v[i]), sy(v[i])); g.setColor(k); g.setStroke(new BasicStroke((float) Math.max(0.8, w * 2 * px), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(d); }
        private void wedge(Color k, double w0, double w1, V3 a, V3 b) {
            double ax = sx(a), ay = sy(a), bx = sx(b), by = sy(b), l = Math.max(1e-3, Math.hypot(bx - ax, by - ay)), nx = -(by - ay) / l, ny = (bx - ax) / l; w0 *= px; w1 *= px; g.setColor(k);
            Path2D d = new Path2D.Double(); d.moveTo(ax + nx * w0, ay + ny * w0); d.lineTo(bx + nx * w1, by + ny * w1); d.lineTo(bx - nx * w1, by - ny * w1); d.lineTo(ax - nx * w0, ay - ny * w0); d.closePath(); g.fill(d); g.fill(new Ellipse2D.Double(ax - w0, ay - w0, w0 * 2, w0 * 2)); g.fill(new Ellipse2D.Double(bx - w1, by - w1, w1 * 2, w1 * 2));
        }
        @Override public void oval(V3 m, V3 a, V3 b, V3 d) {
            Color k = c;
            out.add(new Part(at(m), () -> { // the shadow of a stretched ball is an ellipse
                double sxx = 0, sxy = 0, syy = 0; for (V3 q : new V3[]{a, b, d}) { double u = sx(m.add(q)) - sx(m), v = sy(m.add(q)) - sy(m); sxx += u * u; sxy += u * v; syy += v * v; }
                double t = 0.5 * Math.atan2(2 * sxy, sxx - syy), mean = (sxx + syy) / 2, dif = Math.hypot((sxx - syy) / 2, sxy), r0 = Math.sqrt(Math.max(0.1, mean + dif)), r1 = Math.sqrt(Math.max(0.1, mean - dif));
                Graphics2D q = (Graphics2D) g.create(); q.translate(sx(m), sy(m)); q.rotate(t); q.setColor(k); q.fill(new Ellipse2D.Double(-r0, -r1, r0 * 2, r1 * 2)); q.dispose();
            }));
        }
        @Override public void sheet(V3 a, V3 b, V3 d, V3 e) { Color k = c; out.add(new Part(at(a.lerp(d, 0.5)), () -> { Path2D q = new Path2D.Double(); q.moveTo(sx(a), sy(a)); q.lineTo(sx(b), sy(b)); q.lineTo(sx(d), sy(d)); q.lineTo(sx(e), sy(e)); q.closePath(); g.setColor(k); g.fill(q); g.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(q); })); }
        @Override public void lathe(V3 m, V3 up, V3 side, double size, double... v) {
            Color k = c; double ux = sx(m.add(up)) - sx(m), uy = sy(m.add(up)) - sy(m), l = Math.max(1e-6, Math.hypot(ux, uy)), nx = -uy / l * px, ny = ux / l * px; // as seen from the side
            out.add(new Part(under ? 0.015 : 0.035 + (m.sub(r.head).len() < 0.01 ? 0 : 0.01), () -> {
                Path2D d = new Path2D.Double(); int n = v.length / 2; double ox = sx(m), oy = sy(m);
                for (int i = 0; i < n * 2; i++) { int q = i < n ? i : n * 2 - 1 - i; double y = v[q * 2] * size, w = v[q * 2 + 1] * size * (i < n ? 1 : -1), xx = ox + ux * y + nx * w, yy = oy + uy * y + ny * w; if (i == 0) d.moveTo(xx, yy); else d.lineTo(xx, yy); }
                d.closePath(); g.setColor(k); g.fill(d); g.setStroke(new BasicStroke((float) Math.max(0.8, px * 0.012), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(d);
            }));
        }
    }

    private void hat(Graphics2D g, StickProfile p, double r) {
        g.setColor(new Color(p.paint(5, time)));
        g.setStroke(new BasicStroke((float) Math.max(2, r * 0.22), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double side = Math.sin(turn) >= 0 ? 1 : -1, t = Math.abs(Math.sin(turn));
        switch (p.hat) {
            case 1 -> { g.fill(new java.awt.geom.Arc2D.Double(-r * 1.08, -r * 1.25, r * 2.16, r * 1.9, 0, 180, java.awt.geom.Arc2D.PIE)); g.draw(new Line2D.Double(0, -r * 0.33, side * r * (0.9 + t * 0.85), -r * 0.3)); }
            case 2 -> { g.fill(new java.awt.geom.Rectangle2D.Double(-r * 0.72, -r * 2.05, r * 1.44, r * 1.35)); g.draw(new Line2D.Double(-r * 1.25, -r * 0.75, r * 1.25, -r * 0.75)); }
            case 3 -> poly(g, r, -0.85, -0.6, -1, -1.6, -0.45, -1.15, 0, -1.8, 0.45, -1.15, 1, -1.6, 0.85, -0.6);
            case 4 -> { g.draw(new Line2D.Double(-r * 0.95, -r * 0.4, r * 0.95, -r * 0.4)); g.draw(new java.awt.geom.QuadCurve2D.Double(-side * r * 0.95, -r * 0.4, -side * r * 1.5, -r * (0.6 - 0.15 * Math.sin(time * 8)), -side * r * 2.1, -r * (0.2 + 0.25 * Math.sin(time * 8 + 1)))); }
            case 5 -> { for (int k = -1; k <= 1; k += 2) poly(g, r, k * 0.35, -0.85, k * 0.75, -0.6, k * 1.15, -1.65); }
            case 6 -> g.draw(new Ellipse2D.Double(-r * 0.75, -r * 1.75, r * 1.5, r * 0.45));
            case 7 -> { g.draw(new java.awt.geom.Arc2D.Double(-r * 1.08, -r * 1.12, r * 2.16, r * 2.1, 10, 160, java.awt.geom.Arc2D.OPEN)); for (int k = -1; k <= 1; k += 2) g.fill(new java.awt.geom.RoundRectangle2D.Double(k * r - r * 0.24, -r * 0.4, r * 0.48, r * 0.85, r * 0.3, r * 0.3)); }
            case 8 -> { poly(g, r, -0.85, -0.65, -0.25 * side, -2.5, 0.85, -0.65); g.draw(new Line2D.Double(-r * 1.35, -r * 0.65, r * 1.35, -r * 0.65)); }
            case 9 -> { double w = Math.sin(time * 9) * 0.12; g.setStroke(new BasicStroke((float) Math.max(1.5, r * 0.12))); g.draw(new Line2D.Double(0, -r * 0.95, r * w, -r * 1.7)); g.fill(new Ellipse2D.Double(r * w - r * 0.2, -r * 2, r * 0.4, r * 0.4)); }
            case 10 -> { for (int k = -2; k <= 2; k++) { Graphics2D q = (Graphics2D) g.create(); q.rotate(k * 0.55 - side * t * 0.5); poly(q, r, -0.25, -0.88, 0, -1.65, 0.25, -0.88); q.dispose(); } }
            default -> {}
        }
    }

    private static void poly(Graphics2D g, double r, double... v) {
        Path2D d = new Path2D.Double();
        d.moveTo(v[0] * r, v[1] * r);
        for (int i = 2; i < v.length; i += 2) d.lineTo(v[i] * r, v[i + 1] * r);
        d.closePath(); g.fill(d);
        g.setStroke(new BasicStroke((float) (r * 0.18), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(d); // round its corners
    }

    private void back(Graphics2D g, StickProfile p, StickRig r, Color c) {
        V3[] cl = r.cloth();
        Color it = new Color(p.paint(6, time));
        float w = (float) Math.max(2, px * 0.07);
        switch (p.back) {
            case 1 -> { g.setColor(it); ribbon(g, r.neck, cl, 0, w * 1.5f, 0); g.fill(new Ellipse2D.Double(sx(r.neck) - w * 1.3, sy(r.neck) - w * 0.9, w * 2.6, w * 1.8)); }
            case 3 -> { g.setColor(it); ribbon(g, r.neck, cl, 0.5, w, 0.05); ribbon(g, r.neck, cl, -0.5, w, -0.05); }
            case 2 -> {
                g.setColor(it);
                Path2D d = new Path2D.Double();
                double wide = 0.2 * Math.abs(Math.cos(turn)) + 0.05;
                d.moveTo(sx(r.neck) - wide * 0.6 * px, sy(r.neck));
                for (int i = 0; i < cl.length; i++) d.lineTo(sx(cl[i]) - wide * (0.8 + i * 0.12) * px, sy(cl[i]));
                for (int i = cl.length - 1; i >= 0; i--) d.lineTo(sx(cl[i]) + wide * (0.8 + i * 0.12) * px, sy(cl[i]));
                d.lineTo(sx(r.neck) + wide * 0.6 * px, sy(r.neck)); d.closePath(); g.fill(d);
            }
            case 4 -> {
                g.setColor(c); g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                V3 a = r.hip, b = a.add(0, -0.05, -0.28), e = a.add(0.12 * Math.sin(time * 4), 0.25 + 0.06 * Math.sin(time * 4), -0.5);
                g.draw(new java.awt.geom.QuadCurve2D.Double(sx(a), sy(a), sx(b), sy(b), sx(e), sy(e)));
            }
            case 5 -> {
                g.setColor(new Color(it.getRed(), it.getGreen(), it.getBlue(), 210));
                double flap = Math.sin(time * 6) * 0.14;
                for (int k = -1; k <= 1; k += 2) {
                    V3 a = r.neck.add(0, -0.05, -0.04), b = a.add(k * 0.55, 0.38 + flap, -0.25), e = a.add(k * 0.62, -0.1 + flap, -0.3), m = a.add(k * 0.3, -0.35, -0.12);
                    Path2D d = new Path2D.Double();
                    d.moveTo(sx(a), sy(a)); d.lineTo(sx(b), sy(b)); d.lineTo(sx(e), sy(e)); d.lineTo(sx(m), sy(m)); d.closePath(); g.fill(d);
                }
            }
            default -> {}
        }
    }

    private void ribbon(Graphics2D g, V3 from, V3[] cl, double spread, float w, double z) {
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D d = new Path2D.Double();
        d.moveTo(sx(from), sy(from));
        for (int i = 0; i < cl.length; i++) { V3 v = cl[i].add(spread * 0.05 * (i + 1), 0, z * i * 0.4); d.lineTo(sx(v), sy(v)); }
        g.draw(d);
    }
}
