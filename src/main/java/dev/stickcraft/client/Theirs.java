package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stickcraft.StickCraft;
import dev.stickcraft.rig.StickRig;
import dev.stickcraft.rig.V3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.Method;

/**
 * Moves that other mods make a player do (Better Combat, Emotecraft, spells: whatever is built on Player Animator). They bend the game's own
 * player model; here the skeleton takes over where its hands, feet and head end up. Without such a mod nothing of this is used.
 */
final class Theirs {
    private Theirs() {}
    private static Class<?> animated; private static Method get, active, pass, transform; private static Object zero; private static Object[] kinds; private static Method gx, gy, gz; private static Method bodyOnly;
    static {
        try {
            animated = Class.forName("dev.kosmx.playerAnim.impl.IAnimatedPlayer"); get = animated.getMethod("playerAnimator_getAnimation"); active = get.getReturnType().getMethod("isActive");
            pass = Class.forName("dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode").getMethod("isFirstPersonPass");
            Class<?> t = Class.forName("dev.kosmx.playerAnim.api.TransformType"), v = Class.forName("dev.kosmx.playerAnim.core.util.Vec3f"); kinds = new Object[]{t.getField("POSITION").get(null), t.getField("ROTATION").get(null)};
            zero = v.getField("ZERO").get(null); gx = v.getMethod("getX"); gy = v.getMethod("getY"); gz = v.getMethod("getZ"); transform = get.getReturnType().getMethod("get3DTransform", String.class, t, v);
        } catch (ReflectiveOperationException | LinkageError e) { if (active == null) animated = null; }
        try { bodyOnly = Class.forName("dev.tr7zw.firstperson.FirstPersonModelCore").getMethod("isRenderingPlayer"); } catch (ReflectiveOperationException | LinkageError e) { /* not there */ }
    }

    static boolean moving(LivingEntity p) { try { return animated != null && animated.isInstance(p) && (boolean) active.invoke(get.invoke(p)); } catch (ReflectiveOperationException e) { animated = null; return false; } }
    /** In the view through your own eyes, a mod wants your arms drawn the way others see them. */
    static boolean armsOnly() { try { return pass != null && (boolean) pass.invoke(null); } catch (ReflectiveOperationException e) { return false; } }

    private static V3 v(Matrix4f m, double x, double y, double z) { Vector3f o = m.transformPosition(new Vector3f((float) x / 16, (float) y / 16, (float) z / 16)); return new V3(o.x, o.y, o.z); }
    private static V3 d(Matrix4f m, double x, double y, double z) { Vector3f o = m.transformDirection(new Vector3f((float) x, (float) y, (float) z)); return new V3(o.x, o.y, o.z).norm(); }
    private static Matrix4f of(PoseStack ps, ModelPart p) { ps.pushPose(); p.translateAndRotate(ps); Matrix4f m = new Matrix4f(ps.last().pose()); ps.popPose(); return m; }

    /** Where that mod has them now, in the skeleton's space. Null if it can't be told. */
    static StickRig.Pose pose(AbstractClientPlayer p, float pt, float yaw) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return null;
        PlayerModel<AbstractClientPlayer> m = pr.getModel();
        try {
            Extras.reset(m); pr.setModelProperties(p);
            float walk = Math.min(1, p.walkAnimation.speed(pt)), at = p.walkAnimation.position(pt), bob = p.tickCount + pt, pitch = Mth.lerp(pt, p.xRotO, p.getXRot()), head = Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - yaw);
            m.attackTime = p.getAttackAnim(pt); m.riding = p.isPassenger(); m.young = false;
            m.prepareMobModel(p, at, walk, pt); m.setupAnim(p, at, walk, bob, head, pitch);
            PoseStack ps = new PoseStack(); ps.mulPose(Axis.YP.rotationDegrees(yaw)); pr.setupRotations(p, ps, bob, yaw, pt, 1); ps.scale(-0.9375f, -0.9375f, 0.9375f); ps.translate(0, -1.501f, 0);
            Matrix4f all = ps.last().pose(), body = of(ps, m.body), h = of(ps, m.head), ra = of(ps, m.rightArm), la = of(ps, m.leftArm), rl = of(ps, m.rightLeg), ll = of(ps, m.leftLeg);
            StickRig.Pose o = new StickRig.Pose();
            o.neck = v(body, 0, 0, 0); o.left = d(body, 1, 0, 0); o.up = d(h, 0, -1, 0); o.face = d(h, 0, 0, -1);
            V3 hl = v(ll, 0, 0, 0), hr = v(rl, 0, 0, 0); o.hip = hl.lerp(hr, 0.5);
            o.hand[0] = v(la, 1, 10, 0).sub(v(body, 5, 2, 0)); o.hand[1] = v(ra, -1, 10, 0).sub(v(body, -5, 2, 0)); o.grip[0] = d(la, 0, 0, 1); o.grip[1] = d(ra, 0, 0, 1);
            o.foot[0] = v(ll, 0, 12, 0).sub(hl); o.foot[1] = v(rl, 0, 12, 0).sub(hr);
            // the legs only count if they do something else than walk
            double swing = Mth.cos(at * 0.6662f) * 1.4f * walk; Vector3f up = all.transformDirection(new Vector3f(0, -1, 0)).normalize();
            o.legs = Math.abs(m.rightLeg.xRot - swing) > 0.12 || Math.abs(m.leftLeg.xRot + swing) > 0.12 || Math.abs(m.rightLeg.zRot) > 0.12 || Math.abs(m.leftLeg.zRot) > 0.12 || Math.abs(m.leftLeg.z) > 4.5 || up.y < 0.97 || Math.abs(v(all, 0, 24, 0).y) > 0.06;
            return o;
        } catch (RuntimeException | LinkageError e) { StickCraft.LOG.warn("Another mod's moves don't work on a stick figure", e); animated = null; return null; }
        finally { Extras.reset(m); }
    }

    /** Some moves turn what you hold, too. */
    static void item(LivingEntity p, boolean left, PoseStack ps) {
        if (transform == null || !moving(p)) return;
        try {
            Object a = get.invoke(p), at = transform.invoke(a, left ? "leftItem" : "rightItem", kinds[0], zero), r = transform.invoke(a, left ? "leftItem" : "rightItem", kinds[1], zero);
            ps.translate((float) gx.invoke(at) / 16, (float) gy.invoke(at) / 16, (float) gz.invoke(at) / 16);
            ps.mulPose(Axis.ZP.rotation((float) gz.invoke(r))); ps.mulPose(Axis.YP.rotation((float) gy.invoke(r))); ps.mulPose(Axis.XP.rotation((float) gx.invoke(r)));
        } catch (ReflectiveOperationException | ClassCastException e) { transform = null; }
    }
}
