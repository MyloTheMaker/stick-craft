package dev.stickcraft.desktop;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Minecraft's mobs, put together from their own textures. Feet at 0, 0; two screen pixels per texture pixel, like the blocks. */
final class Mobs {
    private Mobs() {}
    static final int SLIME = 0, SPIDER = 1, CREEPER = 2, ZOMBIE = 3, SKELETON = 4;
    static final String[] NAME = {"slime", "spider", "creeper", "zombie", "skeleton"};
    static final double[] HP = {9, 8, 10, 12, 9}, HALF = {15, 16, 9, 9, 9}, TALL = {30, 24, 50, 60, 60};
    static final int[] COLOR = {0x6CBF5A, 0x3B2F2A, 0x55B04A, 0x4E7A45, 0xC9C9C9};

    static void draw(Graphics2D g0, Desk.Critter c) {
        BufferedImage im = Assets.get("entity/" + NAME[c.kind] + "/" + NAME[c.kind]);
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(c.x, c.y);
        int f = c.vx < -4 || c.look < 0 ? -1 : 1;
        double go = Math.min(1, Math.abs(c.vx) / 50), sw = Math.sin(c.t * 10) * 0.6 * go;
        boolean white = c.hurt > 0.6 || c.fuse >= 0 && c.fuse * 8 % 1 < 0.5;
        if (im == null) { g.setColor(new Color(COLOR[c.kind])); g.fillRoundRect(-(int) HALF[c.kind], -(int) TALL[c.kind], (int) HALF[c.kind] * 2, (int) TALL[c.kind], 8, 8); g.dispose(); return; }
        switch (c.kind) {
            case SLIME -> {
                double q = c.ground ? 1 + 0.06 * Math.sin(c.t * 8) : 0.86; g.scale(q, 1 / q);
                box(g, im, 6, 22, 6, 6, -12, -28, 24, 24);
                box(g, im, 34, 2, 2, 2, -10 + f * 2, -23, 7, 7); box(g, im, 34, 6, 2, 2, 4 + f * 2, -23, 7, 7); box(g, im, 33, 9, 1, 1, f * 2, -12, 4, 4);
                box(g, im, 8, 8, 8, 8, -16, -32, 32, 32);
            }
            case SPIDER -> {
                for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) { Graphics2D q = (Graphics2D) g.create(); q.translate(s * 5, -14); q.scale(s, 1); q.rotate(0.25 + i * 0.16 + Math.sin(c.t * 16 + i * 1.7) * 0.18 * go); box(q, im, 20, 2, 16, 2, 0, -2, 27, 4); q.dispose(); }
                box(g, im, 12, 24, 10, 8, -10 - f * 7, -26, 20, 16); box(g, im, 40, 12, 8, 8, -8 + f * 5, -22, 16, 16);
            }
            case CREEPER -> {
                if (c.fuse >= 0) { double q = 1 + (1 - c.fuse) * 0.25; g.scale(q, q); }
                limb(g, im, 64, 4, 20, 4, 6, -8, -12, sw * 7); limb(g, im, 64, 4, 20, 4, 6, 0, -12, -sw * 7);
                box(g, im, 20, 20, 8, 12, -8, -36, 16, 24); box(g, im, 8, 8, 8, 8, -8, -52, 16, 16);
            }
            case ZOMBIE -> {
                turn(g, im, 4, 20, 4, 12, -1, -24, -sw); turn(g, im, 4, 20, 4, 12, 1, -24, sw);
                box(g, im, 20, 20, 8, 12, -8, -48, 16, 24);
                turn(g, im, 44, 20, 4, 12, 0, -44, -f * (Math.PI / 2 + 0.08 * Math.sin(c.t * 3))); turn(g, im, 44, 20, 4, 12, 0, -41, -f * (Math.PI / 2 - 0.12 + 0.08 * Math.sin(c.t * 3)));
                box(g, im, 8, 8, 8, 8, -8 + f, -64, 16, 16);
            }
            default -> {
                turn(g, im, 2, 18, 2, 12, -2, -24, -sw); turn(g, im, 2, 18, 2, 12, 2, -24, sw);
                box(g, im, 32, 20, 8, 12, -8, -48, 16, 24); box(g, im, 20, 20, 8, 12, -8, -48, 16, 24); // you can see through to its spine
                turn(g, im, 42, 18, 2, 12, 0, -44, -f * Math.PI / 2);
                Graphics2D q = (Graphics2D) g.create(); q.translate(f * 24, -44); q.scale(f, 1); Desk.item(q, Assets.get("item/bow"), 1, 0, 30); q.dispose();
                box(g, im, 8, 8, 8, 8, -8 + f, -64, 16, 16);
            }
        }
        if (white) { g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f)); g.setColor(c.fuse >= 0 ? Color.WHITE : new Color(0xFF3030)); g.fillRect(-(int) HALF[c.kind], -(int) TALL[c.kind], (int) HALF[c.kind] * 2, (int) TALL[c.kind]); }
        g.dispose();
    }

    private static int wide(BufferedImage im) { return 64; }
    private static void box(Graphics2D g, BufferedImage im, double u, double v, double w, double h, double x, double y, double dw, double dh) { Assets.part(g, im, wide(im), u, v, w, h, x, y, dw, dh); }
    private static void limb(Graphics2D g, BufferedImage im, int tw, double u, double v, double w, double h, double x, double y, double shift) { Assets.part(g, im, tw, u, v, w, h, x + shift * 0.4, y - Math.abs(shift) * 0.2, w * 2, h * 2); }
    private static void turn(Graphics2D g, BufferedImage im, double u, double v, double w, double h, double x, double y, double a) { Graphics2D q = (Graphics2D) g.create(); q.translate(x, y); q.rotate(a); box(q, im, u, v, w, h, -w, 0, w * 2, h * 2); q.dispose(); }
}
