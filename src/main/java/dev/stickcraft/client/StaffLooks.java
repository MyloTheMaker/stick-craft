package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.stickcraft.StickCraft;
import dev.stickcraft.item.CoreBlock;
import dev.stickcraft.item.GoldStaff;
import dev.stickcraft.item.StaffLook;
import dev.stickcraft.item.Staffs;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Staffs: a holder, and whatever block is in it. And the Ultimate Core: boxes that keep growing out of a piece of the world. */
final class StaffLooks {
    private StaffLooks() {}
    private static ModelResourceLocation[] part(String n) { return java.util.Arrays.stream(new String[]{"crimson", "gold", "oak", "white"}).map(c -> ModelResourceLocation.standalone(StickCraft.id("item/" + n + "_" + c))).toArray(ModelResourceLocation[]::new); }
    /** The rod, a short one for small pictures, and the holder, each in what it's made of and once plain, to be colored. */
    static final ModelResourceLocation[][] PARTS = {part("rod"), part("rod_short"), part("holder")};
    private static void part(int which, int made, int c, PoseStack ps, MultiBufferSource b, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance(); float r = c < 0 ? 1 : (c >> 16 & 255) / 255f, g = c < 0 ? 1 : (c >> 8 & 255) / 255f, l = c < 0 ? 1 : (c & 255) / 255f;
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), b.getBuffer(Sheets.cutoutBlockSheet()), null, mc.getModelManager().getModel(PARTS[which][c < 0 ? made : 3]), r, g, l, light, overlay, ModelData.EMPTY, null);
    }
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png"), PURPLE = ResourceLocation.withDefaultNamespace("textures/block/purpur_block.png"), ICE = ResourceLocation.withDefaultNamespace("textures/block/blue_ice.png");

    private static BlockEntityWithoutLevelRenderer item;
    static BlockEntityWithoutLevelRenderer item() {
        if (item == null) item = new BlockEntityWithoutLevelRenderer(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
            @Override public void renderByItem(ItemStack s, ItemDisplayContext c, PoseStack ps, MultiBufferSource b, int light, int overlay) {
                if (s.getItem() instanceof net.minecraft.world.item.BlockItem q && q.getBlock() instanceof CoreBlock k) { core(ps, b, overlay, k.world, -1); return; }
                StaffLook k0 = Staffs.look(s); double now = Util.getMillis() % 1000000 / 1000.0; int made = s.getItem() instanceof GoldStaff ? 1 : s.is(StickCraft.CHANCE_STAFF.get()) ? 2 : 0, lit = k0.finish() == 2 ? LightTexture.FULL_BRIGHT : light;
                part(c == ItemDisplayContext.GUI ? 1 : 0, made, k0.now(0, now), ps, b, lit, overlay); part(2, made, k0.now(1, now), ps, b, lit, overlay);
                Block in = Staffs.inside(s); if (in == Blocks.AIR) return;
                ps.pushPose(); ps.translate(0.5, 23.85 / 16, 0.5); float k = 7.66f / 16; ps.scale(k, k, k); ps.translate(-0.5, -0.5, -0.5);
                if (in instanceof CoreBlock q) core(ps, b, overlay, q.world, k0.now(2, now)); else block(in.defaultBlockState(), ps, b, light, overlay);
                ps.popPose();
            }
        };
        return item;
    }
    private static void block(BlockState s, PoseStack ps, MultiBufferSource b, int light, int overlay) {
        try {
            var r = Minecraft.getInstance().getBlockRenderer(); var shape = s.getRenderShape();
            if (shape == net.minecraft.world.level.block.RenderShape.MODEL) r.renderSingleBlock(s, ps, b, light, overlay, ModelData.EMPTY, null);
            else { ps.translate(0.5, 0.5, 0.5); ps.scale(1.6f, 1.6f, 1.6f); Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(s.getBlock()), ItemDisplayContext.FIXED, light, overlay, ps, b, null, 0); } // drawn by code of its own
        } catch (RuntimeException e) { StickCraft.LOG.debug("A block that can't be in a staff: {}", s, e); }
    }

    private static void quad(VertexConsumer v, PoseStack.Pose p, int color, int overlay, float[] a, float[] b, float[] c, float[] d) {
        float[][] q = {a, b, c, d}; float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) v.addVertex(p, q[i][0], q[i][1], q[i][2]).setColor(color).setUv(uv[i][0], uv[i][1]).setOverlay(overlay).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }
    /** The six sides of a box, seen from outside, or from inside. */
    private static void box(VertexConsumer v, PoseStack.Pose p, int color, int overlay, float x0, float y0, float z0, float x1, float y1, float z1, boolean in) {
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        for (int[] f : new int[][]{{1, 0, 3, 2}, {4, 5, 6, 7}, {0, 4, 7, 3}, {5, 1, 2, 6}, {7, 6, 2, 3}, {0, 1, 5, 4}}) if (in) quad(v, p, color, overlay, c[f[1]], c[f[0]], c[f[3]], c[f[2]]); else quad(v, p, color, overlay, c[f[0]], c[f[1]], c[f[2]], c[f[3]]);
    }
    /** The twelve edges of a cube this big, t thick, around the middle. */
    private static void edges(VertexConsumer v, PoseStack.Pose p, int color, int overlay, float s, float t) {
        float a = -s / 2, b = s / 2;
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
            float u0 = i == 0 ? a : b - t, u1 = u0 + t, w0 = j == 0 ? a : b - t, w1 = w0 + t;
            box(v, p, color, overlay, a, u0, w0, b, u1, w1, false); box(v, p, color, overlay, u0, a, w0, u1, b, w1, false); box(v, p, color, overlay, u0, w0, a, u1, w1, b, false);
        }
    }
    private static final float SMALL = 0.62f; private static final int BOXES = 2;
    private static final Block[] MIDDLE = {Blocks.GRASS_BLOCK, Blocks.CRIMSON_NYLIUM, Blocks.END_STONE, Blocks.TUBE_CORAL_BLOCK};
    private static final ResourceLocation[] OTHER = {ResourceLocation.withDefaultNamespace("textures/block/nether_bricks.png"), PURPLE, ResourceLocation.withDefaultNamespace("textures/block/dark_prismarine.png")};
    private static final int[] LIGHT = {0xFFFFFFFF, 0xFFFFA23A, 0xFFF2D6FF, 0xFF8FF0FF}, DARK = {0xFF2C2340, 0xFF4A0F14, 0xFF2A1438, 0xFF0F3350}, WALL = {0xFFE9E9EE, 0xFF2C2340};
    /** In a block from 0 to 1. */
    static void core(PoseStack ps, MultiBufferSource b, int overlay, int world, int glow) {
        double now = Util.getMillis() % 4000000 / 900.0; long n = (long) Math.floor(now); float t = (float) (now - n); // a new box every three quarters of a second
        ps.pushPose(); ps.translate(0.5, 0.5, 0.5);
        for (int i = 0; i < BOXES; i++) { // 0 has only just left the block, the last is as big as it gets
            float f = (i + t) / BOXES, s = Mth.lerp(1 - (1 - f) * (1 - f) * 0.9f - 0.1f * (1 - f), SMALL, 1); int kind = (int) Math.floorMod(n - i, 2L);
            ps.pushPose(); float lean = (1 - f) * (kind == 0 ? 7 : -7); ps.mulPose(Axis.ZP.rotationDegrees(lean)); ps.mulPose(Axis.YP.rotationDegrees(-lean));
            edges(b.getBuffer(RenderType.entityCutout(WHITE)), ps.last(), kind == 0 ? glow >= 0 ? 0xFF000000 | glow : LIGHT[world] : DARK[world], overlay, s, 0.03f + 0.025f * f);
            if (i == BOXES - 1) { // the far walls of the biggest one: other worlds
                float h = s / 2 - 0.004f; ResourceLocation w = world > 0 ? kind == 0 ? OTHER[world - 1] : WHITE : Math.floorMod(n - i, 4L) == 1 ? PURPLE : Math.floorMod(n - i, 4L) == 3 ? ICE : WHITE;
                box(b.getBuffer(RenderType.entityCutout(w)), ps.last(), w == WHITE ? world > 0 ? DARK[world] : WALL[kind] : 0xFFFFFFFF, overlay, -h, -h, -h, h, h, h, true);
            }
            ps.popPose();
        }
        float g = SMALL * (0.96f + 0.04f * Mth.sin((float) (now * Math.PI * 2))); ps.scale(g, g, g); ps.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(MIDDLE[world].defaultBlockState(), ps, b, LightTexture.FULL_BRIGHT, overlay, ModelData.EMPTY, null);
        ps.popPose();
    }
    static final class Core implements BlockEntityRenderer<CoreBlock.Entity> {
        Core(BlockEntityRendererProvider.Context c) {}
        @Override public void render(CoreBlock.Entity e, float pt, PoseStack ps, MultiBufferSource b, int light, int overlay) { core(ps, b, overlay, e.getBlockState().getBlock() instanceof CoreBlock k ? k.world : 0, -1); }
    }
}
