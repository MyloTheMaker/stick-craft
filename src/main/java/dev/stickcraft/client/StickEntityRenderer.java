package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stickcraft.entity.Looks;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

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
        float size = e.getScale() * p.tall / 100f; ps.scale(size, size, size);
        ps.mulPose(Axis.YP.rotationDegrees(-a.yaw));
        boolean lefty = e.getMainArm() == HumanoidArm.LEFT;
        StickDraw.draw(ps, b, p, a.rig, (e.tickCount + pt) / 20.0, light, LivingEntityRenderer.getOverlayCoords(e, 0), new StickDraw.Extra(e, lefty ? e.getOffhandItem() : e.getMainHandItem(), lefty ? e.getMainHandItem() : e.getOffhandItem()));
        if (StickDraw.only < 2 && p.armor) Armor.draw(e, ps, b, a.rig, p.limbR(), p.headR(), light, pt);
        if (p.extras && StickDraw.only < 2 && e instanceof net.minecraft.client.player.AbstractClientPlayer q) Extras.draw(q, ps, b, a.rig, p.headR(), light, pt);
        ps.popPose();
    }
}
