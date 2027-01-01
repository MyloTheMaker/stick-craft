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
    /** In your hotbar, in place of what was there. */
    boolean bagged; Object under;
    public Icon(String name, BufferedImage image, double size, double x, double y) { this.name = name; this.image = image; this.size = size; this.x = realX = firstX = x; this.y = realY = firstY = y; }
    boolean at(double px, double py) { return Math.abs(px - x) < size / 2 && Math.abs(py - y) < size / 2; }
}
