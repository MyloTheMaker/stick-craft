package dev.stickcraft.desktop;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Minecraft's own pictures and letters. None of them are in this mod: the game writes out the ones it is using right now (resource packs
 * included), and without the game they're read from the installed Minecraft.
 */
public final class Assets {
    private Assets() {}

    /** Everything the game should hand over, besides the blocks. Under textures/, without .png. */
    public static final String[] PICTURES = {
        "item/diamond_sword", "item/diamond_pickaxe", "item/bow", "item/brush", "item/blaze_rod", "item/lead", "item/amethyst_shard", "item/gold_nugget", "item/fishing_rod", "item/iron_axe", "block/sponge", "block/command_block_front",
        "gui/sprites/hud/heart/full", "gui/sprites/hud/heart/half", "gui/sprites/hud/heart/container", "gui/sprites/hud/hotbar", "gui/sprites/hud/hotbar_selection",
        "gui/sprites/widget/button", "gui/sprites/widget/button_highlighted", "gui/sprites/container/slot", "font/ascii",
        "entity/slime/slime", "entity/creeper/creeper", "entity/zombie/zombie", "entity/skeleton/skeleton", "entity/spider/spider", "entity/projectiles/arrow",
        "environment/sun", "environment/clouds", "particle/critical_hit", "particle/note", "particle/flame", "particle/generic_5", "particle/damage", "particle/glitter_5",
        "particle/explosion_0", "particle/explosion_2", "particle/explosion_4", "particle/explosion_6", "particle/explosion_8", "particle/explosion_10", "particle/explosion_12", "particle/explosion_14",
        "block/destroy_stage_1", "block/destroy_stage_3", "block/destroy_stage_5", "block/destroy_stage_7", "block/destroy_stage_9"
    };
    /** Under sounds/, without .ogg. */
    public static final String[] SOUNDS = {
        "dig/stone1", "dig/stone2", "dig/wood1", "dig/wood2", "dig/grass1", "dig/sand1", "random/glass1", "random/explode1", "random/fuse", "random/bow", "random/bowhit1", "note/harp", "damage/hit1",
        "entity/player/attack/strong1", "entity/player/attack/sweep1", "entity/player/attack/crit1", "entity/player/attack/knockback1", "random/pop", "random/levelup", "random/orb", "random/click",
        "mob/slime/small1", "mob/slime/big1", "mob/creeper/death", "mob/zombie/death", "mob/skeleton/death", "mob/spider/death", "mob/endermen/portal", "item/brush/brushing_generic1"
    };

    static File dir = new File(".");
    private static final Map<String, BufferedImage> ALL = new HashMap<>();
    private static ZipFile game;

    static void from(File where) {
        dir = where; ALL.clear();
        try {
            String os = System.getProperty("os.name").toLowerCase(), home = System.getProperty("user.home");
            File mc = os.contains("win") ? new File(System.getenv("APPDATA"), ".minecraft") : os.contains("mac") ? new File(home, "Library/Application Support/minecraft") : new File(home, ".minecraft");
            File[] vs = new File(mc, "versions").listFiles();
            File best = new File(mc, "versions/1.21.1/1.21.1.jar");
            if (!best.isFile() && vs != null) for (File v : vs) { File j = new File(v, v.getName() + ".jar"); if (v.getName().startsWith("1.21") && j.length() > 9_000_000) best = j; }
            if (best.isFile()) game = new ZipFile(best);
        } catch (Exception e) { /* then only what the game gave us */ }
    }

    static byte[] bytes(String path) {
        try {
            File f = new File(dir, "mc/" + path);
            if (f.isFile()) return Files.readAllBytes(f.toPath());
            if (game != null) { var e = game.getEntry("assets/minecraft/" + path); if (e != null) try (var in = game.getInputStream(e)) { return in.readAllBytes(); } }
        } catch (Exception e) { /* as if it weren't there */ }
        return null;
    }

    /** Null if Minecraft isn't around. */
    static BufferedImage get(String name) {
        if (ALL.containsKey(name)) return ALL.get(name);
        BufferedImage out = null;
        byte[] b = bytes("textures/" + name + ".png");
        if (b != null) try {
            BufferedImage in = ImageIO.read(new ByteArrayInputStream(b));
            out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics(); g.drawImage(in, 0, 0, null); g.dispose();
        } catch (Exception e) { System.err.println("Can't read " + name + ": " + e); }
        ALL.put(name, out);
        return out;
    }

    /** Written out by the game: pictures of your items and blocks. */
    private static final Map<String, BufferedImage> FILES = new HashMap<>();
    static BufferedImage file(String path) {
        BufferedImage was = FILES.get(path);
        if (was != null) return was;
        byte[] b = bytes(path);
        if (b == null) return null;
        try { BufferedImage im = ImageIO.read(new ByteArrayInputStream(b)); if (im != null) FILES.put(path, im); return im; } catch (Exception e) { return null; }
    }
    static BufferedImage tinted(BufferedImage in, int c) {
        BufferedImage o = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < in.getHeight(); y++) for (int x = 0; x < in.getWidth(); x++) { int p = in.getRGB(x, y); o.setRGB(x, y, p & 0xFF000000 | (p >> 16 & 255) * (c >> 16 & 255) / 255 << 16 | (p >> 8 & 255) * (c >> 8 & 255) / 255 << 8 | (p & 255) * (c & 255) / 255); }
        return o;
    }
    /** Pictures that the game adds on top of the sky: their black is nothing. */
    static BufferedImage glow(String name) {
        BufferedImage in = get(name);
        if (in == null) return null;
        return ALL.computeIfAbsent(name + "*", k -> { BufferedImage o = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB); for (int y = 0; y < in.getHeight(); y++) for (int x = 0; x < in.getWidth(); x++) { int p = in.getRGB(x, y), m = Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255)); o.setRGB(x, y, m << 24 | p & 0xFFFFFF); } return o; });
    }

    /** A part of a picture, given in the sizes of the original texture, so that sharper resource packs work too. */
    static void part(Graphics2D g, BufferedImage im, int texW, double u, double v, double w, double h, double x, double y, double dw, double dh) {
        if (im == null) return;
        double k = im.getWidth() / (double) texW;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        Graphics2D q = (Graphics2D) g.create(); q.translate(x, y); q.scale(dw / 1000, dh / 1000);
        q.drawImage(im, 0, 0, 1000, 1000, (int) (u * k), (int) (v * k), (int) ((u + w) * k), (int) ((v + h) * k), null); q.dispose();
    }

    private static int[] widths;
    static int width(String s, double size) {
        BufferedImage f = get("font/ascii");
        if (f == null) return (int) (s.length() * size * 5.5);
        if (widths == null) {
            int k = f.getWidth() / 128; widths = new int[256];
            for (int c = 0; c < 256; c++) { int wide = c == 32 ? 3 : 0; for (int x = 0; x < 8 * k; x++) for (int y = 0; y < 8 * k; y++) if (f.getRGB(c % 16 * 8 * k + x, c / 16 * 8 * k + y) >>> 24 != 0) wide = Math.max(wide, x / k + 1); widths[c] = wide + 1; }
        }
        int n = 0;
        for (char c : s.toCharArray()) n += widths[c < 256 ? c : '?'];
        return (int) (n * size);
    }
    private static final Map<Integer, BufferedImage> INKED = new HashMap<>();
    /** In the game's letters, with their shadow. x, y = top left; size = screen pixels per letter pixel. */
    static void text(Graphics2D g, String s, double x, double y, double size, int color) {
        BufferedImage f = get("font/ascii");
        if (f == null) { g.setFont(new java.awt.Font("Monospaced", java.awt.Font.BOLD, (int) (size * 9))); g.setColor(Color.BLACK); g.drawString(s, (int) x + 1, (int) (y + size * 8) + 1); g.setColor(new Color(color)); g.drawString(s, (int) x, (int) (y + size * 8)); return; }
        int dark = (color >> 2) & 0x3F3F3F;
        for (int pass = 0; pass < 2; pass++) {
            BufferedImage im = INKED.computeIfAbsent(pass == 0 ? dark : color & 0xFFFFFF, c -> {
                if (INKED.size() > 60) INKED.clear();
                BufferedImage o = new BufferedImage(f.getWidth(), f.getHeight(), BufferedImage.TYPE_INT_ARGB);
                for (int a = 0; a < f.getWidth(); a++) for (int b = 0; b < f.getHeight(); b++) if (f.getRGB(a, b) >>> 24 > 20) o.setRGB(a, b, 0xFF000000 | c);
                return o;
            });
            double at = x + (pass == 0 ? size : 0);
            for (char c : s.toCharArray()) { int n = c < 256 ? c : '?'; part(g, im, 128, n % 16 * 8, n / 16 * 8, 8, 8, at, y + (pass == 0 ? size : 0), 8 * size, 8 * size); at += width(String.valueOf((char) n), size); }
        }
    }

    /** A picture with fixed borders, stretched in between, as the game's buttons are. */
    static boolean nine(Graphics2D g, String name, int texW, int texH, int b, double x, double y, double w, double h, double s) {
        BufferedImage im = get(name);
        if (im == null) return false;
        double[] u = {0, b, texW - b, texW}, v = {0, b, texH - b, texH}, px = {x, x + b * s, x + w - b * s, x + w}, py = {y, y + b * s, y + h - b * s, y + h};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) part(g, im, texW, u[i], v[j], u[i + 1] - u[i], v[j + 1] - v[j], px[i], py[j], px[i + 1] - px[i], py[j + 1] - py[j]);
        return true;
    }
}
