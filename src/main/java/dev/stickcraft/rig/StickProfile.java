package dev.stickcraft.rig;

import java.util.Base64;
import java.util.Random;

/** Everything you can change about a stick figure. Fits in a short code you can share. */
public final class StickProfile implements Cloneable {
    public static final String[] HATS = {"None", "Cap", "Top hat", "Crown", "Headband", "Horns", "Halo", "Headphones", "Wizard", "Antenna", "Spikes"};
    public static final String[] BACKS = {"None", "Scarf", "Cape", "Twin tails", "Tail", "Wings"};
    public static final String[] EYES = {"None", "Dots", "Angry", "Happy", "Visor", "Cyclops"};
    public static final String[] RUNS = {"Classic", "Ninja", "Goofy", "Sneaky", "Heroic"};
    public static final String[] TRAILS = {"None", "Ink", "Sparks", "Notes", "Pixels", "Flames"};
    public static final String[] FINISHES = {"Flat", "Glow", "Rainbow", "Soft", "Fade"};
    public static final String[] HEADS = {"Solid", "Hollow", "Square", "Hollow square", "Diamond"};

    public int color = 0x19B5A5, accent = 0xFFFFFF, item = 0xFFC83D;
    /** Percentages. */
    public int head = 106, thick = 116, torso = 100, arms = 100, legs = 100, bounce = 22, shoulders = 0;
    public int headShape, hat, back, eyes, run, trail, finish;
    public boolean enabled = true, moves = true, outline = false;

    public StickProfile copy() { try { return (StickProfile) clone(); } catch (CloneNotSupportedException e) { throw new AssertionError(e); } }

    private int[] all() {
        return new int[]{color >> 16 & 255, color >> 8 & 255, color & 255, accent >> 16 & 255, accent >> 8 & 255, accent & 255, item >> 16 & 255, item >> 8 & 255, item & 255,
            head, thick, torso, arms, legs, bounce, shoulders, headShape, hat, back, eyes, run, trail, finish, (enabled ? 1 : 0) | (moves ? 2 : 0) | (outline ? 4 : 0)};
    }

    public String code() {
        int[] a = all();
        byte[] b = new byte[a.length + 1];
        b[0] = 1;
        for (int i = 0; i < a.length; i++) b[i + 1] = (byte) a[i];
        return "STICK-" + Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Null if it isn't a code. Whatever is in it, the result is within limits. */
    public static StickProfile parse(String code) {
        if (code == null || !code.trim().startsWith("STICK-") || code.length() > 120) return null;
        byte[] b;
        try { b = Base64.getUrlDecoder().decode(code.trim().substring(6)); } catch (IllegalArgumentException e) { return null; }
        if (b.length != 25 || b[0] != 1) return null;
        int[] v = new int[24];
        for (int i = 0; i < 24; i++) v[i] = b[i + 1] & 255;
        StickProfile p = new StickProfile();
        p.color = v[0] << 16 | v[1] << 8 | v[2];
        p.accent = v[3] << 16 | v[4] << 8 | v[5];
        p.item = v[6] << 16 | v[7] << 8 | v[8];
        p.head = v[9]; p.thick = v[10]; p.torso = v[11]; p.arms = v[12]; p.legs = v[13]; p.bounce = v[14]; p.shoulders = v[15];
        p.headShape = v[16]; p.hat = v[17]; p.back = v[18]; p.eyes = v[19]; p.run = v[20]; p.trail = v[21]; p.finish = v[22];
        p.enabled = (v[23] & 1) != 0; p.moves = (v[23] & 2) != 0; p.outline = (v[23] & 4) != 0;
        return p.clamp();
    }

    private static int in(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int pick(int v, String[] of) { return v < 0 || v >= of.length ? 0 : v; }

    public StickProfile clamp() {
        head = in(head, 50, 200); thick = in(thick, 40, 220); torso = in(torso, 60, 150); arms = in(arms, 60, 170); legs = in(legs, 60, 150);
        bounce = in(bounce, 0, 100); shoulders = in(shoulders, 0, 100);
        headShape = pick(headShape, HEADS); hat = pick(hat, HATS); back = pick(back, BACKS); eyes = pick(eyes, EYES); run = pick(run, RUNS); trail = pick(trail, TRAILS); finish = pick(finish, FINISHES);
        return this;
    }

    public static StickProfile random(Random r) {
        StickProfile p = new StickProfile();
        p.color = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.55f + r.nextFloat() * 0.45f, 0.65f + r.nextFloat() * 0.35f) & 0xFFFFFF;
        p.accent = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.4f + r.nextFloat() * 0.6f, 0.9f) & 0xFFFFFF;
        p.item = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f) & 0xFFFFFF;
        p.head = 80 + r.nextInt(60); p.thick = 75 + r.nextInt(60); p.torso = 85 + r.nextInt(35); p.arms = 85 + r.nextInt(40); p.legs = 85 + r.nextInt(40);
        p.bounce = r.nextInt(101); p.shoulders = r.nextInt(3) == 0 ? r.nextInt(80) : 0;
        p.headShape = r.nextInt(HEADS.length); p.hat = r.nextInt(HATS.length); p.back = r.nextInt(BACKS.length); p.eyes = r.nextInt(EYES.length);
        p.run = r.nextInt(RUNS.length); p.trail = r.nextInt(TRAILS.length); p.finish = r.nextInt(FINISHES.length); p.outline = r.nextInt(3) == 0;
        return p;
    }

    public static StickProfile of(int color, int accent, int headShape, int hat, int back, int eyes, int run) {
        StickProfile p = new StickProfile();
        p.color = color; p.accent = accent; p.headShape = headShape; p.hat = hat; p.back = back; p.eyes = eyes; p.run = run;
        return p;
    }

    public static final String[] PRESET_NAMES = {"Tealeaf", "Inkblot", "Royal", "Ember", "Static", "Noodle", "Tank", "Ghostlight"};
    public static StickProfile preset(int i) {
        StickProfile p = switch (i) {
            case 1 -> of(0x23232B, 0xE8E4D8, 0, 4, 1, 1, 1);
            case 2 -> of(0x7A3FD0, 0xFFD23F, 0, 3, 2, 1, 4);
            case 3 -> of(0xE2502B, 0xFFE08A, 4, 5, 4, 2, 0);
            case 4 -> of(0x3E8BFF, 0x9CFFEE, 3, 9, 0, 4, 0);
            case 5 -> of(0xF26DB0, 0xFFF4C7, 0, 0, 3, 3, 2);
            case 6 -> of(0x6E7B52, 0xC8B273, 2, 0, 0, 2, 4);
            case 7 -> of(0xC9F2FF, 0x8FB8FF, 1, 6, 5, 0, 0);
            default -> new StickProfile();
        };
        if (i == 5) { p.bounce = 100; p.arms = 160; p.legs = 130; p.thick = 65; }
        if (i == 6) { p.thick = 200; p.legs = 75; p.shoulders = 90; p.bounce = 10; }
        if (i == 7) { p.finish = 1; p.trail = 2; }
        return p;
    }

    public double headR() { return 0.2 * head / 100; }
    public double limbR() { return 0.048 * thick / 100; }
    /** The colour right now: rainbow ones change. */
    public int colorAt(double seconds) { return finish == 2 ? java.awt.Color.HSBtoRGB((float) (seconds * 0.15 % 1), 0.75f, 1f) & 0xFFFFFF : color; }
}
