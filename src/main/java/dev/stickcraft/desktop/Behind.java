package dev.stickcraft.desktop;

import java.util.Random;

/** Makes the world behind the screen: one screenful at a time, always the same for the same seed. */
final class Behind {
    private Behind() {}
    static final int FOREST = 1, DESERT = 2, SNOW = 3, NETHER = 4, CAVE = 5;
    /** Rooms from here on are under the taskbar; DEEP itself is where you fall in. */
    static final int DEEP = 1000;
    static boolean deep(int room) { return room > 500; }
    static final String[] NAME = {"Your desktop", "Behind the screen: forest", "Behind the screen: desert", "Behind the screen: snow", "Behind the screen: the Nether", "Under the taskbar: caves"};
    static int biome(int room) { return deep(room) ? CAVE : Math.min(NETHER, Math.abs(room)); }

    static final class Room {
        Tile[] tiles; int[] ink; boolean[] owned;
        /** First row of ground in every column, or null for the desktop itself. */
        int[] top; int index;
        /** The real world: what's behind the empty spots, the color of its sky, and how high its top row is. */
        Tile[] back; int sky, high, x0;
        /** How big it is, if it's bigger than the screen; how light every spot is, 0 to 15. */
        int cols, rows; byte[] light;
    }

    private static double hash(long s, int a, int b) { long h = s + a * 374761393L + b * 668265263L; h = (h ^ h >>> 13) * 1274126177L; h ^= h >>> 16; return (h & 0xFFFFFF) / (double) 0xFFFFFF; }
    private static double smooth(double t) { return t * t * (3 - 2 * t); }
    private static double noise(long s, double x, double y) {
        int a = (int) Math.floor(x), b = (int) Math.floor(y); double u = smooth(x - a), v = smooth(y - b);
        double p = hash(s, a, b) + (hash(s, a + 1, b) - hash(s, a, b)) * u, q = hash(s, a, b + 1) + (hash(s, a + 1, b + 1) - hash(s, a, b + 1)) * u;
        return p + (q - p) * v;
    }

    static Room make(long seed, int room, int cols, int rows, int inkSize) {
        Room m = new Room(); m.index = room; m.tiles = new Tile[cols * rows]; m.ink = new int[inkSize]; m.owned = new boolean[cols * rows];
        if (room == 0) return m;
        m.top = new int[cols];
        int biome = biome(room); Random r = new Random(seed * 31 + room);
        if (biome == CAVE) { cave(m, seed, room, cols, rows, r); return m; }
        for (int c = 0; c < cols; c++) {
            int wc = room * cols + c;
            int top = m.top[c] = Math.max(6, Math.min(rows - 4, (int) (rows * (0.5 + 0.34 * (noise(seed, wc / 14.0, 0) - 0.5) + 0.12 * (noise(seed + 9, wc / 4.0, 0) - 0.5)))));
            for (int y = top; y < rows; y++) {
                int deep = y - top; Tile t;
                if (biome == NETHER) t = deep < 2 && noise(seed + 3, wc / 6.0, 5) > 0.6 ? Tile.SOUL : Tile.NETHERRACK;
                else if (deep == 0) t = biome == DESERT ? Tile.SAND : biome == SNOW ? Tile.SNOWY : Tile.GRASS;
                else if (deep < 4) t = biome == DESERT ? deep < 3 ? Tile.SAND : Tile.SANDSTONE : Tile.DIRT;
                else t = Tile.STONE;
                if (y == rows - 1) t = Tile.BEDROCK;
                else if (deep > 4 && noise(seed + 21, wc / 5.0, y / 3.2) > 0.71) t = null; // a cave
                m.tiles[y * cols + c] = t;
            }
        }
        // ores, in little clumps
        Object[][] ores = biome == NETHER ? new Object[][]{{Tile.QUARTZ_ORE, 9, 1}, {Tile.NETHER_GOLD, 6, 1}, {Tile.GLOW, 5, 1}} : new Object[][]{{Tile.COAL_ORE, 7, 3}, {Tile.IRON_ORE, 6, 4}, {Tile.REDSTONE_ORE, 3, 7}, {Tile.GOLD_ORE, 3, 7}, {Tile.EMERALD_ORE, 1, 7}, {Tile.DIAMOND_ORE, 2, 9}};
        for (Object[] o : ores) for (int n = (Integer) o[1]; n > 0; n--) {
            int c = r.nextInt(cols), low = m.top[c] + (Integer) o[2]; if (low >= rows - 1) low = rows - 2;
            int y = low + r.nextInt(Math.max(1, rows - 1 - low));
            for (int k = 0; k < 4; k++) { int a = c + r.nextInt(2), b = Math.min(rows - 2, y + r.nextInt(2)); if (a < cols) { Tile was = m.tiles[b * cols + a]; if (was == Tile.STONE || was == Tile.NETHERRACK) m.tiles[b * cols + a] = (Tile) o[0]; } }
        }
        // what grows
        if (biome != NETHER) for (int c = 3; c < cols - 3; c += 5 + r.nextInt(6)) {
            int y = m.top[c] - 1;
            if (biome == DESERT) { for (int k = 0; k < 1 + r.nextInt(3); k++) set(m, cols, c, y - k, Tile.CACTUS); continue; }
            if (r.nextInt(9) == 0) { set(m, cols, c, y, Tile.PUMPKIN); continue; }
            int tall = 3 + r.nextInt(3);
            for (int a = -2; a <= 2; a++) for (int b = 0; b < 4; b++) if (!(Math.abs(a) == 2 && (b == 0 || b == 3)) && !(Math.abs(a) == 2 && b > 2)) set(m, cols, c + a, y - tall + 2 - b, Tile.LEAVES);
            for (int k = 0; k < tall; k++) { int at = (y - k) * cols + c; if (y - k > 0) m.tiles[at] = Tile.LOG; }
        }
        // somebody lived here
        if (r.nextInt(3) > 0 && cols > 20) {
            int c = 6 + r.nextInt(cols - 16), base = m.top[c + 3];
            Tile wall = biome == NETHER ? Tile.OBSIDIAN : biome == DESERT ? Tile.SANDSTONE : Tile.PLANKS, post = biome == NETHER ? Tile.GOLD : Tile.LOG;
            for (int a = 0; a < 7; a++) { for (int b = 1; b <= 6; b++) if (base - b >= 0) m.tiles[(base - b) * cols + c + a] = null; for (int y = base; y < Math.min(rows - 1, base + 5); y++) if (m.tiles[y * cols + c + a] == null || y == base) m.tiles[y * cols + c + a] = y == base ? wall : Tile.COBBLE; m.top[c + a] = base; }
            for (int b = 1; b <= 3; b++) { set(m, cols, c, base - b, b < 3 ? null : post); set(m, cols, c + 6, base - b, b < 3 ? null : post); }
            set(m, cols, c, base - 3, post); set(m, cols, c + 6, base - 3, post); for (int a = 0; a < 7; a++) set(m, cols, c + a, base - 4, wall);
            set(m, cols, c + 2, base - 1, Tile.BARREL); set(m, cols, c + 4, base - 1, biome == DESERT ? Tile.BARREL : Tile.CRAFTING); set(m, cols, c + 3, base - 3, Tile.GLOW);
        }
        for (int n = 0; n < 3; n++) { int c = 1 + r.nextInt(cols - 2); for (int y = m.top[c] + 6; y < rows - 2; y++) if (m.tiles[y * cols + c] == null && m.tiles[(y + 1) * cols + c] != null) { m.tiles[y * cols + c] = Tile.BARREL; break; } }
        return m;
    }
    /** All rock, with halls and tunnels through it. */
    private static void cave(Room m, long seed, int room, int cols, int rows, Random r) {
        for (int c = 0; c < cols; c++) for (int y = 0; y < rows; y++) {
            int wc = (room - DEEP) * cols + c; double hall = noise(seed + 40, wc / 7.0, y / 3.6), way = Math.abs(noise(seed + 41, wc / 11.0, y / 6.0) - 0.5);
            boolean open = hall > 0.6 || way < 0.06 || room == DEEP && Math.hypot((c - cols / 2) / 4.0, (y - rows / 2.0) / 2.4) < 1;
            m.tiles[y * cols + c] = y == rows - 1 ? Tile.BEDROCK : y > 0 && open ? null : Tile.STONE;
        }
        Object[][] ores = {{Tile.COAL_ORE, 12}, {Tile.IRON_ORE, 10}, {Tile.REDSTONE_ORE, 6}, {Tile.GOLD_ORE, 5}, {Tile.EMERALD_ORE, 2}, {Tile.DIAMOND_ORE, 4}};
        for (Object[] o : ores) for (int n = (Integer) o[1]; n > 0; n--) { int c = r.nextInt(cols), y = 1 + r.nextInt(rows - 2); for (int k = 0; k < 4; k++) { int a = Math.min(cols - 1, c + r.nextInt(2)), b = Math.min(rows - 2, y + r.nextInt(2)); if (m.tiles[b * cols + a] == Tile.STONE) m.tiles[b * cols + a] = (Tile) o[0]; } }
        int barrels = 3;
        for (int n = 0; n < 400; n++) { // what's on the floors and ceilings
            int c = r.nextInt(cols), y = 1 + r.nextInt(rows - 2); if (m.tiles[y * cols + c] != null) continue;
            if (m.tiles[(y + 1) * cols + c] != null && barrels > 0) { barrels--; m.tiles[y * cols + c] = Tile.BARREL; }
            else if (m.tiles[(y - 1) * cols + c] == Tile.STONE && n % 9 == 0) m.tiles[(y - 1) * cols + c] = Tile.GLOW;
        }
    }
    private static void set(Room m, int cols, int c, int y, Tile t) { if (y > 0 && c >= 0 && c < cols && (m.tiles[y * cols + c] == null || t == null)) m.tiles[y * cols + c] = t; }
}
