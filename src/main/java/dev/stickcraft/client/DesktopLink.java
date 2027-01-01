package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.Powers;
import dev.stickcraft.StickCraft;
import dev.stickcraft.desktop.Assets;
import dev.stickcraft.desktop.DesktopMain;
import dev.stickcraft.desktop.Tile;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
        String look = ClientNet.mine.code(); boolean fire = Powers.knows(ClientNet.powers, Powers.FIRE);
        if (mc.player != null) ClientNet.act(Net.DESKTOP, 0);
        CompletableFuture.runAsync(() -> {
            try { launch(mc, look, fire); } catch (Exception e) { StickCraft.LOG.error("Desktop mode didn't start", e); trouble = String.valueOf(e.getMessage()); }
        });
    }

    private static void launch(Minecraft mc, String look, boolean fire) throws Exception {
        Path dir = mc.gameDirectory.toPath().toAbsolutePath().normalize().resolve("stickcraft");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("profile.txt"), look);
        Files.writeString(dir.resolve("powers.txt"), fire ? "fire" : "");
        export(mc, dir.resolve("mc"));
        List<String> cmd = new ArrayList<>(List.of(java(), "-Xmx512m", "-cp", classpath(), DesktopMain.class.getName(), "--session", dir.toString()));
        StickCraft.LOG.info("Desktop mode: {}", cmd);
        Process p = new ProcessBuilder(cmd).redirectError(dir.resolve("desktop.log").toFile()).start();
        process = p;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                if (l.equals("READY")) { ready = true; StickCraft.LOG.info("Desktop mode is ready"); mc.execute(() -> GLFW.glfwIconifyWindow(mc.getWindow().getWindow())); }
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
            if (mc.player != null) ClientNet.act(Net.REWARD, pixels);
        });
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
        @Override public boolean shouldCloseOnEsc() { return true; }
    }
}
