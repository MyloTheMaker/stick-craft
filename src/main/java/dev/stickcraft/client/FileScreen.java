package dev.stickcraft.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.stickcraft.StickCraft;
import dev.stickcraft.item.FileRef;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Looks into one of your files: pictures and text right here, anything else on your computer. Nothing is opened without a second click. */
final class FileScreen extends Screen {
    private static final ResourceLocation PIC = StickCraft.id("files/open");
    private final Path path; private String text; private List<FormattedCharSequence> lines; private int iw, ih, scroll; private String about; private boolean sure;

    FileScreen(FileRef f) {
        super(Component.literal(f.name()));
        path = FileLooks.path(f.name());
        if (path == null) { about = "stickcraft.file.none"; return; }
        if (!Files.exists(path)) { about = "stickcraft.file.gone"; return; }
        String n = path.getFileName().toString().toLowerCase(Locale.ROOT); String e = n.substring(n.lastIndexOf('.') + 1);
        try {
            if (List.of("png", "jpg", "jpeg", "gif", "bmp").contains(e) && Files.size(path) < 40_000_000) {
                BufferedImage im = javax.imageio.ImageIO.read(path.toFile());
                if (im == null) { about = "stickcraft.file.other_kind"; return; }
                double k = Math.min(1, 1024.0 / Math.max(im.getWidth(), im.getHeight())); iw = Math.max(1, (int) (im.getWidth() * k)); ih = Math.max(1, (int) (im.getHeight() * k));
                NativeImage o = new NativeImage(iw, ih, false);
                for (int y = 0; y < ih; y++) for (int x = 0; x < iw; x++) { int p = im.getRGB(Math.min(im.getWidth() - 1, (int) (x / k)), Math.min(im.getHeight() - 1, (int) (y / k))); o.setPixelRGBA(x, y, p & 0xFF00FF00 | (p >> 16 & 255) | (p & 255) << 16); }
                net.minecraft.client.Minecraft.getInstance().getTextureManager().register(PIC, new DynamicTexture(o));
            } else if (List.of("txt", "md", "log", "json", "csv", "cfg", "ini", "properties", "toml", "yml", "yaml", "xml", "java", "py", "js", "css", "html").contains(e)) {
                try (InputStream in = Files.newInputStream(path)) { text = new String(in.readNBytes(65536), StandardCharsets.UTF_8).replace("\r", "").replace("\t", "    "); }
            } else about = "stickcraft.file.other_kind";
        } catch (Exception x) { StickCraft.LOG.warn("Can't look into {}", path, x); about = "stickcraft.file.other_kind"; iw = 0; text = null; }
    }

    @Override protected void init() {
        lines = text == null ? null : font.split(Component.literal(text), width - 80);
        boolean there = path != null && Files.exists(path);
        Button open = Button.builder(Component.translatable("stickcraft.file.open"), b -> { if (!sure) { sure = true; b.setMessage(Component.translatable("stickcraft.file.sure")); } else { Util.getPlatform().openFile(path.toFile()); sure = false; onClose(); } }).bounds(width / 2 - 154, height - 28, 200, 20).build();
        open.active = there; sure = false; addRenderableWidget(open);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 + 54, height - 28, 100, 20).build());
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { if (lines != null) scroll = Math.max(0, Math.min(Math.max(0, lines.size() - 5), scroll - (int) Math.signum(dy) * 3)); return true; }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        int top = 26, bottom = height - 36;
        if (iw > 0) { double k = Math.min((width - 60) / (double) iw, (bottom - top) / (double) ih); int w = (int) (iw * k), h = (int) (ih * k); g.blit(PIC, (width - w) / 2, top + (bottom - top - h) / 2, w, h, 0, 0, iw, ih, iw, ih); }
        else if (lines != null) { g.fill(30, top, width - 30, bottom, 0xC0101010); for (int i = scroll, y = top + 6; i < lines.size() && y < bottom - 9; i++, y += 10) g.drawString(font, lines.get(i), 40, y, 0xE8E8E8); }
        else if (about != null) g.drawCenteredString(font, Component.translatable(about), width / 2, height / 2 - 10, 0xC0C0C0);
        if (path != null) g.drawCenteredString(font, Component.literal(font.plainSubstrByWidth(path.toString(), width - 40)), width / 2, height - 7 - 32 + 2, 0x707070);
    }
    @Override public boolean isPauseScreen() { return false; }
}
