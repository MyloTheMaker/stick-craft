package dev.stickcraft.desktop;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Blocks for the desktop. The game hands over its own textures (and so your resource pack); without the game there are plain ones. */
public enum Tile {
    DIRT("dirt", 0x8A6244, 0.4), GRASS("grass_block_side", 0x6AA84F, 0.4), STONE("stone", 0x8A8A8A, 0.9), COBBLE("cobblestone", 0x757575, 0.9), PLANKS("oak_planks", 0xB08D57, 0.6), LOG("oak_log", 0x6B5232, 0.7),
    BRICKS("bricks", 0x9C5A4A, 0.9), GLASS("glass", 0xCFEFF5, 0.2), SAND("sand", 0xDCCF9F, 0.35), OBSIDIAN("obsidian", 0x1E1530, 3), GOLD("gold_block", 0xF6D14B, 1), DIAMOND("diamond_block", 0x62E0D9, 1.2), TNT("tnt_side", 0xDB3B2E, 0.1),
    NOTE("note_block", 0x7A4A32, 0.5), SLIME("slime_block", 0x7BCB5E, 0.2), LADDER("ladder", 0xA47C4B, 0.3), GLOW("glowstone", 0xF3C66B, 0.3), CRAFTING("crafting_table_front", 0x8A5A33, 0.6), FURNACE("furnace_front", 0x6E6E6E, 0.9),
    BOOKS("bookshelf", 0x9A7B4F, 0.5), IRON("iron_block", 0xDCDCDC, 1), EMERALD("emerald_block", 0x35C95F, 1.2), REDSTONE("redstone_block", 0xA81E09, 0.8), LAMP("redstone_lamp_on", 0xE8B66B, 0.3), PUMPKIN("jack_o_lantern", 0xD98A1F, 0.5),
    HOME("nether_portal", 0xB04CFF, 0.5);

    public static final Tile[] ALL = values();
    /** Its picture, under textures/block/. */
    public final String texture;
    public final int color;
    /** Seconds to dig. */
    public final double hard;
    public BufferedImage image;
    Tile(String texture, int color, double hard) { this.texture = texture; this.color = color; this.hard = hard; }

    public boolean solid() { return this != LADDER && this != HOME; }
    public String label() { return this == HOME ? "Portal home" : name().charAt(0) + name().substring(1).toLowerCase(); }

    public static void load() {
        for (Tile t : ALL) {
            BufferedImage im = Assets.get("block/" + t.texture);
            if (im != null && im.getHeight() > im.getWidth()) im = im.getSubimage(0, 0, im.getWidth(), im.getWidth()); // the first frame
            if (im == null) { im = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB); for (int i = 0; i < 256; i++) im.setRGB(i % 16, i / 16, 0xFF000000 | t.color); }
            t.image = im;
        }
    }

    String sound() {
        return switch (this) { case DIRT, GRASS, TNT, SLIME -> "dig/grass1"; case PLANKS, LOG, NOTE, LADDER, CRAFTING, BOOKS, PUMPKIN -> "dig/wood1"; case SAND -> "dig/sand1"; case GLASS, GLOW, LAMP, HOME -> "random/glass1"; default -> "dig/stone1"; };
    }

    public void draw(Graphics2D g, double x, double y, double size) { Assets.part(g, image, 16, 0, 0, 16, 16, x, y, size, size); }
}
