package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stickcraft.entity.Looks;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;

/** For the crew and their enemies; players go through body() too. */
final class StickEntityRenderer<T extends Mob & Looks> extends EntityRenderer<T> {
    StickEntityRenderer(EntityRendererProvider.Context c) { super(c); shadowRadius = 0.4f; }
    @Override public ResourceLocation getTextureLocation(T e) { return StickDraw.WHITE; }

    private static final java.util.Map<String, StickProfile> PARSED = new java.util.HashMap<>();
    @Override public void render(T e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
        StickProfile p = PARSED.size() > 500 ? null : PARSED.get(e.look());
        if (p == null) { if (PARSED.size() > 500) PARSED.clear(); p = StickProfile.parse(e.look()); if (p == null) p = new StickProfile(); PARSED.put(e.look(), p); }
        if (!e.isInvisible()) body(e, p, pt, ps, b, light);
        super.render(e, yaw, pt, ps, b, light); // the name
    }

    static void body(LivingEntity e, StickProfile p, float pt, PoseStack ps, MultiBufferSource b, int light) {
        Anim a = Anim.of(e);
        a.update(e, p, pt);
        if (a.rig.cloth() == null) return;
        ps.pushPose();
        ps.scale(e.getScale(), e.getScale(), e.getScale());
        ps.mulPose(Axis.YP.rotationDegrees(-a.yaw));
        int[] armor = null; int i = 0;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) { int c = color(e.getItemBySlot(s)); if (c >= 0) { if (armor == null) armor = new int[]{-1, -1, -1, -1}; armor[i] = c; } i++; }
        boolean lefty = e.getMainArm() == HumanoidArm.LEFT;
        StickDraw.draw(ps, b, p, a.rig, (e.tickCount + pt) / 20.0, light, LivingEntityRenderer.getOverlayCoords(e, 0), new StickDraw.Extra(e, lefty ? e.getOffhandItem() : e.getMainHandItem(), lefty ? e.getMainHandItem() : e.getOffhandItem(), armor));
        ps.popPose();
    }

    private static int color(ItemStack s) {
        if (!(s.getItem() instanceof ArmorItem)) return -1;
        String n = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return n.startsWith("leather") ? DyedItemColor.getOrDefault(s, 0xA06540) & 0xFFFFFF : n.startsWith("iron") ? 0xD8D8D8 : n.startsWith("gold") ? 0xF7D34A : n.startsWith("diamond") ? 0x4AEDD9 : n.startsWith("netherite") ? 0x4D494D : n.startsWith("chain") ? 0x8F8F8F : n.startsWith("turtle") ? 0x47A03A : 0xB0B0C0;
    }

    /** The name over a player's head, as the game does it. */
    static void name(LivingEntity e, Component n, PoseStack ps, MultiBufferSource b, int light, float pt) {
        var d = Minecraft.getInstance().getEntityRenderDispatcher();
        if (d.distanceToSqr(e) > 4096) return;
        Vec3 at = e.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, Mth.rotLerp(pt, e.yRotO, e.getYRot()));
        if (at == null) return;
        boolean clear = !e.isDiscrete();
        ps.pushPose();
        ps.translate(at.x, at.y + 0.5, at.z); ps.mulPose(d.cameraOrientation()); ps.scale(0.025f, -0.025f, 0.025f);
        Font f = Minecraft.getInstance().font; float x = -f.width(n) / 2f; int back = (int) (Minecraft.getInstance().options.getBackgroundOpacity(0.25f) * 255) << 24;
        f.drawInBatch(n, x, 0, 0x20FFFFFF, false, ps.last().pose(), b, clear ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, back, light);
        if (clear) f.drawInBatch(n, x, 0, -1, false, ps.last().pose(), b, Font.DisplayMode.NORMAL, 0, light);
        ps.popPose();
    }
}
