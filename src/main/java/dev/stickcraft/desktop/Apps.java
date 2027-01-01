package dev.stickcraft.desktop;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * What you can do to the open windows: lift, throw, crack, shatter, mend. A program is never closed: a shattered window is only minimized,
 * the pieces are a picture of it, and it comes back as soon as you mend it or let go of the desktop.
 */
final class Apps {
    /** So many hits and it's in pieces. */
    private static final int TOUGH = 8;
    private final Desk d; private final Random r = new Random();
    Apps(Desk d) { this.d = d; }

    /** What Windows says is open, from its own thread; null where there's no Windows. */
    volatile List<Desk.Pane> raw;
    private List<Desk.Pane> lastRaw;
    private boolean again;

    /** A window on the move. Where it is, is ours to say until it lies still. */
    static final class Flung { long id; double x, y, w, h, vx, vy, startX, startY, t, still; boolean heeded, soft, ground; long px = Long.MIN_VALUE, py; }
    private static final class Crack { int n; final List<double[]> at = new ArrayList<>(); }
    private static final class Broken { Desk.Pane was; boolean max, bagged; String name; double t, back = -1; List<Shard> all = new ArrayList<>(); }
    private static final class Shard { double x, y, vx, vy, rot, vr, life = 7, homeX, homeY, fromX, fromY, fromRot, rad; BufferedImage im; boolean rest; }

    final Map<Long, Flung> flung = new LinkedHashMap<>();
    private final Map<Long, double[]> first = new HashMap<>();
    private final Map<Long, Crack> cracks = new HashMap<>();
    private final Map<Long, Broken> broken = new LinkedHashMap<>();
    private final Set<Long> stubborn = new HashSet<>(), paid = new HashSet<>();
    private final List<Shard> shards = new ArrayList<>();

    /** Over your head: a Flung, an Icon, a Desk.Critter or an Actor. */
    Object load;

    // ---- where the windows are

    private void merge() {
        List<Desk.Pane> now = raw;
        if (now == null || now == lastRaw && flung.isEmpty() && !again) return;
        lastRaw = now; again = false;
        List<Desk.Pane> out = new ArrayList<>(); Set<Long> there = new HashSet<>();
        for (Desk.Pane p : now) {
            there.add(p.id());
            Broken b = broken.get(p.id());
            if (b != null) { if (b.t > 1.5 && b.back < 0) { broken.remove(p.id()); } else continue; } // you got it back from the taskbar yourself
            Flung f = flung.get(p.id());
            if (f == null) { out.add(p); continue; }
            f.w = p.w(); f.h = p.h(); f.heeded |= Math.hypot(p.x() - f.startX, p.y() - f.startY) > 3;
            out.add(new Desk.Pane(p.id(), f.x, f.y, p.w(), p.h(), false));
        }
        for (Flung f : new ArrayList<>(flung.values())) if (!there.contains(f.id)) { flung.remove(f.id); if (load == f) load = null; }
        cracks.keySet().retainAll(there);
        d.panes = out;
    }

    private Flung loosen(Desk.Pane p) {
        if (stubborn.contains(p.id())) { d.say("It won't budge"); return null; }
        first.computeIfAbsent(p.id(), k -> new double[]{p.x(), p.y(), p.max() ? 1 : 0});
        if (p.max()) d.windows.restore(p.id(), false);
        return flung.computeIfAbsent(p.id(), k -> { Flung f = new Flung(); f.id = k; f.x = f.startX = p.x(); f.y = f.startY = p.y(); f.w = p.w(); f.h = p.h(); return f; });
    }
    void fling(Desk.Pane p, double vx, double vy, boolean soft) { Flung f = loosen(p); if (f == null) return; f.vx = vx; f.vy = vy; f.soft = soft; f.ground = false; f.still = 0; }

    void tick(double dt) {
        if (d.windows != null) for (Flung f : new ArrayList<>(flung.values())) fly(f, dt);
        for (Broken b : new ArrayList<>(broken.values())) {
            b.t += dt;
            if (b.back >= 0 && (b.back += dt) >= 0.6) { shards.removeAll(b.all); broken.remove(b.was.id()); d.windows.restore(b.was.id(), false); double[] f = first.get(b.was.id()); if (f != null && f[2] == 0) d.windows.place(b.was.id(), (int) Math.round((f[0] + d.left0) * d.scale), (int) Math.round((f[1] + d.top0) * d.scale)); again = true; Synth.play("random/levelup", 1.4, 0.4); d.dirty.add(box(b.was)); }
        }
        for (Shard s : shards) fall(s, dt);
        shards.removeIf(s -> s.life <= 0);
        merge();
    }

    private void fly(Flung f, double dt) {
        f.t += dt; double ox = f.x, oy = f.y;
        if (f == load) { double k = 1 - Math.exp(-dt * 16); f.x += (d.me.x - f.w / 2 - f.x) * k; f.y += (Math.max(-f.h * 0.5, d.me.y - 64 - f.h) - f.y) * k; f.vx = d.me.vx; f.vy = 0; }
        else {
            int n = Math.max(1, (int) Math.ceil(dt * 120)); double q = dt / n;
            for (int i = 0; i < n; i++) {
                f.vy += 1150 * q; f.x += f.vx * q; f.y += f.vy * q;
                if (f.x < 0 && f.vx < 0 || f.x + f.w > d.w && f.vx > 0) { bump(f, Math.abs(f.vx), f.vx < 0 ? f.x : f.x + f.w, f.y + f.h / 2); f.x = Math.max(0, Math.min(Math.max(0, d.w - f.w), f.x)); f.vx *= -0.45; }
                double low = d.floorAt(Math.max(1, Math.min(d.w - 1, f.x + f.w / 2))) - f.h;
                if (f.y >= low) { f.y = low; if (f.vy > 90) { bump(f, f.vy, f.x + f.w / 2, low + f.h); f.vy *= -0.3; } else { f.vy = 0; f.ground = true; } f.vx *= Math.exp(-q * 7); } else f.ground = false;
            }
            if (!broken.containsKey(f.id)) sweep(f);
            if (f.ground && Math.abs(f.vx) < 12 && Math.abs(f.vy) < 20) { f.vx = f.vy = 0; if ((f.still += dt) > 0.5) { flung.remove(f.id); again = true; } } else f.still = 0;
        }
        if (broken.containsKey(f.id)) { flung.remove(f.id); return; }
        if (Math.hypot(f.x - ox, f.y - oy) > 0.01 && cracks.containsKey(f.id)) { d.dirty.add(box(ox, oy, f.w, f.h)); d.dirty.add(box(f.x, f.y, f.w, f.h)); }
        long px = Math.round((f.x + d.left0) * d.scale), py = Math.round((f.y + d.top0) * d.scale);
        if (px != f.px || py != f.py) { f.px = px; f.py = py; d.windows.place(f.id, (int) px, (int) py); }
        if (f.t > 1 && !f.heeded && Math.hypot(f.x - f.startX, f.y - f.startY) > 60) { stubborn.add(f.id); flung.remove(f.id); if (load == f) load = null; again = true; d.say("It won't budge"); } // it belongs to an administrator
    }
    private void bump(Flung f, double speed, double x, double y) {
        if (speed < 260) return;
        Synth.play("dig/stone1", 0.7, Math.min(1, speed / 900)); d.burst(x, y, 6, 0xDDDDDD, 140); d.shove(x, y, 120, speed * 0.5);
        if (f.soft) return;
        Desk.Pane p = pane(f.id); if (p != null) crack(p, x, y, speed > 800 ? 5 : speed > 500 ? 3 : 1, f.vx);
    }
    /** A flying window takes whoever is in the way along. */
    private void sweep(Flung f) {
        if (Math.hypot(f.vx, f.vy) < 260) return;
        for (Desk.Critter c : new ArrayList<>(d.critters)) if (c != load && in(f, c.x, c.y - 14)) d.hurt(c, 10, f.vx * 0.5, -240);
        for (Actor a : new ArrayList<>(d.actors)) if (a.team == 1 && a.dead == 0 && in(f, a.x, a.y - 27)) a.hit(9, f.vx * 0.5, -260, d.me);
    }
    private static boolean in(Flung f, double x, double y) { return x > f.x - 8 && x < f.x + f.w + 8 && y > f.y - 8 && y < f.y + f.h + 8; }
    private Desk.Pane pane(long id) { for (Desk.Pane p : d.panes) if (p.id() == id) return p; return null; }
    Desk.Pane at(double x, double y) { if (d.outside()) return null; for (Desk.Pane p : d.panes) if (x > p.x() && x < p.x() + p.w() && y > p.y() && y < p.y() + p.h()) return p; return null; }

    // ---- breaking

    void crack(Desk.Pane p, double x, double y, int n, double push) {
        if (d.windows == null || !d.set.windows || broken.containsKey(p.id())) return;
        Crack c = cracks.computeIfAbsent(p.id(), k -> new Crack());
        c.n += n; for (int i = 0; i < Math.min(3, n) && c.at.size() < 12; i++) c.at.add(new double[]{Math.max(0, Math.min(1, (x - p.x()) / p.w() + (r.nextDouble() - 0.5) * 0.08 * i)), Math.max(0, Math.min(1, (y - p.y()) / p.h() + (r.nextDouble() - 0.5) * 0.08 * i)), r.nextInt(99999)});
        Synth.play("random/glass1", c.n < TOUGH ? 1.5 : 0.7, 1); d.burst(x, y, 6, 0xDDF4FF, 200); d.dirty.add(box(p));
        if (c.n >= TOUGH) shatter(p, x, y, push);
    }

    private void shatter(Desk.Pane p, double x, double y, double push) {
        BufferedImage im = d.windows.picture(p.id());
        if (im == null) { im = new BufferedImage(Math.max(8, (int) (p.w() * d.scale)), Math.max(8, (int) (p.h() * d.scale)), BufferedImage.TYPE_INT_ARGB_PRE); Graphics2D g = im.createGraphics(); g.setColor(new Color(0xE8EEF4)); g.fillRect(0, 0, im.getWidth(), im.getHeight()); g.setColor(new Color(0xBFD0E4)); g.fillRect(0, 0, im.getWidth(), (int) (24 * d.scale)); g.dispose(); }
        Broken b = new Broken(); b.was = p; b.max = p.max() || first.containsKey(p.id()) && first.get(p.id())[2] > 0;
        double kx = im.getWidth() / p.w(), ky = im.getHeight() / p.h();
        int nx = (int) Math.max(3, Math.min(9, p.w() / 62)), ny = (int) Math.max(2, Math.min(7, p.h() / 56)); double[][][] at = new double[nx + 1][ny + 1][];
        for (int i = 0; i <= nx; i++) for (int j = 0; j <= ny; j++) at[i][j] = new double[]{(i + (i == 0 || i == nx ? 0 : (r.nextDouble() - 0.5) * 0.75)) * p.w() / nx, (j + (j == 0 || j == ny ? 0 : (r.nextDouble() - 0.5) * 0.75)) * p.h() / ny};
        for (int i = 0; i < nx; i++) for (int j = 0; j < ny; j++) {
            double[] A = at[i][j], B = at[i + 1][j], C = at[i + 1][j + 1], D = at[i][j + 1];
            for (double[][] t : r.nextBoolean() ? new double[][][]{{A, B, C}, {A, C, D}} : new double[][][]{{A, B, D}, {B, C, D}}) piece(b, im, kx, ky, t, x, y, push);
        }
        flung.remove(p.id()); cracks.remove(p.id()); if (load instanceof Flung f && f.id == p.id()) load = null;
        d.windows.minimize(p.id()); broken.put(p.id(), b); shards.addAll(b.all); again = true;
        Synth.play("random/glass1", 0.6, 1); Synth.play("random/explode1", 1.6, 0.4); d.shove(p.x() + p.w() / 2, p.y() + p.h() / 2, Math.max(p.w(), p.h()), 420); d.dirty.add(box(p));
        if (paid.add(p.id())) { d.pixels += 3; d.text(x, y, "+3 pixels", 0xC9A6FF); }
        d.tip("mend"); d.did("shatter");
    }
    private void piece(Broken b, BufferedImage im, double kx, double ky, double[][] t, double x, double y, double push) {
        double x0 = Math.min(t[0][0], Math.min(t[1][0], t[2][0])), y0 = Math.min(t[0][1], Math.min(t[1][1], t[2][1])), x1 = Math.max(t[0][0], Math.max(t[1][0], t[2][0])), y1 = Math.max(t[0][1], Math.max(t[1][1], t[2][1]));
        int w = (int) Math.ceil((x1 - x0) * kx) + 1, h = (int) Math.ceil((y1 - y0) * ky) + 1; if (w < 3 || h < 3) return;
        Shard s = new Shard(); s.im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE); Graphics2D g = s.im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Path2D q = new Path2D.Double(); for (int i = 0; i < 3; i++) { double a = (t[i][0] - x0) * kx, c = (t[i][1] - y0) * ky; if (i == 0) q.moveTo(a, c); else q.lineTo(a, c); } q.closePath();
        g.clip(q); g.drawImage(im, (int) Math.round(-x0 * kx), (int) Math.round(-y0 * ky), null); g.setColor(new Color(255, 255, 255, 170)); g.setStroke(new BasicStroke((float) (1.6 * kx))); g.draw(q); g.dispose();
        s.homeX = b.was.x() + (x0 + x1) / 2; s.homeY = b.was.y() + (y0 + y1) / 2; s.x = s.homeX; s.y = s.homeY; s.rad = Math.hypot(x1 - x0, y1 - y0) / 2;
        double l = Math.hypot(s.x - x, s.y - y) + 40, f = 26000 / l + 90; s.vx = (s.x - x) / l * f + push * 0.35 + r.nextInt(120) - 60; s.vy = (s.y - y) / l * f - 140 - r.nextInt(160); s.vr = (r.nextDouble() - 0.5) * 9; s.life = 6 + r.nextDouble() * 2;
        b.all.add(s);
    }
    private void fall(Shard s, double dt) {
        if (s.life > 50) { // on its way back
            double k = Math.min(1, (100 - s.life) / 0.55); s.life -= dt; k = k * k * (3 - 2 * k); s.x = s.fromX + (s.homeX - s.fromX) * k; s.y = s.fromY + (s.homeY - s.fromY) * k; s.rot = s.fromRot * (1 - k); return;
        }
        s.life -= dt; if (s.rest) return;
        s.vy += 1200 * dt; s.x += s.vx * dt; s.y += s.vy * dt; s.rot += s.vr * dt;
        if (s.x < 0 || s.x > d.w) { s.vx *= -0.5; s.x = Math.max(0, Math.min(d.w, s.x)); }
        double low = d.holeAt(s.x) ? d.h + 300 : d.floorAt(s.x) - Math.min(7, s.rad * 0.3);
        if (s.y > low) { s.y = low; if (s.vy > 130) { s.vy *= -0.28; s.vx *= 0.6; s.vr *= 0.5; } else s.rest = true; }
    }

    /** All the pieces fly back together, and every window goes back to where it was. */
    void mend() {
        boolean any = false;
        for (Broken b : broken.values()) if (b.back < 0) {
            any = true; b.back = 0; if (b.bagged) b.back = 0.6;
            for (Shard s : b.all) { s.fromX = s.x; s.fromY = s.y; s.fromRot = Math.IEEEremainder(s.rot, Math.PI * 2); s.life = 100; if (!shards.contains(s)) shards.add(s); }
        }
        for (Desk.Pane p : d.panes) { double[] f = first.get(p.id()); if (f != null && (Math.abs(f[0] - p.x()) > 2 || Math.abs(f[1] - p.y()) > 2) && d.windows != null) { any = true; d.windows.place(p.id(), (int) Math.round((f[0] + d.left0) * d.scale), (int) Math.round((f[1] + d.top0) * d.scale)); } }
        flung.clear(); if (load instanceof Flung) load = null;
        for (Desk.Pane p : d.panes) if (cracks.containsKey(p.id())) { any = true; d.dirty.add(box(p)); }
        cracks.clear(); stubborn.clear(); again = true;
        if (!any) d.say("Nothing is broken"); if (any) Synth.play("random/glass1", 1.8, 0.5);
    }
    /** You're letting go of the desktop: every program has its window again. */
    void release() {
        drop();
        if (d.windows != null) {
            for (Broken b : broken.values()) if (!b.bagged) d.windows.restore(b.was.id(), b.max);
            first.forEach((id, f) -> { if (f[2] > 0 && !broken.containsKey(id) && pane(id) != null) d.windows.restore(id, true); });
        }
        broken.values().removeIf(b -> !b.bagged); first.clear(); flung.clear(); cracks.clear(); shards.clear(); stubborn.clear(); again = true;
    }
    /** Going home for good: also what came along as a block opens again. */
    void releaseAll() { for (Broken b : broken.values()) b.bagged = false; release(); }

    // ---- carrying things

    /** X: picks up what you point at, or what's next to you; or puts it down. */
    void grab() {
        Actor me = d.me;
        if (load != null) { drop(); return; }
        if (me.dead > 0) return;
        for (boolean point : new boolean[]{true, false}) {
            double x = point ? d.mouseX : me.x + me.face * 18, y = point ? d.mouseY : me.y - 24, near = point ? 20 : 34;
            if (point && Math.hypot(x - me.x, y - me.y + 27) > 210) continue;
            for (Actor a : d.actors) if (a != me && a.dead == 0 && a.size < 1.5 && Math.abs(a.x - x) < near && Math.abs(a.y - 27 - y) < 36) { take(a); a.grabbed = true; a.ground = false; a.plan.clear(); return; }
            for (Desk.Critter c : d.critters) if (Math.abs(c.x - x) < near + 4 && Math.abs(c.y - 18 - y) < 30) { take(c); return; }
            if (!d.outside() && d.set.icons) for (Icon i : d.icons) if (!i.bagged && d.shown(i) && Math.abs(i.x - x) < near && Math.abs(i.y - y) < near) { take(i); i.vx = i.vy = 0; return; }
        }
        Desk.Pane p = at(d.mouseX, d.mouseY);
        if (p == null || apart(p) > 260) { p = null; double best = 90; if (!d.outside()) for (Desk.Pane q : d.panes) { double k = apart(q); if (k < best) { best = k; p = q; } } }
        if (p != null && !d.set.windows) p = null;
        if (p == null || d.windows == null) { d.say("Nothing to grab here"); return; }
        Flung f = loosen(p); if (f != null) { f.soft = false; f.still = 0; take(f); }
    }
    private double apart(Desk.Pane p) { double x = Math.max(0, Math.max(p.x() - d.me.x, d.me.x - p.x() - p.w())), y = Math.max(0, Math.max(p.y() - d.me.y, d.me.y - 54 - p.y() - p.h())); return Math.hypot(x, y); }
    private void take(Object o) { load = o; d.me.emote = -1; Synth.play("random/pop", 0.7, 0.8); }

    /** Keeps it over your head. */
    void hold() {
        Actor me = d.me; if (load == null) return;
        if (me.dead > 0 || load instanceof Desk.Critter c && !d.critters.contains(c) || load instanceof Actor a && a.dead > 0) { drop(); return; }
        if (load instanceof Icon i) { d.dirty.add(box(i.x - 70, i.y - 50, 140, 110)); i.x = me.x; i.y = me.y - 78; i.vx = i.vy = 0; d.dirty.add(box(i.x - 70, i.y - 50, 140, 110)); }
        else if (load instanceof Desk.Critter c) { c.x = me.x; c.y = me.y - 60; c.vx = c.vy = 0; c.fuse = -1; }
        else if (load instanceof Actor a) { a.x = me.x; a.y = me.y - 58; a.vx = me.vx; a.vy = me.vy; }
    }
    void drop() {
        Object o = load; load = null;
        if (o instanceof Actor a) { a.grabbed = false; a.vx = d.me.vx; a.vy = 0; }
        else if (o instanceof Flung f) { f.vx = d.me.vx * 0.5; f.vy = 0; f.soft = true; }
        else if (o instanceof Icon i) { i.x = Math.max(16, Math.min(d.w - 16, d.me.x + d.me.face * 30)); i.y = d.me.y - 20; }
    }
    void hurl() {
        Object o = load; Actor me = d.me; load = null; if (o == null) return;
        d.did("throw");
        double y0 = me.y - 78, a = Math.atan2(d.mouseY - y0, d.mouseX - me.x), vx = Math.cos(a), vy = Math.sin(a); me.face = vx < 0 ? -1 : 1;
        if (o instanceof Flung f) { f.vx = vx * 900; f.vy = vy * 900 - 120; f.soft = false; f.still = 0; }
        else if (o instanceof Icon i) { i.vx = vx * 1200; i.vy = vy * 1200; i.hot = 1.2; }
        else if (o instanceof Desk.Critter c) { c.vx = vx * 760; c.vy = vy * 760 - 120; c.toss = 1.4; c.ground = false; }
        else if (o instanceof Actor q) { q.grabbed = false; q.vx = vx * 820; q.vy = vy * 820 - 120; if (q.team == 1) q.hit(4, 0, 0, me); }
        Synth.play("entity/player/attack/sweep1", 0.8, 0.8); d.burst(me.x, me.y - 60, 6, 0xFFFFFF, 130);
    }

    // ---- taking a program along into Minecraft

    /** Programs put their own name last in the title; what comes before it is your business. */
    static String program(String title) { String s = title; for (String q : new String[]{" - ", " \u2014 ", " \u2013 ", " | "}) { int i = s.lastIndexOf(q); if (i >= 0) s = s.substring(i + q.length()); } s = s.strip(); return s.isEmpty() ? "Program" : s.length() > 40 ? s.substring(0, 40) : s; }
    /** True if what you hold is now in your inventory. */
    boolean bag() {
        if (load instanceof Icon i) { load = null; d.bag(i); return true; }
        if (!(load instanceof Flung f)) { d.say("Hold an icon or a window first (X)"); return false; }
        if (!d.real) { d.say("That only works with Minecraft running"); return false; }
        Desk.Pane p = pane(f.id); if (p == null) return false;
        BufferedImage im = d.windows.picture(f.id); String n = program(d.windows.title(f.id));
        d.onApp.accept(n, im); d.keep(n);
        Broken b = new Broken(); b.was = p; b.bagged = true; b.name = n; b.max = first.containsKey(f.id) && first.get(f.id)[2] > 0;
        load = null; flung.remove(f.id); cracks.remove(f.id); d.windows.minimize(f.id); broken.put(f.id, b); again = true; d.stars(d.me.x, d.me.y - 70, 14, "particle/generic_5");
        d.text(d.me.x, d.me.y - 90, "+ " + n, 0xFFFFFF); d.did("program"); return true;
    }
    /** Puts a program that you had in your bag back. */
    boolean unbag(String name) { for (Broken b : broken.values()) if (b.bagged && b.name.equals(name) && b.back < 0) { b.back = 0.6; return true; } return false; }

    // ---- drawing

    private static Rectangle box(Desk.Pane p) { return box(p.x(), p.y(), p.w(), p.h()); }
    private static Rectangle box(double x, double y, double w, double h) { return new Rectangle((int) x - 4, (int) y - 4, (int) w + 9, (int) h + 9); }
    void grow(Rectangle now) { for (Shard s : shards) if (!s.rest || s.life < 1.3) Desk.grow(now, s.x, s.y, s.rad + 6); }

    void paint(Graphics2D g) {
        List<Desk.Pane> ps = d.panes;
        if (!d.outside()) for (int i = 0; i < ps.size(); i++) {
            Desk.Pane p = ps.get(i); Crack c = cracks.get(p.id()); if (c == null) continue;
            Area see = new Area(new Rectangle2D.Double(p.x(), p.y(), p.w(), p.h()));
            for (int k = 0; k < i; k++) { Desk.Pane q = ps.get(k); see.subtract(new Area(new Rectangle2D.Double(q.x(), q.y(), q.w(), q.h()))); }
            Graphics2D q = (Graphics2D) g.create(); q.clip(see); q.setStroke(new BasicStroke(1.5f));
            for (double[] at : c.at) {
                Random s = new Random((long) at[2]); double x = p.x() + at[0] * p.w(), y = p.y() + at[1] * p.h(); int rays = 6 + s.nextInt(4);
                for (int k = 0; k < rays; k++) { double a = (k + s.nextDouble() * 0.7) * Math.PI * 2 / rays, cx = x, cy = y; for (int j = 0; j < 4; j++) { double l = 10 + s.nextInt(16 + c.n * 4), nx = cx + Math.cos(a) * l, ny = cy + Math.sin(a) * l; q.setColor(new Color(0, 0, 0, 150)); q.draw(new Line2D.Double(cx + 1, cy + 1, nx + 1, ny + 1)); q.setColor(new Color(255, 255, 255, 235)); q.draw(new Line2D.Double(cx, cy, nx, ny)); cx = nx; cy = ny; a += (s.nextDouble() - 0.5) * 1.1; } }
            }
            q.dispose();
        }
        if (d.outside()) return;
        double k = 1 / d.scale;
        for (Shard s : shards) {
            Graphics2D q = g;
            if (s.life < 1) { q = (Graphics2D) g.create(); q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, s.life))); }
            AffineTransform t = AffineTransform.getTranslateInstance(s.x, s.y); t.rotate(s.rot); t.scale(k, k); t.translate(-s.im.getWidth() / 2.0, -s.im.getHeight() / 2.0); q.drawImage(s.im, t, null);
            if (q != g) q.dispose();
        }
    }
}
