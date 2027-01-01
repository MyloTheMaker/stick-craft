package dev.stickcraft.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.stickcraft.StickCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/** Has the game itself draw an item or a block, seen from the front, into a small picture for the desktop. */
final class Shots {
    private Shots() {}

    private static void take(Path file, int size, Matrix4f view, float back, Runnable draw) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget t = new TextureTarget(size, size, true, Minecraft.ON_OSX);
        t.setClearColor(0, 0, 0, 0); t.clear(Minecraft.ON_OSX); t.bindWrite(true);
        RenderSystem.backupProjectionMatrix(); RenderSystem.setProjectionMatrix(view, VertexSorting.ORTHOGRAPHIC_Z);
        Matrix4fStack m = RenderSystem.getModelViewStack(); m.pushMatrix(); m.identity(); m.translate(0, 0, back); RenderSystem.applyModelViewMatrix();
        float fog = RenderSystem.getShaderFogStart(); RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        try {
            draw.run();
            try (NativeImage im = new NativeImage(size, size, false)) { RenderSystem.bindTexture(t.getColorTextureId()); im.downloadTexture(0, false); im.flipY(); Files.createDirectories(file.getParent()); im.writeToFile(file); }
        } catch (Exception e) { StickCraft.LOG.warn("No picture of {}", file, e); }
        finally { RenderSystem.setShaderFogStart(fog); m.popMatrix(); RenderSystem.applyModelViewMatrix(); RenderSystem.restoreProjectionMatrix(); t.destroyBuffers(); mc.getMainRenderTarget().bindWrite(true); }
    }

    static void item(ItemStack s, Path file) {
        take(file, 64, new Matrix4f().setOrtho(0, 16, 16, 0, 1000, 21000), -11000, () -> {
            Minecraft mc = Minecraft.getInstance(); Lighting.setupFor3DItems();
            GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource()); g.renderItem(s, 0, 0); g.flush();
        });
    }

    static void block(BlockState s, Path file) {
        if (!s.getFluidState().isEmpty() && s.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) { fluid(s, file); return; }
        take(file, 32, new Matrix4f().setOrtho(0, 1, 0, 1, 0.1f, 20), -10, () -> {
            Minecraft mc = Minecraft.getInstance(); Lighting.setupForFlatItems();
            var b = mc.renderBuffers().bufferSource();
            mc.getBlockRenderer().renderSingleBlock(s, new PoseStack(), b, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY); b.endBatch(); Lighting.setupFor3DItems();
        });
    }

    /** What other mods have hung on you, seen from the side on a figure that just stands there; without the figure. False if there's nothing. */
    static boolean extras(net.minecraft.client.player.AbstractClientPlayer p, Path file) throws java.io.IOException {
        dev.stickcraft.rig.StickRig r = new dev.stickcraft.rig.StickRig(); var in = new dev.stickcraft.rig.StickRig.In(); in.ground = true; in.emote = -1; in.attack = -1; for (int i = 0; i < 90; i++) { in.time = i / 30.0; r.update(ClientNet.mine, in, 1 / 30.0); }
        take(file, 192, new Matrix4f().setOrtho(-1.5f, 1.5f, -0.5f, 2.5f, 0.1f, 60), -30, () -> {
            Lighting.setupForFlatItems(); var b = Minecraft.getInstance().renderBuffers().bufferSource(); PoseStack ps = new PoseStack(); ps.translate(0, 1, 0); ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90)); ps.translate(-r.neck.x, -r.neck.y, -r.neck.z); // hung by the neck, in the middle
            Extras.draw(p, ps, b, r, ClientNet.mine.headR(), LightTexture.FULL_BRIGHT, 1); b.endBatch(); Lighting.setupFor3DItems();
        });
        BufferedImage im = javax.imageio.ImageIO.read(file.toFile()); for (int y = 0; y < 192; y++) for (int x = 0; x < 192; x++) if (im.getRGB(x, y) >>> 24 > 40) return true;
        return false;
    }

    private static void fluid(BlockState s, Path file) {
        try {
            var x = IClientFluidTypeExtensions.of(s.getFluidState()); ResourceLocation id = x.getStillTexture(); int c = x.getTintColor();
            var r = Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/" + id.getPath() + ".png")).orElseThrow();
            BufferedImage in; try (var q = r.open()) { in = javax.imageio.ImageIO.read(q); }
            int n = in.getWidth(); BufferedImage o = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB); Graphics2D g = o.createGraphics(); g.drawImage(in, 0, 0, null); g.dispose();
            for (int y = 0; y < n; y++) for (int k = 0; k < n; k++) { int p = o.getRGB(k, y); o.setRGB(k, y, p & 0xFF000000 | (p >> 16 & 255) * (c >> 16 & 255) / 255 << 16 | (p >> 8 & 255) * (c >> 8 & 255) / 255 << 8 | (p & 255) * (c & 255) / 255); }
            Files.createDirectories(file.getParent()); javax.imageio.ImageIO.write(o, "png", file.toFile());
        } catch (Exception e) { StickCraft.LOG.warn("No picture of {}", s, e); }
    }
}
