package dev.stickcraft.desktop;

import java.awt.image.BufferedImage;

/** One of the icons on your real desktop. Only ever its place changes, never the file behind it. */
public final class Icon {
    public final String name;
    public final BufferedImage image;
    public final double size;
    /** Where the file is; null for things like the Recycle Bin. */
    public String path;
    /** Middle of the picture, in our pixels; where it is now, where Windows has it, and where it was when we came. */
    public double x, y, realX, realY;
    public final double firstX, firstY;
    double vx, vy;
    /** More than 0: just thrown, and it hurts. */
    double hot;
    /** Where it was before everything fell down. */
    double upX = Double.NaN, upY;
    /** In your hotbar, in place of what was there. */
    boolean bagged; Object under;
    public Icon(String name, BufferedImage image, double size, double x, double y) { this.name = name; this.image = image; this.size = size; this.x = realX = firstX = x; this.y = realY = firstY = y; }
    /** As long as a name can be over in the game. */
    public static String shortName(String n) { return n.length() > 64 ? n.substring(0, 64) : n; }
    boolean at(double px, double py) { return Math.abs(px - x) < size / 2 && Math.abs(py - y) < size / 2; }
}
