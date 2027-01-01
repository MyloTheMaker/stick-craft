package dev.stickcraft.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.stickcraft.StickCraft;
import dev.stickcraft.item.FileBlock;
import dev.stickcraft.item.FileEntity;
import dev.stickcraft.item.FileRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/** Pictures of your desktop's icons, which desktop mode left in the game's folder; and where their files are. */
final class FileLooks {
    private FileLooks() {}
    private static final ResourceLocation PAPER = ResourceLocation.withDefaultNamespace("textures/item/paper.png");
    private static final Map<String, ResourceLocation> PICS = new HashMap<>();
    private static Path dir() { return Minecraft.getInstance().gameDirectory.toPath().resolve("stickcraft/files"); }
    static void forget() { PICS.values().removeIf(v -> v == PAPER); PICS.clear(); }

    private static ResourceLocation pic(FileRef f) {
        if (f == null || Minecraft.getInstance().player == null || !f.owner().equals(Minecraft.getInstance().player.getUUID())) return PAPER;
        return PICS.computeIfAbsent(f.name(), n -> {
            Path p = dir().resolve(Integer.toHexString(n.hashCode()) + ".png");
            if (!Files.isRegularFile(p)) return PAPER;
            try (InputStream in = Files.newInputStream(p)) { ResourceLocation id = StickCraft.id("files/" + Integer.toHexString(n.hashCode())); Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(NativeImage.read(in))); return id; }
            catch (Exception e) { StickCraft.LOG.warn("No picture for {}", n, e); return PAPER; }
        });
    }
    /** Null if it isn't known here, or isn't a file at all. */
    static Path path(String name) {
        String key = Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8));
        try { for (String l : Files.readAllLines(dir().resolve("files.txt"))) if (l.startsWith(key + "\t")) { String v = l.substring(key.length() + 1); return v.isEmpty() ? null : Path.of(new String(Base64.getDecoder().decode(v), StandardCharsets.UTF_8)); } } catch (Exception e) { /* never been to the desktop */ }
        return null;
    }

    /** The picture, a few pixels thick, in a block from 0 to 1. */
    private static void draw(FileRef f, PoseStack ps, MultiBufferSource b, int light, int overlay) {
        VertexConsumer v = b.getBuffer(RenderType.entityCutoutNoCull(pic(f)));
        for (int i = -3; i <= 3; i++) { float z = 0.5f + i * 0.012f; for (float[] q : new float[][]{{0, 0, 1, 1}, {1, 0, 0, 1}, {1, 1, 0, 0}, {0, 1, 1, 0}}) v.addVertex(ps.last(), q[0], q[1], z).setColor(-1).setUv(q[2], q[3]).setOverlay(overlay).setLight(light).setNormal(ps.last(), 0, 1, 0); }
    }

    static final class Block implements BlockEntityRenderer<FileEntity> {
        Block(BlockEntityRendererProvider.Context c) {}
        @Override public void render(FileEntity e, float pt, PoseStack ps, MultiBufferSource b, int light, int overlay) {
            ps.pushPose();
            ps.translate(0.5, 0, 0.5); ps.mulPose(Axis.YP.rotationDegrees(-e.getBlockState().getValue(FileBlock.FACING).toYRot())); ps.translate(-0.5, 0, -0.5);
            draw(e.file, ps, b, light, overlay);
            ps.popPose();
            Minecraft mc = Minecraft.getInstance();
            if (e.file == null || !(mc.hitResult instanceof BlockHitResult h) || !h.getBlockPos().equals(e.getBlockPos())) return;
            ps.pushPose(); ps.translate(0.5, 1.25, 0.5); ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation()); ps.scale(0.02f, -0.02f, 0.02f);
            mc.font.drawInBatch(e.file.name(), -mc.font.width(e.file.name()) / 2f, 0, -1, false, ps.last().pose(), b, Font.DisplayMode.NORMAL, 0x60000000, light);
            ps.popPose();
        }
    }

    private static BlockEntityWithoutLevelRenderer item;
    static BlockEntityWithoutLevelRenderer item() {
        if (item == null) item = new BlockEntityWithoutLevelRenderer(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
            @Override public void renderByItem(ItemStack s, ItemDisplayContext c, PoseStack ps, MultiBufferSource b, int light, int overlay) { draw(s.get(StickCraft.FILE.get()), ps, b, light, overlay); }
        };
        return item;
    }
}
