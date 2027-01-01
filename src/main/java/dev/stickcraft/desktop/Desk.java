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
    /** Per block, and per dot of ink. Everything here is measured so; ui says how big that is on your screen: as big as one of your icons. */
    public static final int B = 32, I = 8;

    public record Pane(long id, double x, double y, double w, double h, boolean max) {}
    /** What the computer can tell us and do for us; all of it in screen pixels. */
    public interface Windows {
        List<Pane> list();
        void push(long id, int dx, int dy);
        void minimize(long id);
        /** Puts its corner there. */
        void place(long id, int x, int y);
        /** What it looks like, or null if it won't say. */
        BufferedImage picture(long id);
        String title(long id);
        /** Open again after minimize, or smaller again after being maximized; or maximized. */
        void restore(long id, boolean max);
        /** The icons on the desktop, with the middle of each picture. */
        List<Icon> icons() throws Exception;
        void moveIcon(String name, double x, double y);
        void hideIcons(boolean hide);
        /** How big their pictures are, in screen pixels. */
        int iconSize();
    }

    /** The screen. */
    final int W, H, FLOOR, COLS, ROWS, OY;
    /** Where we are: the screen, or something bigger that the camera moves about in. */
    int w, h, floor, cols, rows, oy, icols, irows;
    /** So many blocks more than you can see on every side, out in the real world. */
    public static final int MX = 12, MY = 12;
    Tile[] tiles;
    int[] ink;
    /** Put there out of your real inventory, so you get it back. */
    boolean[] owned;
    private BufferedImage still;
    /** Real pixels for each of ours in what we draw, and screen units for each of ours. */
    private final double view;
    public double ui = 1;
    /** Where the controls go: the main screen, in screen units. */
    public int hudX, hudY, hudW;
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
    /** The open windows as things to pick up and break. */
    final Apps apps = new Apps(this);

    /** The open windows, in our pixels, front first; filled in from outside. */
    public volatile List<Pane> panes = List.of();
    private List<Pane> seen = List.of();
    public Windows windows;
    public double scale = 1;
    /** Left edge and top of our screen, in screen pixels. */
    public double left0, top0;
    public final List<Icon> icons = new ArrayList<>();
    /** Fire was learned in the game. */
    public boolean fire;
    public int pixels, kills, bestWave;
    public Runnable onHome = () -> {}, onRest = () -> {};
    public java.util.function.BiConsumer<Integer, Integer> nudgeCursor = (a, b) -> {};

    private int wave; private double waveWait = -1, homeT; private boolean waves;
    private double respawn;
    private String banner = ""; private double bannerT;

    private static final class Shot { double x, y, vx, vy, life = 4, spin; int kind, team; Tile tile; Actor by; BufferedImage im; }
    private static final class Bit { double x, y, vx, vy, life, size; int color, kind; BufferedImage im; int u, v; }
    private static final class Word { double x, y, life = 1; String s; int color; }
    static final class Critter {
        int kind, look = 1; double x, y, vx, vy, hp, max, hurt, t, toss, fuse = -1, hopT, shootT = 1; boolean ground; int color;
        double half() { return Mobs.HALF[kind]; }
        double tall() { return Mobs.TALL[kind]; }
    }

    /** One of your screens; floor is where its taskbar starts. */
    public record Area(double x, double y, double w, double floor) {}
    private final List<Area> areas;

    public Desk(int w, int h, int floor) { this(w, h, floor, List.of(new Area(0, 0, w, floor)), 1); }
    public Desk(int w, int h, int floor, List<Area> areas, double view) {
        W = this.w = w; H = this.h = h; FLOOR = this.floor = floor; this.areas = areas; this.view = view; hudW = w;
        double low = floor; for (Area a : areas) low = Math.max(low, a.floor);
        cols = (w + B - 1) / B; int up = (floor + B - 1) / B; rows = up + (int) Math.ceil((low - floor) / B); oy = floor - up * B;
        COLS = cols; ROWS = rows; OY = oy; icols = cols * B / I; irows = rows * B / I;
        holes = new boolean[cols]; barDug = new double[cols];
        enter(room(0));
    }

    // ---- the desktop, and what's behind it

    public long seed = 20270101;
    private final Map<Integer, Behind.Room> rooms = new HashMap<>();
    Behind.Room here;
    /** Cracks in the left and right edge of the screen; at 5 it breaks. */
    final int[] cracks = new int[2];
    private static final List<Pane> NONE = List.of();

    private Behind.Room room(int i) { return rooms.computeIfAbsent(i, this::make); }
    private Behind.Room make(int i) { int k = Behind.deep(i) ? 2 : 1, c = COLS * k, q = ROWS * k; Behind.Room m = Behind.make(seed, i, c, q, c * q * (B / I) * (B / I)); if (k > 1) { m.cols = c; m.rows = q; } return m; }
    private void enter(Behind.Room m) { here = m; tiles = m.tiles; ink = m.ink; owned = m.owned;
        boolean big = m.cols > 0; cols = big ? m.cols : COLS; rows = big ? m.rows : ROWS; oy = big ? 0 : OY; w = big ? cols * B : W; h = big ? rows * B : H; floor = big ? h : FLOOR; icols = cols * B / I; irows = rows * B / I;
        int pw = (int) Math.ceil(w * view), ph = (int) Math.ceil(h * view); if (still == null || still.getWidth() != pw || still.getHeight() != ph) still = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB_PRE);
        camX = camY = camVX = camVY = 0; if (big && m.back == null) { m.light = shine(); } shade(); redrawAll(); dirty.add(new Rectangle(0, 0, w, h)); }

    // ---- the camera, where there's more than a screenful

    double camX, camY; private double camVX, camVY, ahead, shownX = -1, shownY = -1, sx = -999, sy = -999;
    private boolean roams() { return here.cols > 0; }
    /** Glides after you, looking a little ahead, without ever jumping. */
    private void camera(double dt) {
        if (!roams()) return;
        ahead += (Math.max(-110, Math.min(110, me.vx * 0.4)) - ahead) * (1 - Math.exp(-dt * 2.2));
        double tx = Math.max(0, Math.min(w - W, me.x + ahead - W / 2.0)), ty = Math.max(0, Math.min(h - FLOOR, me.y - 27 - FLOOR * 0.56)), fast = Math.abs(me.vy) > 500 ? 0.16 : 0.3;
        // a spring that never swings past
        double o = 2 / 0.32, q = o * dt, e = 1 / (1 + q + 0.48 * q * q + 0.235 * q * q * q), c = camX - tx, t = (camVX + o * c) * dt; camVX = (camVX - o * t) * e; camX = tx + (c + t) * e;
        o = 2 / fast; q = o * dt; e = 1 / (1 + q + 0.48 * q * q + 0.235 * q * q * q); c = camY - ty; t = (camVY + o * c) * dt; camVY = (camVY - o * t) * e; camY = ty + (c + t) * e;
        mouseX = sx + camX; mouseY = sy + camY;
    }
    private void lookAt(double screenX, double screenY) { camX = Math.max(0, Math.min(w - W, me.x - screenX)); camY = Math.max(0, Math.min(h - FLOOR, me.y - screenY)); camVX = camVY = 0; mouseX = sx + camX; mouseY = sy + camY; }

    /** How light it is in caves of our own: from what glows, fading with every block. */
    private byte[] shine() {
        byte[] l = new byte[cols * rows]; java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        for (int i = 0; i < l.length; i++) if (tiles[i] != null && tiles[i].glow) { l[i] = 15; q.add(i); }
        if (here.index == Behind.DEEP && exitRoom == here.index) { int i = Math.max(0, Math.min(rows - 1, row(exitY - 10))) * cols + Math.max(0, Math.min(cols - 1, col(exitX))); l[i] = 13; q.add(i); }
        while (!q.isEmpty()) {
            int i = q.poll(), c = i % cols; int n = l[i] - (tiles[i] != null && tiles[i].full && !tiles[i].glow ? 5 : 1); if (n <= 0) continue;
            for (int k : new int[]{c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, i - cols, i + cols}) if (k >= 0 && k < l.length && l[k] < n) { l[k] = (byte) n; q.add(k); }
        }
        return l;
    }
    private BufferedImage dark;
    private static int night(int light) { double d = 1 - light / 15.0; return (int) (d * d * 0.35 * 255 + d * 0.33 * 255) << 24 | 0x04030A; }
    private void shade() {
        if (here.light == null) { dark = null; return; }
        dark = new BufferedImage(cols, rows, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < cols * rows; i++) dark.setRGB(i % cols, i / cols, night(here.light[i]));
    }
    /** New light: only what changed is drawn again. */
    private void relight(byte[] now) {
        if (now == null || here.light == null || dark == null) return;
        int x0 = 9999, y0 = 9999, x1 = -1, y1 = -1;
        for (int i = 0; i < now.length; i++) if (now[i] != here.light[i]) { int c = i % cols, q = i / cols; dark.setRGB(c, q, night(now[i])); x0 = Math.min(x0, c); x1 = Math.max(x1, c); y0 = Math.min(y0, q); y1 = Math.max(y1, q); }
        here.light = now; if (x1 >= 0) redraw((x0 - 1) * B, oy + (y0 - 1) * B, (x1 - x0 + 3) * B, (y1 - y0 + 3) * B);
    }
    public int room() { return here.index; }
    boolean outside() { return here.index != 0; }
    private List<Pane> panes() { return outside() ? NONE : panes; }

    /** The lowest you can stand there. */
    double floorAt(double x) { if (!outside()) for (Area a : areas) if (x >= a.x && x < a.x + a.w) return a.floor; return floor; }
    /** Columns where the taskbar has been dug through, and how far you are with the others. */
    final boolean[] holes; private final double[] barDug;
    boolean holeAt(double x) { int c = col(x); return !outside() && c >= 0 && c < cols && holes[c]; }
    /** The taskbar, or the very edge of the screen if it hides: the column there, or -1. */
    private int bar(double x, double y) {
        if (outside() || x < 0 || x >= w || y >= h + 40) return -1;
        double f = floorAt(x); for (Area a : areas) if (x >= a.x && x < a.x + a.w && a.floor > f + 1) return -1; // another screen is under this one
        return y < f - (h - f < 10 ? 8 : 0) || holes[col(x)] ? -1 : col(x);
    }
    private void digBar(int c, double by) {
        if (c < 0 || c >= cols || holes[c]) return;
        double x = c * B + 16, y = floorAt(x);
        if ((barDug[c] += by) < 1) return;
        holes[c] = true; digX = -1; Synth.play("dig/stone1", 0.7, 1); Synth.play("random/glass1", 0.7, 0.6);
        burst(x, y + 6, 26, 0x9AA4B5, 260); crumbs(c, row(y + 2), Tile.STONE, 16); redraw(c * B - 4, (int) y - 10, B + 8, h - (int) y + 10);
        if (!fell) { fell = true; say("Jump in!"); }
    }
    private boolean fell;
    private boolean wall(double x, double y) {
        if (x < 0 || x >= w) return true;
        if (outside()) return y >= floor;
        if (y >= floorAt(x) && holes[col(x)]) return false;
        double top = 1e9; boolean in = false;
        for (Area a : areas) if (x >= a.x && x < a.x + a.w) { top = Math.min(top, a.y); in |= y >= a.y && y < a.floor; }
        return !in && !(y < top);
    }

    /** Through the edge: -1 to the left, 1 to the right. */
    private void leaveBy(int side) {
        go(here.index + side, side);
    }
    private void go(int to, int side) {
        if (real && to != 0 && (!outside() || here.back != null)) { // ask the game what's there
            if (time < askedRoom) return;
            askedRoom = time + 1.5; going = true; goTo = to; goSide = side; tell("ROOM " + to + " " + (COLS + 2 * MX) + " " + (ROWS + 2 * MY)); return;
        }
        if (real) tell("ROOM 0 0 0");
        through(to, side);
    }
    private double askedRoom = -9; private boolean going; private int goTo, goSide;

    /** What the game sees: room|first column|highest row|sky|what's in front|what's behind|how light, as numbers of the list after that. Or nothing: not loaded. */
    public void world(String line) {
        String[] v = line.split("\\|", -1);
        if (v.length < 8) { boolean deep = going && goTo == Behind.DEEP && !outside(); going = false; if (deep) through(goTo, 0); else say("The world isn't loaded that far"); return; } // solid rock down there: then caves of our own
        int room = Integer.parseInt(v[0]);
        if (!going && room != here.index) return;
        String[] names = v[7].split(","); Tile[] list = new Tile[names.length];
        for (int i = 0; i < names.length; i++) list[i] = Tile.of("world:" + names[i]);
        int x0 = Integer.parseInt(v[1]), high = Integer.parseInt(v[2]), C = COLS + 2 * MX, Q = ROWS + 2 * MY, n = C * Q; moving = false;
        Tile[] front = new Tile[n], back = new Tile[n]; byte[] light = new byte[n];
        for (int i = 0; i < n; i++) { front[i] = at(list, v[4], i); back[i] = at(list, v[5], i); light[i] = (byte) (v[6].charAt(i) - 'a'); }
        if (going) {
            going = false; if (goTo != room) return;
            Behind.Room m = new Behind.Room(); m.index = room; m.cols = C; m.rows = Q; m.x0 = x0; m.high = high; m.sky = Integer.parseInt(v[3]); m.tiles = front; m.back = back; m.light = light; m.owned = new boolean[n]; m.ink = new int[n * (B / I) * (B / I)];
            recent.clear(); fresh = new boolean[n]; rooms.put(room, m); through(room, goSide); return;
        }
        recent.removeIf(k -> time - k[2] > 0.5); // what you only just did, the game may not know yet
        for (double[] k : recent) { int c = (int) k[0] - x0, q = high - (int) k[1], oc = (int) k[0] - here.x0, oq = here.high - (int) k[1]; if (c >= 0 && q >= 0 && c < C && q < Q && oc >= 0 && oq >= 0 && oc < C && oq < Q) front[q * C + c] = tiles[oq * C + oc]; }
        int dc = x0 - here.x0, dr = here.high - high; here.sky = Integer.parseInt(v[3]);
        if (dc != 0 || dr != 0) scroll(dc, dr);
        here.x0 = x0; here.high = high;
        for (int i = 0; i < n; i++) if (tiles[i] != front[i] || here.back[i] != back[i]) { tiles[i] = front[i]; here.back[i] = back[i]; fresh[i] = true; } else fresh[i] = false;
        for (int i = 0; i < n; i++) if (here.light[i] != light[i]) { here.light[i] = light[i]; dark.setRGB(i % C, i / C, night(light[i])); for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int c = i % C + a, q = i / C + b; if (c >= 0 && q >= 0 && c < C && q < Q) fresh[q * C + c] = true; } }
        for (int q = 0; q < Q; q++) for (int c = 0; c < C; c++) if (fresh[q * C + c]) { int e = c; while (e + 1 < C && fresh[q * C + e + 1]) e++; redraw(c * B, q * B, (e - c + 1) * B, B); c = e; } // a strip at a time
    }
    private boolean[] fresh = new boolean[0];
    private final List<double[]> recent = new ArrayList<>();
    private boolean moving;
    /** The game gave us another piece of the world: everything here moves over by that many blocks, and on the screen nothing does. */
    private void scroll(int dc, int dr) {
        Tile[] t = new Tile[cols * rows], b = new Tile[cols * rows]; byte[] l = new byte[cols * rows]; int[] k = new int[ink.length]; int f = B / I;
        for (int q = 0; q < rows; q++) for (int c = 0; c < cols; c++) { int oc = c + dc, oq = q + dr; if (oc < 0 || oq < 0 || oc >= cols || oq >= rows) { t[q * cols + c] = Tile.BEDROCK; continue; } int i = oq * cols + oc; t[q * cols + c] = tiles[i]; b[q * cols + c] = here.back[i]; l[q * cols + c] = here.light[i]; }
        for (int q = 0; q < irows; q++) for (int c = 0; c < icols; c++) { int oc = c + dc * f, oq = q + dr * f; if (oc >= 0 && oq >= 0 && oc < icols && oq < irows) k[q * icols + c] = ink[oq * icols + oc]; }
        here.tiles = tiles = t; here.back = b; here.light = l; here.ink = ink = k; shade();
        double px = B * view; Graphics2D g = still.createGraphics();
        if (Math.abs(px - Math.rint(px)) < 1e-6) { int sx = -dc * (int) Math.rint(px), sy = -dr * (int) Math.rint(px); g.copyArea(0, 0, still.getWidth(), still.getHeight(), sx, sy); g.dispose(); } else { g.dispose(); redrawAll(); }
        double x = -dc * B, y = -dr * B;
        for (Being q : beings.values()) { q.x += x; q.y += y; q.tx += x; q.ty += y; } for (Actor a : actors) { a.x += x; a.y += y; } for (Critter c : critters) { c.x += x; c.y += y; } for (Shot q : shots) { q.x += x; q.y += y; } for (Bit q : bits) { q.x += x; q.y += y; } for (Word q : words) { q.x += x; q.y += y; }
        critters.removeIf(c -> c != apps.load && (c.x < 0 || c.x > w || c.y < 0 || c.y > h)); if (hook != null && !hook.cursor) { hook.x += x; hook.y += y; }
        exitX += x; exitY += y; camX += x; camY += y; shownX += x * view; shownY += y * view; mouseX = sx + camX; mouseY = sy + camY; digX = digX < 0 ? -1 : digX - dc; digY -= dr;
    }
    /** Asks for more of the world before the camera gets to the end of what we have. */
    private void wander() {
        if (moving && time < askedRoom) return;
        int dx = camX < 5 * B ? -8 : camX > w - W - 5 * B ? 8 : 0, dy = camY < 5 * B ? -8 : camY > h - FLOOR - 5 * B ? 8 : 0;
        if (dx == 0 && dy == 0) return;
        moving = true; askedRoom = time + 0.5; tell("MOVE " + dx + " " + dy);
    }
    private static Tile at(Tile[] l, String s, int i) { int n = (s.charAt(i * 2) - 35) * 90 + s.charAt(i * 2 + 1) - 35; return n == 0 ? null : l[n - 1]; }

    /** Somewhere to stand there, as near to that height as can be. */
    private double spot(double x, double y) {
        for (double d = 0; d < floor; d += 8) for (int k = -1; k <= 1; k += 2) { double q = y + d * k; if (q > oy + 70 && q <= floor && free(x, q, 9, 54) && !free(x, q + 8, 9, 20)) return q; }
        return ground(x);
    }

    /** Where there's room for you under ground, as near to that column and the middle of the screen as can be. */
    private double[] hollow(double x) {
        double best = 1e9; double[] at = null;
        for (int ty = 2; ty < rows; ty++) for (int tx = 0; tx < cols; tx++) {
            double cx = tx * B + 16, cy = oy + ty * B; if (tile(tx, ty) == null || !tile(tx, ty).solid || !free(cx, cy - 1, 9, 54)) continue;
            double q = Math.abs(cx - x) + Math.abs(cy - h * 0.55); if (q < best) { best = q; at = new double[]{cx, cy}; }
        }
        return at;
    }
    /** Under the taskbar: where the way up is. */
    double exitX, exitY; private double upT; private int exitRoom;

    private void through(int to, int side) {
        apps.drop(); hook = null;
        List<Actor> with = new ArrayList<>();
        for (Actor a : actors) if (a.team == 0 && (a == me || Math.abs(a.x - me.x) < 500)) with.add(a);
        actors.removeIf(a -> a.team == 1); critters.clear(); shots.clear(); bits.clear();
        if (waves) { waves = false; }
        int old = here.index; double atX = me.x, atY = me.y;
        enter(room(to));
        if (Behind.deep(to) && side == 0) {
            double[] at = hollow(w / 2.0); if (at == null) at = new double[]{me.x, oy + 2 * B};
            exitX = at[0]; exitY = at[1]; exitRoom = to;
            for (Actor a : actors) if (a == me || with.contains(a)) { a.plan.clear(); a.x = at[0]; a.y = at[1]; a.vx = a.vy = 0; }
            say("Caves"); tip("world"); did("caves"); foeT = 5; if (here.back == null) relight(shine()); lookAt(W / 2.0, FLOOR * 0.35); Synth.play("mob/endermen/portal", 0.6, 0.5); dirty.add(new Rectangle(0, 0, w, h)); return;
        }
        if (world()) { // out into the open, at the edge you came through; from there on the camera comes along
            double x = w / 2.0 + side * B, y = spot(x, h / 2.0); exitX = x; exitY = y; exitRoom = to;
            for (Actor a : actors) if (a == me || with.contains(a)) { a.plan.clear(); a.x = x; a.y = y; a.vy = 0; }
            lookAt(side < 0 ? W - 40 : 40, Math.max(120, Math.min(FLOOR - 40, atY))); say("Your world"); tip("world"); foeT = 5; Synth.play("mob/endermen/portal", 0.8, 0.5); return;
        }
        for (Actor a : actors) { if (!with.contains(a) && a != me) continue; a.plan.clear(); a.x = side < 0 ? w - a.half() - 10 : a.half() + 10; double at = world() ? spot(a.x, old == 0 ? oy + rows * B / 2.0 : a.y) : ground(a.x); a.y = outside() || Math.abs(a.y - at) > 120 ? at : a.y; a.vy = 0; }
        say(Behind.deep(to) ? "" : world() ? old == 0 ? "Out in your real world" : "" : Behind.NAME[Behind.biome(here.index)]); foeT = 5;
        Synth.play("mob/endermen/portal", 0.8, 0.5);
        dirty.add(new Rectangle(0, 0, w, h));
    }
    /** The first spot from the top with something under it. */
    private double ground(double x) { for (double y = 60; y < floorAt(x); y += 4) if (!free(x, y + 4, 9, 20)) return y; return floorAt(x); }
    void comeBack() {
        if (!outside()) return;
        boolean left = here.index < 0, deep = Behind.deep(here.index); int hole = -1; hook = null; going = false;
        if (deep) for (int c = 0; c < COLS; c++) if (holes[c] && (hole < 0 || Math.abs(c * B - fellX) < Math.abs(hole * B - fellX))) hole = c;
        apps.drop();
        if (real) tell("ROOM 0 0 0");
        critters.clear(); shots.clear(); actors.removeIf(a -> a.team == 1);
        enter(room(0));
        for (Actor a : actors) { a.x = left ? 40 : w - 40; if (hole >= 0) { int c = hole; while (c < cols && holes[c]) c++; if (c >= cols) { c = hole; while (c > 0 && holes[c]) c--; } a.x = c * B + 16; } a.y = ground(a.x); a.vx = a.vy = 0; a.plan.clear(); }
        dirty.add(new Rectangle(0, 0, w, h));
    }
    private double foeT = 5, fellX;

    /** Hitting the edge of the screen. */
    private boolean smash(Actor a) {
        if (a != me || outside()) return false;
        int side = a.face < 0 ? 0 : 1; double edge = side == 0 ? 0 : w;
        if (Math.abs(a.x - edge) > 34 || cracks[side] >= 5) return false;
        cracks[side]++;
        double y = a.y - 30;
        Synth.play("random/glass1", cracks[side] < 5 ? 1.5 : 0.7, 1);
        for (int i = 0; i < (cracks[side] < 5 ? 8 : 60); i++) { Bit b = bit(edge, y + r.nextInt(70) - 35, 0xDDF4FF); b.vx = (side == 0 ? 1 : -1) * r.nextInt(400); b.vy = r.nextInt(400) - 260; b.size = 3 + r.nextInt(7); b.life = 0.9; }
        if (cracks[side] == 5) { say("Walk through!"); did("edge"); Synth.play("random/explode1", 1.5, 0.4); }
        dirty.add(new Rectangle(side == 0 ? 0 : w - 80, (int) floorAt(a.x) - 200, 80, 210));
        return true;
    }

    // ---- blocks and ink

    Tile tile(int tx, int ty) { return tx < 0 || ty < 0 || tx >= cols || ty >= rows ? null : tiles[ty * cols + tx]; }
    int col(double x) { return (int) Math.floor(x / B); }
    int row(double y) { return (int) Math.floor((y - oy) / B); }
    Tile tileAt(double x, double y) { return tile(col(x), row(y)); }
    boolean climb(double x, double y) { Tile t = tileAt(x, y); return t != null && (t.climb || t.fluid); }
    boolean wet(double x, double y) { Tile t = tileAt(x, y); return t != null && t.fluid; }
    /** Out in the real world, where only you can change things, and the game does it. */
    boolean world() { return real && outside() && here.back != null; }

    private boolean solid(double x, double y) {
        if (wall(x, y)) return true;
        if (y < oy) return false;
        Tile t = tileAt(x, y);
        if (t != null && t.solid()) return true;
        if (!outside()) for (Icon i : icons) if (!i.bagged && i != dragged && i != apps.load && i != falling && i.at(x, y) && shown(i)) return true;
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
        if (tx < 0 || ty < 0 || tx >= cols || ty >= rows || tile(tx, ty) != null || wall(tx * B + 16, oy + ty * B + 16)) return false;
        if (t == Tile.SAND) while (ty + 1 < rows && tile(tx, ty + 1) == null && !wall(tx * B + 16, oy + ty * B + 48)) ty++;
        tiles[ty * cols + tx] = t; owned[ty * cols + tx] = false; placed = ty * cols + tx;
        around(tx, ty);
        crumbs(tx, ty, t, 3);
        if (t == Tile.NOTE) Synth.note((rows - ty) - 2); else Synth.play(t.sound(), 0.8, 0.7);
        return true;
    }

    private int placed;
    /** That block and its neighbors, whose edges and light it changes. */
    private void around(int tx, int ty) { if (!outside()) { redraw(tx * B, oy + ty * B, B, B); return; } redraw((tx - 1) * B, oy + (ty - 1) * B, 3 * B, 3 * B); if (roams() && here.back == null) relight(shine()); }
    Tile dig(int tx, int ty, boolean loud) {
        Tile t = tile(tx, ty);
        if (t == null) return null;
        if (t == Tile.BEDROCK || world() && !mining) return null;
        if (world()) { recent.add(new double[]{here.x0 + tx, here.high - ty, time}); tell("DIG " + (here.x0 + tx) + " " + (here.high - ty) + " " + Math.min(slot, 8)); touched = time; asked = false; }
        tiles[ty * cols + tx] = null;
        if (owned[ty * cols + tx]) { owned[ty * cols + tx] = false; tell("GIVE " + t.id + " 1"); text(tx * B + 16, oy + ty * B, "+1", 0xFFFFFF); }
        else if (outside() && !world() && t != Tile.TNT) found(t, tx * B + 16, oy + ty * B);
        around(tx, ty);
        crumbs(tx, ty, t, loud ? 12 : 4);
        if (loud) Synth.play(t.sound(), 0.8 + r.nextDouble() * 0.2, 1);
        Tile up = tile(tx, ty - 1);
        if (up == Tile.SAND) { tiles[(ty - 1) * cols + tx] = null; redraw(tx * B, oy + (ty - 1) * B, B, B); dropSand(tx, ty); int a = ty - 2; while (tile(tx, a) == Tile.SAND) { tiles[a * cols + tx] = null; redraw(tx * B, oy + a * B, B, B); dropSand(tx, a + 1); a--; } }
        return t;
    }
    private void dropSand(int tx, int ty) { while (ty + 1 < rows && tile(tx, ty + 1) == null) ty++; tiles[ty * cols + tx] = Tile.SAND; redraw(tx * B, oy + ty * B, B, B); }

    /** Something natural was dug up behind the screen. */
    private void found(Tile t, double x, double y) {
        if (t == Tile.BARREL) { int n = 2 + r.nextInt(5); pixels += n; text(x, y, "+" + n + " pixels", 0xC9A6FF); stars(x, y, 10, "particle/glitter_5"); Synth.play("random/levelup", 1, 0.6); return; }
    }
    private boolean mining;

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

    private static final int[] SKY = {0, 0x86B4FF, 0x9CC4FF, 0xB9CFE8, 0x2E0B0B, 0x0D0B12};
    /** Behind everything out there, and it doesn't move with the camera. */
    private void sky(Graphics2D g) {
        int biome = Behind.biome(here.index);
        if (world()) { Color c = new Color(here.sky); g.setPaint(c.getBlue() < 40 ? c : new java.awt.GradientPaint(0, 0, c, 0, FLOOR, new Color(Math.min(255, c.getRed() + 50), Math.min(255, c.getGreen() + 40), Math.min(255, c.getBlue() + 20)))); g.fillRect(0, 0, W, FLOOR); return; }
        g.setColor(new Color(SKY[biome])); g.fillRect(0, 0, W, FLOOR);
        if (biome == Behind.NETHER || biome == Behind.CAVE) return;
        Assets.part(g, Assets.glow("environment/sun"), 32, 0, 0, 32, 32, W * 0.72 - here.index * 60, 30, 130, 130);
        Graphics2D q = (Graphics2D) g.create(); q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.75f)); Assets.part(q, Assets.get("environment/clouds"), 256, Math.floorMod(here.index * 29, 190), 40, 60, 9, 0, 40, W, W * 9 / 60.0); q.dispose();
    }
    private boolean full(int tx, int ty) { Tile t = tile(tx, ty); return t != null && t.full && t.solid; }
    /** A hole goes back a block: its walls throw a shadow on what's behind, and the blocks around it have an edge. */
    private void depth(Graphics2D g, int tx, int ty) {
        int x = tx * B, y = oy + ty * B, n = 11; Color a = new Color(0, 0, 0, 120), b = new Color(0, 0, 0, 0);
        if (full(tx, ty - 1)) { g.setPaint(new java.awt.GradientPaint(0, y, a, 0, y + n + 5, b)); g.fillRect(x, y, B, n + 5); }
        if (full(tx, ty + 1)) { g.setPaint(new java.awt.GradientPaint(0, y + B, a, 0, y + B - n, b)); g.fillRect(x, y + B - n, B, n); }
        if (full(tx - 1, ty)) { g.setPaint(new java.awt.GradientPaint(x, 0, a, x + n, 0, b)); g.fillRect(x, y, n, B); }
        if (full(tx + 1, ty)) { g.setPaint(new java.awt.GradientPaint(x + B, 0, a, x + B - n, 0, b)); g.fillRect(x + B - n, y, n, B); }
    }
    private void edge(Graphics2D g, int tx, int ty) {
        int x = tx * B, y = oy + ty * B;
        if (!full(tx, ty - 1)) { g.setColor(new Color(255, 255, 255, 46)); g.fillRect(x, y, B, 3); }
        if (!full(tx, ty + 1)) { g.setColor(new Color(0, 0, 0, 90)); g.fillRect(x, y + B - 3, B, 3); }
        g.setColor(new Color(0, 0, 0, 50)); if (!full(tx - 1, ty)) g.fillRect(x, y, 2, B); if (!full(tx + 1, ty)) g.fillRect(x + B - 2, y, 2, B);
    }

    private void redraw(int x, int y, int ww, int hh) {
        Graphics2D g = still.createGraphics();
        g.scale(view, view); g.setClip(x, y, ww, hh);
        g.setComposite(AlphaComposite.Clear); g.fillRect(x, y, ww, hh);
        g.setComposite(AlphaComposite.SrcOver);
        int biome = Behind.biome(here.index);
        if (!outside()) for (int c = Math.max(0, col(x)); c <= Math.min(cols - 1, col(x + ww - 1)); c++) if (holes[c]) { // down into the dark
            int f = (int) floorAt(c * B + 1), deep = Math.max(8, h - f); if (h - f < 8) f = h - 8;
            for (int k = f; k < h; k += B) Tile.STONE.draw(g, c * B, k, B);
            g.setPaint(new java.awt.GradientPaint(0, f, new Color(0, 0, 0, 120), 0, f + deep, new Color(4, 3, 8, 250))); g.fillRect(c * B, f, B, deep);
            g.setColor(new Color(0xC8D2E0)); Random q = new Random(c);
            for (int s = 0; s < 2; s++) if (c + s * 2 - 1 < 0 || c + s * 2 - 1 >= cols || !holes[c + s * 2 - 1]) for (int k = f; k < h; k += 5) g.fillRect(s == 0 ? c * B : c * B + B - 2 - q.nextInt(4), k, 2 + q.nextInt(3), 5);
        }
        for (int ty = Math.max(0, row(y)); ty <= row(y + hh - 1); ty++) for (int tx = Math.max(0, col(x)); tx <= col(x + ww - 1); tx++) {
            Tile t = tile(tx, ty);
            if (here.top != null && tx < cols && ty < rows && ty >= here.top[tx] && (t == null || t == Tile.LADDER || t == Tile.GLASS || t == Tile.LEAVES)) { // the back of the hole
                (biome == Behind.NETHER ? Tile.NETHERRACK : biome != Behind.CAVE && ty < here.top[tx] + 4 ? biome == Behind.DESERT ? Tile.SANDSTONE : Tile.DIRT : Tile.STONE).draw(g, tx * B, oy + ty * B, B); g.setColor(new Color(0, 0, 0, 115)); g.fillRect(tx * B, oy + ty * B, B, B);
            }
            if (here.back != null && tx < cols && ty < rows && (t == null || !t.full) && here.back[ty * cols + tx] != null) { here.back[ty * cols + tx].draw(g, tx * B, oy + ty * B, B); g.setColor(new Color(0, 0, 0, 95)); g.fillRect(tx * B, oy + ty * B, B, B); }
            if (outside() && (t == null || !t.full) && (here.back != null ? tx < cols && ty < rows && here.back[ty * cols + tx] != null : here.top != null && tx < cols && ty < rows && ty >= here.top[tx])) depth(g, tx, ty);
            if (t != null) { t.draw(g, tx * B, oy + ty * B, B); if (outside() && t.full && t.solid) edge(g, tx, ty); }
        }
        if (dark != null && outside()) { // the light: from the middle of one block to the next, and only on what's there
            g.setComposite(AlphaComposite.SrcAtop); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int c0 = Math.max(0, x / B - 2), r0 = Math.max(0, (y - oy) / B - 2), c1 = Math.min(cols, (x + ww) / B + 3), r1 = Math.min(rows, (y + hh - oy) / B + 3);
            if (c1 > c0 && r1 > r0) g.drawImage(dark, c0 * B, oy + r0 * B, c1 * B, oy + r1 * B, c0, r0, c1, r1, null);
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int iy = Math.max(0, (y - oy) / I - 1); iy <= Math.min(irows - 1, (y + hh - oy) / I + 1); iy++) for (int ix = Math.max(0, x / I - 1); ix <= Math.min(icols - 1, (x + ww) / I + 1); ix++) {
            int c = ink[iy * icols + ix];
            if (c != 0) { g.setColor(new Color(c)); g.fillOval(ix * I - 2, oy + iy * I - 2, 12, 12); }
        }
        g.dispose();
        dirty.add(new Rectangle(x, y, ww, hh));
    }
    private void redrawAll() { redraw(0, 0, w, h); }

    public void clear() {
        if (outside()) { say("That only works on your desktop"); return; }
        Map<String, Integer> back = new HashMap<>();
        for (int i = 0; i < tiles.length; i++) { if (owned[i] && tiles[i] != null) back.merge(tiles[i].id, 1, Integer::sum); owned[i] = false; tiles[i] = null; }
        back.forEach((id, n) -> tell("GIVE " + id + " " + n));
        java.util.Arrays.fill(ink, 0); java.util.Arrays.fill(cracks, 0); java.util.Arrays.fill(holes, false); java.util.Arrays.fill(barDug, 0); redrawAll();
    }

    public void save(File f) {
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(f)))) {
            o.writeInt(-3); o.writeInt(COLS); o.writeInt(ROWS); o.writeLong(seed); o.writeInt(cracks[0]); o.writeInt(cracks[1]); for (boolean b : holes) o.writeBoolean(b);
            List<Tile> used = new ArrayList<>();
            List<Behind.Room> keep = new ArrayList<>(); for (Behind.Room m : rooms.values()) if (!real || m.index == 0) keep.add(m);
            for (Behind.Room m : keep) for (Tile t : m.tiles) if (t != null && !used.contains(t)) used.add(t);
            o.writeInt(used.size());
            for (Tile t : used) { o.writeUTF(t.id); o.writeUTF(t.label); o.writeUTF(t.texture); o.writeInt(t.color); o.writeDouble(t.hard); o.writeBoolean(t.solid); o.writeUTF(t.sound); }
            o.writeInt(keep.size());
            for (Behind.Room m : keep) {
                o.writeInt(m.index);
                for (int i = 0; i < m.tiles.length; i++) { o.writeShort(used.indexOf(m.tiles[i])); o.writeBoolean(m.owned[i]); }
                for (int i : m.ink) o.writeInt(i);
            }
        } catch (Exception e) { System.err.println("Couldn't save the desktop: " + e); }
    }
    /** False if there's nothing to go on with: then whatever you had built is yours again. */
    public boolean open(File f) {
        if (!f.isFile()) return false;
        try (DataInputStream i = new DataInputStream(new GZIPInputStream(new FileInputStream(f)))) {
            int kind = i.readInt(); if (kind != -2 && kind != -3 || i.readInt() != COLS || i.readInt() != ROWS) return false;
            seed = i.readLong(); cracks[0] = i.readInt(); cracks[1] = i.readInt(); if (kind == -3) for (int n = 0; n < COLS; n++) holes[n] = i.readBoolean();
            Tile[] used = new Tile[i.readInt()];
            for (int n = 0; n < used.length; n++) { String id = i.readUTF(), label = i.readUTF(), tex = i.readUTF(); int c = i.readInt(); double hard = i.readDouble(); boolean solid = i.readBoolean(); used[n] = Tile.real(id, label, tex, c, hard, solid, i.readUTF()); }
            Map<Integer, Behind.Room> in = new HashMap<>();
            for (int k = i.readInt(); k > 0; k--) {
                Behind.Room m = make(i.readInt());
                for (int n = 0; n < m.tiles.length; n++) { int t = i.readShort(); m.tiles[n] = t < 0 ? null : used[t]; m.owned[n] = i.readBoolean(); }
                for (int n = 0; n < m.ink.length; n++) m.ink[n] = i.readInt();
                in.put(m.index, m);
            }
            rooms.clear(); rooms.putAll(in); enter(room(0));
            return true;
        } catch (Exception e) { System.err.println("Couldn't open the desktop: " + e); return false; }
    }

    // ---- moving about

    boolean slick(Actor a) { return false; }

    /** The top of a window counts where nothing in front covers it. */
    private Pane ledge(double x, double from, double to) {
        List<Pane> ps = panes();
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
            a.x = Math.max(half, Math.min(w - half - 1, a.x)); a.y = Math.min(a.y, floorAt(a.x));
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
        List<Pane> ps = panes();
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
        if (a == me) for (Being b : beings.values()) if (near(a, b.x, b.y, b.w / 2, b.h, reach)) { any = true; b.hurt = 1; tell("HIT " + b.id + " " + Math.min(slot, 8)); stars(b.x, b.y - b.h * 0.6, combo == 3 ? 12 : 5, "particle/critical_hit"); Synth.play("entity/player/attack/strong1", 1, 0.8); }
        for (int ty = row(a.y - 50); ty <= row(a.y - 6); ty++) {
            int tx = col(a.x + a.face * 28);
            if (tile(tx, ty) == Tile.TNT) { dig(tx, ty, false); light(tx * B + 16, oy + ty * B + 30, a.face * 120, -160, a.team); }
            if (tile(tx, ty) == Tile.NOTE) { Synth.note(rows - ty - 2); burst(tx * B + 16, oy + ty * B, 2, 0xFF7AD9, 60); }
        }
        if (a == me && a.down && !outside()) digBar(col(a.x + a.face * 20), 0.34);
        boolean broke = !any && smash(a);
        if (a == me && playing && set.windows && !any && !broke && windows != null) { // the window you aim at
            Pane p = apps.at(mouseX, mouseY);
            if (p != null && Math.hypot(mouseX - a.x, mouseY - a.y + 27) < 190 && iconAt(mouseX, mouseY) == null) { apps.crack(p, mouseX, mouseY, (a.tool == Actor.Tool.PICK ? 3 : a.tool == Actor.Tool.SWORD ? 2 : 1) * (combo == 3 ? 2 : 1), a.face * 500); if (combo == 3) { Pane q = apps.at(mouseX, mouseY); if (q != null && q.id == p.id && !q.max) apps.fling(q, a.face * 620, -380, false); } return; }
        }
        if (playing && !outside() && set.icons) for (Icon i : icons) if (!i.bagged && shown(i) && near(a, i.x, i.y + i.size / 2, i.size / 2, i.size, reach)) { i.vx += a.face * (combo == 3 ? 260 : 420) * (combo >= 2 ? 1.6 : 0.6); i.vy -= combo == 3 ? 900 : 90; stars(i.x, i.y, 4, "particle/critical_hit"); Synth.play("entity/player/attack/strong1", 1, 0.6); }
        if (a == me && set.windows && playing) {
            List<Pane> ps = panes();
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
        if (a == me && a.standing instanceof Long id) for (Pane p : panes()) if (p.id == id) { apps.crack(p, a.x, a.y, 4, 0); break; }
        if (a == me && a.standing == null && a.y >= floorAt(a.x) - 3) for (int c = -1; c <= 1; c++) digBar(col(a.x) + c, c == 0 ? 0.5 : 0.25);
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
        if (!outside()) { for (Pane p : panes()) { double qx = Math.max(p.x, Math.min(p.x + p.w, x)), qy = Math.max(p.y, Math.min(p.y + p.h, y)); if (Math.hypot(qx - x, qy - y) < rad * 1.2) { apps.crack(p, qx, qy, 5, (p.x + p.w / 2 - x) * 2); if (!p.max) apps.fling(p, Math.signum(p.x + p.w / 2 - x) * 420, -420, false); } } if (y + rad > floorAt(x)) for (int c = col(x - rad * 0.6); c <= col(x + rad * 0.6); c++) digBar(c, 1); }
        for (int ty = row(y - rad); ty <= row(y + rad); ty++) for (int tx = col(x - rad); tx <= col(x + rad); tx++) {
            Tile t = tile(tx, ty);
            if (t == null || t == Tile.OBSIDIAN || t == Tile.BEDROCK || world() || Math.hypot(tx * B + 16 - x, oy + ty * B + 16 - y) > rad) continue;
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
        if (set.numbers) text(c.x, c.y - 40, String.valueOf((int) Math.ceil(dmg)), 0xFFE08A); stars(c.x, c.y - 16, 3, "particle/damage");
        if (c.hp <= 0 && critters.remove(c)) { kills++; pixels += 1; stars(c.x, c.y - 20, 12, "particle/generic_5"); Synth.play(c.kind == 0 ? "mob/slime/small1" : "mob/" + Mobs.NAME[c.kind] + "/death", 1, 0.8); Synth.play("random/orb", 1, 0.3); }
    }
    void died(Actor a) {
        if (a.team == 1) { kills++; pixels += a.size > 1.5 ? 25 : 3; }
        if (a == me) {
            if (real) for (int i = 0; i < 36; i++) if (inv[i].kind.equals("totem") && !inv[i].none()) { spend(i, "USE"); a.dead = 0; a.hp = 10; say("The totem saved you"); stars(a.x, a.y - 30, 40, "particle/glitter_5"); Synth.play("random/levelup", 0.7, 1); return; }
            say("Redrawing..."); respawn = 2;
        }
        Synth.play("random/pop", 0.6, 1);
    }

    void text(double x, double y, String s, int color) { Word v = new Word(); v.x = x + r.nextInt(16) - 8; v.y = y; v.s = s; v.color = color; words.add(v); }
    private Bit bit(double x, double y, int color) { Bit b = new Bit(); b.x = x; b.y = y; b.color = color; b.life = 0.4 + r.nextDouble() * 0.5; b.size = 2 + r.nextInt(5); if (bits.size() < 500) bits.add(b); return b; }
    /** Bits of the block itself. */
    private void crumbs(int tx, int ty, Tile t, int n) { burst(tx * B + 16, oy + ty * B + 16, n, t.color, 110); for (int i = Math.max(0, bits.size() - n); i < bits.size(); i++) { Bit b = bits.get(i); b.im = t.image; b.u = r.nextInt(12); b.v = r.nextInt(12); b.size = 6 + r.nextInt(4); } }
    void stars(double x, double y, int n, String pic) { for (int i = 0; i < n; i++) { Bit b = bit(x, y, 0xFFFFFF); double a = r.nextDouble() * 6.3; b.vx = Math.cos(a) * 130; b.vy = Math.sin(a) * 130 - 40; b.size = 14; b.im = Assets.get(pic); b.kind = 1; b.u = -1; } }
    /** Pushes icons away from there. */
    void shove(double x, double y, double rad, double force) { if (!outside()) for (Icon i : icons) { double q = Math.hypot(i.x - x, i.y - y); if (!i.bagged && i != apps.load && q < rad && shown(i)) { i.vx += (i.x - x) / (q + 1) * force * (1 - q / rad); i.vy += (i.y - y) / (q + 1) * force * (1 - q / rad); } } }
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
            case 1 -> StickProfile.of(0xB05CE0, 0xD9FFB0, 4, 8, 1, 1, 0);
            case 2 -> StickProfile.of(0xE88FB4, 0x40302A, 0, 0, 3, 1, 0);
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
        say("Crew's here");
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
    private void waves() { if (outside()) say("Waves only come to your desktop"); else toggleWaves(); }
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
        for (int i = 0; i < tiles.length; i++) if (tiles[i] != null && !owned[i]) count++;
        if (count > 150) return;
        String[] art = new String[][]{
            {"  P  ", " PPP ", "PPPPP", "L O L", "L   L"}, {"S S", "SSS", " S ", " S ", " S "}, {"   C", "  CC", " CCC", "CCCC"},
            {" R R ", "RRRRR", " RRR ", "  R  "}, {"W W W", "SSSSS", "S S S", "S   S"}, {"NNNNN"}, {"  W  ", "  G  ", " GDG ", "  G  "}, {"B   B", "B   B", "BOOOB"}, {"KKK", "TFK"}, {" J ", "III", " I "}
        }[r.nextInt(10)];
        int left = col(a.x) + (r.nextBoolean() ? 2 : -art[0].length() - 2), bottom = row(floorAt(a.x) - 1);
        if (outside()) return;
        for (int c = Math.max(0, left - 1); c <= Math.min(cols - 1, left + art[0].length()); c++) if (holes[c] || barDug[c] > 0 || me != null && Math.abs(c * B + 16 - me.x) < 50) return; // not over the way down, nor on you
        for (int y = 0; y < art.length; y++) for (int x = 0; x < art[0].length(); x++) if (tile(left + x, bottom - y) != null || left < 0 || left + art[0].length() > cols) return;
        for (int y = art.length - 1; y >= 0; y--) for (int x = 0; x < art[y].length(); x++) {
            Tile t = switch (art[y].charAt(x)) { case 'P' -> Tile.PLANKS; case 'L' -> Tile.LOG; case 'O' -> Tile.GLASS; case 'S' -> Tile.STONE; case 'C' -> Tile.COBBLE; case 'R' -> Tile.BRICKS; case 'W' -> Tile.GLOW; case 'N' -> Tile.NOTE; case 'G' -> Tile.GOLD; case 'D' -> Tile.DIAMOND; case 'B' -> Tile.SLIME; case 'K' -> Tile.BOOKS; case 'F' -> Tile.FURNACE; case 'T' -> Tile.CRAFTING; case 'I' -> Tile.IRON; case 'J' -> Tile.PUMPKIN; default -> null; };
            if (t != null) a.plan.add(new int[]{left + x, bottom - (art.length - 1 - y), t.ordinal()});
        }
    }

    // ---- a frame

    StickProfile allowed(StickProfile p) { if (!fire && p.trail == 5) p.trail = 0; return p; }
    private double spawnX() { return (hudX + hudW / 2.0) / ui; }
    public void spawnMe(StickProfile p) { me = new Actor(this, allowed(p), 0, spawnX(), 80); me.name = myName; actors.add(me); use(0); }

    public void tick(double dt) {
        if (menu != null && playing) { apps.tick(dt); carry(); return; }
        apps.tick(dt); carry(); rushing(dt); living(dt); pixelT -= dt; hudSeen += dt;
        if (hudSlot != slot || palette || me.hp < me.maxHp) { hudSlot = slot; hudSeen = 0; } if (hudPixels != pixels) { if (hudPixels >= 0) pixelT = 3; hudPixels = pixels; }
        int n = Math.max(1, (int) Math.ceil(dt * 120));
        for (int i = 0; i < n; i++) step(dt / n);
    }

    private void step(double dt) {
        time += dt; bannerT -= dt; if (playing) tipping(dt);
        if (playing && me.dead == 0) controls(dt);
        for (Actor a : new ArrayList<>(actors)) a.tick(dt);
        actors.removeIf(a -> a != me && a.dead > 1.4);
        apps.hold(); swing(dt);
        if (!outside()) { // whoever went down the hole
            critters.removeIf(c -> c.y > h + 50 && c != apps.load); actors.removeIf(a -> a.team == 1 && a.y > h + 50);
            for (Actor a : actors) if (a.y > h + 50) { if (a == me && playing && a.dead == 0) { a.y = h + 50; a.vy = 0; fellX = a.x; go(Behind.DEEP, 0); break; } a.x = a == me ? spawnX() : me.x; a.y = 60; a.vx = a.vy = 0; }
        } else if (playing && here.index == exitRoom && roams() && me.dead == 0 && me.jump && Math.abs(me.x - exitX) < 20 && me.y < exitY + 20 && me.y > exitY - 140) { if ((upT += dt) > 0.45) { upT = 0; comeBack(); } } else upT = 0;
        if (me.dead > 0 && (respawn -= dt) <= 0) { me.dead = 0; me.hp = me.maxHp; comeBack(); me.x = spawnX(); me.y = 60; me.vx = me.vy = 0; if (waves) { toggleWaves(); } burst(me.x, me.y, 20, me.look.color, 160); }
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
        camera(dt);
        int side = roams() ? 0 : me.x <= me.half() + 4 && me.walk < 0 ? -1 : me.x >= w - me.half() - 4 && me.walk > 0 ? 1 : 0;
        if (playing && me.dead == 0 && side != 0 && (outside() || cracks[side < 0 ? 0 : 1] >= 5 && me.y > floorAt(me.x) - 130)) leaveBy(side);
        if (world()) {
            wander();
            Tile in = tileAt(me.x, me.y - 10); if (in != null && in.hot && me.hurt == 0 && me.dead == 0) me.hit(4, 0, -200, null);
        }
        if (outside() && !world() && (foeT -= dt) < 0) { // it isn't empty
            foeT = 7 + r.nextInt(8);
            if (critters.size() < 4) { double x = 40 + r.nextInt(w - 80); if (Math.abs(x - me.x) > 260) { critter(r.nextInt(5), x); if (Behind.deep(here.index)) { double[] at = hollow(x); if (at == null || Math.hypot(at[0] - me.x, at[1] - me.y) < 200) critters.remove(critters.size() - 1); else { critters.get(critters.size() - 1).x = at[0]; critters.get(critters.size() - 1).y = at[1] - 2; } } else critters.get(critters.size() - 1).y = ground(x) - 2; } }
        }
        if (playing && tileAt(me.x, me.y - 20) == Tile.HOME) { if ((homeT += dt) > 0.7) { homeT = -99; home(); } } else homeT = 0;
    }

    private void crawl(Critter c, double dt) {
        if (c == apps.load) return;
        c.toss -= dt; double was = Math.hypot(c.vx, c.vy);
        c.t += dt; c.hurt = Math.max(0, c.hurt - dt * 3); c.hopT -= dt;
        Actor target = null; double best = 9999;
        for (Actor a : actors) if (a.team == 0 && a.dead == 0 && Math.abs(a.x - c.x) + Math.abs(a.y - c.y) < best) { best = Math.abs(a.x - c.x) + Math.abs(a.y - c.y); target = a; }
        double dir = target == null ? 0 : Math.signum(target.x - c.x);
        if (dir != 0) c.look = (int) dir;
        if (c.kind == 0) { if (c.ground) { c.vx *= Math.exp(-dt * 10); if (c.hopT <= 0) { c.hopT = 0.9; c.vy = -360; c.vx = dir * 170; c.ground = false; Synth.play("mob/slime/small1", 1, 0.25); } } }
        else if (c.hurt < 0.3 && c.toss <= 0) {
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
        if (c.toss > 0 && was > 330 && Math.hypot(c.vx, c.vy) < was * 0.75) { c.toss = 0; c.hurt = 0; hurt(c, 9, 0, -160); Synth.play("damage/hit1", 0.8, 0.8); }
        if (target == null || c.toss > 0) return;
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
        if (s.kind == 4) { Bit q = bit(s.x, s.y, 0xFF8A2E); q.kind = 2; q.vx = r.nextInt(40) - 20; q.vy = -30; q.im = Assets.get("particle/flame"); q.u = -1; q.size = 12 + r.nextInt(12); q.life = 0.3; } else if (s.kind != 7) s.vy += (s.kind == 1 || s.kind > 4 ? 900 : 380) * dt;
        s.x += s.vx * dt; s.y += s.vy * dt;
        for (Actor a : new ArrayList<>(actors)) if (a.team != s.team && a.dead == 0 && Math.abs(a.x - s.x) < a.half() + (s.kind == 1 ? 18 : 6) && s.y < a.y && s.y > a.y - a.tall() - 10) { a.hit(s.kind == 1 ? 5 : s.team == 1 ? 2 : 5, Math.signum(s.vx) * 160, -120, s.by); return true; }
        if (s.team == 0) for (Critter c : new ArrayList<>(critters)) if (Math.abs(c.x - s.x) < c.half() + 6 && s.y < c.y + 4 && s.y > c.y - c.tall() - 4) { hurt(c, 5, Math.signum(s.vx) * 160, -120); return true; }
        if (s.kind == 5 && solid(s.x + s.vx * dt, s.y + s.vy * dt) || s.kind == 5 && s.life < 0.1) { // where the pearl lands, you do
            burst(me.x, me.y - 27, 14, 0x2CCDB1, 130); double y = s.y; while (y > 40 && !free(s.x, y, me.half(), me.tall())) y -= 6;
            if (free(s.x, y, me.half(), me.tall())) { me.x = s.x; me.y = y; me.vx = me.vy = 0; } burst(me.x, me.y - 27, 14, 0x2CCDB1, 130); Synth.play("mob/endermen/portal", 1, 0.8); return true;
        }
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
                if (i == null) { i = new Icon(n.name, n.image, B, x, y); i.path = n.path; } // one icon, one block
                i.x = i.realX = x; i.y = i.realY = y; i.vx = i.vy = 0; i.upX = Double.NaN;
                icons.add(i);
            }
            windows.hideIcons(!icons.isEmpty());
            onIcons.run();
        } catch (Throwable e) { System.err.println("No icons: " + e); try { windows.hideIcons(false); } catch (Throwable f) { /* nothing was hidden then */ } }
    }
    /** The names of the icons in your pocket: they come along into Minecraft. */
    public List<String> carried() { List<String> out = new ArrayList<>(); for (Icon i : pocket) out.add(i.name); return out; }
    public Runnable onIcons = () -> {};
    /** Tells Windows where they are now, and lets it show them again. What's still in your hotbar goes back where it was. */
    public void giveIcons() {
        if (windows == null) return;
        if (gravity) gravity();
        for (Icon i : pocket) { i.bagged = false; i.x = i.realX; i.y = i.realY; } pocket.clear();
        for (Icon i : icons) { if (i.bagged) { i.x = i.realX; i.y = i.realY; continue; } // it's in your inventory; Windows goes on showing where it lives
            i.vx = i.vy = 0; if (Math.hypot(i.x - i.realX, i.y - i.realY) > 2) { windows.moveIcon(i.name, (i.x + left0) * scale, (i.y + top0) * scale); i.realX = i.x; i.realY = i.y; } }
        windows.hideIcons(false);
    }
    public void tidy() {
        pocket.clear(); if (gravity) gravity();
        for (Icon i : icons) { i.bagged = false; i.vx = i.vy = 0; i.x = i.firstX; i.y = i.firstY; }
        say("Every icon is back where it was");
        dirty.add(new Rectangle(0, 0, w, h));
    }
    private void iconsMove(double dt) {
        for (Icon i : icons) {
            i.hot -= dt;
            if (i.hot > 0 && Math.hypot(i.vx, i.vy) > 250 && i != apps.load) {
                for (Critter c : new ArrayList<>(critters)) if (Math.abs(c.x - i.x) < c.half() + 16 && i.y > c.y - c.tall() - 16 && i.y < c.y + 8) { hurt(c, 8, i.vx * 0.3, -200); i.vx *= -0.3; i.hot = 0; }
                for (Actor a : new ArrayList<>(actors)) if (a.team == 1 && a.dead == 0 && Math.abs(a.x - i.x) < a.half() + 16 && i.y > a.y - a.tall() - 8 && i.y < a.y + 8) { a.hit(8, i.vx * 0.3, -200, me); i.vx *= -0.3; i.hot = 0; }
            }
            if (gravity && i != dragged && i != apps.load && !i.bagged) { tumble(i, dt); continue; }
            if (i.vx == 0 && i.vy == 0 || i == dragged || i == apps.load) continue;
            double half = i.size / 2;
            i.x += i.vx * dt; i.y += i.vy * dt;
            if (i.x < half || i.x > w - half) { i.x = Math.max(half, Math.min(w - half, i.x)); i.vx *= -0.6; }
            if (i.y < half || i.y > floorAt(i.x) - half) { i.y = Math.max(half, Math.min(floorAt(i.x) - half, i.y)); i.vy *= -0.6; }
            double f = Math.exp(-dt * 2.6); i.vx *= f; i.vy *= f;
            if (Math.hypot(i.vx, i.vy) < 8) i.vx = i.vy = 0;
            dirty.add(new Rectangle((int) (i.x - 70), (int) (i.y - 50), 140, 110));
        }
    }
    // ---- everything falls down

    boolean gravity; private Icon falling;
    /** T: icons and windows fall to the ground and pile up. Once more, and every icon is back up where it was. */
    public void gravity() {
        if (outside()) { say("Gravity works here already"); return; }
        gravity = !gravity;
        for (Icon i : icons) { if (gravity) { i.upX = i.x; i.upY = i.y; i.vx = r.nextInt(60) - 30; } else if (!Double.isNaN(i.upX)) { if (!i.bagged) { i.x = i.upX; i.y = i.upY; } i.upX = Double.NaN; i.vx = i.vy = 0; } }
        if (gravity && windows != null) for (Pane p : panes) if (!p.max) apps.fling(p, 0, 0, true);
        say(gravity ? "Gravity on!" : "Gravity off"); Synth.play(gravity ? "random/explode1" : "random/levelup", gravity ? 0.6 : 1.2, 0.5); dirty.add(new Rectangle(0, 0, w, h));
    }
    private boolean rests(Icon i, double x, double y) { for (int k = -14; k <= 14; k += 14) if (solid(x + k, y + 15.5) || solid(x + k, y - 15)) return true; return ledge(x, y + 15, y + 17) != null; }
    private void tumble(Icon i, double dt) {
        falling = i;
        try {
            double x = i.x, y = i.y; i.vy += 1150 * dt; i.vx *= Math.exp(-dt * 0.6);
            double nx = Math.max(16, Math.min(w - 16, i.x + i.vx * dt)); if (nx != i.x + i.vx * dt) i.vx *= -0.4;
            if (!rests(i, nx, i.y)) i.x = nx; else if (!rests(i, i.x, i.y)) i.vx *= -0.3;
            double ny = Math.min(i.y + i.vy * dt, holeAt(i.x) ? h - 16 : floorAt(i.x) - 16);
            if (ny > i.y && !rests(i, i.x, ny) || ny < i.y && !solid(i.x, ny - 16)) i.y = ny; else { if (i.vy > 300) Synth.play("dig/wood1", 1, 0.25); i.vy = i.vy > 120 ? i.vy * -0.25 : 0; i.vx *= Math.exp(-dt * 12); }
            if (Math.abs(i.x - x) + Math.abs(i.y - y) > 0.02) dirty.add(new Rectangle((int) (i.x - 75), (int) (i.y - 60), 150, 130));
        } finally { falling = null; }
    }

    // ---- a rope, from your fishing rod

    private static final class Hook { double x, y, dx, dy, len; long pane; boolean cursor; }
    private Hook hook;
    boolean swinging(Actor a) { return a == me && hook != null && !a.ground; }
    /** To the first thing in that direction. With nothing there it holds on to your mouse pointer. */
    private void cast() {
        double x = me.x, y = me.eye(), a = Math.atan2(mouseY - y, mouseX - x); Synth.play("random/bow", 1.3, 0.5);
        Hook q = new Hook();
        for (double k = 24; k < 620; k += 6) {
            double px = x + Math.cos(a) * k, py = y + Math.sin(a) * k;
            for (Critter c : critters) if (Math.abs(c.x - px) < c.half() + 8 && py < c.y + 4 && py > c.y - c.tall() - 4) { c.vx = -Math.cos(a) * 620; c.vy = -260; c.toss = 0.5; c.ground = false; right = false; stars(px, py, 5, "particle/critical_hit"); return; } // reeled in
            for (Actor o : actors) if (o.team == 1 && o.dead == 0 && Math.abs(o.x - px) < o.half() + 8 && py < o.y && py > o.y - o.tall()) { o.vx = -Math.cos(a) * 620; o.vy = -260; right = false; stars(px, py, 5, "particle/critical_hit"); return; }
            boolean mouse = k > Math.hypot(mouseX - x, mouseY - y); Pane p = mouse ? apps.at(mouseX, mouseY) : null;
            if (p != null && !p.max) { q.pane = p.id; q.x = mouseX; q.y = mouseY; q.dx = mouseX - p.x; q.dy = mouseY - p.y; break; }
            if (mouse && !outside()) { q.cursor = true; q.x = mouseX; q.y = mouseY; break; }
            if (solid(px, py) || py < 0) { q.x = px; q.y = Math.max(0, py); break; }
            if (k + 6 >= 620) { right = false; return; }
        }
        q.len = Math.max(30, Math.hypot(q.x - x, q.y - y) * 0.94); hook = q; me.jumps = 1;
    }
    private void swing(double dt) {
        if (hook == null) return;
        if (!right || !playing || me.dead > 0 || !cur().kind.equals("rod")) { hook = null; if (!me.ground) me.jumps = 1; return; }
        if (hook.cursor) { hook.x = mouseX; hook.y = mouseY; }
        if (hook.pane != 0) { Pane on = null; for (Pane p : panes()) if (p.id == hook.pane) on = p; if (on == null) { hook = null; return; } hook.x = on.x + hook.dx; hook.y = on.y + hook.dy; }
        hook.len = Math.max(26, Math.min(700, hook.len + ((k(KeyEvent.VK_S, KeyEvent.VK_DOWN) ? 260 : 0) - (k(KeyEvent.VK_W, KeyEvent.VK_UP) ? 260 : 0)) * dt));
        if (!me.ground) me.vx += me.walk * 420 * dt;
        double ex = me.x - hook.x, ey = me.eye() - hook.y, q = Math.hypot(ex, ey); if (q <= hook.len || q < 1) return;
        ex /= q; ey /= q; double out = me.vx * ex + me.vy * ey; if (out > 0) { me.vx -= ex * out; me.vy -= ey * out; }
        double pull = Math.min(q - hook.len, 900 * dt), nx = me.x - ex * pull, ny = me.y - ey * pull;
        if (free(nx, ny, me.half(), me.tall())) { me.x = nx; me.y = ny; } else if (free(nx, me.y, me.half(), me.tall())) me.x = nx; else if (free(me.x, ny, me.half(), me.tall())) me.y = ny;
    }

    /** Tells the game to put this in your inventory. */
    void keep(String name) { String n = Icon.shortName(name); tell("FILE " + java.util.Base64.getEncoder().encodeToString(n.getBytes(java.nio.charset.StandardCharsets.UTF_8))); touched = time - 0.45; asked = false; }
    /** A program you take along: its name, and what it looks like, which may be null. */
    java.util.function.BiConsumer<String, BufferedImage> onApp = (a, b) -> {};

    /** Without the game: icons you dug out, the last one on top. They go in a pocket of their own. */
    final List<Icon> pocket = new ArrayList<>();
    void bag(Icon i) {
        i.bagged = true; i.vx = i.vy = 0; if (real) keep(i.name); else { pocket.add(i); use(12); }
        stars(i.x, i.y, 8, "particle/generic_5"); Synth.play("random/pop", 1, 0.8);
        text(i.x, i.y - 20, "+ " + i.name, 0xFFFFFF); did("icon");
        dirty.add(new Rectangle((int) i.x - 80, (int) i.y - 60, 160, 130));
    }
    private void put() {
        right = false;
        if (pocket.isEmpty()) return;
        if (outside()) { say("Icons belong on the desktop"); return; }
        int tx = col(mouseX), ty = row(mouseY); double x = tx * B + 16, y = oy + ty * B + 16; // in the grid, like a block
        if (tile(tx, ty) != null || wall(x, y) || iconAt(x, y) != null) return;
        Icon i = pocket.remove(pocket.size() - 1); i.bagged = false; i.x = x; i.y = y; Synth.play("dig/wood1", 1, 0.8);
        dirty.add(new Rectangle((int) i.x - 80, (int) i.y - 60, 160, 130));
    }
    /** A file out of your inventory: if it's one of these icons, that is where the icon goes. */
    private void putFile(Item it, int tx, int ty, boolean close) {
        right = false; if (!close) return;
        double x = tx * B + 16, y = oy + ty * B + 16; Icon i = null; for (Icon q : icons) if (Icon.shortName(q.name).equals(it.name)) i = q;
        if (i == null) { if (apps.unbag(it.name)) { spend(slot, "USE"); say(it.name + " is open again"); } else say("It isn't on this desktop. Place it in the world"); return; }
        if (tile(tx, ty) != null || wall(x, y) || iconAt(x, y) != null && iconAt(x, y) != i) return;
        dirty.add(new Rectangle((int) i.x - 80, (int) i.y - 60, 160, 130)); i.bagged = false; i.x = x; i.y = y; i.vx = i.vy = 0; spend(slot, "USE"); Synth.play("dig/wood1", 1, 0.8);
        dirty.add(new Rectangle((int) x - 80, (int) y - 60, 160, 130));
    }
    private void hand(boolean down) {
        if (!down) {
            if (dragged != null) { dragged.vx = mvx; dragged.vy = mvy; dragged = null; }
            if (held != null) { held.grabbed = false; held.vx = mvx; held.vy = mvy; held = null; }
            if (window != null && Math.hypot(mvx, mvy) > 260) { for (Pane p : panes) if (p.id == window.id) apps.fling(p, Math.max(-1500, Math.min(1500, mvx)), Math.max(-1200, Math.min(1200, mvy)), false); } // let go in full swing
            window = null; return;
        }
        mvx = mvy = 0;
        for (Actor a : actors) if (a != me && Math.abs(a.x - mouseX) < 26 * a.size && mouseY < a.y + 6 && mouseY > a.y - 76 * a.size) { held = a; a.grabbed = true; a.ground = false; return; }
        if (outside()) return;
        dragged = iconAt(mouseX, mouseY);
        if (dragged != null) return;
        for (Pane p : panes) if (mouseX > p.x && mouseX < p.x + p.w && mouseY > p.y && mouseY < p.y + p.h) { if (!p.max) window = p; return; }
    }
    /** Back into the game: out in the world, your player comes out right there. */
    private void home() { if (apps.load instanceof Apps.Flung || apps.load instanceof Icon) apps.bag(); if (world()) tell("EMERGE " + (here.x0 + col(me.x)) + " " + (here.high - row(me.y - 4))); onHome.run(); }
    public void showDesktop() { if (windows == null) { say("Only on Windows"); return; } for (Pane p : panes) windows.minimize(p.id); say("There's your desktop"); }

    // ---- what you carry

    /** Straight to the game. */
    public java.util.function.Consumer<String> tell = l -> {};
    private void tell(String s) { if (real) tell.accept(s); }
    /** Your real inventory from the game, rather than endless everything. */
    public boolean real;
    private boolean creative;
    final Item[] inv = new Item[36];
    private double touched = -9; private boolean asked;
    { for (int i = 0; i < 36; i++) inv[i] = new Item(); }
    private final Item[] extra = {Item.of("pen", "Pen", "item/brush"), Item.of("eraser", "Eraser", "block/sponge"), Item.of("hand", "Lead: drag things", "item/lead")};
    int slot;

    void stock() { // without the game
        Object[] o = {Item.of("sword", "Diamond sword", "item/diamond_sword"), Item.of("pick", "Diamond pickaxe", "item/diamond_pickaxe"), Item.of("bow", "Bow", "item/bow"), Item.of("rod", "Fishing rod", "item/fishing_rod"), Tile.PLANKS, Tile.STONE, Tile.TNT, Tile.SLIME, Tile.NOTE};
        for (int i = 0; i < 9; i++) inv[i] = o[i] instanceof Tile t ? Item.of(t) : (Item) o[i];
    }

    /** What the game says is in your slots: 1 or 0 for creative, then a field for every slot, with tabs between. */
    public void inventory(String line) {
        if (time - touched < 0.5) { asked = false; return; } // from before what we just did: ask again later
        String[] f = line.split("\t", -1);
        creative = f[0].equals("1");
        for (int i = 0; i < 36 && i + 1 < f.length; i++) {
            Item n = new Item();
            String[] v = f[i + 1].split("\\|", -1);
            if (v.length >= 10) try {
                n.id = v[0]; n.count = creative ? -1 : Integer.parseInt(v[1]); n.kind = v[2]; n.name = new String(java.util.Base64.getDecoder().decode(v[3]), java.nio.charset.StandardCharsets.UTF_8);
                n.icon = v[4].equals(inv[i].id + "") ? inv[i].icon : Assets.file("items/" + v[4] + ".png");
                if (n.kind.equals("file")) { n.tile = Tile.picture("file:" + n.name, n.name, n.icon); }
                if (n.kind.equals("block")) n.tile = Tile.real(n.id, n.name, v[9], Integer.parseInt(v[8]), Double.parseDouble(v[5]), v[6].equals("1"), v[7]);
            } catch (RuntimeException e) { n = new Item(); System.err.println("Can't read slot " + i + ": " + e); }
            inv[i] = n;
        }
        if (me != null) use(slot);
    }
    /** What you're wearing: helmet, chestplate, leggings, boots. */
    final BufferedImage[] worn = new BufferedImage[4];
    boolean elytra;
    public void armor(String l) { String[] v = l.split("\\|", -1); elytra = v.length > 4 && v[4].equals("1"); for (int i = 0; i < 4 && i < v.length; i++) worn[i] = v[i].isEmpty() ? null : Assets.file("armor/" + v[i] + ".png"); }
    /** One less of it. how: PLACE if it can come back, USE if it's gone. */
    private boolean spend(int i, String how) {
        Item it = inv[i];
        if (it.none()) return false;
        if (real) { tell(how + " " + i + " " + it.id); touched = time; asked = false; }
        if (it.count > 0 && --it.count == 0) { inv[i] = new Item(); use(slot); }
        return true;
    }

    // ---- you

    private final boolean[] keys = new boolean[1024];
    private boolean left, right, palette;
    private Icon digging; private double digT; private int digX = -1, digY = -1;

    /** 0 to 8: your hotbar. 9 to 11: pen, eraser, lead. 12: the pocket with icons. */
    void use(int s) { slot = Math.floorMod(s, real ? 12 : 13); me.tool = slot == 12 ? pocket.isEmpty() ? Actor.Tool.FISTS : Actor.Tool.ITEM : cur().tool(); }
    private Item cur() { return slot < 9 ? inv[slot] : slot < 12 ? extra[slot - 9] : new Item(); }

    private boolean k(int... c) { for (int i : c) if (keys[i]) return true; return false; }

    private boolean foeClose() {
        for (Critter c : critters) if (Math.hypot(c.x - me.x, c.y - me.y) < 80) return true;
        for (Actor a : actors) if (a.team == 1 && a.dead == 0 && Math.hypot(a.x - me.x, a.y - me.y) < 90 * a.size) return true;
        return false;
    }

    private double eating, rest;
    /** Pressed since last time, even if it was let go again already. */
    private boolean tapL, tapR;
    private void controls(double dt) {
        boolean left = this.left || tapL, right = this.right || tapR; tapL = tapR = false;
        me.walk = (k(KeyEvent.VK_D, KeyEvent.VK_RIGHT) ? 1 : 0) - (k(KeyEvent.VK_A, KeyEvent.VK_LEFT) ? 1 : 0);
        me.sprint = !k(KeyEvent.VK_SHIFT);
        me.jump = k(KeyEvent.VK_SPACE, KeyEvent.VK_W, KeyEvent.VK_UP);
        me.down = k(KeyEvent.VK_S, KeyEvent.VK_DOWN);
        me.aimX = mouseX; me.aimY = mouseY; me.pointing = false; rest -= dt;
        if (real && !asked && time - touched > 0.6) { asked = true; tell("SYNC"); }
        int tx = col(mouseX), ty = row(mouseY);
        boolean close = Math.hypot(mouseX - me.x, mouseY - me.y + 27) < 210;
        if (left || right) { if (Math.abs(mouseX - me.x) > 14 && me.walk == 0) me.face = mouseX > me.x ? 1 : -1; }
        Actor.Tool t = me.tool;
        if (apps.load != null) { if (left) { apps.hurl(); this.left = false; } return; }
        if ((left || right) && (t == Actor.Tool.PEN || t == Actor.Tool.ERASER)) { me.pointing = true; pen(mouseX, mouseY, t == Actor.Tool.ERASER); }
        else if (left && t == Actor.Tool.HAND) me.pointing = true;
        else if (left) { // as in the game: dig what you point at, or else hit
            boolean thing = close && (tile(tx, ty) != null || !outside() && iconAt(mouseX, mouseY) != null || bar(mouseX, mouseY) >= 0);
            if (thing && !(foeClose() && t != Actor.Tool.PICK)) { me.pointing = true; digging(tx, ty, true, dt * (creative ? 9 : !real || t == Actor.Tool.PICK ? 1.4 : 0.6)); }
            else if (t == Actor.Tool.BOW) bow(); else { digX = -1; digging = null; me.attack(); }
        }
        if (right && t != Actor.Tool.PEN && t != Actor.Tool.ERASER) useIt(tx, ty, close, dt); else eating = 0;
        if (!left) { digX = -1; digging = null; } if (!left && !right) lastX = Double.NaN;
    }

    private void bow() {
        me.pointing = true;
        if (me.shootWait > 0) return;
        if (real && !creative) { int a = -1; for (int i = 0; i < 36; i++) if (inv[i].kind.equals("arrow") && !inv[i].none()) a = i; if (a < 0) { me.shootWait = 1; say("No arrows"); return; } spend(a, "USE"); }
        me.shootWait = 0.35; shoot(me, mouseX, mouseY);
    }

    private void useIt(int tx, int ty, boolean close, double dt) {
        Tile at = close ? tile(tx, ty) : null;
        if (world() && at != null && at.solid && rest <= 0) { rest = 0.3; tell("TAP " + (here.x0 + tx) + " " + (here.high - ty)); touched = time - 0.3; asked = false; } // doors, levers, buttons
        if (at == Tile.TNT) { owned[ty * cols + tx] = false; tiles[ty * cols + tx] = null; redraw(tx * B, oy + ty * B, B, B); light(tx * B + 16, oy + ty * B + 30, 0, -120, 0); right = false; return; }
        if (at == Tile.NOTE) { right = false; Synth.note(rows - ty - 2); Bit b = bit(tx * B + 16, oy + ty * B, 0xFF7AD9); b.kind = 2; b.vx = 0; b.vy = -40; return; }
        if (slot == 12) { put(); return; }
        Item it = cur();
        if (it.none()) return;
        me.pointing = true;
        switch (it.kind) {
            case "block" -> build(tx, ty, close, it.tile);
            case "file" -> { if (world()) build(tx, ty, close, it.tile); else if (outside()) { right = false; say("Files belong in the world or on the desktop"); } else putFile(it, tx, ty, close); }
            case "rod" -> { if (hook == null) cast(); }
            case "bow" -> bow();
            case "food" -> { me.pointing = false; me.eating = 0.15; if ((eating += dt) > 1.2 && me.hp < me.maxHp) { eating = 0; spend(slot, "USE"); me.hp = Math.min(me.maxHp, me.hp + 6); Synth.play("random/pop", 0.7, 0.8); text(me.x, me.y - 70, "+6", 0x7CE08A); } }
            case "staff" -> { if (rest <= 0) { rest = 0.5; throwBlock(me, mouseX, mouseY); } }
            case "notes" -> { if (rest <= 0) { rest = 0.18; fling(7, 760, 0); Synth.note((int) ((me.y - mouseY) / 30) + 4); } }
            case "pearl", "throw" -> { if (rest <= 0) { rest = 0.3; fling(it.kind.equals("pearl") ? 5 : 6, 700, 0); shots.get(shots.size() - 1).im = it.icon; spend(slot, "USE"); Synth.play("random/bow", 0.6, 0.5); } }
            case "rocket" -> { if (rest <= 0) { rest = 0.6; double a = Math.atan2(mouseY - me.y + 27, mouseX - me.x); me.vx = Math.cos(a) * 760; me.vy = Math.sin(a) * 760; me.jumps = 1; spend(slot, "USE"); stars(me.x, me.y - 20, 14, "particle/flame"); Synth.play("random/fuse", 1.5, 1); } }
            case "egg" -> { if (rest <= 0 && it.id.startsWith("minecraft:")) { int n = List.of(Mobs.NAME).indexOf(it.id.substring(10).replace("_spawn_egg", "")); if (n < 0) { rest = 1; say("It doesn't know this place"); return; } rest = 0.5; critter(n, mouseX); critters.get(critters.size() - 1).y = Math.min(mouseY, floorAt(mouseX) - 2); spend(slot, "USE"); } }
            default -> me.pointing = false;
        }
    }
    private void fling(int kind, double speed, double up) { Shot s = new Shot(); s.kind = kind; s.by = me; s.x = me.x + me.face * 12; s.y = me.eye(); double a = Math.atan2(mouseY - s.y, mouseX - s.x); s.vx = Math.cos(a) * speed; s.vy = Math.sin(a) * speed - up; shots.add(s); }

    private void build(int tx, int ty, boolean close, Tile t) {
        if (world()) {
            if (!close || t == null || rest > 0 || tx < 0 || ty < 0 || tx >= cols || ty >= rows || tile(tx, ty) != null && !tile(tx, ty).fluid || slot > 8) return;
            if (t.solid() && me.x + me.half() > tx * B && me.x - me.half() < tx * B + B && me.y > oy + ty * B && me.y - me.tall() < oy + ty * B + B) return;
            rest = 0.16; recent.add(new double[]{here.x0 + tx, here.high - ty, time}); tell("PUT " + slot + " " + (here.x0 + tx) + " " + (here.high - ty)); touched = time; asked = false;
            tiles[ty * cols + tx] = t; around(tx, ty); Synth.play(t.sound(), 0.8, 0.7);
            if (inv[slot].count > 0 && --inv[slot].count == 0) { inv[slot] = new Item(); use(slot); }
            return;
        }
        if (!close || t == null || tile(tx, ty) != null || !outside() && iconAt(tx * B + 16, oy + ty * B + 16) != null) return;
        double bx = tx * B, by = oy + ty * B;
        if (t.solid() && me.x + me.half() > bx && me.x - me.half() < bx + B && me.y > by && me.y - me.tall() < by + B) return;
        if (place(tx, ty, t, me)) { if (real && !creative && slot < 9) owned[placed] = true; if (slot < 9) spend(slot, "PLACE"); }
    }
    private void digging(int tx, int ty, boolean close, double dt) {
        Icon i = outside() ? null : iconAt(mouseX, mouseY);
        if (i != null && close && set.icons && tile(tx, ty) == null) {
            if (digging != i) { digging = i; digT = 0; }
            digX = -1; digT += dt * 1.2;
            if (r.nextDouble() < dt * 14) burst(mouseX, mouseY, 1, i.image.getRGB(i.image.getWidth() / 2, i.image.getHeight() / 2) & 0xFFFFFF, 80);
            if (digT >= 1) { digging = null; bag(i); left = right = false; }
            return;
        }
        digging = null;
        int b = close && tile(tx, ty) == null ? bar(mouseX, mouseY) : -1;
        if (b >= 0) { digX = -1; if (r.nextDouble() < dt * 12) burst(mouseX, floorAt(mouseX), 2, 0xB8C2D0, 120); if ((barDug[b] * 6) % 1 < dt * 9) Synth.play("dig/stone1", 0.8, 0.3); digBar(b, dt * 1.3); dirty.add(new Rectangle(b * B - 2, (int) floorAt(mouseX) - 14, B + 4, h)); return; }
        Tile t = tile(tx, ty);
        if (t == null || !close || t == Tile.BEDROCK || t.fluid || t.hard > 1e6) { digX = -1; return; }
        if (tx != digX || ty != digY) { digX = tx; digY = ty; digT = 0; }
        digT += dt / Math.max(0.05, t.hard);
        if (r.nextDouble() < dt * 10) crumbs(tx, ty, t, 1);
        if ((digT * 6) % 1 < dt / Math.max(0.05, t.hard) * 6) Synth.play(t.sound(), 0.6, 0.3);
        if (digT >= 1) { mining = true; dig(tx, ty, true); mining = false; digX = -1; }
    }

    public void key(int code, boolean down) {
        if (code < 0 || code >= keys.length) return;
        boolean first = down && !keys[code];
        keys[code] = down;
        if (!first) return;
        if (menu != null) { if (code == KeyEvent.VK_ESCAPE) turn(menu.isEmpty() ? null : ""); return; }
        switch (code) {
            case KeyEvent.VK_SPACE, KeyEvent.VK_W, KeyEvent.VK_UP -> me.jumpTap = true;
            case KeyEvent.VK_S, KeyEvent.VK_DOWN -> me.downTap = true;
            case KeyEvent.VK_Q, KeyEvent.VK_CONTROL -> me.dashTap = true;
            case KeyEvent.VK_E -> palette = !palette;
            case KeyEvent.VK_F -> { me.emote = (me.emote + 1) % StickRig.EMOTES.length; me.emoteT = 0; }
            case KeyEvent.VK_V -> blaze();
            case KeyEvent.VK_X -> apps.grab();
            case KeyEvent.VK_B -> apps.bag();
            case KeyEvent.VK_Z -> apps.mend();
            case KeyEvent.VK_T -> gravity();
            case KeyEvent.VK_G -> waves();
            case KeyEvent.VK_C -> toggleCrew();
            case KeyEvent.VK_M -> { flip(() -> set.sound = !set.sound); say(set.sound ? "Sound on" : "Sound off"); }
            case KeyEvent.VK_H -> turn("controls");
            case KeyEvent.VK_R -> { me.look = allowed(StickProfile.random(r)); burst(me.x, me.y - 28, 20, me.look.color, 160); }
            case KeyEvent.VK_ESCAPE -> { if (palette) palette = false; else turn(""); }
            case KeyEvent.VK_0 -> use(9);
            case KeyEvent.VK_MINUS -> use(10);
            case KeyEvent.VK_EQUALS -> use(11);
            case KeyEvent.VK_BACK_QUOTE, KeyEvent.VK_TAB -> use(12);
            default -> { if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_9) use(code - KeyEvent.VK_1); }
        }
    }
    public void wheel(int n) { use(slot + n); }

    private Actor held; private double grabX, grabY, grabTime, mvx, mvy;
    public void mouse(double x, double y) {
        sx = x; sy = y; if (roams()) { x += camX; y += camY; }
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
        if (down) for (Button b : buttons()) if (b.at.contains(hx(), hy())) { b.run.run(); if (menu != null || b.icon == null) Synth.play("random/click", 1, 0.5); dirty.add(new Rectangle((int) camX, (int) camY, W, H)); return false; }
        if (menu != null) return false;
        if (down && button == 1) tapL = true; if (down && button == 3) tapR = true;
        if (button == 2) hand(down); // the wheel always grabs
        else if (button == 1) { left = down; if (me.tool == Actor.Tool.HAND || !down) hand(down); } else if (button == 3) right = down;
        return false;
    }
    public void play(boolean on) {
        if (on != playing) { if (on) takeIcons(); else { comeBack(); if (dragged != null) dragged = null; window = null; hook = null; apps.release(); giveIcons(); } }
        playing = on; left = right = false; palette = false; menu = null; java.util.Arrays.fill(keys, false);
        for (Actor a : actors) a.grabbed = false;
        held = null; if (on) { me.emote = -1; me.plan.clear(); }
        dirty.add(new Rectangle(0, 0, w, h));
    }

    /** The mouse, as the controls see it: they don't grow with your icons. */
    private double hx() { return sx * ui - hudX; }
    private double hy() { return sy * ui - hudY; }

    private record Button(Rectangle at, String label, Object icon, Runnable run) {}
    Settings set = new Settings();
    /** The page of the menu that's open, or null. Everything stands still meanwhile. */
    String menu;
    private double hudSeen = 9, pixelT = -1; private int hudSlot = -1, hudPixels = -1;

    void turn(String page) { menu = page; palette = false; left = right = false; java.util.Arrays.fill(keys, false); dirty.add(new Rectangle((int) camX, (int) camY, W, H)); }
    private static String on(boolean b) { return b ? "on" : "off"; }
    private void flip(Runnable r) { r.run(); set.save(); Synth.muted = !set.sound; }

    /** What's on a page of the menu. */
    private Object[][] page() {
        Runnable back = () -> turn("");
        return switch (menu) {
            case "play" -> new Object[][]{{waves ? "Stop the waves" : "Waves", (Runnable) () -> { turn(null); waves(); }}, {coins != null ? "Stop the coin rush" : "Coin rush", (Runnable) () -> { turn(null); rush(); }}, {"Crew: " + on(actors.stream().anyMatch(a -> a.team == 0 && a != me)), (Runnable) this::toggleCrew}, {"Gravity: " + on(gravity), (Runnable) () -> { turn(null); gravity(); }}, {"Back", back}};
            case "tidy" -> new Object[][]{{"Mend the windows", (Runnable) () -> { turn(null); apps.mend(); }}, {"Icons back in their places", (Runnable) () -> { turn(null); tidy(); }}, {"Minimize every window", (Runnable) () -> { turn(null); showDesktop(); }}, {"Clear my blocks and ink", (Runnable) () -> { turn(null); clear(); }}, {"Back", back}};
            case "settings" -> new Object[][]{{"Sound: " + on(set.sound), (Runnable) () -> flip(() -> set.sound = !set.sound)}, {"Move and break windows: " + on(set.windows), (Runnable) () -> flip(() -> set.windows = !set.windows)}, {"Move icons: " + on(set.icons), (Runnable) () -> flip(() -> set.icons = !set.icons)}, {"Damage numbers: " + on(set.numbers), (Runnable) () -> flip(() -> set.numbers = !set.numbers)}, {"Tips: " + on(set.tips), (Runnable) () -> flip(() -> { set.tips = !set.tips; if (set.tips) set.had.clear(); })}, {"Back", back}};
            case "controls" -> new Object[][]{{"Back", back}};
            default -> new Object[][]{{"Keep playing", (Runnable) () -> turn(null)}, {real ? "Back to Minecraft" : "Quit", (Runnable) this::home}, {"Use my computer", (Runnable) () -> { turn(null); onRest.run(); }}, {"Play", (Runnable) () -> turn("play")}, {"Tidy up", (Runnable) () -> turn("tidy")}, {"Controls", (Runnable) () -> turn("controls")}, {"Settings", (Runnable) () -> turn("settings")}};
        };
    }
    private static final String[][] CONTROLS = {{"A D, SPACE", "run, jump, flip, wall jump"}, {"SHIFT, S, Q", "walk; duck and slide; dash"}, {"LEFT", "hit, dig, shoot"}, {"RIGHT", "place, use, eat"}, {"1-9, E", "hotbar, inventory"}, {"X", "grab, then click to throw"}, {"B", "keep what you hold"}, {"Z", "mend the windows"}, {"T, G, C", "gravity, waves, crew"}, {"0 - =", "pen, eraser, lead"}, {"F, V, M", "emote, fire, sound"}, {"ESC", "this menu"}};

    private List<Button> buttons() {
        List<Button> out = new ArrayList<>();
        if (menu != null) {
            Object[][] p = page(); int n = p.length, y0 = (int) (FLOOR * ui / 2) - n * 14 + (menu.equals("controls") ? 150 : 24); y0 = Math.min(y0, (int) (FLOOR * ui) - n * 28 - 8);
            for (int i = 0; i < n; i++) out.add(new Button(new Rectangle(hudW / 2 - 130, y0 + i * 28, 260, 25), (String) p[i][0], null, (Runnable) p[i][1]));
            return out;
        }
        int x0 = hudW / 2 - 180, y0 = 10;
        for (int i = 0; i < 9; i++) { int n = i; out.add(new Button(new Rectangle(x0 + i * 40, y0, 40, 40), String.valueOf(i + 1), inv[i], () -> use(n))); }
        if (slot > 8 || palette) for (int i = 0; i < (real ? 3 : 4); i++) { int n = 9 + i; if (palette || slot == n) out.add(new Button(new Rectangle(x0 + 372 + (palette ? i * 40 : 0), y0, 40, 40), "", i < 3 ? extra[i] : pocket.isEmpty() ? "Icons you dug out" : pocket.get(pocket.size() - 1), () -> use(n))); }
        if (palette && real) for (int i = 9; i < 36; i++) { int n = i; out.add(new Button(new Rectangle(x0 + i % 9 * 40, y0 + 50 + (i / 9 - 1) * 40, 40, 40), "", inv[i], () -> { if (slot > 8) use(0); Item a = inv[n]; inv[n] = inv[slot]; inv[slot] = a; tell("SWAP " + slot + " " + n); touched = time; asked = false; use(slot); })); }
        else if (palette) {
            List<Item> all = new ArrayList<>(List.of(new Item(), Item.of("sword", "Diamond sword", "item/diamond_sword"), Item.of("pick", "Diamond pickaxe", "item/diamond_pickaxe"), Item.of("bow", "Bow", "item/bow"), Item.of("rod", "Fishing rod", "item/fishing_rod")));
            for (Tile t : Tile.ALL) if (t != Tile.SNOWY && t != Tile.BEDROCK) all.add(Item.of(t));
            for (int i = 0; i < all.size(); i++) { Item o = all.get(i); out.add(new Button(new Rectangle(x0 + i % 13 * 40, y0 + 50 + i / 13 * 40, 40, 40), "", o, () -> { if (slot > 8) use(0); inv[slot] = o; use(slot); palette = false; })); }
        }
        return out;
    }

    // ---- one tip at a time, and each only once

    private final java.util.ArrayDeque<String> tips = new java.util.ArrayDeque<>(); private double tipT = -1, tipWait = 2;
    private static final Map<String, String> TIPS = Map.ofEntries(Map.entry("move", "A and D to run, SPACE to jump. ESC opens the menu"), Map.entry("icon", "Hold LEFT CLICK on an icon: it goes into your inventory"), Map.entry("bar", "You can dig down into the taskbar"), Map.entry("edge", "Punch the side of the screen until it breaks"), Map.entry("grab", "X picks up windows, icons and mobs"), Map.entry("throw", "CLICK throws it, X puts it down, B keeps it"),
        Map.entry("mend", "Z mends every window. Nothing was closed"), Map.entry("world", "This is your real world. Hold W in the light to go back"), Map.entry("put", "RIGHT CLICK puts it down: here, or anywhere in Minecraft"), Map.entry("rope", "Hold RIGHT CLICK to swing. W and S: shorter, longer"), Map.entry("glide", "Hold SPACE in the air to glide"));
    void tip(String id) { if (set.tips && set.had.add(id)) { tips.add(TIPS.get(id)); set.save(); } }
    private double playedFor;
    private void tipping(double dt) {
        playedFor += dt;
        if (playedFor > 1) tip("move"); if (playedFor > 14 && !icons.isEmpty()) tip("icon"); if (playedFor > 32 && apps.raw != null && !panes.isEmpty()) tip("grab"); if (playedFor > 60) tip("bar"); if (!outside() && playedFor > 20 && (me.x < 40 || me.x > w - 40)) tip("edge");
        if (apps.load != null) tip("throw"); if (slot < 9 && cur().kind.equals("rod")) tip("rope"); if (slot < 9 && cur().kind.equals("file")) tip("put"); if (elytra) tip("glide");
        if (tipT > 0) { if ((tipT -= dt) <= 0) { tips.poll(); tipWait = 3; } } else if (!tips.isEmpty() && (tipWait -= dt) <= 0) tipT = 6;
    }

    // ---- coin rush: a dozen coins against the clock

    /** x, y, still there. */
    private List<double[]> coins; private double rushT; private int got;
    void rush() {
        if (coins != null) { coins = null; say("Another time"); return; }
        if (outside()) { say("Coins are for the desktop"); return; }
        coins = new ArrayList<>(); rushT = 40; got = 0;
        for (int i = 0; i < 400 && coins.size() < 12; i++) {
            double x = 30 + r.nextInt(w - 60), y = ground(x) - 24 - (r.nextInt(3) == 0 ? 60 + r.nextInt(80) : r.nextInt(30));
            List<Pane> ps = panes(); if (!ps.isEmpty() && r.nextInt(3) == 0) { Pane p = ps.get(r.nextInt(ps.size())); if (!p.max && p.y > 90 && p.y < floorAt(x) - 30) { x = Math.max(20, Math.min(w - 20, p.x + r.nextDouble() * p.w)); y = p.y - 24; } }
            boolean near = y < 70 || !free(x, y + 8, 8, 16); for (double[] c : coins) near |= Math.hypot(c[0] - x, c[1] - y) < 70;
            if (!near) coins.add(new double[]{x, y});
        }
        say("Go!"); Synth.play("random/orb", 0.8, 0.7);
    }
    private void rushing(double dt) {
        if (coins == null) return;
        if (outside() || me.dead > 0 || (rushT -= dt) <= 0) { say(got + " of " + (got + coins.size()) + " coins"); pixels += got / 3; coins = null; return; }
        for (int i = coins.size() - 1; i >= 0; i--) { double[] c = coins.get(i); if (Math.abs(c[0] - me.x) < 22 && Math.abs(c[1] - me.y + 26) < 40) { coins.remove(i); got++; stars(c[0], c[1], 6, "particle/glitter_5"); Synth.play("random/orb", 1 + got * 0.05, 0.7); dirty.add(new Rectangle((int) c[0] - 20, (int) c[1] - 20, 40, 40)); } }
        if (coins.isEmpty()) { int ms = (int) ((40 - rushT) * 10); boolean best = set.bestCoins == 0 || ms < set.bestCoins; if (best) { set.bestCoins = ms; set.save(); } pixels += 4 + (int) (rushT / 6); coins = null; did("coins"); say(ms / 10 + "." + ms % 10 + " seconds" + (best ? ", a record!" : ", your best is " + set.bestCoins / 10 + "." + set.bestCoins % 10)); Synth.play("random/levelup", 1, 0.8); }
    }
    /** Something to be proud of, for the game's list of advancements. */
    void did(String what) {
        if (!done.add(what)) return;
        tell("DID " + what);
        String t = switch (what) { case "caves" -> "bar"; case "throw" -> "grab"; default -> what; }; // no need to be told anymore
        if (!TIPS.containsKey(t)) return;
        boolean now = TIPS.get(t).equals(tips.peek()) && tipT > 0; set.had.add(t); tips.remove(TIPS.get(t)); if (now) { tipT = -1; tipWait = 2; }
    }
    private final java.util.Set<String> done = new java.util.HashSet<>();

    // ---- who lives in the real world

    /** A mob or a player out there, as the game last told us. */
    static final class Being { int id; String pic; double x, y, tx, ty, w, h, hurt, walk; int dir = 1; boolean foe, hit; BufferedImage[] im = new BufferedImage[5]; boolean here; }
    final Map<Integer, Being> beings = new java.util.LinkedHashMap<>();
    /** id|picture|x|y|width|height|which way|flags, with ; between. */
    public void beings(String l) {
        for (Being b : beings.values()) b.here = false;
        if (world()) for (String q : l.split(";")) { String[] v = q.split("\\|"); if (v.length < 8) continue;
            int id = Integer.parseInt(v[0]); boolean isNew = !beings.containsKey(id); Being b = beings.computeIfAbsent(id, k -> new Being()); b.id = id; b.pic = v[1]; b.here = true;
            b.tx = (Double.parseDouble(v[2]) - here.x0) * B; b.ty = (here.high + 1 - Double.parseDouble(v[3])) * B; b.w = Double.parseDouble(v[4]) * B; b.h = Double.parseDouble(v[5]) * B; b.dir = Integer.parseInt(v[6]); int f = Integer.parseInt(v[7]); b.foe = (f & 1) != 0; boolean hit = (f & 2) != 0; if (hit && !b.hit) { b.hurt = 1; if (set.numbers) text(b.tx, b.ty - b.h, "!", 0xFFE08A); } b.hit = hit;
            if (isNew || Math.hypot(b.tx - b.x, b.ty - b.y) > 200) { b.x = b.tx; b.y = b.ty; }
            for (int i = 0; i < 5; i++) if (b.im[i] == null) b.im[i] = Assets.file("mobs/" + b.pic + "-" + i + ".png");
        }
        for (Being b : beings.values()) if (!b.here) { dirty.add(box(b)); if (b.hurt > 0) stars(b.x, b.y - b.h / 2, 10, "particle/generic_5"); }
        beings.values().removeIf(b -> !b.here);
    }
    private static Rectangle box(Being b) { double k = Math.max(b.w, b.h) + 14; return new Rectangle((int) (b.x - k), (int) (b.y - k - 10), (int) k * 2, (int) k + 24); }
    private void living(double dt) {
        if (!world()) { beings.clear(); return; }
        for (Being b : beings.values()) {
            double k = 1 - Math.exp(-dt * 12), ox = b.x, oy = b.y; dirty.add(box(b)); b.x += (b.tx - b.x) * k; b.y += (b.ty - b.y) * k; b.walk += Math.abs(b.x - ox); b.hurt = Math.max(0, b.hurt - dt * 3); if (Math.hypot(b.x - ox, b.y - oy) > 0.05) dirty.add(box(b));
            if (b.foe && me.dead == 0 && me.hurt == 0 && Math.abs(b.x - me.x) < b.w / 2 + 8 && me.y > b.y - b.h && me.y - 50 < b.y) me.hit(2, Math.signum(me.x - b.x) * 220, -180, null);
        }
    }

    // ---- drawing

    final List<Rectangle> dirty = new ArrayList<>();
    private Rectangle before = new Rectangle();
    /** What has to be painted again since last time. */
    public Rectangle changed() {
        Rectangle now = new Rectangle(-1, -1, 0, 0);
        for (Actor a : actors) grow(now, a.x, a.y - 30 * a.size, 105 * a.size);
        for (Critter c : critters) grow(now, c.x, c.y - 30, 62);
        if (coins != null) for (double[] c : coins) grow(now, c[0], c[1], 18);
        for (Shot s : shots) grow(now, s.x, s.y, 34);
        for (Bit b : bits) grow(now, b.x, b.y, 16);
        for (Word v : words) grow(now, v.x, v.y, 30);
        apps.grow(now); if (hook != null) { grow(now, hook.x, hook.y, 12); grow(now, me.x, me.y - 40, 40); }
        if (roams()) grow(now, exitX, exitY - 30, 70);
        if (playing) grow(now, mouseX, mouseY, 60);
        for (Rectangle d : dirty) if (now.width <= 0) now.setBounds(d); else now.add(d);
        dirty.clear();
        if (roams()) { double x = Math.rint(camX * view), y = Math.rint(camY * view); if (x != shownX || y != shownY) { shownX = x; shownY = y; now.setBounds(0, 0, W, H); } else now.translate((int) -camX, (int) -camY); } // from there to the screen
        if (playing || bannerT > -0.2) now.add(hudArea());
        Rectangle out = now.union(before);
        before = now;
        return out;
    }
    private Rectangle hudArea() { if (menu != null) return new Rectangle(0, 0, W, H); return new Rectangle((int) (hudX / ui), (int) (hudY / ui), (int) (hudW / ui) + 1, (int) ((palette ? 262 : 168) / ui) + 1); }
    static void grow(Rectangle r, double x, double y, double by) { Rectangle q = new Rectangle((int) (x - by), (int) (y - by), (int) by * 2, (int) by * 2); if (r.width <= 0) r.setBounds(q); else r.add(q); }

    public void paint(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Graphics2D screen = g;
        if (outside()) { sky(g); g = (Graphics2D) g.create(); g.clipRect(0, 0, W, FLOOR); if (roams()) g.translate(-Math.rint(camX * view) / view, -Math.rint(camY * view) / view); }
        if (playing && !outside()) for (Icon i : icons) if (!i.bagged) icon(g, i);
        Graphics2D flat = (Graphics2D) g.create(); flat.scale(1 / view, 1 / view);
        java.awt.geom.AffineTransform at = flat.getTransform(); if (Math.abs(at.getScaleX() - 1) < 1e-6) flat.setTransform(new java.awt.geom.AffineTransform(1, 0, 0, 1, Math.rint(at.getTranslateX()), Math.rint(at.getTranslateY()))); // pixel for pixel, which is quick
        flat.drawImage(still, 0, 0, null); flat.dispose();
        edges(g); apps.paint(g);
        if (!outside()) for (int c = 0; c < cols; c++) if (barDug[c] > 0 && !holes[c]) { // cracks in the taskbar
            double f = floorAt(c * B + 1), y = Math.min(f, h - 12); Random q = new Random(c * 31L); g.setStroke(new BasicStroke(1.6f));
            for (int i = 0; i < 2 + barDug[c] * 7; i++) { double x1 = c * B + 4 + q.nextInt(24), x2 = c * B + 4 + q.nextInt(24), y2 = y + 5 + q.nextInt((int) Math.max(8, h - y)); g.setColor(new Color(0, 0, 0, 170)); g.draw(new java.awt.geom.Line2D.Double(x1 + 1, y + 1, x2 + 1, y2 + 1)); g.setColor(new Color(255, 255, 255, 220)); g.draw(new java.awt.geom.Line2D.Double(x1, y, x2, y2)); }
        }
        if (playing && here.index == exitRoom && roams()) { // the way back up
            g.setPaint(new java.awt.GradientPaint(0, (float) exitY - 90, new Color(170, 215, 255, 0), 0, (float) exitY, new Color(190, 225, 255, 130))); g.fill(new java.awt.geom.Rectangle2D.Double(exitX - 15, exitY - 90, 30, 90));
            if (Math.abs(me.x - exitX) < 70 && Math.abs(me.y - exitY) < 70) label(g, "hold W: back to the desktop", exitX, exitY - 112, 1.5, 0xCFEFFF);
        }
        if (hook != null) { double ex = me.x + me.face * 8, ey = me.eye() - 6, sag = Math.max(0, hook.len - Math.hypot(hook.x - ex, hook.y - ey)) * 0.4; java.awt.geom.QuadCurve2D c = new java.awt.geom.QuadCurve2D.Double(ex, ey, (ex + hook.x) / 2, (ey + hook.y) / 2 + sag, hook.x, hook.y); g.setStroke(new BasicStroke(3)); g.setColor(new Color(0x222222)); g.draw(c); g.setStroke(new BasicStroke(1.4f)); g.setColor(new Color(0xE8E8E8)); g.draw(c); g.fillOval((int) hook.x - 4, (int) hook.y - 4, 8, 8); }
        if (playing) {
            if (digX >= 0) Assets.part(g, Assets.get("block/destroy_stage_" + (1 + 2 * Math.min(4, (int) (digT * 5)))), 16, 0, 0, 16, 16, digX * B, oy + digY * B, B, B);
            if (digging != null) Assets.part(g, Assets.get("block/destroy_stage_" + (1 + 2 * Math.min(4, (int) (digT * 5)))), 16, 0, 0, 16, 16, digging.x - digging.size / 2, digging.y - digging.size / 2, digging.size, digging.size);
            if (me.tool == Actor.Tool.BLOCK || me.tool == Actor.Tool.PICK || slot == 12) { g.setColor(new Color(255, 255, 255, 130)); g.setStroke(new BasicStroke(2)); g.drawRect(col(mouseX) * B + 1, oy + row(mouseY) * B + 1, B - 2, B - 2); }
        }
        if (apps.load instanceof Icon i && outside()) icon(g, i);
        for (Being b : beings.values()) {
            boolean goes = Math.abs(b.tx - b.x) > 1.5; BufferedImage im = b.im[goes ? 1 + (int) (b.walk / Math.max(8, b.h * 0.28)) % 4 : 0]; if (im == null) im = b.im[0]; if (im == null) continue;
            double k = Math.max(b.w, b.h) * 1.5; Graphics2D q = (Graphics2D) g.create(); q.translate(b.x, b.y + k * 0.1); q.scale(b.dir, 1); q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR); q.drawImage(im, (int) (-k / 2), (int) -k, (int) k, (int) k, null);
            if (b.hurt > 0.4) { q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f)); q.drawImage(red(b, im), (int) (-k / 2), (int) -k, (int) k, (int) k, null); } q.dispose();
        }
        if (coins != null) for (double[] c : coins) { double s = 22 * Math.abs(Math.cos(time * 3 + c[0])) + 3; Assets.part(g, Assets.get("item/gold_nugget"), 16, 0, 0, 16, 16, c[0] - s / 2, c[1] - 11 + Math.sin(time * 4 + c[0]) * 3, s, 22); if (Assets.get("item/gold_nugget") == null) { g.setColor(new Color(0xFFC83D)); g.fillOval((int) (c[0] - s / 2), (int) c[1] - 11, (int) s, 22); } }
        for (Critter c : critters) { Mobs.draw(g, c); if (c.hp < c.max) bar(g, c.x, c.y - c.tall() - 14, 26, c.hp / c.max, 0xE05050); }
        for (Actor a : actors) {
            if (!playing) { g.setColor(new Color(0, 0, 0, 1)); g.fillOval((int) (a.x - 24 * a.size), (int) (a.y - 74 * a.size), (int) (48 * a.size), (int) (78 * a.size)); } // so that there's something to click on
            StickPainter p = new StickPainter(); p.x = a.x; p.y = a.y; p.px = B * a.size; p.turn = a.turn; p.time = time; if (a == me) p.armor = worn;
            Graphics2D q = g;
            if (a.dead > 0.9) { q = (Graphics2D) g.create(); q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, 1 - (a.dead - 0.9) * 2))); }
            p.paint(q, a.look, a.rig, a.hurt > 0.7 ? Color.WHITE : null, hold(a), null);
            if (a.hp < a.maxHp && a.dead == 0) bar(g, a.x, a.y - 78 * a.size, 34 * a.size, a.hp / a.maxHp, a.team == 1 ? 0xE05050 : 0x5CD67A);
            if (a != me && a.name != null && (a.size > 1.5 || Math.hypot(mouseX - a.x, mouseY - a.y + 30) < 60)) label(g, a.name, a.x, a.y - 86 * a.size - 14, 2, 0xFFFFFF);
        }
        for (Shot s : shots) {
            if (s.kind == 4) continue; // all flames
            if (s.kind == 7) { g.setColor(Color.getHSBColor((float) (s.life % 1), 0.8f, 1)); g.fillOval((int) s.x - 6, (int) s.y - 2, 9, 7); g.fillRect((int) s.x + 1, (int) s.y - 15, 2, 15); continue; }
            if (s.kind > 4) { if (s.im != null) Assets.part(g, s.im, s.im.getWidth(), 0, 0, s.im.getWidth(), s.im.getHeight(), s.x - 9, s.y - 9, 18, 18); else { g.setColor(Color.WHITE); g.fillOval((int) s.x - 5, (int) s.y - 5, 10, 10); } continue; }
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
        Graphics2D flatHud = (Graphics2D) screen.create(); flatHud.scale(1 / ui, 1 / ui); flatHud.translate(hudX, hudY); g = flatHud;
        if (playing) hud(g);
        if (bannerT > 0 && menu == null) faded(g, Math.min(1, bannerT * 2), q -> { int y = palette ? 236 : playing ? 72 : 30, bw = Assets.width(banner, 2); q.setColor(new Color(0x90101010, true)); q.fillRoundRect(hudW / 2 - bw / 2 - 12, y - 6, bw + 24, 29, 8, 8); label(q, banner, hudW / 2.0, y, 2, 0xFFFFFF); });
        else if (tipT > 0 && menu == null && playing && !palette) faded(g, Math.min(1, Math.min(tipT, 6 - tipT) * 2), q -> { int tw = Assets.width(tips.peek(), 1.5); q.setColor(new Color(0x90101010, true)); q.fillRoundRect(hudW / 2 - tw / 2 - 10, 70, tw + 20, 24, 8, 8); label(q, tips.peek(), hudW / 2.0, 76, 1.5, 0xE8F4FF); });
    }

    /** Cracks where you hit the edge, and the hole once it gives way. */
    private void edges(Graphics2D g) {
        if (outside()) return;
        for (int s = 0; s < 2; s++) {
            if (cracks[s] == 0) continue;
            double x = s == 0 ? 0 : w, in = s == 0 ? 1 : -1, y = floorAt(s == 0 ? 1 : w - 1); Random q = new Random(s + 7);
            if (cracks[s] >= 5) { // jagged, with the sky behind it
                java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(x, y - 128);
                for (int i = 0; i <= 12; i++) p.lineTo(x + in * ((i % 2 == 0 ? 9 : 22) + q.nextInt(8)), y - 124 + i * 10.3);
                p.lineTo(x, y); p.closePath(); g.setColor(new Color(SKY[1])); g.fill(p); g.setColor(Color.WHITE); g.setStroke(new BasicStroke(2)); g.draw(p);
            }
            g.setStroke(new BasicStroke(1.6f));
            for (int i = 0; i < cracks[s] * 3; i++) { double a = (q.nextDouble() - 0.5) * 2.8, cx = x, cy = y - 40 - q.nextInt(40); for (int k = 0; k < 3; k++) { double nx = cx + in * Math.cos(a) * (8 + q.nextInt(12)), ny = cy + Math.sin(a) * (8 + q.nextInt(14)); g.setColor(new Color(0, 0, 0, 130)); g.draw(new java.awt.geom.Line2D.Double(cx + 1, cy + 1, nx + 1, ny + 1)); g.setColor(new Color(255, 255, 255, 220)); g.draw(new java.awt.geom.Line2D.Double(cx, cy, nx, ny)); cx = nx; cy = ny; a += (q.nextDouble() - 0.5) * 1.2; } }
        }
    }

    private StickPainter.Held hold(Actor a) {
        if (a == me && apps.load != null) return null;
        Object o = a != me ? a.tool : slot == 12 ? pocket.isEmpty() ? null : pocket.get(pocket.size() - 1) : cur();
        if (o == null || o == Actor.Tool.FISTS || o == Actor.Tool.HAND || o instanceof Item i && (i.none() || i.kind.equals("hand"))) return null;
        return (g, x, y, ang) -> {
            Graphics2D q = (Graphics2D) g.create(); q.translate(x, y);
            int f = Math.sin(a.turn) >= 0 ? 1 : -1;
            q.scale(a.size, a.size);
            if (o instanceof Icon i) { q.drawImage(i.image, -14, -14, 28, 28, null); q.dispose(); return; }
            if (o instanceof Item i && (i.kind.equals("block") || i.kind.equals("file"))) { i.tile.draw(q, i.kind.equals("file") ? -12 : -8, i.kind.equals("file") ? -12 : -8, i.kind.equals("file") ? 24 : 16); q.dispose(); return; }
            Actor.Tool t = o instanceof Item i ? i.tool() : (Actor.Tool) o; BufferedImage im = o instanceof Item i ? i.icon : null;
            if (t == Actor.Tool.ITEM || t == Actor.Tool.ERASER) { if (im != null) Assets.part(q, im, im.getWidth(), 0, 0, im.getWidth(), im.getHeight(), -10, -12, 20, 20); q.dispose(); return; }
            q.rotate(t == Actor.Tool.BOW || t == Actor.Tool.PEN ? ang : ang - f * 0.95);
            if (f < 0) q.scale(1, -1);
            switch (t) {
                case SWORD -> item(q, im != null ? im : Assets.get("item/diamond_sword"), 0, 0, 36);
                case PICK -> item(q, im != null ? im : Assets.get("item/diamond_pickaxe"), 0, 0, 32);
                case BOW -> item(q, im != null ? im : Assets.get("item/bow"), 1, 0, 30);
                case PEN -> item(q, im != null ? im : Assets.get("item/brush"), 2, 0, 28);
                case STAFF -> { item(q, Assets.get("item/blaze_rod"), 0, -14, 48); Assets.part(q, Assets.get("block/command_block_front"), 16, 0, 0, 16, 16, 38, -9, 18, 18); }
                default -> {}
            }
            q.dispose();
        };
    }

    /** An item's picture lying along the x axis, its handle at 0. way: 1 for bows, which point the other way in theirs, 2 for brushes, whose bristles are where others have the handle. */
    static void item(Graphics2D g, BufferedImage im, int way, double from, double size) {
        Graphics2D q = (Graphics2D) g.create(); q.translate(from, 0);
        if (way == 2) { q.translate(size * 0.9, 0); q.rotate(Math.PI); }
        q.rotate(way == 1 ? Math.PI * 0.75 : Math.PI / 4);
        if (im == null) { q.setColor(new Color(0x9AD7D2)); q.setStroke(new BasicStroke(4)); q.drawLine(0, 0, (int) (size * 0.7), -(int) (size * 0.7)); }
        else Assets.part(q, im, im.getWidth(), 0, 0, im.getWidth(), im.getHeight(), way == 1 ? -size * 0.5 : -size * 0.18, way == 1 ? -size * 0.5 : -size * 0.82, size, size);
        q.dispose();
    }

    private void icon(Graphics2D g, Icon i) {
        Graphics2D q = (Graphics2D) g.create();
        java.awt.geom.Area see = null;
        for (Pane p : panes) if (p.x < i.x + 60 && p.x + p.w > i.x - 60 && p.y < i.y + 70 && p.y + p.h > i.y - 50) { if (see == null) see = new java.awt.geom.Area(new Rectangle(0, 0, w, h)); see.subtract(new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(p.x, p.y, p.w, p.h))); }
        if (see != null) q.clip(see);
        q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        q.drawImage(i.image, (int) (i.x - i.size / 2), (int) (i.y - i.size / 2), (int) i.size, (int) i.size, null);
        q.setFont(new Font("Segoe UI", Font.PLAIN, 12).deriveFont((float) (12 / ui))); FontMetrics m = q.getFontMetrics();
        String s = i.name; while (s.length() > 3 && m.stringWidth(s) > 86 / ui) s = s.substring(0, s.length() - 2); if (s.length() < i.name.length()) s += "\u2026";
        int x = (int) (i.x - m.stringWidth(s) / 2.0), y = (int) (i.y + i.size / 2 + 15 / ui);
        q.setColor(new Color(0, 0, 0, 190)); q.drawString(s, x + 1, y + 1); q.setColor(Color.WHITE); q.drawString(s, x, y);
        q.dispose();
    }

    private static BufferedImage red(Being b, BufferedImage im) { BufferedImage o = new BufferedImage(im.getWidth(), im.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE); Graphics2D g = o.createGraphics(); g.drawImage(im, 0, 0, null); g.setComposite(AlphaComposite.SrcAtop); g.setColor(new Color(0xFF3030)); g.fillRect(0, 0, im.getWidth(), im.getHeight()); g.dispose(); return o; }
    private static void faded(Graphics2D g, double a, java.util.function.Consumer<Graphics2D> draw) { Graphics2D q = (Graphics2D) g.create(); q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, a)))); draw.accept(q); q.dispose(); }
    private static void bar(Graphics2D g, double x, double y, double ww, double v, int color) {
        g.setColor(new Color(0, 0, 0, 150)); g.fillRoundRect((int) (x - ww / 2 - 1), (int) y - 1, (int) ww + 2, 6, 4, 4);
        g.setColor(new Color(color)); g.fillRoundRect((int) (x - ww / 2), (int) y, (int) (ww * Math.max(0, v)), 4, 3, 3);
    }
    private static void label(Graphics2D g, String s, double x, double y, double size, int c) { Assets.text(g, s, x - Assets.width(s, size) / 2.0, y, size, c); }

    private void hud(Graphics2D g) {
        List<Button> all = buttons(); double mx = hx(), my = hy();
        if (menu != null) { menu(g, all, mx, my); return; }
        // the hotbar steps back when you don't need it
        boolean near = my < 90 && Math.abs(mx - hudW / 2.0) < 260; double see = palette || near || hudSeen < 2.5 ? 1 : Math.max(0.35, 1 - (hudSeen - 2.5));
        faded(g, see, q -> slots(q, all, mx, my));
        int x0 = hudW / 2 - 180;
        if (me.hp < me.maxHp) for (int k = 0; k < 10; k++) { double v = me.hp - k * 2; int hx = x0 + k * 15; Assets.part(g, Assets.get("gui/sprites/hud/heart/container"), 9, 0, 0, 9, 9, hx, 53, 15, 15); if (v > 0) Assets.part(g, Assets.get(v > 1 ? "gui/sprites/hud/heart/full" : "gui/sprites/hud/heart/half"), 9, 0, 0, 9, 9, hx, 53, 15, 15); }
        if (pixelT > 0) faded(g, pixelT, q -> { Assets.part(q, Assets.get("item/amethyst_shard"), 16, 0, 0, 16, 16, x0 + 300, 52, 18, 18); Assets.text(q, String.valueOf(pixels), x0 + 321, 55, 1.5, 0xFFFFFF); });
        if (coins != null) label(g, got + " of " + (got + coins.size()) + "   " + (int) Math.ceil(rushT), hudW / 2.0, 100, 2, 0xFFE08A);
        else if (waves && wave > 0 && bannerT <= 0) label(g, "Wave " + wave, hudW / 2.0, 100, 1.5, 0xE0E0E0);
    }
    private void menu(Graphics2D g, List<Button> all, double mx, double my) {
        int high = (int) (FLOOR * ui); g.setColor(new Color(0x80000000, true)); g.fillRect(-hudX, -hudY, (int) (W * ui) + 2, (int) (H * ui) + 2);
        String title = switch (menu) { case "play" -> "Play"; case "tidy" -> "Tidy up"; case "settings" -> "Settings"; case "controls" -> "Controls"; default -> "StickCraft"; };
        int top = all.get(0).at.y;
        if (menu.equals("controls")) { int y = top - 12 - CONTROLS.length * 21; g.setColor(new Color(0xB0101010, true)); g.fillRoundRect(hudW / 2 - 200, y - 52, 420, top - y + 90, 12, 12); label(g, title, hudW / 2.0, y - 40, 3, 0xFFFFFF); for (String[] c : CONTROLS) { Assets.text(g, c[0], hudW / 2.0 - 24 - Assets.width(c[0], 1.5), y, 1.5, 0xFFE08A); Assets.text(g, c[1], hudW / 2.0 - 8, y, 1.5, 0xE8E8E8); y += 21; } }
        else label(g, title, hudW / 2.0, top - 44, 3, 0xFFFFFF);
        for (Button b : all) { Rectangle q = b.at; boolean over = q.contains(mx, my); if (!Assets.nine(g, over ? "gui/sprites/widget/button_highlighted" : "gui/sprites/widget/button", 200, 20, 3, q.x, q.y, q.width, q.height, 1.5)) { g.setColor(new Color(over ? 0x8A8AA8 : 0x6F6F6F)); g.fillRect(q.x, q.y, q.width, q.height); } Assets.text(g, b.label, q.x + (q.width - Assets.width(b.label, 1.5)) / 2.0, q.y + 7, 1.5, over ? 0xFFFFA0 : 0xFFFFFF); }
    }
    private void slots(Graphics2D g, List<Button> all, double mx, double my) {
        int i = 0, x0 = all.get(0).at.x;
        if (Assets.get("gui/sprites/hud/hotbar") != null) Assets.part(g, Assets.get("gui/sprites/hud/hotbar"), 182, 0, 0, 182, 22, x0 - 2, 8, 364, 44);
        for (Button b : all) {
            Rectangle q = b.at;
            if (i >= 9 && !Assets.nine(g, "gui/sprites/container/slot", 18, 18, 1, q.x, q.y, q.width, q.height, 2)) { g.setColor(new Color(0x8B8B8B)); g.fillRect(q.x + 1, q.y + 1, q.width - 2, q.height - 2); }
            if (i < 9 && Assets.get("gui/sprites/hud/hotbar") == null) { g.setColor(new Color(0, 0, 0, 120)); g.fillRect(q.x + 1, q.y + 1, 38, 38); }
            if (b.icon instanceof Icon c) { g.drawImage(c.image, q.x + 5, q.y + 5, 30, 30, null); if (pocket.size() > 1) count(g, pocket.size(), q); }
            else if (b.icon instanceof Item it && !it.none()) {
                if (it.icon != null) Assets.part(g, it.icon, it.icon.getWidth(), 0, 0, it.icon.getWidth(), it.icon.getHeight(), q.x + 4, q.y + 4, 32, 32); else if (it.tile != null) it.tile.draw(g, q.x + 6, q.y + 6, 28);
                if (it.count > 1) count(g, it.count, q);
            }
            if (i < 9 ? i == slot : slot > 8 && (palette ? i == slot : i == 9)) { if (!Assets.nine(g, "gui/sprites/hud/hotbar_selection", 24, 23, 4, q.x - 4, q.y - 4, 48, 48, 2)) { g.setColor(Color.WHITE); g.setStroke(new BasicStroke(3)); g.drawRect(q.x, q.y, 39, 39); } }
            i++;
        }
        for (Button b : all) if (b.at.contains(mx, my)) {
            String s = b.icon instanceof Item t ? t.none() ? "" : t.name : b.icon instanceof Icon c ? c.name : String.valueOf(b.icon);
            if (s.isEmpty()) continue;
            int ww = Assets.width(s, 1.5); g.setColor(new Color(0xE0100010, true)); g.fillRoundRect(b.at.x, b.at.y + 46, ww + 12, 20, 6, 6); Assets.text(g, s, b.at.x + 6, b.at.y + 50, 1.5, 0xFFFFFF);
        }
    }
    private static void count(Graphics2D g, int n, Rectangle q) { String s = String.valueOf(n); Assets.text(g, s, q.x + 38 - Assets.width(s, 2), q.y + 21, 2, 0xFFFFFF); }
}
