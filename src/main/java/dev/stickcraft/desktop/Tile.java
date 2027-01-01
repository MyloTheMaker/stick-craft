package dev.stickcraft.desktop;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Blocks for the desktop. These are always there; any other block of yours is added when it turns up in your inventory. */
public final class Tile {
    private static final Map<String, Tile> BY = new HashMap<>();
    private static final List<Tile> LIST = new ArrayList<>();
    private static Tile t(String id, String texture, int color, double hard, String sound) { Tile t = new Tile(id.contains(":") ? id : "minecraft:" + id, texture, color, hard, sound); LIST.add(t); return t; }
    private static final String G = "dig/grass1", W = "dig/wood1", S = "dig/stone1", D = "dig/sand1", L = "random/glass1";

    public static final Tile DIRT = t("dirt", "dirt", 0x8A6244, 0.4, G), GRASS = t("grass_block", "grass_block_side", 0x6AA84F, 0.4, G), STONE = t("stone", "stone", 0x8A8A8A, 0.9, S), COBBLE = t("cobblestone", "cobblestone", 0x757575, 0.9, S),
        PLANKS = t("oak_planks", "oak_planks", 0xB08D57, 0.6, W), LOG = t("oak_log", "oak_log", 0x6B5232, 0.7, W), BRICKS = t("bricks", "bricks", 0x9C5A4A, 0.9, S), GLASS = t("glass", "glass", 0xCFEFF5, 0.2, L), SAND = t("sand", "sand", 0xDCCF9F, 0.35, D),
        OBSIDIAN = t("obsidian", "obsidian", 0x1E1530, 3, S), GOLD = t("gold_block", "gold_block", 0xF6D14B, 1, S), DIAMOND = t("diamond_block", "diamond_block", 0x62E0D9, 1.2, S), TNT = t("tnt", "tnt_side", 0xDB3B2E, 0.1, G), NOTE = t("note_block", "note_block", 0x7A4A32, 0.5, W),
        SLIME = t("slime_block", "slime_block", 0x7BCB5E, 0.2, G), LADDER = t("ladder", "ladder", 0xA47C4B, 0.3, W), GLOW = t("glowstone", "glowstone", 0xF3C66B, 0.3, L), CRAFTING = t("crafting_table", "crafting_table_front", 0x8A5A33, 0.6, W), FURNACE = t("furnace", "furnace_front", 0x6E6E6E, 0.9, S),
        BOOKS = t("bookshelf", "bookshelf", 0x9A7B4F, 0.5, W), IRON = t("iron_block", "iron_block", 0xDCDCDC, 1, S), EMERALD = t("emerald_block", "emerald_block", 0x35C95F, 1.2, S), REDSTONE = t("redstone_block", "redstone_block", 0xA81E09, 0.8, S), LAMP = t("redstone_lamp", "redstone_lamp_on", 0xE8B66B, 0.3, L),
        PUMPKIN = t("jack_o_lantern", "jack_o_lantern", 0xD98A1F, 0.5, W), HOME = t("stickcraft:home", "nether_portal", 0xB04CFF, 0.5, L),
        // the world behind the screen
        SANDSTONE = t("sandstone", "sandstone", 0xD8CB9B, 0.7, S), SNOWY = t("snowy_grass", "grass_block_snow", 0xE8EEF0, 0.4, G), SNOW = t("snow_block", "snow", 0xF3FAFA, 0.3, D), LEAVES = t("oak_leaves", "oak_leaves", 0x4C8A2C, 0.15, G), CACTUS = t("cactus", "cactus_side", 0x5B8C2E, 0.3, G),
        COAL_ORE = t("coal_ore", "coal_ore", 0x555555, 1.1, S), IRON_ORE = t("iron_ore", "iron_ore", 0xB79A86, 1.2, S), GOLD_ORE = t("gold_ore", "gold_ore", 0xE3C85A, 1.3, S), DIAMOND_ORE = t("diamond_ore", "diamond_ore", 0x6FE3DD, 1.5, S), REDSTONE_ORE = t("redstone_ore", "redstone_ore", 0xB3281C, 1.3, S), EMERALD_ORE = t("emerald_ore", "emerald_ore", 0x3FCB68, 1.5, S),
        NETHERRACK = t("netherrack", "netherrack", 0x6E3434, 0.3, S), SOUL = t("soul_sand", "soul_sand", 0x54413A, 0.4, D), QUARTZ_ORE = t("nether_quartz_ore", "nether_quartz_ore", 0x9A6A62, 1, S), NETHER_GOLD = t("nether_gold_ore", "nether_gold_ore", 0xA5622E, 1, S),
        BARREL = t("barrel", "barrel_side", 0x86663A, 0.6, W), BEDROCK = t("bedrock", "bedrock", 0x555555, 1e9, S);

    public static final Tile[] ALL = LIST.toArray(new Tile[0]);
    static { LADDER.solid = HOME.solid = false; LADDER.climb = true; GLOW.glow = LAMP.glow = PUMPKIN.glow = HOME.glow = true; LADDER.full = GLASS.full = LEAVES.full = false; }

    public final String id, texture, sound;
    public final int color;
    /** Seconds to dig. */
    public final double hard;
    public boolean solid = true;
    /** Water and the like; something to climb; something that burns; something you can't see past. */
    public boolean fluid, climb, hot, glow, full = true;
    public String label;
    public BufferedImage image;

    private Tile(String id, String texture, int color, double hard, String sound) {
        this.id = id; this.texture = texture; this.color = color; this.hard = hard; this.sound = sound;
        String n = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        label = id.equals("stickcraft:home") ? "Portal home" : n.substring(0, 1).toUpperCase() + n.substring(1);
        BY.put(id, this);
    }

    /** A block of yours that isn't one of those above. */
    static Tile real(String id, String label, String face, int color, double hard, boolean solid, String sound) {
        Tile t = BY.get(id);
        if (t != null) return t;
        t = new Tile(id, face, color, hard, sound); t.label = label; t.solid = solid; t.glow = id.contains("torch") || id.contains("lantern") || id.contains("shroomlight") || id.contains("froglight") || id.contains("campfire");
        t.image = Assets.file("faces/" + face + ".png");
        if (t.image == null) t.image = plain(color);
        return t;
    }
    /** One of your files as a block. */
    static Tile picture(String id, String label, BufferedImage im) { Tile t = BY.get(id); if (t == null) { t = new Tile(id, "file", 0xFFFFFF, 0.3, W); t.label = label; t.full = false; } t.image = im != null ? im : plain(0xFFFFFF); return t; }
    /** A block of the real world as it stands there: key|id|label|color|hard|flags|sound */
    static void world(String line) {
        String[] v = line.split("\\|", -1); String key = "world:" + v[0];
        if (BY.containsKey(key)) return;
        Tile t = new Tile(key, v[0], Integer.parseInt(v[3]), Double.parseDouble(v[4]), v[6]);
        int f = Integer.parseInt(v[5]); t.solid = (f & 1) != 0; t.fluid = (f & 2) != 0; t.full = (f & 4) != 0; t.climb = (f & 8) != 0; t.hot = (f & 16) != 0;
        t.label = new String(java.util.Base64.getDecoder().decode(v[2]), java.nio.charset.StandardCharsets.UTF_8);
        t.image = Assets.file("faces/" + v[0] + ".png"); if (t.image == null) t.image = plain(t.color);
    }
    static Tile of(String id) { return BY.get(id); }

    private static BufferedImage plain(int color) { BufferedImage im = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB); for (int i = 0; i < 256; i++) im.setRGB(i % 16, i / 16, 0xFF000000 | color); return im; }

    public static void load() {
        for (Tile t : ALL) {
            BufferedImage im = Assets.get("block/" + t.texture);
            if (im != null && im.getHeight() > im.getWidth()) im = im.getSubimage(0, 0, im.getWidth(), im.getWidth()); // the first frame
            t.image = im != null ? im : plain(t.color);
        }
        if (Assets.get("block/oak_leaves") != null) LEAVES.image = Assets.tinted(LEAVES.image, 0x77AB2F); // gray in the game's files
    }

    public int ordinal() { return LIST.indexOf(this); }
    public boolean solid() { return solid; }
    public String label() { return label; }
    String sound() { return sound; }
    public void draw(Graphics2D g, double x, double y, double size) { Assets.part(g, image, 16, 0, 0, 16, 16, x, y, size, size); }
}
