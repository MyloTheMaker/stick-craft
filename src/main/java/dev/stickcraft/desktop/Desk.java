package dev.stickcraft.desktop;

import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** The little world on top of your desktop: blocks, ink, windows to stand on, friends and rivals. Knows nothing about Swing windows. */
public final class Desk {
    /** Pixels per block, and per dot of ink. */
    public static final int B = 32, I = 8;

    public record Pane(long id, double x, double y, double w, double h, boolean max) {}
    /** What the computer can tell us and do for us; all of it in screen pixels. */
    public interface Windows {
        List<Pane> list();
        void push(long id, int dx, int dy);
        void minimize(long id);
        /** The icons on the desktop, with the middle of each picture. */
        List<Icon> icons() throws Exception;
        void moveIcon(String name, double x, double y);
        void hideIcons(boolean hide);
    }

    final int w, h, floor, cols, rows, oy, icols, irows;
    final Tile[] tiles;
    final int[] ink;
    private final BufferedImage still;
    public double time, mouseX = -999, mouseY = -999;
    public boolean playing;
    public Actor me;
    public String myName = "You";
    public final List<Actor> actors = new ArrayList<>();
    final List<Critter> critters = new ArrayList<>();
    private final List<Shot> shots = new ArrayList<>();
    private final List<Bit> bits = new ArrayList<>();
    private final List<Word> words = new ArrayList<>();
    private final Random r = new Random();

    /** The open windows, in our pixels, front first; filled in from outside. */
    public volatile List<Pane> panes = List.of();
    private List<Pane> seen = List.of();
    public Windows windows;
    public double scale = 1;
    public boolean mischief = true;
    /** Left edge and top of our screen, in screen pixels. */
    public double left0, top0;
    public final List<Icon> icons = new ArrayList<>();
    /** Fire was learned in the game. */
    public boolean fire;
    public int pixels, kills, bestWave;
    public Runnable onHome = () -> {}, onRest = () -> {};
    public java.util.function.BiConsumer<Integer, Integer> nudgeCursor = (a, b) -> {};

    private int wave; private double waveWait = -1, homeT; private boolean waves;
    private double helpT = 14, respawn;
    private String banner = ""; private double bannerT;

    private static final class Shot { double x, y, vx, vy, life = 4, spin; int kind, team; Tile tile; Actor by; }
    private static final class Bit { double x, y, vx, vy, life, size; int color, kind; BufferedImage im; int u, v; }
    private static final class Word { double x, y, life = 1; String s; int color; }
    static final class Critter {
        int kind, look = 1; double x, y, vx, vy, hp, max, hurt, t, fuse = -1, hopT, shootT = 1; boolean ground; int color;
        double half() { return Mobs.HALF[kind]; }
        double tall() { return Mobs.TALL[kind]; }
    }

    public Desk(int w, int h, int floor) {
        this.w = w; this.h = h; this.floor = floor;
        cols = (w + B - 1) / B; rows = (floor + B - 1) / B; oy = floor - rows * B;
        icols = cols * B / I; irows = rows * B / I;
        tiles = new Tile[cols * rows]; ink = new int[icols * irows];
        still = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    // ---- blocks and ink

    Tile tile(int tx, int ty) { return tx < 0 || ty < 0 || tx >= cols || ty >= rows ? null : tiles[ty * cols + tx]; }
    int col(double x) { return (int) Math.floor(x / B); }
    int row(double y) { return (int) Math.floor((y - oy) / B); }
    Tile tileAt(double x, double y) { return tile(col(x), row(y)); }

    private boolean solid(double x, double y) {
        if (x < 0 || x >= w || y >= floor) return true;
        if (y < oy) return false;
        Tile t = tileAt(x, y);
        if (t != null && t.solid()) return true;
        for (Icon i : icons) if (!i.bagged && i != dragged && i.at(x, y) && shown(i)) return true;
        int ix = (int) (x / I), iy = (int) ((y - oy) / I);
        return ix < icols && iy < irows && ink[iy * icols + ix] != 0;
    }

    boolean free(double x, double y, double half, double tall) {
        for (double a = -half; ; a = Math.min(half, a + 6)) {
            for (double b = 1; ; b = Math.min(tall, b + 6)) {
                if (solid(x + a, y - b)) return false;
                if (b >= tall) break;
            }
            if (a >= half) return true;
        }
    }

    /** by = null: put there by the world. False if it can't go there. */
    boolean place(int tx, int ty, Tile t, Actor by) {
        if (tx < 0 || ty < 0 || tx >= cols || ty >= rows || tile(tx, ty) != null) return false;
        if (t == Tile.SAND) while (ty + 1 < rows && tile(tx, ty + 1) == null) ty++;
        tiles[ty * cols + tx] = t;
        redraw(tx * B, oy + ty * B, B, B);
        crumbs(tx, ty, t, 3);
        if (t == Tile.NOTE) Synth.note((rows - ty) - 2); else Synth.play(t.sound(), 0.8, 0.7);
        return true;
    }

    Tile dig(int tx, int ty, boolean loud) {
        Tile t = tile(tx, ty);
        if (t == null) return null;
        tiles[ty * cols + tx] = null;
        redraw(tx * B, oy + ty * B, B, B);
        crumbs(tx, ty, t, loud ? 12 : 4);
        if (loud) Synth.play(t.sound(), 0.8 + r.nextDouble() * 0.2, 1);
        Tile up = tile(tx, ty - 1);
        if (up == Tile.SAND) { tiles[(ty - 1) * cols + tx] = null; redraw(tx * B, oy + (ty - 1) * B, B, B); dropSand(tx, ty); int a = ty - 2; while (tile(tx, a) == Tile.SAND) { tiles[a * cols + tx] = null; redraw(tx * B, oy + a * B, B, B); dropSand(tx, a + 1); a--; } }
        return t;
    }
    private void dropSand(int tx, int ty) { while (ty + 1 < rows && tile(tx, ty + 1) == null) ty++; tiles[ty * cols + tx] = Tile.SAND; redraw(tx * B, oy + ty * B, B, B); }

    private double lastX = Double.NaN, lastY;
    /** Draws (or rubs out) from the last point to this one. */
    void pen(double x, double y, boolean erase) {
        if (Double.isNaN(lastX)) { lastX = x; lastY = y; }
        double len = Math.hypot(x - lastX, y - lastY);
        int n = Math.max(1, (int) (len / 4));
        for (int i = 1; i <= n; i++) dot(lastX + (x - lastX) * i / n, lastY + (y - lastY) * i / n, erase ? 2 : 0, erase ? 0 : 0xFF000000 | me.look.colorAt(time));
        if (!erase && len > 2 && r.nextInt(3) == 0) burst(x, y, 1, me.look.colorAt(time), 40);
        lastX = x; lastY = y;
    }
    private void dot(double x, double y, int rad, int color) {
        int cx = (int) Math.floor(x / I), cy = (int) Math.floor((y - oy) / I);
        for (int a = -rad; a <= rad; a++) for (int b = -rad; b <= rad; b++) {
            int ix = cx + a, iy = cy + b;
            if (ix < 0 || iy < 0 || ix >= icols || iy >= irows || ink[iy * icols + ix] == color) continue;
            if (color != 0 && me != null && Math.abs(ix * I + 4 - me.x) < me.half() + 5 && Math.abs(oy + iy * I + 4 - me.y + 27) < 32) continue; // not into yourself
            ink[iy * icols + ix] = color;
            redraw(ix * I - 4, oy + iy * I - 4, 16, 16);
        }
    }

    private void redraw(int x, int y, int ww, int hh) {
        Graphics2D g = still.createGraphics();
        g.setClip(x, y, ww, hh);
        g.setComposite(AlphaComposite.Clear); g.fillRect(x, y, ww, hh);
        g.setComposite(AlphaComposite.SrcOver); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int ty = row(y); ty <= row(y + hh - 1); ty++) for (int tx = col(x); tx <= col(x + ww - 1); tx++) {
            Tile t = tile(tx, ty);
            if (t != null) t.draw(g, tx * B, oy + ty * B, B);
        }
        for (int iy = Math.max(0, (y - oy) / I - 1); iy <= Math.min(irows - 1, (y + hh - oy) / I + 1); iy++) for (int ix = Math.max(0, x / I - 1); ix <= Math.min(icols - 1, (x + ww) / I + 1); ix++) {
            int c = ink[iy * icols + ix];
            if (c != 0) { g.setColor(new Color(c)); g.fillOval(ix * I - 2, oy + iy * I - 2, 12, 12); }
        }
        g.dispose();
        dirty.add(new Rectangle(x, y, ww, hh));
    }
    private void redrawAll() { redraw(0, 0, w, h); }

    public void clear() { java.util.Arrays.fill(tiles, null); java.util.Arrays.fill(ink, 0); redrawAll(); }

    public void save(File f) {
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(f)))) {
            o.writeInt(cols); o.writeInt(rows);
            for (Tile t : tiles) o.writeByte(t == null ? -1 : t.ordinal());
            for (int i : ink) o.writeInt(i);
        } catch (Exception e) { System.err.println("Couldn't save the desktop: " + e); }
    }
    public void open(File f) {
        if (!f.isFile()) return;
        try (DataInputStream i = new DataInputStream(new GZIPInputStream(new FileInputStream(f)))) {
            if (i.readInt() != cols || i.readInt() != rows) return;
            for (int n = 0; n < tiles.length; n++) { int t = i.readByte(); tiles[n] = t < 0 || t >= Tile.ALL.length ? null : Tile.ALL[t]; }
            for (int n = 0; n < ink.length; n++) ink[n] = i.readInt();
            redrawAll();
        } catch (Exception e) { System.err.println("Couldn't open the desktop: " + e); }
    }

    // ---- moving about

    boolean slick(Actor a) { return false; }

    /** The top of a window counts where nothing in front covers it. */
    private Pane ledge(double x, double from, double to) {
        List<Pane> ps = panes;
        for (int i = 0; i < ps.size(); i++) {
            Pane p = ps.get(i);
            if (p.max || p.y < 40 || x < p.x || x > p.x + p.w || from > p.y + 3 || to < p.y) continue;
            boolean covered = false;
            for (int k = 0; k < i && !covered; k++) { Pane q = ps.get(k); covered = x >= q.x && x <= q.x + q.w && p.y > q.y && p.y < q.y + q.h; }
            if (!covered) return p;
        }
        return null;
    }

    /** The height of the ground around there; far below if there is none within reach. */
    double groundNear(double x, double y, double reach) {
        for (double at = y - reach; at <= y + reach; at += 4) if (solid(x, at) || ledge(x, at, at + 4) != null) return Math.abs(at - y) <= 4 ? y : at;
        return y + reach * 3;
    }

    void move(Actor a, double dt) {
        double half = a.half(), tall = a.tall();
        if (!free(a.x, a.y, half, tall)) { // something was put where it stands
            for (int s = 4; s <= 96; s += 4) if (free(a.x, a.y - s, half, tall)) { a.y -= s; break; }
            a.x = Math.max(half, Math.min(w - half - 1, a.x)); a.y = Math.min(a.y, floor);
        }
        boolean was = a.ground;
        double dx = a.vx * dt;
        while (Math.abs(dx) > 0.01) {
            double s = Math.max(-4, Math.min(4, dx)); dx -= s;
            if (free(a.x + s, a.y, half, tall)) { a.x += s; continue; }
            boolean up = false;
            if (was) for (int k = 2; k <= 18 && !up; k += 2) if (free(a.x + s, a.y - k, half, tall)) { a.x += s; a.y -= k; up = true; }
            if (!up) { a.vx = 0; break; }
        }
        a.ground = false; a.standing = null;
        double dy = a.vy * dt;
        boolean drop = a.down && a.vy < 700;
        while (Math.abs(dy) > 0.001) {
            double s = Math.max(-4, Math.min(4, dy)); dy -= s;
            Pane p = s > 0 && !drop ? ledge(a.x, a.y, a.y + s) : null;
            if (p != null) { a.y = p.y; a.standing = p.id; land(a); break; }
            if (free(a.x, a.y + s, half, tall)) { a.y += s; continue; }
            if (s > 0) {
                while (free(a.x, a.y + 0.5, half, tall)) a.y += 0.5;
                if (tileAt(a.x, a.y + 4) == Tile.SLIME && a.vy > 220 && !a.down) { a.vy *= -0.9; a.jumps = 1; Synth.play("mob/slime/big1", 1, 0.6); } else land(a);
            } else a.vy = 0;
            break;
        }
        if (!a.ground && was && a.vy >= 0 && a.vy < 120) for (int k = 1; k <= 10; k++) if (!free(a.x, a.y + k, half, tall)) { a.y += k - 1; land(a); break; }
        a.wall = !free(a.x + 3, a.y - 12, half, 24) ? 1 : !free(a.x - 3, a.y - 12, half, 24) ? -1 : 0;
        if (a.y < -400) { a.y = -400; a.vy = 0; }
    }
    private void land(Actor a) { a.vy = 0; a.ground = true; if (tileAt(a.x, a.y + 4) == Tile.NOTE && Math.abs(a.vx) > 30 && r.nextInt(12) == 0) Synth.note(rows - row(a.y + 4) - 2); }

    /** Windows that moved take along whoever stands on them. */
    private void carry() {
        List<Pane> now = panes;
        if (now == seen) return;
        Map<Long, Pane> old = new HashMap<>();
        for (Pane p : seen) old.put(p.id, p);
        for (Pane p : now) {
            Pane o = old.get(p.id);
            if (o == null || o.x == p.x && o.y == p.y) continue;
            for (Actor a : actors) if (Long.valueOf(p.id).equals(a.standing)) {
                double nx = a.x + p.x - o.x, ny = p.y;
                if (free(nx, ny, a.half(), a.tall())) { a.x = nx; a.y = ny; }
            }
        }
        seen = now;
    }

    Object platformNear(Actor a) {
        List<Pane> ps = panes;
        if (ps.isEmpty()) return null;
        Pane p = ps.get(r.nextInt(ps.size()));
        return p.max ? null : (Object) (Double) Math.max(20, Math.min(w - 20.0, p.x + p.w * r.nextDouble()));
    }

    // ---- fighting

    Object[] nearestFoe(Actor a) {
        double best = a.team == 1 ? 2000 : 620; Object[] f = null;
        for (Actor o : actors) if (o.team != a.team && o.dead == 0) { double q = Math.hypot(o.x - a.x, o.y - a.y); if (q < best) { best = q; f = new Object[]{o.x, o.y, o}; } }
        if (a.team == 0) for (Critter c : critters) { double q = Math.hypot(c.x - a.x, c.y - a.y); if (q < best) { best = q; f = new Object[]{c.x, c.y, c}; } }
        return f;
    }

    void strike(Actor a, int combo) {
        double reach = (a.tool == Actor.Tool.SWORD ? 66 : 48) * a.size, dmg = (a.tool == Actor.Tool.SWORD ? 5 : 3) * (combo == 3 ? 1.8 : 1) * (a.team == 1 ? 0.55 : 1) * Math.sqrt(a.size);
        double kx = a.face * (combo >= 2 ? 330 : 130), ky = combo == 3 ? -430 : -110;
        boolean any = false;
        for (Actor o : new ArrayList<>(actors)) if (o.team != a.team && near(a, o.x, o.y, o.half(), o.tall(), reach)) { o.hit(dmg, kx, ky, a); any = true; }
        if (a.team == 0) for (Critter c : new ArrayList<>(critters)) if (near(a, c.x, c.y, c.half(), c.tall(), reach)) { hurt(c, dmg, kx, ky); any = true; }
        if (any) { Synth.play(combo == 3 ? "entity/player/attack/crit1" : combo == 2 ? "entity/player/attack/knockback1" : "entity/player/attack/strong1", 1, 0.8); stars(a.x + a.face * reach * 0.6, a.y - 34 * a.size, combo == 3 ? 12 : 5, "particle/critical_hit"); }
        for (int ty = row(a.y - 50); ty <= row(a.y - 6); ty++) {
            int tx = col(a.x + a.face * 28);
            if (tile(tx, ty) == Tile.TNT) { dig(tx, ty, false); light(tx * B + 16, oy + ty * B + 30, a.face * 120, -160, a.team); }
            if (tile(tx, ty) == Tile.NOTE) { Synth.note(rows - ty - 2); burst(tx * B + 16, oy + ty * B, 2, 0xFF7AD9, 60); }
        }
        if (playing) for (Icon i : icons) if (!i.bagged && shown(i) && near(a, i.x, i.y + i.size / 2, i.size / 2, i.size, reach)) { i.vx += a.face * (combo == 3 ? 260 : 420) * (combo >= 2 ? 1.6 : 0.6); i.vy -= combo == 3 ? 900 : 90; stars(i.x, i.y, 4, "particle/critical_hit"); Synth.play("entity/player/attack/strong1", 1, 0.6); }
        if (a == me && mischief && playing) {
            List<Pane> ps = panes;
            for (Pane p : ps) { // kicking a window by its side moves it
                double edge = a.face > 0 ? p.x : p.x + p.w;
                if (!p.max && Math.abs(a.x + a.face * 20 - edge) < 34 && a.y - 20 > p.y && a.y - 20 < p.y + p.h && windows != null) { windows.push(p.id, (int) (a.face * (combo == 3 ? 90 : 35) * scale), 0); burst(edge, a.y - 30, 10, 0xFFFFFF, 160); break; }
            }
        }
    }
    private boolean near(Actor a, double x, double y, double half, double tall, double reach) {
        double dx = (x - a.x) * a.face;
        return dx > -half - 8 && dx < reach + half && y - tall < a.y + 12 && y > a.y - a.tall() - 26;
    }

    void slam(Actor a) {
        burst(a.x, a.y, 20, 0xDDDDDD, 260); Synth.play("random/explode1", 1.6, 0.5); shove(a.x, a.y, 130, 500);
        for (Actor o : new ArrayList<>(actors)) if (o.team != a.team && Math.hypot(o.x - a.x, o.y - a.y) < 110) o.hit(5, Math.signum(o.x - a.x) * 240, -330, a);
        if (a.team == 0) for (Critter c : new ArrayList<>(critters)) if (Math.hypot(c.x - a.x, c.y - a.y) < 110) hurt(c, 6, Math.signum(c.x - a.x) * 240, -330);
    }

    void shoot(Actor a, double tx, double ty) {
        Shot s = new Shot(); s.by = a; s.team = a.team; s.x = a.x + a.face * 12; s.y = a.eye() + 4;
        double dx = tx - s.x, dy = ty - s.y - Math.abs(tx - s.x) * 0.06, l = Math.max(1, Math.hypot(dx, dy));
        s.vx = dx / l * 900; s.vy = dy / l * 900;
        shots.add(s); Synth.play("random/bow", 1, 0.7);
    }
    private double blazeT = -9;
    private void blaze() {
        if (!fire) { say("Learn Fire in Minecraft first"); return; }
        if (time - blazeT < 0.9 || me.dead > 0) return;
        blazeT = time; me.face = mouseX > me.x ? 1 : -1;
        double a = Math.atan2(mouseY - me.eye(), mouseX - me.x);
        for (int i = -2; i <= 2; i++) { Shot s = new Shot(); s.kind = 4; s.by = me; s.x = me.x + me.face * 16; s.y = me.eye() + 6; s.vx = Math.cos(a + i * 0.09) * 560; s.vy = Math.sin(a + i * 0.09) * 560; s.life = 0.65; shots.add(s); }
        Synth.play("random/fuse", 1.6, 1);
    }
    void throwBlock(Actor a, double tx, double ty) {
        Shot s = new Shot(); s.kind = 1; s.by = a; s.team = a.team; s.x = a.x; s.y = a.y - 80 * a.size;
        s.tile = new Tile[]{Tile.STONE, Tile.COBBLE, Tile.OBSIDIAN, Tile.GOLD}[r.nextInt(4)];
        double t = Math.max(0.35, Math.abs(tx - s.x) / 520);
        s.vx = (tx - s.x) / t; s.vy = (ty - s.y) / t - 450 * t;
        shots.add(s);
    }
    void light(double x, double y, double vx, double vy, int team) { Shot s = new Shot(); s.kind = 2; s.tile = Tile.TNT; s.team = team; s.x = x; s.y = y - 14; s.vx = vx; s.vy = vy; s.life = 1.6; shots.add(s); Synth.play("random/fuse", 1, 0.8); }

    void boom(double x, double y, double rad, int team) {
        Synth.play("random/explode1", 1, 1);
        for (int i = 0; i < 9; i++) { Bit b = bit(x + (r.nextDouble() - 0.5) * rad * 1.3, y + (r.nextDouble() - 0.5) * rad * 1.3, 0xFFFFFF); b.kind = 3; b.size = 46 + r.nextInt(50); b.life = 0.35 + r.nextDouble() * 0.3; b.vx = b.vy = 0; }
        shove(x, y, rad * 2.2, 900);
        for (int ty = row(y - rad); ty <= row(y + rad); ty++) for (int tx = col(x - rad); tx <= col(x + rad); tx++) {
            Tile t = tile(tx, ty);
            if (t == null || t == Tile.OBSIDIAN || Math.hypot(tx * B + 16 - x, oy + ty * B + 16 - y) > rad) continue;
            dig(tx, ty, false);
            if (t == Tile.TNT) { light(tx * B + 16, oy + ty * B + 30, r.nextInt(200) - 100, -200, team); shots.get(shots.size() - 1).life = 0.2 + r.nextDouble() * 0.3; }
        }
        for (double a = -rad; a <= rad; a += I) for (double b = -rad; b <= rad; b += I) if (a * a + b * b < rad * rad * 0.7) dot(x + a, y + b, 0, 0);
        for (Actor o : new ArrayList<>(actors)) { double q = Math.hypot(o.x - x, o.y - 27 - y); if (q < rad * 1.5) o.hit(o == me ? 4 : 9 * (1 - q / rad / 2), (o.x - x) / (q + 1) * 420, -380, null); }
        for (Critter c : new ArrayList<>(critters)) { double q = Math.hypot(c.x - x, c.y - y); if (q < rad * 1.5) hurt(c, 10, (c.x - x) / (q + 1) * 420, -380); }
    }

    void hurt(Critter c, double dmg, double kx, double ky) {
        if (c.hurt > 0.6) return;
        c.hp -= dmg; c.hurt = 1; c.vx += kx; c.vy += ky; c.ground = false;
        text(c.x, c.y - 40, String.valueOf((int) Math.ceil(dmg)), 0xFFE08A); stars(c.x, c.y - 16, 3, "particle/damage");
        if (c.hp <= 0 && critters.remove(c)) { kills++; pixels += 1; stars(c.x, c.y - 20, 12, "particle/generic_5"); Synth.play(c.kind == 0 ? "mob/slime/small1" : "mob/" + Mobs.NAME[c.kind] + "/death", 1, 0.8); Synth.play("random/orb", 1, 0.3); }
    }
    void died(Actor a) {
        if (a.team == 1) { kills++; pixels += a.size > 1.5 ? 25 : 3; }
        if (a == me) { say("Redrawing..."); respawn = 2; }
        Synth.play("random/pop", 0.6, 1);
    }

    void text(double x, double y, String s, int color) { Word v = new Word(); v.x = x + r.nextInt(16) - 8; v.y = y; v.s = s; v.color = color; words.add(v); }
    private Bit bit(double x, double y, int color) { Bit b = new Bit(); b.x = x; b.y = y; b.color = color; b.life = 0.4 + r.nextDouble() * 0.5; b.size = 2 + r.nextInt(5); if (bits.size() < 500) bits.add(b); return b; }
    /** Bits of the block itself. */
    private void crumbs(int tx, int ty, Tile t, int n) { burst(tx * B + 16, oy + ty * B + 16, n, t.color, 110); for (int i = Math.max(0, bits.size() - n); i < bits.size(); i++) { Bit b = bits.get(i); b.im = t.image; b.u = r.nextInt(12); b.v = r.nextInt(12); b.size = 6 + r.nextInt(4); } }
    private void stars(double x, double y, int n, String pic) { for (int i = 0; i < n; i++) { Bit b = bit(x, y, 0xFFFFFF); double a = r.nextDouble() * 6.3; b.vx = Math.cos(a) * 130; b.vy = Math.sin(a) * 130 - 40; b.size = 14; b.im = Assets.get(pic); b.kind = 1; b.u = -1; } }
    /** Pushes icons away from there. */
    private void shove(double x, double y, double rad, double force) { for (Icon i : icons) { double q = Math.hypot(i.x - x, i.y - y); if (!i.bagged && q < rad && shown(i)) { i.vx += (i.x - x) / (q + 1) * force * (1 - q / rad); i.vy += (i.y - y) / (q + 1) * force * (1 - q / rad); } } }
    void burst(double x, double y, int n, int color, double speed) { for (int i = 0; i < n; i++) { Bit b = bit(x, y, color); double a = r.nextDouble() * 6.3; b.vx = Math.cos(a) * speed * r.nextDouble(); b.vy = Math.sin(a) * speed * r.nextDouble() - speed * 0.4; } }
    void trail(Actor a) {
        int c = switch (a.look.trail) { case 2 -> 0xFFE27A; case 3 -> 0xFF7AD9; case 4 -> a.look.item; case 5 -> r.nextBoolean() ? 0xFF7A2E : 0xFFC93C; default -> a.look.colorAt(time); };
        Bit b = bit(a.x + r.nextInt(10) - 5, a.y - 6 - r.nextInt(40), c); b.vy = a.look.trail == 5 ? -50 : 0; b.kind = a.look.trail == 3 || a.look.trail == 5 ? 2 : 0; b.size = 4 + r.nextInt(4);
        if (a.look.trail == 5) { b.im = Assets.get("particle/flame"); b.u = -1; b.size = 14; } if (a.look.trail == 2) { b.im = Assets.get("particle/glitter_5"); b.u = -1; b.size = 12; }
    }
    /** Burning hands. */
    void flame(Actor a) { int i = r.nextInt(2); double b = B * a.size; var v = a.rig.hand[i]; Bit q = bit(a.x + (v.z * Math.sin(a.turn) + v.x * Math.cos(a.turn)) * b, a.y - v.y * b - 4, 0xFF8A2E); q.kind = 2; q.vx = r.nextInt(20) - 10; q.vy = -60; q.im = Assets.get("particle/flame"); q.u = -1; q.size = 16; q.life = 0.35; }
    public void say(String s) { banner = s; bannerT = 2.4; }

    // ---- friends, rivals, waves

    private static final String[] CREW = {"Mason", "Flask", "Clover", "Cog"};
    public Actor crew(int i) {
        StickProfile p = switch (i) {
            case 0 -> StickProfile.of(0xD9883B, 0xFFFFFF, 0, 1, 0, 1, 0);
            case 1 -> StickProfile.of(0xB05CE0, 0xD9FFB0, 4, 8, 1, 1, 3);
            case 2 -> StickProfile.of(0xE88FB4, 0x40302A, 0, 0, 3, 3, 2);
            default -> StickProfile.of(0x4C6B8A, 0xFF9B54, 2, 7, 0, 4, 4);
        };
        Actor a = new Actor(this, p, 0, Math.max(30, Math.min(w - 30, (me == null ? w / 2.0 : me.x) + 60 * (i + 1) - 150)), 60);
        a.name = CREW[i]; a.tool = new Actor.Tool[]{Actor.Tool.PICK, Actor.Tool.BOW, Actor.Tool.FISTS, Actor.Tool.SWORD}[i];
        actors.add(a); burst(a.x, a.y, 12, p.color, 120);
        return a;
    }
    public void toggleCrew() {
        if (actors.removeIf(a -> a.team == 0 && a != me)) { say("Crew dismissed"); return; }
        for (int i = 0; i < 4; i++) crew(i);
        say("Crew: Mason, Flask, Clover and Cog");
    }
    Actor rival(double x, double size) {
        StickProfile p = StickProfile.of(size > 1.5 ? 0x8C1C2B : new int[]{0x4A1F2A, 0x2E2E3A, 0x5B2330}[r.nextInt(3)], 0xFF4D4D, size > 1.5 ? 1 : r.nextInt(3), size > 1.5 ? 3 : 5 * r.nextInt(2), size > 1.5 ? 2 : 0, 2, 1);
        Actor a = new Actor(this, p, 1, x, 40); a.size = size; a.maxHp = a.hp = size > 1.5 ? 120 : 11; a.name = size > 1.5 ? "The Sketch Tyrant" : "Rival";
        a.tool = size > 1.5 ? Actor.Tool.STAFF : new Actor.Tool[]{Actor.Tool.FISTS, Actor.Tool.SWORD, Actor.Tool.BOW}[r.nextInt(3)];
        if (a.tool == Actor.Tool.BOW) a.hp = a.maxHp = 7;
        actors.add(a); burst(x, 40, 16, p.color, 160);
        return a;
    }
    void critter(int kind, double x) {
        Critter c = new Critter(); c.kind = kind; c.x = x; c.y = 30; c.hp = c.max = Mobs.HP[kind]; c.color = Mobs.COLOR[kind];
        critters.add(c);
    }
    public void toggleWaves() {
        waves = !waves; wave = 0; waveWait = 1.2;
        actors.removeIf(a -> a.team == 1); critters.clear();
        say(waves ? "Waves are coming!" : "Peace and quiet");
    }
    private void nextWave() {
        wave++; bestWave = Math.max(bestWave, wave);
        say(wave % 5 == 0 ? "Wave " + wave + ": THE SKETCH TYRANT" : "Wave " + wave);
        if (wave % 5 == 0) rival(me.x < w / 2.0 ? w - 90 : 90, 2.1);
        for (int i = 0; i < 1 + wave * 0.8 && i < 9; i++) {
            double x = r.nextBoolean() ? 30 + r.nextInt(120) : w - 30 - r.nextInt(120);
            int k = r.nextInt(8);
            if (k > 5 && wave > 1) rival(x, 1); else critter(k % (wave == 1 ? 2 : wave == 2 ? 4 : 5), x);
        }
    }

    /** Something small to build, near the builder. */
    void planSomething(Actor a) {
        int count = 0;
        for (Tile t : tiles) if (t != null) count++;
        if (count > 150) return;
        String[] art = new String[][]{
            {"  P  ", " PPP ", "PPPPP", "L O L", "L   L"}, {"S S", "SSS", " S ", " S ", " S "}, {"   C", "  CC", " CCC", "CCCC"},
            {" R R ", "RRRRR", " RRR ", "  R  "}, {"W W W", "SSSSS", "S S S", "S   S"}, {"NNNNN"}, {"  W  ", "  G  ", " GDG ", "  G  "}, {"B   B", "B   B", "BOOOB"}, {"KKK", "TFK"}, {" J ", "III", " I "}
        }[r.nextInt(10)];
        int left = col(a.x) + (r.nextBoolean() ? 2 : -art[0].length() - 2), bottom = rows - 1;
        for (int y = 0; y < art.length; y++) for (int x = 0; x < art[0].length(); x++) if (tile(left + x, bottom - y) != null || left < 0 || left + art[0].length() > cols) return;
        for (int y = art.length - 1; y >= 0; y--) for (int x = 0; x < art[y].length(); x++) {
            Tile t = switch (art[y].charAt(x)) { case 'P' -> Tile.PLANKS; case 'L' -> Tile.LOG; case 'O' -> Tile.GLASS; case 'S' -> Tile.STONE; case 'C' -> Tile.COBBLE; case 'R' -> Tile.BRICKS; case 'W' -> Tile.GLOW; case 'N' -> Tile.NOTE; case 'G' -> Tile.GOLD; case 'D' -> Tile.DIAMOND; case 'B' -> Tile.SLIME; case 'K' -> Tile.BOOKS; case 'F' -> Tile.FURNACE; case 'T' -> Tile.CRAFTING; case 'I' -> Tile.IRON; case 'J' -> Tile.PUMPKIN; default -> null; };
            if (t != null) a.plan.add(new int[]{left + x, bottom - (art.length - 1 - y), t.ordinal()});
        }
    }

    // ---- a frame

    StickProfile allowed(StickProfile p) { if (!fire && p.trail == 5) p.trail = 0; return p; }
    public void spawnMe(StickProfile p) { me = new Actor(this, allowed(p), 0, w / 2.0, 80); me.name = myName; actors.add(me); use(0); }

    public void tick(double dt) {
        carry();
        int n = Math.max(1, (int) Math.ceil(dt * 120));
        for (int i = 0; i < n; i++) step(dt / n);
    }

    private void step(double dt) {
        time += dt; bannerT -= dt; if (playing) helpT -= dt;
        if (playing && me.dead == 0) controls(dt);
        for (Actor a : new ArrayList<>(actors)) a.tick(dt);
        actors.removeIf(a -> a != me && a.dead > 1.4);
        if (me.dead > 0 && (respawn -= dt) <= 0) { me.dead = 0; me.hp = me.maxHp; me.x = w / 2.0; me.y = 60; me.vx = me.vy = 0; if (waves) { toggleWaves(); } burst(me.x, me.y, 20, me.look.color, 160); }
        for (Critter c : new ArrayList<>(critters)) crawl(c, dt);
        iconsMove(dt);
        for (int i = shots.size() - 1; i >= 0; i--) if (fly(shots.get(i), dt)) shots.remove(i);
        for (Bit b : bits) { b.life -= dt; b.x += b.vx * dt; b.y += b.vy * dt; if (b.kind == 0) b.vy += 500 * dt; else { b.vx *= 1 - 3 * dt; b.vy *= 1 - 3 * dt; if (b.kind == 2) b.y -= 40 * dt; } }
        bits.removeIf(b -> b.life <= 0);
        for (Word v : words) { v.life -= dt * 1.3; v.y -= 40 * dt; }
        words.removeIf(v -> v.life <= 0);
        if (waves) {
            boolean clear = critters.isEmpty() && actors.stream().noneMatch(a -> a.team == 1);
            if (clear && waveWait < 0) { waveWait = 2.5; me.hp = Math.min(me.maxHp, me.hp + 6); if (wave > 0) { pixels += wave; say("Wave " + wave + " cleared! +" + wave + " pixels"); } }
            if (waveWait >= 0 && (waveWait -= dt) < 0) nextWave();
        }
        if (playing && tileAt(me.x, me.y - 20) == Tile.HOME) { if ((homeT += dt) > 0.7) { homeT = -99; onHome.run(); } } else homeT = 0;
    }

    private void crawl(Critter c, double dt) {
        c.t += dt; c.hurt = Math.max(0, c.hurt - dt * 3); c.hopT -= dt;
        Actor target = null; double best = 9999;
        for (Actor a : actors) if (a.team == 0 && a.dead == 0 && Math.abs(a.x - c.x) + Math.abs(a.y - c.y) < best) { best = Math.abs(a.x - c.x) + Math.abs(a.y - c.y); target = a; }
        double dir = target == null ? 0 : Math.signum(target.x - c.x);
        if (dir != 0) c.look = (int) dir;
        if (c.kind == 0) { if (c.ground) { c.vx *= Math.exp(-dt * 10); if (c.hopT <= 0) { c.hopT = 0.9; c.vy = -360; c.vx = dir * 170; c.ground = false; Synth.play("mob/slime/small1", 1, 0.25); } } }
        else if (c.hurt < 0.3) {
            double v = switch (c.kind) { case 1 -> 165; case 2 -> c.fuse >= 0 ? 0 : 95; case 3 -> 75; default -> best > 330 ? 95 : best < 150 ? -95 : 0; };
            c.vx += (dir * v - c.vx) * (1 - Math.exp(-dt * 8));
            if (c.kind == 1 && c.ground && best < 170 && best > 50 && c.hopT <= 0) { c.hopT = 1.3; c.vy = -330; c.vx = dir * 300; c.ground = false; }
            if (c.kind == 4 && target != null && best < 480 && (c.shootT -= dt) < 0) {
                c.shootT = 1.6; Shot s = new Shot(); s.team = 1; s.x = c.x + dir * 24; s.y = c.y - 44;
                double dx = target.x - s.x, dy = target.y - 30 - s.y - Math.abs(dx) * 0.12, l = Math.max(1, Math.hypot(dx, dy)); s.vx = dx / l * 620; s.vy = dy / l * 620; shots.add(s); Synth.play("random/bow", 0.9, 0.5);
            }
        }
        for (Critter o : critters) if (o != c && Math.abs(o.x - c.x) < c.half() + o.half() && Math.abs(o.y - c.y) < 30) c.vx += (c.x == o.x ? r.nextInt(3) - 1 : Math.signum(c.x - o.x)) * 900 * dt; // not all on one spot
        c.vy += 1150 * dt;
        double nx = c.x + c.vx * dt;
        if (free(nx, c.y, c.half(), c.tall())) c.x = nx; else if (c.ground) { if (free(nx, c.y - 9, c.half(), c.tall())) { c.y -= 9; c.x = nx; } else { c.vy = -430; c.ground = false; } } else c.vx = 0;
        double ny = c.y + c.vy * dt; c.ground = false;
        Pane p = c.vy > 0 && !(target != null && target.y > c.y + 60) ? ledge(c.x, c.y, ny) : null;
        if (p != null) { c.y = p.y; c.vy = 0; c.ground = true; }
        else if (free(c.x, ny, c.half(), c.tall())) c.y = ny; else { if (c.vy > 0) c.ground = true; c.vy = 0; }
        if (target == null) return;
        boolean touch = Math.abs(target.x - c.x) < c.half() + target.half() + 4 && target.y > c.y - c.tall() - 4 && target.y - target.tall() < c.y;
        if (c.kind == 2) {
            if (touch && c.fuse < 0) { c.fuse = 1; Synth.play("random/fuse", 1, 1); }
            if (c.fuse >= 0 && (c.fuse -= dt) < 0) { critters.remove(c); boom(c.x, c.y - 16, 84, 1); }
        } else if (touch && c.hurt == 0) target.hit(c.kind == 4 ? 1 : 3, dir * 180, -150, null);
    }

    /** True when it's gone. */
    private boolean fly(Shot s, double dt) {
        s.life -= dt; s.spin += dt * 9;
        if (s.kind == 2) {
            s.vy += 1000 * dt;
            if (free(s.x + s.vx * dt, s.y + 14, 13, 26)) s.x += s.vx * dt; else s.vx = 0;
            if (free(s.x, s.y + 14 + s.vy * dt, 13, 26)) s.y += s.vy * dt; else { s.vy = 0; s.vx *= 1 - 8 * dt; }
            if (s.life <= 0) { boom(s.x, s.y, 92, s.team); return true; }
            return false;
        }
        if (s.kind == 4) { Bit q = bit(s.x, s.y, 0xFF8A2E); q.kind = 2; q.vx = r.nextInt(40) - 20; q.vy = -30; q.im = Assets.get("particle/flame"); q.u = -1; q.size = 12 + r.nextInt(12); q.life = 0.3; } else s.vy += (s.kind == 1 ? 900 : 380) * dt;
        s.x += s.vx * dt; s.y += s.vy * dt;
        for (Actor a : new ArrayList<>(actors)) if (a.team != s.team && a.dead == 0 && Math.abs(a.x - s.x) < a.half() + (s.kind == 1 ? 18 : 6) && s.y < a.y && s.y > a.y - a.tall() - 10) { a.hit(s.kind == 1 ? 5 : s.team == 1 ? 2 : 5, Math.signum(s.vx) * 160, -120, s.by); return true; }
        if (s.team == 0) for (Critter c : new ArrayList<>(critters)) if (Math.abs(c.x - s.x) < c.half() + 6 && s.y < c.y + 4 && s.y > c.y - c.tall() - 4) { hurt(c, 5, Math.signum(s.vx) * 160, -120); return true; }
        if (solid(s.x, s.y)) {
            int tx = col(s.x), ty = row(s.y);
            if (tile(tx, ty) == Tile.TNT) { dig(tx, ty, false); light(tx * B + 16, oy + ty * B + 30, 0, -120, s.team); }
            if (tile(tx, ty) == Tile.NOTE) Synth.note(rows - ty - 2);
            if (s.kind == 1) { crumbs(tx, ty, s.tile, 14); Synth.play("dig/stone1", 0.7, 1); } else Synth.play("random/bowhit1", 1, 0.6);
            return true;
        }
        return s.life <= 0;
    }

    // ---- your real icons and windows

    Icon dragged; private Pane window;

    /** Not under a window. */
    boolean shown(Icon i) { for (Pane p : panes) if (i.x > p.x && i.x < p.x + p.w && i.y > p.y && i.y < p.y + p.h) return false; return true; }
    private Icon iconAt(double x, double y) { for (Icon i : icons) if (!i.bagged && i.at(x, y) && shown(i)) return i; return null; }

    /** Looks where Windows has them, and takes over showing them. */
    private void takeIcons() {
        if (windows == null) return;
        try {
            Map<String, Icon> old = new HashMap<>();
            for (Icon i : icons) old.put(i.name, i);
            List<Icon> now = windows.icons();
            icons.clear();
            for (Icon n : now) {
                double x = n.x / scale - left0, y = n.y / scale - top0;
                Icon i = old.get(n.name);
                if (i == null) i = new Icon(n.name, n.image, n.size / scale, x, y);
                i.x = i.realX = x; i.y = i.realY = y; i.vx = i.vy = 0;
                icons.add(i);
            }
            windows.hideIcons(!icons.isEmpty());
        } catch (Throwable e) { System.err.println("No icons: " + e); try { windows.hideIcons(false); } catch (Throwable f) { /* nothing was hidden then */ } }
    }
    /** Tells Windows where they are now, and lets it show them again. What's still in your hotbar goes back where it was. */
    public void giveIcons() {
        if (windows == null) return;
        for (int n = 0; n < 9; n++) if (bar[n] instanceof Icon i) { bar[n] = i.under; i.bagged = false; i.x = i.realX; i.y = i.realY; }
        for (Icon i : icons) { i.bagged = false; i.vx = i.vy = 0; if (Math.hypot(i.x - i.realX, i.y - i.realY) > 2) { windows.moveIcon(i.name, (i.x + left0) * scale, (i.y + top0) * scale); i.realX = i.x; i.realY = i.y; } }
        windows.hideIcons(false);
    }
    public void tidy() {
        for (int n = 0; n < 9; n++) if (bar[n] instanceof Icon i) bar[n] = i.under;
        for (Icon i : icons) { i.bagged = false; i.vx = i.vy = 0; i.x = i.firstX; i.y = i.firstY; }
        say("Every icon is back where it was");
        dirty.add(new Rectangle(0, 0, w, h));
    }
    private void iconsMove(double dt) {
        for (Icon i : icons) {
            if (i.vx == 0 && i.vy == 0 || i == dragged) continue;
            double half = i.size / 2;
            i.x += i.vx * dt; i.y += i.vy * dt;
            if (i.x < half || i.x > w - half) { i.x = Math.max(half, Math.min(w - half, i.x)); i.vx *= -0.6; }
            if (i.y < half || i.y > floor - half - 16) { i.y = Math.max(half, Math.min(floor - half - 16, i.y)); i.vy *= -0.6; }
            double f = Math.exp(-dt * 2.6); i.vx *= f; i.vy *= f;
            if (Math.hypot(i.vx, i.vy) < 8) i.vx = i.vy = 0;
            dirty.add(new Rectangle((int) (i.x - 70), (int) (i.y - 50), 140, 110));
        }
    }
    private void bag(Icon i) {
        int at = bar[slot] instanceof Tile ? slot : 8;
        while (at > 0 && !(bar[at] instanceof Tile)) at--;
        if (!(bar[at] instanceof Tile)) { say("Your hotbar is full"); return; }
        i.bagged = true; i.under = bar[at]; bar[at] = i; i.vx = i.vy = 0;
        stars(i.x, i.y, 8, "particle/generic_5"); Synth.play("random/pop", 1, 0.8);
        say("Picked up " + i.name + ": put it down anywhere");
        dirty.add(new Rectangle((int) i.x - 80, (int) i.y - 60, 160, 130));
    }
    private boolean put() {
        if (!(bar[slot] instanceof Icon i)) return false;
        bar[slot] = i.under; use(slot); i.bagged = false; i.x = mouseX; i.y = Math.min(mouseY, floor - i.size / 2); Synth.play("dig/wood1", 1, 0.8); left = false;
        dirty.add(new Rectangle((int) i.x - 80, (int) i.y - 60, 160, 130));
        return true;
    }
    private void hand(boolean down) {
        if (!down) {
            if (dragged != null) { dragged.vx = mvx; dragged.vy = mvy; dragged = null; }
            if (held != null) { held.grabbed = false; held.vx = mvx; held.vy = mvy; held = null; }
            window = null; return;
        }
        mvx = mvy = 0;
        for (Actor a : actors) if (a != me && Math.abs(a.x - mouseX) < 26 * a.size && mouseY < a.y + 6 && mouseY > a.y - 76 * a.size) { held = a; a.grabbed = true; a.ground = false; return; }
        dragged = iconAt(mouseX, mouseY);
        if (dragged != null) return;
        for (Pane p : panes) if (mouseX > p.x && mouseX < p.x + p.w && mouseY > p.y && mouseY < p.y + p.h) { if (!p.max) window = p; return; }
    }
    public void showDesktop() { if (windows == null) { say("Only on Windows"); return; } for (Pane p : panes) windows.minimize(p.id); say("There's your desktop"); }

    // ---- you

    private final boolean[] keys = new boolean[1024];
    private boolean left, right, palette;
    private Icon digging; private double digT; private int digX = -1, digY = -1;
    /** What's in the nine slots: a Tool or a Tile. */
    final Object[] bar = {Actor.Tool.SWORD, Actor.Tool.PICK, Actor.Tool.BOW, Actor.Tool.PEN, Actor.Tool.HAND, Tile.PLANKS, Tile.TNT, Tile.SLIME, Tile.NOTE};
    int slot;

    void use(int s) {
        slot = Math.floorMod(s, 9);
        me.tool = bar[slot] instanceof Actor.Tool t ? t : Actor.Tool.BLOCK;
    }

    private boolean k(int... c) { for (int i : c) if (keys[i]) return true; return false; }

    private void controls(double dt) {
        me.walk = (k(KeyEvent.VK_D, KeyEvent.VK_RIGHT) ? 1 : 0) - (k(KeyEvent.VK_A, KeyEvent.VK_LEFT) ? 1 : 0);
        me.sprint = !k(KeyEvent.VK_SHIFT);
        me.jump = k(KeyEvent.VK_SPACE, KeyEvent.VK_W, KeyEvent.VK_UP);
        me.down = k(KeyEvent.VK_S, KeyEvent.VK_DOWN);
        me.aimX = mouseX; me.aimY = mouseY; me.pointing = false;
        int tx = col(mouseX), ty = row(mouseY);
        boolean close = Math.hypot(mouseX - me.x, mouseY - me.y + 27) < 260;
        if (left || right) { if (Math.abs(mouseX - me.x) > 14 && me.walk == 0) me.face = mouseX > me.x ? 1 : -1; }
        if (left) switch (me.tool) {
            case PEN, ERASER -> { me.pointing = true; pen(mouseX, mouseY, me.tool == Actor.Tool.ERASER); }
            case HAND -> me.pointing = true;
            case PICK -> { me.pointing = true; digging(tx, ty, close, dt); }
            case BOW -> { me.pointing = true; if (me.shootWait <= 0) { me.shootWait = 0.35; shoot(me, mouseX, mouseY); } }
            case BLOCK -> { me.pointing = true; build(tx, ty, close); }
            default -> me.attack();
        }
        if (right) {
            if (bar[slot] instanceof Tile || bar[slot] instanceof Icon) { me.pointing = true; digging(tx, ty, close, dt); }
            else if (tile(tx, ty) == Tile.TNT && close) { dig(tx, ty, false); light(tx * B + 16, oy + ty * B + 30, 0, -120, 0); }
            else if (tile(tx, ty) == Tile.NOTE && close) { right = false; Synth.note(rows - ty - 2); burst(tx * B + 16, oy + ty * B, 2, 0xFF7AD9, 60); }
        }
        if (!left && !right) { digX = -1; digging = null; lastX = Double.NaN; }
    }

    private void build(int tx, int ty, boolean close) {
        if (put() || !close || tile(tx, ty) != null) return;
        double bx = tx * B, by = oy + ty * B;
        Tile t = (Tile) bar[slot];
        if (t.solid() && me.x + me.half() > bx && me.x - me.half() < bx + B && me.y > by && me.y - me.tall() < by + B) return;
        place(tx, ty, t, me);
    }
    private void digging(int tx, int ty, boolean close, double dt) {
        Icon i = iconAt(mouseX, mouseY);
        if (i != null && close && tile(tx, ty) == null) {
            if (digging != i) { digging = i; digT = 0; }
            digX = -1; digT += dt * 1.6;
            if (r.nextDouble() < dt * 14) burst(mouseX, mouseY, 1, i.image.getRGB(i.image.getWidth() / 2, i.image.getHeight() / 2) & 0xFFFFFF, 80);
            if (digT >= 1) { digging = null; bag(i); left = right = false; }
            return;
        }
        digging = null;
        Tile t = tile(tx, ty);
        if (t == null || !close) { digX = -1; return; }
        if (tx != digX || ty != digY) { digX = tx; digY = ty; digT = 0; }
        digT += dt / t.hard * 1.4;
        if (r.nextDouble() < dt * 14) crumbs(tx, ty, t, 1);
        if ((digT * 6) % 1 < dt / t.hard * 8) Synth.play(t.sound(), 0.6, 0.3);
        if (digT >= 1) { dig(tx, ty, true); digX = -1; }
    }

    public void key(int code, boolean down) {
        if (code < 0 || code >= keys.length) return;
        boolean first = down && !keys[code];
        keys[code] = down;
        if (!first) return;
        helpT = Math.min(helpT, 6);
        switch (code) {
            case KeyEvent.VK_SPACE, KeyEvent.VK_W, KeyEvent.VK_UP -> me.jumpTap = true;
            case KeyEvent.VK_S, KeyEvent.VK_DOWN -> me.downTap = true;
            case KeyEvent.VK_Q, KeyEvent.VK_CONTROL -> me.dashTap = true;
            case KeyEvent.VK_E -> palette = !palette;
            case KeyEvent.VK_F -> { me.emote = (me.emote + 1) % StickRig.EMOTES.length; me.emoteT = 0; }
            case KeyEvent.VK_V -> blaze();
            case KeyEvent.VK_G -> toggleWaves();
            case KeyEvent.VK_C -> toggleCrew();
            case KeyEvent.VK_M -> { Synth.muted = !Synth.muted; say(Synth.muted ? "Sound off" : "Sound on"); }
            case KeyEvent.VK_H -> helpT = helpT > 0 ? 0 : 15;
            case KeyEvent.VK_R -> { me.look = allowed(StickProfile.random(r)); burst(me.x, me.y - 28, 20, me.look.color, 160); }
            case KeyEvent.VK_ESCAPE -> { if (palette) palette = false; else onRest.run(); }
            default -> { if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_9) use(code - KeyEvent.VK_1); }
        }
    }
    public void wheel(int n) { use(slot + n); }

    private Actor held; private double grabX, grabY, grabTime, mvx, mvy;
    public void mouse(double x, double y) {
        if (held != null) { mvx = mvx * 0.6 + (x - mouseX) * 24; mvy = mvy * 0.6 + (y - mouseY) * 24; held.x = x; held.y = y + 50; held.vx = mvx; held.vy = mvy; }
        else if (dragged != null || window != null) {
            mvx = mvx * 0.6 + (x - mouseX) * 24; mvy = mvy * 0.6 + (y - mouseY) * 24;
            if (dragged != null) { dirty.add(new Rectangle((int) dragged.x - 80, (int) dragged.y - 60, 160, 130)); dragged.x += x - mouseX; dragged.y += y - mouseY; dirty.add(new Rectangle((int) dragged.x - 80, (int) dragged.y - 60, 160, 130)); }
            else if (x != mouseX || y != mouseY) windows.push(window.id, (int) Math.round((x - mouseX) * scale), (int) Math.round((y - mouseY) * scale));
        }
        mouseX = x; mouseY = y;
    }
    /** True if that should start playing. */
    public boolean press(int button, boolean down) {
        if (!playing) {
            if (down) {
                for (Actor a : actors) if (Math.abs(a.x - mouseX) < 26 * a.size && mouseY < a.y + 6 && mouseY > a.y - 76 * a.size) { held = a; a.grabbed = true; a.ground = false; a.emote = -1; a.plan.clear(); grabX = mouseX; grabY = mouseY; grabTime = time; mvx = mvy = 0; }
                return held == null;
            }
            if (held == null) return false;
            Actor a = held; held = null; a.grabbed = false;
            a.vx = Math.max(-1200, Math.min(1200, mvx)); a.vy = Math.max(-1100, Math.min(900, mvy));
            return a == me && Math.hypot(mouseX - grabX, mouseY - grabY) < 6 && time - grabTime < 0.4;
        }
        if (down) for (Button b : buttons()) if (b.at.contains(mouseX, mouseY)) { b.run.run(); return false; }
        if (button == 1) { left = down; if (me.tool == Actor.Tool.HAND || !down) hand(down); } else if (button == 3) right = down;
        return false;
    }
    public void play(boolean on) {
        if (on != playing) { if (on) takeIcons(); else { if (dragged != null) dragged = null; window = null; giveIcons(); } }
        playing = on; left = right = false; palette = false; java.util.Arrays.fill(keys, false);
        for (Actor a : actors) a.grabbed = false;
        held = null; if (on) { me.emote = -1; me.plan.clear(); }
        dirty.add(new Rectangle(0, 0, w, h));
    }

    private record Button(Rectangle at, String label, Object icon, Runnable run) {}
    private List<Button> buttons() {
        List<Button> out = new ArrayList<>();
        int x0 = w / 2 - 9 * 20 - 90, y0 = 14;
        for (int i = 0; i < 9; i++) { int n = i; out.add(new Button(new Rectangle(x0 + i * 40, y0, 40, 40), String.valueOf(i + 1), bar[i], () -> use(n))); }
        String[] names = {"Home", waves ? "Peace" : "Waves", "Crew", "Show desktop", "Tidy icons", "Clear", "Help"};
        Runnable[] does = {() -> onHome.run(), this::toggleWaves, this::toggleCrew, this::showDesktop, this::tidy, this::clear, () -> helpT = helpT > 0 ? 0 : 15};
        int x = x0 + 9 * 40 + 14, y = y0 + 7;
        for (int i = 0; i < names.length; i++) { int ww = 18 + Assets.width(names[i], 1.5); if (x + ww > w - 4) { x = x0 + 9 * 40 + 14; y += 30; } out.add(new Button(new Rectangle(x, y, ww, 26), names[i], null, does[i])); x += ww + 6; }
        if (palette) {
            List<Object> all = new ArrayList<>(List.of(Actor.Tool.FISTS, Actor.Tool.SWORD, Actor.Tool.PICK, Actor.Tool.BOW, Actor.Tool.PEN, Actor.Tool.ERASER, Actor.Tool.HAND));
            all.addAll(List.of(Tile.ALL));
            for (int i = 0; i < all.size(); i++) { Object o = all.get(i); out.add(new Button(new Rectangle(x0 + i % 9 * 40, y0 + 62 + i / 9 * 40, 40, 40), "", o, () -> { if (bar[slot] instanceof Icon) return; bar[slot] = o; use(slot); palette = false; dirty.add(new Rectangle(0, 0, w, 300)); })); }
        }
        return out;
    }

    // ---- drawing

    private final List<Rectangle> dirty = new ArrayList<>();
    private Rectangle before = new Rectangle();
    /** What has to be painted again since last time. */
    public Rectangle changed() {
        Rectangle now = new Rectangle(-1, -1, 0, 0);
        for (Actor a : actors) grow(now, a.x, a.y - 30 * a.size, 105 * a.size);
        for (Critter c : critters) grow(now, c.x, c.y - 30, 62);
        for (Shot s : shots) grow(now, s.x, s.y, 34);
        for (Bit b : bits) grow(now, b.x, b.y, 16);
        for (Word v : words) grow(now, v.x, v.y, 30);
        if (playing) { grow(now, mouseX, mouseY, 60); now.add(new Rectangle(0, 0, w, 300)); }
        if (bannerT > -0.2) now.add(new Rectangle(0, 0, w, 300));
        Rectangle out = now.union(before);
        for (Rectangle d : dirty) out = out.union(d);
        dirty.clear(); before = now;
        return out;
    }
    private static void grow(Rectangle r, double x, double y, double by) { Rectangle q = new Rectangle((int) (x - by), (int) (y - by), (int) by * 2, (int) by * 2); if (r.width <= 0) r.setBounds(q); else r.add(q); }

    public void paint(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        if (playing) for (Icon i : icons) if (!i.bagged) icon(g, i);
        g.drawImage(still, 0, 0, null);
        if (playing) {
            if (digX >= 0) Assets.part(g, Assets.get("block/destroy_stage_" + (1 + 2 * Math.min(4, (int) (digT * 5)))), 16, 0, 0, 16, 16, digX * B, oy + digY * B, B, B);
            if (digging != null) Assets.part(g, Assets.get("block/destroy_stage_" + (1 + 2 * Math.min(4, (int) (digT * 5)))), 16, 0, 0, 16, 16, digging.x - digging.size / 2, digging.y - digging.size / 2, digging.size, digging.size);
            if (bar[slot] instanceof Tile || me.tool == Actor.Tool.PICK) { g.setColor(new Color(255, 255, 255, 130)); g.setStroke(new BasicStroke(2)); g.drawRect(col(mouseX) * B + 1, oy + row(mouseY) * B + 1, B - 2, B - 2); }
        }
        for (Critter c : critters) { Mobs.draw(g, c); if (c.hp < c.max) bar(g, c.x, c.y - c.tall() - 14, 26, c.hp / c.max, 0xE05050); }
        for (Actor a : actors) {
            if (!playing) { g.setColor(new Color(0, 0, 0, 1)); g.fillOval((int) (a.x - 24 * a.size), (int) (a.y - 74 * a.size), (int) (48 * a.size), (int) (78 * a.size)); } // so that there's something to click on
            StickPainter p = new StickPainter(); p.x = a.x; p.y = a.y; p.px = B * a.size; p.turn = a.turn; p.time = time;
            Graphics2D q = g;
            if (a.dead > 0.9) { q = (Graphics2D) g.create(); q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, 1 - (a.dead - 0.9) * 2))); }
            p.paint(q, a.look, a.rig, a.hurt > 0.7 ? Color.WHITE : null, hold(a), null);
            if (a.hp < a.maxHp && a.dead == 0) bar(g, a.x, a.y - 78 * a.size, 34 * a.size, a.hp / a.maxHp, a.team == 1 ? 0xE05050 : 0x5CD67A);
            if (a != me && a.name != null && (a.size > 1.5 || Math.hypot(mouseX - a.x, mouseY - a.y + 30) < 60)) label(g, a.name, a.x, a.y - 86 * a.size - 14, 2, 0xFFFFFF);
        }
        for (Shot s : shots) {
            if (s.kind == 4) continue; // all flames
            Graphics2D q = (Graphics2D) g.create(); q.translate(s.x, s.y);
            if (s.kind == 0) { q.rotate(Math.atan2(s.vy, s.vx)); if (Assets.get("entity/projectiles/arrow") != null) Assets.part(q, Assets.get("entity/projectiles/arrow"), 32, 0, 0, 16, 5, -26, -5, 32, 10); else { q.setStroke(new BasicStroke(3)); q.setColor(new Color(0x7A5A35)); q.drawLine(-22, 0, 4, 0); } }
            else { if (s.kind == 1) q.rotate(s.spin); s.tile.draw(q, -14, -14, 28); if (s.kind == 2 && s.life * 5 % 1 < 0.5) { q.setColor(new Color(255, 255, 255, 170)); q.fillRect(-14, -14, 28, 28); } }
            q.dispose();
        }
        for (Bit b : bits) {
            if (b.kind == 3) { Assets.part(g, Assets.get("particle/explosion_" + 2 * (int) Math.max(0, Math.min(7, 7 - b.life * 13))), 32, 0, 0, 32, 32, b.x - b.size / 2, b.y - b.size / 2, b.size, b.size); continue; }
            if (b.im != null) { double n = b.u < 0 ? b.im.getWidth() : 4; Assets.part(g, b.im, b.u < 0 ? b.im.getWidth() : 16, Math.max(0, b.u), b.v, n, b.u < 0 ? b.im.getHeight() : n, b.x - b.size / 2, b.y - b.size / 2, b.size, b.size); continue; }
            g.setColor(new Color(b.color >> 16 & 255, b.color >> 8 & 255, b.color & 255, (int) (255 * Math.min(1, Math.max(0, b.life * 3)))));
            if (b.kind == 2) { g.fillOval((int) b.x, (int) b.y, 6, 5); g.fillRect((int) b.x + 4, (int) b.y - 8, 2, 10); } else g.fillRect((int) (b.x - b.size / 2), (int) (b.y - b.size / 2), (int) b.size, (int) b.size);
        }
        for (Word v : words) label(g, v.s, v.x, v.y, 2, v.color);
        if (playing) hud(g);
        if (bannerT > 0) { int bw = Assets.width(banner, 3) + 28, by = helpT > 0 && playing ? 250 : 84; g.setColor(new Color(0xA0101010, true)); g.fillRect(w / 2 - bw / 2, by - 10, bw, 42); }
        if (bannerT > 0) label(g, banner, w / 2.0, helpT > 0 && playing ? 250 : 84, 3, 0xFFFFFF);
    }

    private StickPainter.Held hold(Actor a) {
        Object o = a == me && a.tool == Actor.Tool.BLOCK ? bar[slot] : a.tool;
        if (o == Actor.Tool.FISTS || o == Actor.Tool.HAND) return null;
        return (g, x, y, ang) -> {
            Graphics2D q = (Graphics2D) g.create(); q.translate(x, y);
            int f = Math.sin(a.turn) >= 0 ? 1 : -1;
            q.scale(a.size, a.size);
            if (o instanceof Tile t) { t.draw(q, -8, -8, 16); q.dispose(); return; }
            if (o instanceof Icon i) { q.drawImage(i.image, -14, -14, 28, 28, null); q.dispose(); return; }
            q.rotate(o == Actor.Tool.BOW || o == Actor.Tool.PEN ? ang : ang - f * 0.95);
            if (f < 0) q.scale(1, -1);
            switch ((Actor.Tool) o) {
                case SWORD -> item(q, "item/diamond_sword", 0, 34);
                case PICK -> item(q, "item/diamond_pickaxe", 0, 30);
                case BOW -> item(q, "item/bow", 0, 30);
                case PEN -> item(q, "item/brush", 0, 28);
                case ERASER -> Assets.part(q, Assets.get("block/sponge"), 16, 0, 0, 16, 16, -8, -8, 16, 16);
                case STAFF -> { item(q, "item/blaze_rod", -14, 48); Assets.part(q, Assets.get("block/command_block_front"), 16, 0, 0, 16, 16, 38, -9, 18, 18); }
                default -> {}
            }
            q.dispose();
        };
    }

    /** An item's picture lying along the x axis, its handle at 0. Bows point the other way in theirs. */
    static void item(Graphics2D g, String name, double from, double size) {
        Graphics2D q = (Graphics2D) g.create(); q.translate(from, 0);
        boolean bow = name.endsWith("bow"), brush = name.endsWith("brush"); // its bristles are where others have the handle
        if (brush) { q.translate(size * 0.9, 0); q.rotate(Math.PI); }
        q.rotate(bow ? Math.PI * 0.75 : Math.PI / 4);
        BufferedImage im = Assets.get(name);
        if (im == null) { q.setColor(new Color(0x9AD7D2)); q.setStroke(new BasicStroke(4)); q.drawLine(0, 0, (int) (size * 0.7), -(int) (size * 0.7)); }
        else Assets.part(q, im, 16, 0, 0, 16, 16, bow ? -size * 0.5 : -size * 0.18, bow ? -size * 0.5 : -size * 0.82, size, size);
        q.dispose();
    }

    private void icon(Graphics2D g, Icon i) {
        Graphics2D q = (Graphics2D) g.create();
        java.awt.geom.Area see = null;
        for (Pane p : panes) if (p.x < i.x + 60 && p.x + p.w > i.x - 60 && p.y < i.y + 70 && p.y + p.h > i.y - 50) { if (see == null) see = new java.awt.geom.Area(new Rectangle(0, 0, w, h)); see.subtract(new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(p.x, p.y, p.w, p.h))); }
        if (see != null) q.clip(see);
        q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        q.drawImage(i.image, (int) (i.x - i.size / 2), (int) (i.y - i.size / 2), (int) i.size, (int) i.size, null);
        q.setFont(new Font("Segoe UI", Font.PLAIN, 12)); FontMetrics m = q.getFontMetrics();
        String s = i.name; while (s.length() > 3 && m.stringWidth(s) > 86) s = s.substring(0, s.length() - 2); if (s.length() < i.name.length()) s += "\u2026";
        int x = (int) (i.x - m.stringWidth(s) / 2.0), y = (int) (i.y + i.size / 2 + 15);
        q.setColor(new Color(0, 0, 0, 190)); q.drawString(s, x + 1, y + 1); q.setColor(Color.WHITE); q.drawString(s, x, y);
        q.dispose();
    }

    private static void bar(Graphics2D g, double x, double y, double ww, double v, int color) {
        g.setColor(new Color(0, 0, 0, 150)); g.fillRoundRect((int) (x - ww / 2 - 1), (int) y - 1, (int) ww + 2, 6, 4, 4);
        g.setColor(new Color(color)); g.fillRoundRect((int) (x - ww / 2), (int) y, (int) (ww * Math.max(0, v)), 4, 3, 3);
    }
    private static void label(Graphics2D g, String s, double x, double y, double size, int c) { Assets.text(g, s, x - Assets.width(s, size) / 2.0, y, size, c); }

    private void hud(Graphics2D g) {
        List<Button> all = buttons();
        int i = 0, x0 = all.get(0).at.x;
        if (Assets.get("gui/sprites/hud/hotbar") != null) Assets.part(g, Assets.get("gui/sprites/hud/hotbar"), 182, 0, 0, 182, 22, x0 - 2, 12, 364, 44);
        for (Button b : all) {
            Rectangle q = b.at;
            boolean over = q.contains(mouseX, mouseY);
            if (b.icon == null) {
                if (!Assets.nine(g, over ? "gui/sprites/widget/button_highlighted" : "gui/sprites/widget/button", 200, 20, 3, q.x, q.y, q.width, q.height, 1.5)) { g.setColor(new Color(0x6F6F6F)); g.fillRect(q.x, q.y, q.width, q.height); }
                Assets.text(g, b.label, q.x + (q.width - Assets.width(b.label, 1.5)) / 2.0, q.y + 7, 1.5, over ? 0xFFFFA0 : 0xFFFFFF);
            } else {
                if (i >= 9 && !Assets.nine(g, "gui/sprites/container/slot", 18, 18, 1, q.x, q.y, q.width, q.height, 2)) { g.setColor(new Color(0x8B8B8B)); g.fillRect(q.x + 1, q.y + 1, q.width - 2, q.height - 2); }
                if (i < 9 && Assets.get("gui/sprites/hud/hotbar") == null) { g.setColor(new Color(0, 0, 0, 120)); g.fillRect(q.x + 1, q.y + 1, 38, 38); }
                if (b.icon instanceof Tile t) t.draw(g, q.x + 6, q.y + 6, 28);
                else if (b.icon instanceof Icon c) g.drawImage(c.image, q.x + 5, q.y + 5, 30, 30, null);
                else { String pic = switch ((Actor.Tool) b.icon) { case SWORD -> "item/diamond_sword"; case PICK -> "item/diamond_pickaxe"; case BOW -> "item/bow"; case PEN -> "item/brush"; case ERASER -> "block/sponge"; case HAND -> "item/lead"; default -> null; };
                    if (pic != null) Assets.part(g, Assets.get(pic), 16, 0, 0, 16, 16, q.x + 4, q.y + 4, 32, 32); else { g.setColor(new Color(me.look.colorAt(time))); g.fillOval(q.x + 11, q.y + 11, 18, 18); } }
                if (i == slot) { if (!Assets.nine(g, "gui/sprites/hud/hotbar_selection", 24, 23, 4, q.x - 4, q.y - 4, 48, 48, 2)) { g.setColor(Color.WHITE); g.setStroke(new BasicStroke(3)); g.drawRect(q.x, q.y, 39, 39); } }
            }
            i++;
        }
        for (Button b : all) if (b.icon != null && b.at.contains(mouseX, mouseY)) {
            String s = b.icon instanceof Tile t ? t.label() : b.icon instanceof Icon c ? c.name : b.icon.toString().charAt(0) + b.icon.toString().substring(1).toLowerCase();
            int ww = Assets.width(s, 2); g.setColor(new Color(0xF0100010, true)); g.fillRect(b.at.x, b.at.y + 46, ww + 14, 26); g.setColor(new Color(0x5028007F, true)); g.setStroke(new BasicStroke(2)); g.drawRect(b.at.x + 1, b.at.y + 47, ww + 12, 24); Assets.text(g, s, b.at.x + 7, b.at.y + 51, 2, 0xFFFFFF);
        }
        int x = x0 - 176;
        for (int k = 0; k < 10; k++) { double v = me.hp - k * 2; int hx = x + k * 16; Assets.part(g, Assets.get("gui/sprites/hud/heart/container"), 9, 0, 0, 9, 9, hx, 15, 18, 18); if (v > 0) Assets.part(g, Assets.get(v > 1 ? "gui/sprites/hud/heart/full" : "gui/sprites/hud/heart/half"), 9, 0, 0, 9, 9, hx, 15, 18, 18); }
        Assets.part(g, Assets.get("item/amethyst_shard"), 16, 0, 0, 16, 16, x, 36, 20, 20);
        Assets.text(g, pixels + (waves ? "   wave " + wave : ""), x + 22, 39, 2, 0xFFFFFF);
        if (helpT > 0 && !palette) {
            String[] t = {"A D move   SPACE jump, flip, wall jump   SHIFT walk", "S duck, slide, drop, slam   Q dash   F emote", "1-9 pick a slot   E all tools and blocks", "LEFT hit, dig, shoot, draw, build   RIGHT dig", "Dig your icons with the pickaxe and put them anywhere", "Lead: drag icons, windows and friends", (fire ? "V fire   " : "") + "G waves   C crew   R new look   M sound", "ESC let go: it lives on your desktop by itself"};
            int ww = 0; for (String q : t) ww = Math.max(ww, Assets.width(q, 1.5));
            g.setColor(new Color(0xC0101010, true)); g.fillRect(w / 2 - ww / 2 - 12, 64, ww + 24, 14 + t.length * 19);
            for (int k = 0; k < t.length; k++) Assets.text(g, t[k], w / 2.0 - ww / 2.0, 72 + k * 19, 1.5, 0xFFFFFF);
        }
    }
}
