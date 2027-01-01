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
        if (running()) { Outing.both = false; mc.setScreen(new Away()); return; }
        GameWindow.leaveFullScreen(); Outing.both = false;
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
                if (l.equals("READY")) { ready = true; StickCraft.LOG.info("Desktop mode is ready"); mc.execute(() -> { GameWindow.handOver(); send("PLAY"); GameWindow.hide(); }); }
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
            Outing.end();
            if (mc.screen instanceof Away) mc.setScreen(null);
            FileLooks.forget();
            if (mc.player != null) ClientNet.act(Net.REWARD, pixels);
        });
    }

    // ---- what the desktop says and hears while it runs

    private static String lastInventory, lastArmor, lastExtras;
    private static final java.util.Set<String> KNOWN = new java.util.HashSet<>();
    private static int ticks;
    private static void forgetAll() { lastInventory = lastArmor = lastExtras = null; KNOWN.clear(); }
    static boolean running() { Process p = process; return p != null && p.isAlive(); }

    private static Path dir() { return Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize().resolve("stickcraft/mc"); }
    static void send(String s) {
        Process p = process;
        if (p == null || !p.isAlive()) return;
        try { p.getOutputStream().write((s + "\n").getBytes(StandardCharsets.UTF_8)); p.getOutputStream().flush(); } catch (Exception e) { /* it's leaving */ }
    }
    private static String b64(String s) { return java.util.Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    static void op(int what, int slot, BlockPos at, String id) { net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Net.Desk(what, slot, at, id)); }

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
            case "SYNC" -> lastInventory = null;
            case "OUT" -> Outing.leave(v);
            case "SEEN" -> { if (!Outing.out()) GameWindow.hide(); }
            case "HOLD" -> Outing.use(Integer.parseInt(v[1]), v[2].equals("1"));
            case "CLOSE" -> { if (mc.screen != null && !(mc.screen instanceof Away) && !Outing.out()) { mc.player.closeContainer(); mc.setScreen(new Away()); } }
            case "INVENTORY" -> Outing.inventory();
            case "OPEN" -> op(DeskServer.OPEN, 0, no, v[1]);
            case "DID" -> op(DeskServer.DID, 0, no, v[1]);
            default -> StickCraft.LOG.info("Desktop: {}", l);
        }
    }
    static void tick() {
        Process p = process;
        if (!ready || p == null || !p.isAlive()) return;
        Minecraft mc = Minecraft.getInstance(); ticks++;
        if (ticks % 4 != 0) return;
        StringBuilder b = new StringBuilder("INV\t").append(mc.player.getAbilities().instabuild ? 1 : 0);
        for (int i = 0; i < 36; i++) b.append('\t').append(slot(mc, mc.player.getInventory().getItem(i)));
        String s = b.toString();
        if (!s.equals(lastInventory)) { lastInventory = s; send(s); }
        StringBuilder w = new StringBuilder("ARMOR\t");
        for (EquipmentSlot q : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack a = mc.player.getItemBySlot(q); String k = a.isEmpty() ? "" : "a" + Integer.toHexString(ItemStack.hashItemAndComponents(a) * 31 + q.ordinal());
            if (!k.isEmpty() && KNOWN.add(k)) { var im = Armor.texture(mc.player, q); if (im == null) KNOWN.add("-" + k); else try { Files.createDirectories(dir().resolve("armor")); javax.imageio.ImageIO.write(im, "png", dir().resolve("armor/" + k + ".png").toFile()); } catch (java.io.IOException e) { KNOWN.add("-" + k); } }
            w.append(KNOWN.contains("-" + k) ? "" : k).append("|");
        }
        w.append(mc.player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(mc.player) ? "1" : "0");
        if (ticks % 40 == 0 && mc.screen instanceof Away) extras(mc);
        if (!w.toString().equals(lastArmor)) { lastArmor = w.toString(); send(lastArmor); }
    }

    /** A picture of what other mods have put on you, if anything, for the figure on the desktop to wear. */
    private static void extras(Minecraft mc) {
        Path f = dir().resolve("extras.png"); String k = "";
        try { if (Shots.extras(mc.player, f)) k = Integer.toHexString(java.util.Arrays.hashCode(Files.readAllBytes(f))); } catch (Exception e) { StickCraft.LOG.debug("No picture of what you wear", e); }
        if (!k.equals(lastExtras)) { lastExtras = k; send("EXTRAS\t" + k); }
    }

    private static String slot(Minecraft mc, ItemStack s) {
        if (s.isEmpty()) return "";
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), pic = id.replaceAll("[^a-z0-9_.-]", "_") + (s.getComponentsPatch().isEmpty() ? "" : "_" + Integer.toHexString(s.getComponentsPatch().hashCode()));
        if (KNOWN.add("i" + pic)) Shots.item(s.copyWithCount(1), dir().resolve("items/" + pic + ".png"));
        Item i = s.getItem(); String kind = "item", extra = "0|0|x|0|x"; // "item": used for real, whatever it is
        double[] hurts = {0}; s.forEachModifier(EquipmentSlot.MAINHAND, (a, f) -> { if (a.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) hurts[0] += f.amount(); });
        if (i instanceof BowItem || i instanceof CrossbowItem) kind = "bow";
        else if (i instanceof ArrowItem || s.is(net.minecraft.tags.ItemTags.ARROWS)) kind = "arrow";
        else if (i instanceof Stylus || i instanceof BrushItem) kind = "pen";
        else if (i == Items.LEAD) kind = "hand";
        else if (i instanceof CommandStaff) kind = "staff";
        else if (i instanceof NoteBlaster) kind = "notes";
        else if (i instanceof EnderpearlItem) kind = "pearl";
        else if (i instanceof SnowballItem || i instanceof EggItem) kind = "throw";
        else if (i instanceof FireworkRocketItem) kind = "rocket";
        else if (i instanceof FishingRodItem || i instanceof dev.stickcraft.item.InkLine) kind = "rod";
        else if (i instanceof dev.stickcraft.item.FileItem && s.has(StickCraft.FILE.get())) kind = "file";
        else if (i instanceof SpawnEggItem && id.startsWith("minecraft:")) kind = "egg";
        else if (i == Items.TOTEM_OF_UNDYING) kind = "totem";
        else if (s.getFoodProperties(mc.player) != null) kind = "food";
        else if (i instanceof BlockItem bi) {
            kind = "block"; BlockState st = bi.getBlock().defaultBlockState(); String look = "0|1|dig/stone1|8947848|";
            try { look = hard(mc, st) + "|" + (st.getCollisionShape(mc.level, BlockPos.ZERO).isEmpty() ? 0 : 1) + "|" + sound(st) + "|" + (st.getMapColor(mc.level, BlockPos.ZERO).col & 0xFFFFFF) + "|"; } catch (RuntimeException e) { StickCraft.LOG.debug("An unusual block: {}", id, e); }
            extra = look + face(st, s, pic);
        }
        else if (s.is(net.minecraft.tags.ItemTags.PICKAXES) || s.is(net.minecraft.tags.ItemTags.SHOVELS) || s.is(net.minecraft.tags.ItemTags.HOES) || i instanceof DiggerItem && !(s.is(net.minecraft.tags.ItemTags.AXES))) kind = "pick";
        else if (i instanceof SwordItem || i instanceof TridentItem || i instanceof MaceItem || hurts[0] >= 3) kind = "sword";
        else if (s.has(net.minecraft.core.component.DataComponents.TOOL)) kind = "pick";
        return id + "|" + s.getCount() + "|" + kind + "|" + b64(s.getHoverName().getString()) + "|" + pic + "|" + extra;
    }
    /** The block from the front. Those that only show through code of their own (chests, many machines) are drawn as the item is. */
    private static String face(BlockState s, ItemStack as, String pic) {
        String k = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().replaceAll("[^a-z0-9_.-]", "_") + "_" + Integer.toHexString(s.getValues().toString().hashCode());
        if (KNOWN.add("f" + k)) { Path f = dir().resolve("faces/" + k + ".png"); try { Shots.block(s, f); } catch (RuntimeException e) { StickCraft.LOG.debug("No face: {}", s, e); } if (blank(f)) { try { Files.copy(dir().resolve("items/" + pic + ".png"), f, StandardCopyOption.REPLACE_EXISTING); } catch (java.io.IOException e) { /* then its color */ } } }
        return k;
    }
    private static boolean blank(Path f) { try { var im = javax.imageio.ImageIO.read(f.toFile()); int n = 0; for (int y = 0; y < im.getHeight(); y++) for (int x = 0; x < im.getWidth(); x++) if (im.getRGB(x, y) >>> 24 > 40) n++; return n < im.getWidth() * im.getHeight() / 40; } catch (Exception e) { return true; } }
    private static String hard(Minecraft mc, BlockState s) { float h = s.getDestroySpeed(mc.level, BlockPos.ZERO); return String.valueOf(h < 0 ? 1e9 : Math.max(0.05, Math.min(6, h * 0.6))); }
    private static String sound(BlockState s) {
        String n = s.getSoundType().getBreakSound().getLocation().getPath();
        return n.contains("glass") ? "random/glass1" : n.contains("wood") || n.contains("ladder") || n.contains("bamboo") ? "dig/wood1" : n.contains("sand") || n.contains("snow") ? "dig/sand1" : n.contains("grass") || n.contains("gravel") || n.contains("crop") || n.contains("wool") ? "dig/grass1" : "dig/stone1";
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
    static final class Away extends Screen {
        Away() { super(Component.translatable("stickcraft.away")); }
        @Override protected void init() {
            addRenderableWidget(Button.builder(Component.translatable("stickcraft.away.call"), b -> { if (process == null || !process.isAlive()) onClose(); else call(); }).bounds(width / 2 - 75, height / 2 + 20, 150, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("stickcraft.away.both"), b -> { Outing.both = true; onClose(); }).bounds(width / 2 - 75, height / 2 + 44, 150, 20).build());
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
