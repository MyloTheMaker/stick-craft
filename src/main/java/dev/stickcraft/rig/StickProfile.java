package dev.stickcraft.rig;

import java.util.Base64;
import java.util.Random;

/** Everything you can change about a stick figure. Fits in a short code you can share. */
public final class StickProfile implements Cloneable {
    public static final String[] HATS = {"None", "Cap", "Top hat", "Crown", "Headband", "Horns", "Halo", "Headphones", "Wizard", "Antenna", "Spikes", "Beanie", "Santa", "Pirate", "Viking", "Cowboy", "Chef", "Propeller", "Cat ears", "Bunny ears", "Flower", "Graduate", "Bow", "Party hat"};
    public static final String[] BACKS = {"None", "Scarf", "Cape", "Twin tails", "Tail", "Wings", "Sword", "Bat wings", "Angel wings", "Fox tail", "Jetpack", "Quiver", "Shell", "Guitar"};
    public static final String[] EYES = {"None", "Dots", "Angry", "Happy", "Visor", "Cyclops", "Big", "Sleepy", "Hearts", "Stars", "Crosses", "Wink", "Tall", "Drawn by you"};
    public static final String[] RUNS = {"Classic", "Ninja", "Goofy", "Sneaky", "Heroic", "Zombie", "Airplane", "Robot", "Ballet", "March"};
    public static final String[] TRAILS = {"None", "Ink", "Sparks", "Notes", "Pixels", "Flames", "Hearts", "Snow", "Bubbles", "Petals", "Smoke", "Souls"};
    public static final String[] FINISHES = {"Flat", "Glow", "Rainbow", "Soft", "Fade", "Stripes", "Pulse", "Shift"};
    public static final String[] HEADS = {"Solid", "Hollow", "Square", "Hollow square", "Diamond", "Triangle", "Hexagon", "Star", "Heart", "Egg", "TV"};
    public static final String[] HAIRS = {"None", "Spiky", "Mohawk", "Ponytail", "Long", "Bob", "Curly", "Bun", "Fringe", "Buzz cut", "Pigtails", "Quiff"};
    public static final String[] MOUTHS = {"None", "Smile", "Grin", "Frown", "Open", "Flat", "Tongue", "Cat", "Fangs", "Moustache", "Beard"};
    public static final String[] FACES = {"None", "Glasses", "Shades", "Monocle", "Eye patch", "Mask", "Bandana", "Blush", "Scar", "Goggles", "Clown nose", "War paint"};
    public static final String[] WEARS = {"None", "Tie", "Bow tie", "Belt", "Sash", "Necklace", "Buttons", "Skirt", "Medal", "Poncho", "Shirt"};
    public static final String[] GLOVES = {"None", "Gloves", "Mittens", "Bracelets", "Boxing", "Claws"};
    public static final String[] SHOES = {"None", "Sneakers", "Boots", "Clown", "Socks", "Skates", "Paws"};
    public static final String[] STANCES = {"Relaxed", "Hands on hips", "Arms crossed", "Ready", "Shy", "Salute", "Proud", "Slouch"};
    /** What can have a color of its own; the first three go with the body otherwise, the others with the second color. */
    public static final String[] PAINTS = {"Head", "Arms", "Legs", "Hands and feet", "Hair", "Hat", "Back", "Clothes", "On the face"};

    public int color = 0x19B5A5, accent = 0xFFFFFF, item = 0xFFC83D;
    /** Percentages. */
    public int head = 106, thick = 116, torso = 100, arms = 100, legs = 100, bounce = 22, shoulders = 0, tall = 100, neck = 0, hands = 100, feet = 100, eyeSize = 100, hatSize = 100;
    public int headShape, hat, back, eyes, run, trail, finish, hair, mouth, face, wear, gloves, shoes, stance;
    public boolean enabled = true, moves = true, outline = false, armor = true, extras = true, blink = true;
    /** -1: as it comes. */
    public int[] paint = new int[9]; { java.util.Arrays.fill(paint, -1); }
    /** Eyes drawn by hand: 12 rows of 12 dots, the left one is the highest bit. */
    public int[] drawn = {0, 0, 0, 0b001100001100, 0b001100001100, 0b001100001100, 0, 0, 0b010000000010, 0b001100001100, 0b000011110000, 0};

    public StickProfile copy() { try { StickProfile p = (StickProfile) clone(); p.paint = paint.clone(); p.drawn = drawn.clone(); return p; } catch (CloneNotSupportedException e) { throw new AssertionError(e); } }

    private int flags() { return (enabled ? 1 : 0) | (moves ? 2 : 0) | (outline ? 4 : 0) | (armor ? 8 : 0) | (extras ? 16 : 0) | (blink ? 32 : 0); }
    public String code() {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); b.write(2);
        for (int c : new int[]{color, accent, item}) { b.write(c >> 16); b.write(c >> 8); b.write(c); }
        for (int v : new int[]{head, thick, torso, arms, legs, bounce, shoulders, tall, neck, hands, feet, eyeSize, hatSize, headShape, hat, back, eyes, run, trail, finish, hair, mouth, face, wear, gloves, shoes, stance, flags()}) b.write(v);
        int mask = 0; for (int i = 0; i < 9; i++) if (paint[i] >= 0) mask |= 1 << i;
        b.write(mask >> 8); b.write(mask); for (int c : paint) if (c >= 0) { b.write(c >> 16); b.write(c >> 8); b.write(c); }
        if (eyes == 13) for (int i = 0; i < 12; i += 2) { int v = drawn[i] << 12 | drawn[i + 1]; b.write(v >> 16); b.write(v >> 8); b.write(v); }
        return "STICK-" + Base64.getUrlEncoder().withoutPadding().encodeToString(b.toByteArray());
    }

    /** Null if it isn't a code. Whatever is in it, the result is within limits. Codes from before 1.2 still work. */
    public static StickProfile parse(String code) {
        if (code == null || !code.trim().startsWith("STICK-") || code.length() > 160) return null;
        byte[] b;
        try { b = Base64.getUrlDecoder().decode(code.trim().substring(6)); } catch (IllegalArgumentException e) { return null; }
        if (b.length < 25 || b[0] != 1 && b[0] != 2 || b[0] == 1 && b.length != 25) return null;
        StickProfile p = new StickProfile(); int[] at = {1}; java.util.function.IntSupplier n = () -> at[0] < b.length ? b[at[0]++] & 255 : 0, rgb = () -> n.getAsInt() << 16 | n.getAsInt() << 8 | n.getAsInt();
        p.color = rgb.getAsInt(); p.accent = rgb.getAsInt(); p.item = rgb.getAsInt();
        p.head = n.getAsInt(); p.thick = n.getAsInt(); p.torso = n.getAsInt(); p.arms = n.getAsInt(); p.legs = n.getAsInt(); p.bounce = n.getAsInt(); p.shoulders = n.getAsInt();
        if (b[0] == 2) { if (b.length < 40) return null; p.tall = n.getAsInt(); p.neck = n.getAsInt(); p.hands = n.getAsInt(); p.feet = n.getAsInt(); p.eyeSize = n.getAsInt(); p.hatSize = n.getAsInt(); }
        p.headShape = n.getAsInt(); p.hat = n.getAsInt(); p.back = n.getAsInt(); p.eyes = n.getAsInt(); p.run = n.getAsInt(); p.trail = n.getAsInt(); p.finish = n.getAsInt();
        if (b[0] == 2) { p.hair = n.getAsInt(); p.mouth = n.getAsInt(); p.face = n.getAsInt(); p.wear = n.getAsInt(); p.gloves = n.getAsInt(); p.shoes = n.getAsInt(); p.stance = n.getAsInt(); }
        int f = n.getAsInt(); p.enabled = (f & 1) != 0; p.moves = (f & 2) != 0; p.outline = (f & 4) != 0;
        if (b[0] == 2) {
            p.armor = (f & 8) != 0; p.extras = (f & 16) != 0; p.blink = (f & 32) != 0;
            int mask = n.getAsInt() << 8 | n.getAsInt(); for (int i = 0; i < 9; i++) p.paint[i] = (mask >> i & 1) != 0 ? rgb.getAsInt() : -1;
            if (p.eyes == 13) for (int i = 0; i < 12; i += 2) { int v = rgb.getAsInt(); p.drawn[i] = v >> 12 & 4095; p.drawn[i + 1] = v & 4095; }
        }
        return p.clamp();
    }

    private static int in(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int pick(int v, String[] of) { return v < 0 || v >= of.length ? 0 : v; }

    public StickProfile clamp() {
        head = in(head, 50, 200); thick = in(thick, 40, 220); torso = in(torso, 60, 150); arms = in(arms, 60, 170); legs = in(legs, 60, 150);
        bounce = in(bounce, 0, 100); shoulders = in(shoulders, 0, 100); tall = in(tall, 75, 125); neck = in(neck, 0, 100); hands = in(hands, 50, 250); feet = in(feet, 50, 250); eyeSize = in(eyeSize, 50, 200); hatSize = in(hatSize, 80, 160);
        headShape = pick(headShape, HEADS); hat = pick(hat, HATS); back = pick(back, BACKS); eyes = pick(eyes, EYES); run = pick(run, RUNS); trail = pick(trail, TRAILS); finish = pick(finish, FINISHES);
        hair = pick(hair, HAIRS); mouth = pick(mouth, MOUTHS); face = pick(face, FACES); wear = pick(wear, WEARS); gloves = pick(gloves, GLOVES); shoes = pick(shoes, SHOES); stance = pick(stance, STANCES);
        return this;
    }

    private static int some(Random r, String[] of, int oneIn) { return r.nextInt(oneIn) == 0 ? 1 + r.nextInt(of.length - 1) : 0; }
    public static StickProfile random(Random r) {
        StickProfile p = new StickProfile();
        p.color = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.55f + r.nextFloat() * 0.45f, 0.65f + r.nextFloat() * 0.35f) & 0xFFFFFF;
        p.accent = r.nextInt(3) == 0 ? 0x1B1B22 : java.awt.Color.HSBtoRGB(r.nextFloat(), 0.3f + r.nextFloat() * 0.5f, 0.95f) & 0xFFFFFF;
        p.item = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f) & 0xFFFFFF;
        p.head = 85 + r.nextInt(50); p.thick = 80 + r.nextInt(55); p.torso = 88 + r.nextInt(30); p.arms = 88 + r.nextInt(30); p.legs = 88 + r.nextInt(30);
        p.bounce = r.nextInt(80); p.shoulders = r.nextInt(3) == 0 ? r.nextInt(80) : 0; p.tall = 88 + r.nextInt(26);
        p.headShape = r.nextInt(3) == 0 ? r.nextInt(HEADS.length) : 0; p.back = some(r, BACKS, 3); p.eyes = 1 + r.nextInt(EYES.length - 2); p.mouth = some(r, MOUTHS, 2); p.face = some(r, FACES, 4);
        if (r.nextBoolean()) p.hat = some(r, HATS, 1); else p.hair = some(r, HAIRS, 1);
        p.wear = some(r, WEARS, 3); p.gloves = some(r, GLOVES, 4); p.shoes = some(r, SHOES, 3);
        p.run = r.nextInt(5); p.stance = some(r, STANCES, 3); p.trail = some(r, TRAILS, 3); p.finish = some(r, FINISHES, 4); p.outline = r.nextInt(5) == 0;
        for (int i = 3; i < 9; i++) if (r.nextInt(3) == 0) p.paint[i] = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.7f, 0.95f) & 0xFFFFFF;
        return p;
    }

    public static StickProfile of(int color, int accent, int headShape, int hat, int back, int eyes, int run) {
        StickProfile p = new StickProfile();
        p.color = color; p.accent = accent; p.headShape = headShape; p.hat = hat; p.back = back; p.eyes = eyes; p.run = run;
        return p;
    }

    public static final String[] PRESET_NAMES = {"Tealeaf", "Inkblot", "Royal", "Ember", "Static", "Noodle", "Tank", "Ghostlight", "Captain", "Frostbite", "Professor", "Kitten", "Ranger", "Popstar", "Knockout", "Channel 9"};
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
        switch (i) {
            case 8 -> { p.color = 0xC9543A; p.accent = 0x1B1B22; p.item = 0x26262E; p.hat = 13; p.eyes = 1; p.face = 4; p.mouth = 10; p.shoes = 2; p.wear = 4; p.paint[7] = 0xE0B03C; p.paint[4] = 0x5A3320; p.back = 6; }
            case 9 -> { p.color = 0x8FD3F5; p.item = 0xD93A3A; p.hat = 12; p.eyes = 6; p.mouth = 1; p.back = 1; p.gloves = 2; p.shoes = 2; p.trail = 7; }
            case 10 -> { p.color = 0x4A5A78; p.item = 0x2B2B35; p.hat = 21; p.eyes = 1; p.face = 1; p.mouth = 9; p.wear = 1; p.paint[7] = 0xC23B3B; p.stance = 1; }
            case 11 -> { p.color = 0xF2A65A; p.accent = 0x2B1B12; p.item = 0xF7D9B8; p.hat = 18; p.eyes = 12; p.mouth = 7; p.back = 4; p.shoes = 6; p.gloves = 0; p.head = 125; p.tall = 88; p.paint[5] = 0xF2A65A; }
            case 12 -> { p.color = 0x4E8B4A; p.item = 0x7A4A24; p.hat = 15; p.eyes = 7; p.back = 11; p.wear = 3; p.shoes = 2; p.stance = 2; }
            case 13 -> { p.color = 0xF7C3E0; p.accent = 0x7A1F5C; p.item = 0xFF5FA8; p.hair = 10; p.paint[4] = 0x6A3BE0; p.eyes = 9; p.mouth = 2; p.wear = 7; p.trail = 6; p.run = 8; p.shoes = 1; }
            case 14 -> { p.color = 0xB8402F; p.accent = 0xFFFFFF; p.item = 0xE8E8EE; p.hat = 4; p.eyes = 2; p.gloves = 4; p.paint[3] = 0xD02020; p.shoes = 2; p.stance = 3; p.shoulders = 70; p.thick = 140; }
            case 15 -> { p.color = 0x3A3A48; p.accent = 0x7CFFB2; p.item = 0x9A9AA8; p.headShape = 10; p.eyes = 13; p.head = 125; p.run = 7; p.finish = 0; p.paint[0] = 0x2A2A34; }
            default -> {}
        }
        return p;
    }

    public double headR() { return 0.2 * head / 100; }
    /** From the top of the spine to the middle of the head. */
    public double headUp() { return headR() * 0.96 + neck * 0.0025; }
    public int paint(int part, double seconds) { return paint[part] >= 0 ? paint[part] : part < 3 ? colorAt(seconds) : item; }
    public double limbR() { return 0.048 * thick / 100; }
    /** The colour right now: rainbow ones change. */
    public int colorAt(double seconds) {
        return switch (finish) {
            case 2 -> java.awt.Color.HSBtoRGB((float) (seconds * 0.15 % 1), 0.75f, 1f) & 0xFFFFFF;
            case 6 -> mix(color, 0xFFFFFF, 0.22 + 0.22 * Math.sin(seconds * 3));
            case 7 -> mix(color, item, 0.5 + 0.5 * Math.sin(seconds * 0.9));
            default -> color;
        };
    }
    public static int mix(int a, int b, double t) { int o = 0; for (int s = 16; s >= 0; s -= 8) o |= (int) ((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s; return o; }

    /** How far the head's surface is from its middle in a direction (to its left, up, ahead; length 1), in head sizes. */
    public static double shape(int shape, double x, double y, double z) {
        double rho = Math.hypot(x, y), a = Math.atan2(y, x) - Math.PI / 2;
        switch (shape) {
            case 2, 3: return 0.95 / Math.pow(Math.pow(Math.abs(x), 5) + Math.pow(Math.abs(y), 5) + Math.pow(Math.abs(z), 5), 0.2);
            case 4: return 1.12 / Math.pow(Math.pow(Math.abs(x), 1.25) + Math.pow(Math.abs(y), 1.25) + Math.pow(Math.abs(z), 1.25), 0.8);
            case 5: return slab(rho, poly(a, 3, 0.66), z);
            case 6: return slab(rho, poly(a, 6, 0.95), z);
            case 7: { double t = Math.abs(Math.floorMod((long) Math.round((a + 0.0) * 1e6), (long) Math.round(0.4 * Math.PI * 1e6)) / (0.4 * Math.PI * 1e6) - 0.5) * 2; return slab(rho, 0.68 + 0.62 * Math.pow(t, 1.25), z); }
            case 8: return slab(rho, heart(a), z);
            case 9: return 1 / Math.sqrt((x * x + z * z) / 0.74 + y * y / 1.3);
            case 10: return 0.98 / Math.pow(Math.pow(Math.abs(x) / 1.2, 6) + Math.pow(Math.abs(y) / 0.92, 6) + Math.pow(Math.abs(z) / 0.85, 6), 1 / 6.0);
            default: return 1;
        }
    }
    private static double slab(double rho, double flat, double z) { return 1 / Math.pow(Math.pow(rho / flat, 3) + Math.pow(Math.abs(z) / 0.72, 3), 1 / 3.0); }
    private static double poly(double a, int n, double in) { double w = 2 * Math.PI / n, q = ((a % w) + w) % w; q = Math.min(q, w - q); return Math.min(in / Math.cos(w / 2 - q), in * (n == 3 ? 1.75 : 1.12)); }
    private static final double[] HEART = new double[361];
    private static double heart(double a) {
        if (HEART[0] == 0) for (int i = 360; i >= 0; i--) { double t = Math.toRadians(i) + Math.PI / 2, lo = 0, hi = 2; for (int k = 0; k < 30; k++) { double m = (lo + hi) / 2, x = m * Math.cos(t), y = m * Math.sin(t) + 0.08, q = x * x + y * y - 1; if (q * q * q - x * x * y * y * y < 0) lo = m; else hi = m; } HEART[i] = lo * 1.02; }
        double d = ((Math.toDegrees(a) % 360) + 360) % 360; int i = (int) d; return HEART[i] + (HEART[Math.min(360, i + 1)] - HEART[i]) * (d - i);
    }
}
