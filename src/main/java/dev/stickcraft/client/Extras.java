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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * Backpacks, rings, capes, belts: whatever other mods draw on a player. They do that as layers over the game's own player model, so that model
 * is bent into the stick figure's pose, out of sight, and their layers are drawn on it. Nothing here knows any mod by name.
 */
final class Extras {
    private Extras() {}
    private static final Set<Class<?>> BROKEN = new HashSet<>();

    private static boolean ours(RenderLayer<?, ?> l) { return !BROKEN.contains(l.getClass()) && (l instanceof ParrotOnShoulderLayer || !l.getClass().getName().startsWith("net.minecraft.") && !l.getClass().getName().startsWith("dev.tr7zw.skinlayers.")); // (a stick figure has no skin) }

    /** Through your own eyes: no head in the way. */
    static boolean headless;
    /** ps: where the skeleton's own space is, looking ahead along z. R: how big the head is. */
    static void draw(AbstractClientPlayer p, PoseStack ps, MultiBufferSource b, StickRig r, double R, int light, float pt) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return;
        boolean any = false; for (RenderLayer<?, ?> l : pr.layers) any |= ours(l);
        if (!any) return;
        PlayerModel<AbstractClientPlayer> m = pr.getModel(); pose(m, r, R); m.crouching = p.isCrouching(); m.young = false; m.riding = p.isPassenger(); m.attackTime = 0; m.head.visible = m.hat.visible = !headless;
        ps.pushPose(); space(ps);
        float bob = p.tickCount + pt, yaw = net.minecraft.util.Mth.wrapDegrees(net.minecraft.util.Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - net.minecraft.util.Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)), pitch = net.minecraft.util.Mth.lerp(pt, p.xRotO, p.getXRot()), walk = Math.min(1, p.walkAnimation.speed(pt)), at = p.walkAnimation.position(pt);
        for (RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> l : java.util.List.copyOf(pr.layers)) {
            if (!ours(l)) continue;
            ps.pushPose(); var depth = ps.last();
            try { l.render(ps, b, light, p, at, walk, pt, bob, yaw, pitch); }
            catch (RuntimeException | LinkageError e) { BROKEN.add(l.getClass()); StickCraft.LOG.warn("{} can't draw on a stick figure", l.getClass().getName(), e); while (ps.last() != depth && !ps.clear()) ps.popPose(); }
            ps.popPose();
        }
        ps.popPose(); reset(m);
    }
    static void reset(PlayerModel<?> m) { for (ModelPart q : parts(m)) { q.xScale = q.yScale = q.zScale = 1; q.visible = true; q.resetPose(); } }
    /** From the skeleton's space to the game's models: upside down, and looking the other way. */
    static void space(PoseStack ps) { ps.translate(0, 1.501f, 0); ps.mulPose(Axis.YP.rotationDegrees(180)); ps.scale(-1, -1, 1); }
    private static ModelPart[] parts(PlayerModel<?> m) { return new ModelPart[]{m.head, m.hat, m.body, m.jacket, m.rightArm, m.rightSleeve, m.leftArm, m.leftSleeve, m.rightLeg, m.rightPants, m.leftLeg, m.leftPants}; }

    private static Vector3f dir(V3 v) { return new Vector3f((float) v.x, (float) -v.y, (float) -v.z); }
    /** Turns a part so that its length goes along `down` and its back is towards `back`; at: where it hangs, in the skeleton's space; x, z: pixels to the side. */
    private static void put(ModelPart q, V3 at, V3 down, V3 back, double length, double wide, double x, double z) {
        Vector3f y = dir(down).normalize(), b = dir(back); b.sub(new Vector3f(y).mul(b.dot(y))); if (b.length() < 0.05f) b.set(1, 0, 0).cross(y); b.normalize();
        Vector3f r = new Vector3f(y).cross(b).normalize(); Vector3f e = new Quaternionf().setFromNormalized(new Matrix3f(r, y, b)).getEulerAnglesZYX(new Vector3f());
        q.x = (float) (at.x * 16 + r.x * x + b.x * z); q.y = (float) ((1.501 - at.y) * 16 + r.y * x + b.y * z); q.z = (float) (-at.z * 16 + r.z * x + b.z * z);
        q.xRot = e.x; q.yRot = e.y; q.zRot = e.z; q.visible = true; q.xScale = q.zScale = (float) wide; q.yScale = (float) length;
    }
    static void pose(PlayerModel<?> m, StickRig r, double R) {
        V3 behind = new V3(0, 0, -1), spine = r.hip.sub(r.neck); double big = R * 2.1 / 0.5;
        put(m.head, r.head.sub(r.up.mul(R * 1.05)), r.up.mul(-1), r.face.mul(-1), big, big, 0, 0);
        put(m.body, r.neck, spine, behind, 0.85, 0.85, 0, -0.7); // a stick is thinner than a player: things sit a little nearer
        for (int i = 0; i < 2; i++) {
            ModelPart arm = i == 0 ? m.leftArm : m.rightArm, leg = i == 0 ? m.leftLeg : m.rightLeg; V3 a = r.hand[i].sub(r.shoulder[i]), l = r.foot[i].sub(r.hip);
            put(arm, r.shoulder[i], a, behind, Math.max(0.3, a.len() * 1.6), 0.75, i == 0 ? -1 : 1, 0); put(leg, r.hip, l, behind, Math.max(0.3, l.len() * 16 / 12), 0.75, 0, 0);
        }
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body); m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm); m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
    }
}
