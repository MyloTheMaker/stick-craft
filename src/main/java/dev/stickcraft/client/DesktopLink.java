package dev.stickcraft.client;

import dev.stickcraft.DeskServer;
import dev.stickcraft.Net;
import dev.stickcraft.Powers;
import dev.stickcraft.StickCraft;
import dev.stickcraft.desktop.Assets;
import dev.stickcraft.desktop.DesktopMain;
import dev.stickcraft.desktop.Tile;
import dev.stickcraft.item.CommandStaff;
import dev.stickcraft.item.NoteBlaster;
import dev.stickcraft.item.Stylus;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/** Lets your stick figure out of the game: hands Minecraft's pictures and sounds to the desktop program, starts it, and waits for it to come home. */
final class DesktopLink {
    private DesktopLink() {}
    private static Process process;
    private static volatile int pixels;
    private static volatile boolean ready;
    private static volatile String trouble;

    static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (process != null && process.isAlive()) { mc.setScreen(new Away()); return; }
        ready = false; trouble = null; pixels = 0;
        mc.setScreen(new Away());
        String key = mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString() : mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "none";
        String world = key.replaceAll("[^A-Za-z0-9._-]", "_"); forgetAll();
        String look = ClientNet.mine.code(); boolean fire = Powers.knows(ClientNet.powers, Powers.FIRE);
        if (mc.player != null) ClientNet.act(Net.DESKTOP, 0);
        CompletableFuture.runAsync(() -> {
            try { launch(mc, look, fire, world); } catch (Exception e) { StickCraft.LOG.error("Desktop mode didn't start", e); trouble = String.valueOf(e.getMessage()); }
        });
    }

    private static void launch(Minecraft mc, String look, boolean fire, String key) throws Exception {
        Path dir = mc.gameDirectory.toPath().toAbsolutePath().normalize().resolve("stickcraft");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("profile.txt"), look);
        Files.writeString(dir.resolve("powers.txt"), fire ? "fire" : "");
        export(mc, dir.resolve("mc"));
        List<String> cmd = new ArrayList<>(List.of(java(), "-Xmx1g", "-cp", classpath(), DesktopMain.class.getName(), "--session", dir.toString(), "--world", key));
        StickCraft.LOG.info("Desktop mode: {}", cmd);
        Process p = new ProcessBuilder(cmd).redirectError(dir.resolve("desktop.log").toFile()).start();
        process = p;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                if (l.equals("READY")) { ready = true; StickCraft.LOG.info("Desktop mode is ready"); mc.execute(() -> GLFW.glfwIconifyWindow(mc.getWindow().getWindow())); }
                else if (!l.startsWith("PIXELS ") && !l.equals("HOME")) { String line = l; mc.execute(() -> { try { said(line); } catch (RuntimeException e) { StickCraft.LOG.warn("The desktop said {}", line, e); } }); }
                else if (l.startsWith("PIXELS ")) pixels = Integer.parseInt(l.substring(7));
            }
        }
        int code = p.waitFor();
        if (code != 0) { // make sure the desktop is as it was
            new ProcessBuilder(java(), "-cp", classpath(), DesktopMain.class.getName(), "--restore").start();
            StickCraft.LOG.warn("Desktop mode ended with {}: {}", code, Files.readString(dir.resolve("desktop.log")));
            if (!ready) { trouble = "see stickcraft/desktop.log"; return; }
        }
        StickCraft.LOG.info("Back from the desktop with {} pixels", pixels);
        mc.execute(() -> {
            GLFW.glfwRestoreWindow(mc.getWindow().getWindow()); GLFW.glfwFocusWindow(mc.getWindow().getWindow());
            if (mc.screen instanceof Away) mc.setScreen(null);
            FileLooks.forget();
            if (mc.player != null) ClientNet.act(Net.REWARD, pixels);
        });
    }

    // ---- what the desktop says and hears while it runs

    private static String lastInventory, lastWorld, lastArmor, lastMobs;
    private static final java.util.Set<String> KNOWN = new java.util.HashSet<>();
    /** Which part of the world it is looking at: 0 = none; -1 and 1 are the screenfuls left and right of where you stood. */
    private static int room, cols, rows, high, fromX, x0, plane, ticks;
    private static void forgetAll() { lastInventory = lastWorld = lastArmor = lastMobs = null; KNOWN.clear(); room = 0; }

    private static Path dir() { return Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize().resolve("stickcraft/mc"); }
    private static void send(String s) {
        Process p = process;
        if (p == null || !p.isAlive()) return;
        try { p.getOutputStream().write((s + "\n").getBytes(StandardCharsets.UTF_8)); p.getOutputStream().flush(); } catch (Exception e) { /* it's leaving */ }
    }
    private static String b64(String s) { return java.util.Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    private static void op(int what, int slot, BlockPos at, String id) { net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Net.Desk(what, slot, at, id)); }

    private static void said(String l) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        String[] v = l.split(" "); BlockPos no = BlockPos.ZERO;
        switch (v[0]) {
            case "PLACE" -> op(DeskServer.PLACE, Integer.parseInt(v[1]), no, v[2]);
            case "USE" -> op(DeskServer.USE, Integer.parseInt(v[1]), no, v[2]);
            case "GIVE" -> op(DeskServer.GIVE, Integer.parseInt(v[2]), no, v[1]);
            case "SWAP" -> op(DeskServer.SWAP, Integer.parseInt(v[1]), new BlockPos(Integer.parseInt(v[2]), 0, 0), "");
            case "LOST" -> op(DeskServer.LOST, 0, no, "");
            case "FILE" -> { FileLooks.forget(); op(DeskServer.FILE, 0, no, new String(java.util.Base64.getDecoder().decode(v[1]), StandardCharsets.UTF_8)); }
            case "SYNC" -> lastInventory = lastWorld = null;
            case "ROOM" -> {
                int to = Integer.parseInt(v[1]);
                if (to == 0) { room = 0; return; }
                if (room == 0) { fromX = mc.player.getBlockX(); plane = mc.player.getBlockZ(); cols = Integer.parseInt(v[2]); rows = Integer.parseInt(v[3]); high = low(mc, mc.player.getBlockY() + rows / 2); x0 = fromX - cols / 2; }
                int was = room; room = to; lastWorld = null;
                if (was == 0 && to > 500 && !cave(mc) || !look(mc)) { room = was; send("WORLD\t"); }
            }
            case "MOVE" -> { // the camera gets near the end of what it has
                int wasX = x0, wasHigh = high; x0 = Math.max(fromX - 190, Math.min(fromX + 190 - cols, x0 + Integer.parseInt(v[1]))); high = low(mc, high - Integer.parseInt(v[2])); lastWorld = null;
                if (!look(mc)) { x0 = wasX; high = low(mc, wasHigh - Integer.parseInt(v[2])); look(mc); }
            }
            case "DIG" -> op(DeskServer.DIG, Integer.parseInt(v[3]), at(v[1], v[2]), "");
            case "PUT" -> op(DeskServer.PUT, Integer.parseInt(v[1]), at(v[2], v[3]), "");
            case "TAP" -> op(DeskServer.TAP, 0, at(v[1], v[2]), "");
            case "HIT" -> op(DeskServer.HIT, Integer.parseInt(v[2]), new BlockPos(Integer.parseInt(v[1]), 0, 0), "");
            case "DID" -> op(DeskServer.DID, 0, no, v[1]);
            case "EMERGE" -> op(DeskServer.EMERGE, 0, at(v[1], v[2]), "");
            default -> StickCraft.LOG.info("Desktop: {}", l);
        }
    }
    /** Finds the height with the most open caves under you. False if there's nothing but rock. */
    private static boolean cave(Minecraft mc) {
        int low = mc.level.getMinBuildHeight(), mx = dev.stickcraft.desktop.Desk.MX, my = dev.stickcraft.desktop.Desk.MY, seen = rows - 2 * my, top = Math.min(mc.player.getBlockY() + 4, mc.level.getMaxBuildHeight() - 1); BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        if (!mc.level.hasChunk(x0 >> 4, plane >> 4) || !mc.level.hasChunk(x0 + cols - 1 >> 4, plane >> 4)) return false;
        int n = top - low + 1; if (n < 4) return false; int[] open = new int[n], stand = new int[n];
        for (int c = mx; c < cols - mx; c++) { int air = 0; for (int y = top; y >= low; y--) {
            BlockState s = mc.level.getBlockState(at.set(x0 + c, y, plane)); boolean clear = s.getCollisionShape(mc.level, at).isEmpty() && s.getFluidState().isEmpty();
            if (clear) { if (mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at) < 4) { air++; open[y - low]++; } else air = 0; } else { if (air >= 2) stand[y - low]++; air = 0; }
        } }
        int best = 0, where = 0;
        for (int h = low + seen - 2; h <= Math.max(low + seen - 2, top); h += 2) { int o = 0, st = 0; for (int y = Math.max(low, h - seen + 3); y < Math.min(h, top + 1); y++) { o += open[y - low]; st += stand[y - low]; } o = Math.min(o, seen * (cols - 2 * mx) / 5); if (st >= 3 && o >= best) { best = o; where = h; } } // the nearest of the good ones
        if (best < 8) return false;
        high = low(mc, where + my); return true;
    }
    private static int low(Minecraft mc, int h) { return Math.max(mc.level.getMinBuildHeight() + rows - 1, Math.min(mc.level.getMaxBuildHeight() + 8, h)); }
    private static BlockPos at(String x, String y) { return new BlockPos(Integer.parseInt(x), Integer.parseInt(y), plane); }

    static void tick() {
        Process p = process;
        if (!ready || p == null || !p.isAlive()) return;
        Minecraft mc = Minecraft.getInstance(); ticks++;
        if (room != 0 && ticks % 2 == 0) mobs(mc);
        if (ticks % 4 != 0) return;
        StringBuilder b = new StringBuilder("INV\t").append(mc.player.getAbilities().instabuild ? 1 : 0);
        for (int i = 0; i < 36; i++) b.append('\t').append(slot(mc, mc.player.getInventory().getItem(i)));
        String s = b.toString();
        if (!s.equals(lastInventory)) { lastInventory = s; send(s); }
        if (room != 0) look(mc);
        StringBuilder w = new StringBuilder("ARMOR\t");
        for (EquipmentSlot q : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack a = mc.player.getItemBySlot(q); String k = a.isEmpty() ? "" : "a" + Integer.toHexString(ItemStack.hashItemAndComponents(a) * 31 + q.ordinal());
            if (!k.isEmpty() && KNOWN.add(k)) { var im = Armor.texture(mc.player, q); if (im == null) KNOWN.add("-" + k); else try { Files.createDirectories(dir().resolve("armor")); javax.imageio.ImageIO.write(im, "png", dir().resolve("armor/" + k + ".png").toFile()); } catch (java.io.IOException e) { KNOWN.add("-" + k); } }
            w.append(KNOWN.contains("-" + k) ? "" : k).append("|");
        }
        w.append(mc.player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(mc.player) ? "1" : "0");
        if (!w.toString().equals(lastArmor)) { lastArmor = w.toString(); send(lastArmor); }
    }

    /** Who is about in the slice that's in view. */
    private static void mobs(Minecraft mc) {
        StringBuilder b = new StringBuilder("MOBS\t"); int fresh = 0;
        var box = new net.minecraft.world.phys.AABB(x0, high - rows + 1, plane - 1.2, x0 + cols, high + 1, plane + 2.2);
        for (net.minecraft.world.entity.LivingEntity e : mc.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box, q -> q != mc.player && q.isAlive() && !q.isInvisible() && !q.isSpectator() && !(q instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            String k = e.getId() + "_" + Integer.toHexString(e.getType().hashCode() * 31 + (e.isBaby() ? 1 : 0));
            if (!KNOWN.contains("m" + k)) { if (fresh++ > 0) continue; KNOWN.add("m" + k); Shots.mob(e, dir().resolve("mobs"), k); } // one at a time
            double yaw = Math.toRadians(e.yBodyRot); int f = (e instanceof net.minecraft.world.entity.monster.Enemy ? 1 : 0) | (e.hurtTime > 0 ? 2 : 0);
            b.append(e.getId()).append('|').append(k).append('|').append(String.format(java.util.Locale.ROOT, "%.2f|%.2f|%.2f|%.2f", e.getX(), e.getY(), e.getBbWidth(), e.getBbHeight())).append('|').append(-Math.sin(yaw) < 0 ? -1 : 1).append('|').append(f).append(';');
        }
        String s = b.toString(); if (!s.equals(lastMobs)) { lastMobs = s; send(s); }
    }

    private static String slot(Minecraft mc, ItemStack s) {
        if (s.isEmpty()) return "";
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), pic = id.replaceAll("[^a-z0-9_.-]", "_") + (s.getComponentsPatch().isEmpty() ? "" : "_" + Integer.toHexString(s.getComponentsPatch().hashCode()));
        if (KNOWN.add("i" + pic)) Shots.item(s.copyWithCount(1), dir().resolve("items/" + pic + ".png"));
        Item i = s.getItem(); String kind = "item", extra = "0|0|x|0|x";
        if (i instanceof SwordItem || i instanceof TridentItem || i instanceof MaceItem) kind = "sword";
        else if (i instanceof DiggerItem) kind = "pick";
        else if (i instanceof BowItem || i instanceof CrossbowItem) kind = "bow";
        else if (i instanceof ArrowItem) kind = "arrow";
        else if (i instanceof Stylus || i instanceof BrushItem) kind = "pen";
        else if (i == Items.LEAD) kind = "hand";
        else if (i instanceof CommandStaff) kind = "staff";
        else if (i instanceof NoteBlaster) kind = "notes";
        else if (i instanceof EnderpearlItem) kind = "pearl";
        else if (i instanceof SnowballItem || i instanceof EggItem) kind = "throw";
        else if (i instanceof FireworkRocketItem) kind = "rocket";
        else if (i instanceof FishingRodItem) kind = "rod";
        else if (i instanceof dev.stickcraft.item.FileItem && s.has(StickCraft.FILE.get())) kind = "file";
        else if (i instanceof SpawnEggItem) kind = "egg";
        else if (i == Items.TOTEM_OF_UNDYING) kind = "totem";
        else if (i instanceof BlockItem bi && s.getComponentsPatch().isEmpty() && s.getFoodProperties(mc.player) == null) {
            kind = "block"; BlockState st = bi.getBlock().defaultBlockState();
            extra = hard(mc, st) + "|" + (st.getCollisionShape(mc.level, BlockPos.ZERO).isEmpty() ? 0 : 1) + "|" + sound(st) + "|" + (st.getMapColor(mc.level, BlockPos.ZERO).col & 0xFFFFFF) + "|" + face(st);
        } else if (s.getFoodProperties(mc.player) != null) kind = "food";
        return id + "|" + s.getCount() + "|" + kind + "|" + b64(s.getHoverName().getString()) + "|" + pic + "|" + extra;
    }
    private static String face(BlockState s) {
        String k = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().replaceAll("[^a-z0-9_.-]", "_") + "_" + Integer.toHexString(s.getValues().toString().hashCode());
        if (KNOWN.add("f" + k)) Shots.block(s, dir().resolve("faces/" + k + ".png"));
        return k;
    }
    private static String hard(Minecraft mc, BlockState s) { float h = s.getDestroySpeed(mc.level, BlockPos.ZERO); return String.valueOf(h < 0 ? 1e9 : Math.max(0.05, Math.min(6, h * 0.6))); }
    private static String sound(BlockState s) {
        String n = s.getSoundType().getBreakSound().getLocation().getPath();
        return n.contains("glass") ? "random/glass1" : n.contains("wood") || n.contains("ladder") || n.contains("bamboo") ? "dig/wood1" : n.contains("sand") || n.contains("snow") ? "dig/sand1" : n.contains("grass") || n.contains("gravel") || n.contains("crop") || n.contains("wool") ? "dig/grass1" : "dig/stone1";
    }

    /** Sends the slice of the world that's in view, if it changed. False if it isn't loaded. */
    private static boolean look(Minecraft mc) {
        if (!mc.level.hasChunk(x0 >> 4, plane >> 4) || !mc.level.hasChunk(x0 + cols - 1 >> 4, plane >> 4) || mc.player.getBlockZ() >> 4 != plane >> 4 && Math.abs(mc.player.getBlockZ() - plane) > 2) return false;
        List<String> names = new ArrayList<>(); java.util.Map<BlockState, Integer> index = new java.util.HashMap<>();
        StringBuilder front = new StringBuilder(), back = new StringBuilder(), shine = new StringBuilder(); byte[] light = new byte[cols * rows]; BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            BlockState s = mc.level.getBlockState(at.set(x0 + c, high - r, plane)), b = null;
            if (!s.isSolidRender(mc.level, at)) for (int d = 1; d <= 6 && b == null; d++) { BlockState q = mc.level.getBlockState(at.set(x0 + c, high - r, plane - d)); if (!q.isAir()) b = q; }
            two(front, s.isAir() ? 0 : s.is(StickCraft.FILE_BLOCK.get()) && mc.level.getBlockEntity(at.set(x0 + c, high - r, plane)) instanceof dev.stickcraft.item.FileEntity f && f.file != null ? file(mc, s, f.file, names) : number(mc, s, index, names)); two(back, b == null ? 0 : number(mc, b, index, names));
            at.set(x0 + c, high - r, plane); light[r * cols + c] = (byte) (s.isSolidRender(mc.level, at) ? -1 : Math.max(mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at), mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at)));
        }
        for (int i = 0; i < light.length; i++) { // blocks are as light as what's next to them
            int l = light[i], c = i % cols; if (l < 0) { l = 0; if (c > 0) l = Math.max(l, light[i - 1]); if (c < cols - 1) l = Math.max(l, light[i + 1]); if (i >= cols) l = Math.max(l, light[i - cols]); if (i + cols < light.length) l = Math.max(l, light[i + cols]); }
            shine.append((char) ('a' + l));
        }
        Vec3 sky = mc.level.dimensionType().hasSkyLight() ? mc.level.getSkyColor(mc.player.position(), 1) : mc.level.dimension() == net.minecraft.world.level.Level.NETHER ? new Vec3(0.2, 0.03, 0.03) : new Vec3(0.08, 0.05, 0.1);
        if (room > 500 && high <= mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, fromX, plane)) sky = new Vec3(0.06, 0.05, 0.08);
        int color = (int) (sky.x * 15) * 17 << 16 | (int) (sky.y * 15) * 17 << 8 | (int) (sky.z * 15) * 17; // in steps, or dusk would never sit still
        String line = "WORLD\t" + room + "|" + x0 + "|" + high + "|" + color + "|" + front + "|" + back + "|" + shine + "|" + String.join(",", names);
        if (!line.equals(lastWorld)) { lastWorld = line; send(line); }
        return true;
    }
    /** One of your files that stands there: with its own picture. */
    private static int file(Minecraft mc, BlockState s, dev.stickcraft.item.FileRef f, List<String> names) {
        String k = "file_" + Integer.toHexString(f.hashCode()); int had = names.indexOf(k); if (had >= 0) return had + 1;
        if (KNOWN.add("t" + k)) { Shots.item(dev.stickcraft.item.FileItem.of(f), dir().resolve("faces/" + k + ".png")); send("TILE\t" + k + "|stickcraft:file|" + b64(f.name()) + "|16777215|0.3|1|dig/wood1"); }
        names.add(k); return names.size();
    }
    private static void two(StringBuilder b, int n) { b.append((char) (35 + n / 90)).append((char) (35 + n % 90)); }
    private static int number(Minecraft mc, BlockState s, java.util.Map<BlockState, Integer> index, List<String> names) {
        Integer n = index.get(s);
        if (n != null) return n;
        String k = face(s);
        if (KNOWN.add("t" + k)) {
            boolean fluid = !s.getFluidState().isEmpty() && s.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL;
            int flags = (s.getCollisionShape(mc.level, BlockPos.ZERO).isEmpty() ? 0 : 1) | (fluid ? 2 : 0) | (s.isSolidRender(mc.level, BlockPos.ZERO) ? 4 : 0) | (s.is(net.minecraft.tags.BlockTags.CLIMBABLE) ? 8 : 0) | (s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || s.is(net.minecraft.tags.BlockTags.FIRE) ? 16 : 0);
            send("TILE\t" + k + "|" + BuiltInRegistries.BLOCK.getKey(s.getBlock()) + "|" + b64(s.getBlock().getName().getString()) + "|" + (s.getMapColor(mc.level, BlockPos.ZERO).col & 0xFFFFFF) + "|" + hard(mc, s) + "|" + flags + "|" + sound(s));
        }
        names.add(k); index.put(s, names.size()); return names.size();
    }

    static void call() { Process p = process; if (p != null && p.isAlive()) try { p.getOutputStream().write("QUIT\n".getBytes(StandardCharsets.UTF_8)); p.getOutputStream().flush(); } catch (Exception e) { p.destroy(); } }

    private static String java() {
        boolean win = System.getProperty("os.name").startsWith("Windows");
        for (String n : win ? new String[]{"javaw.exe", "java.exe"} : new String[]{"java"}) { File f = new File(System.getProperty("java.home"), "bin/" + n); if (f.isFile()) return f.getPath(); }
        return ProcessHandle.current().info().command().orElse("java");
    }

    /** This mod's jar, and the game's own JNA, which is what can see windows and icons. */
    private static String classpath() throws Exception {
        String dev = System.getProperty("stickcraft.classes");
        Path me = ModList.get().getModFileById(StickCraft.ID).getFile().getFilePath();
        List<String> out = new ArrayList<>();
        out.add(dev != null && Files.isDirectory(Path.of(dev)) ? dev : me.toAbsolutePath().toString());
        String jna = null;
        for (String prop : new String[]{"java.class.path", "jdk.module.path", "legacyClassPath"}) for (String s : System.getProperty(prop, "").split(File.pathSeparator)) if (new File(s).getName().matches("jna-\\d.*\\.jar")) jna = s;
        if (jna == null && System.getProperty("libraryDirectory") != null) {
            Path lib = Path.of(System.getProperty("libraryDirectory"), "net/java/dev/jna/jna");
            if (Files.isDirectory(lib)) try (Stream<Path> f = Files.walk(lib)) { jna = f.filter(q -> q.getFileName().toString().matches("jna-\\d.*\\.jar")).map(Path::toString).findFirst().orElse(null); }
        }
        if (jna == null) { var src = com.sun.jna.Native.class.getProtectionDomain().getCodeSource(); if (src != null && src.getLocation() != null) { String u = src.getLocation().toString().replaceFirst("^(union|jar):/*", "file:/").replaceFirst("(%23|#|!).*$", ""); try { File f = new File(new java.net.URI(u)); if (f.isFile()) jna = f.getPath(); } catch (Exception e) { /* then without */ } } }
        if (jna != null) out.add(jna); else StickCraft.LOG.warn("JNA not found: the desktop won't see windows or icons");
        return String.join(File.pathSeparator, out);
    }

    private static void export(Minecraft mc, Path to) throws Exception {
        List<String> pics = new ArrayList<>(List.of(Assets.PICTURES));
        for (Tile t : Tile.ALL) pics.add("block/" + t.texture);
        for (String n : pics) copy(mc, "textures/" + n + ".png", to.resolve("textures/" + n + ".png"));
        Path mark = to.resolve("sounds/version.txt"); String v = SharedConstants.getCurrentVersion().getName() + " " + Assets.SOUNDS.length;
        if (Files.isRegularFile(mark) && Files.readString(mark).equals(v)) return;
        for (String n : Assets.SOUNDS) {
            var r = mc.getResourceManager().getResource(ResourceLocation.withDefaultNamespace("sounds/" + n + ".ogg"));
            if (r.isEmpty()) { StickCraft.LOG.warn("No sound {}", n); continue; }
            try (InputStream in = r.get().open(); JOrbisAudioStream s = new JOrbisAudioStream(in)) {
                ByteBuffer b = s.readAll(); byte[] raw = new byte[b.remaining()]; b.get(raw); AudioFormat f = s.getFormat();
                Path file = to.resolve("sounds/" + n + ".wav"); Files.createDirectories(file.getParent());
                AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(raw), f, raw.length / f.getFrameSize()), AudioFileFormat.Type.WAVE, file.toFile());
            } catch (Exception e) { StickCraft.LOG.warn("Couldn't convert {}", n, e); }
        }
        Files.writeString(mark, v);
    }
    private static void copy(Minecraft mc, String name, Path file) throws Exception {
        var r = mc.getResourceManager().getResource(ResourceLocation.withDefaultNamespace(name));
        if (r.isEmpty()) { StickCraft.LOG.warn("No picture {}", name); Files.deleteIfExists(file); return; }
        Files.createDirectories(file.getParent());
        try (InputStream in = r.get().open()) { Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING); }
    }

    /** What's on screen in the game meanwhile. */
    private static final class Away extends Screen {
        Away() { super(Component.translatable("stickcraft.away")); }
        @Override protected void init() {
            addRenderableWidget(Button.builder(Component.translatable("stickcraft.away.call"), b -> { if (process == null || !process.isAlive()) onClose(); else call(); }).bounds(width / 2 - 75, height / 2 + 20, 150, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("stickcraft.away.both"), b -> onClose()).bounds(width / 2 - 75, height / 2 + 44, 150, 20).build());
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            super.render(g, mx, my, pt);
            g.drawCenteredString(font, trouble != null ? Component.translatable("stickcraft.away.trouble", trouble) : ready ? title : Component.translatable("stickcraft.away.wait"), width / 2, height / 2 - 14, trouble != null ? 0xFF8080 : 0xFFFFFF);
            if (ready) g.drawCenteredString(font, Component.translatable("stickcraft.away.pixels", pixels), width / 2, height / 2 + 2, 0xC9A6FF);
        }
        /** The world goes on: it can be dug from out there. You are safe meanwhile (see DeskServer). */
        @Override public boolean isPauseScreen() { return false; }
        @Override public boolean shouldCloseOnEsc() { return true; }
    }
}
