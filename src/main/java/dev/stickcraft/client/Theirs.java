package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stickcraft.StickCraft;
import dev.stickcraft.rig.StickRig;
import dev.stickcraft.rig.V3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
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
 * Moves that other mods make a player do (Better Combat, Emotecraft, spells: whatever is built on Player Animator; and Epic Fight, which has bones of its own). They bend the game's own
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

    // ---- Epic Fight

    private static Method efPatch, efMode, efAnimator, efPose, efArmature, efJoint, efBound, efApply; private static Class<?> efPlayer;
    static {
        try {
            efPlayer = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch"); efPatch = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class);
            efMode = efPlayer.getMethod("isEpicFightMode"); efAnimator = efPlayer.getMethod("getAnimator"); efArmature = efPlayer.getMethod("getArmature"); efPose = Class.forName("yesman.epicfight.api.animation.Animator").getMethod("getPose", float.class);
            Class<?> a = Class.forName("yesman.epicfight.api.model.Armature"), j = Class.forName("yesman.epicfight.api.animation.Joint"), m = Class.forName("yesman.epicfight.api.utils.math.OpenMatrix4f"); efJoint = a.getMethod("searchJointByName", String.class); efBound = a.getMethod("getBoundTransformFor", efPose.getReturnType(), j); efApply = m.getMethod("transform", m, net.minecraft.world.phys.Vec3.class);
        } catch (ReflectiveOperationException | LinkageError e) { if (efPlayer != null) StickCraft.LOG.warn("This Epic Fight isn't one StickCraft knows", e); efPlayer = null; }
    }
    static boolean epic(LivingEntity p) { try { if (efPlayer == null) return false; Object o = efPatch.invoke(null, p, efPlayer); return o != null && (boolean) efMode.invoke(o); } catch (ReflectiveOperationException | RuntimeException e) { efPlayer = null; return false; } }
    /** Its figures look the other way. */
    private static V3 j(Object m, double x, double y, double z) throws ReflectiveOperationException { var v = (net.minecraft.world.phys.Vec3) efApply.invoke(null, m, new net.minecraft.world.phys.Vec3(x, y, z)); return new V3(-v.x, v.y, -v.z).mul(0.9375); }
    private static StickRig.Pose epicPose(AbstractClientPlayer p, float pt) {
        try {
            Object patch = efPatch.invoke(null, p, efPlayer), a = efArmature.invoke(patch), pose = efPose.invoke(efAnimator.invoke(patch), pt); String[] side = {"_L", "_R"};
            java.util.function.Function<String, Object> of = n -> { try { return efBound.invoke(a, pose, efJoint.invoke(a, n)); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } };
            Object head = of.apply("Head"); Object[] arm = {of.apply("Arm_L"), of.apply("Arm_R")}, tool = {of.apply("Tool_L"), of.apply("Tool_R")}, thigh = {of.apply("Thigh_L"), of.apply("Thigh_R")}, shin = {of.apply("Leg_L"), of.apply("Leg_R")};
            StickRig.Pose o = new StickRig.Pose(); o.legs = true; o.tool = new V3[2][]; V3 zero = j(head, 0, 0, 0); o.neck = zero; o.hip = j(thigh[0], 0, 0, 0).lerp(j(thigh[1], 0, 0, 0), 0.5); o.left = j(arm[0], 0, 0, 0).sub(j(arm[1], 0, 0, 0)).norm();
            V3 fwd = o.left.cross(o.neck.sub(o.hip)).norm(); o.up = j(head, 0, 1, 0).sub(zero).norm(); if (o.up.dot(o.neck.sub(o.hip)) < 0) o.up = o.up.mul(-1); o.face = j(head, 0, 0, 1).sub(zero).norm(); if (o.face.dot(fwd) < 0) o.face = o.face.mul(-1);
            for (int i = 0; i < 2; i++) {
                V3 t = j(tool[i], 0, 0, 0), k = j(shin[i], 0, 0, 0), h = j(thigh[i], 0, 0, 0); o.hand[i] = t.sub(j(arm[i], 0, 0, 0).lerp(j(arm[1 - i], 0, 0, 0), 0.35)); o.tool[i] = new V3[]{j(tool[i], 1, 0, 0).sub(t).norm(), j(tool[i], 0, 1, 0).sub(t).norm(), j(tool[i], 0, 0, 1).sub(t).norm()}; o.grip[i] = o.tool[i][2];
                V3 bone = j(shin[i], 0, 1, 0).sub(k).norm(); if (bone.dot(k.sub(h)) < 0 && bone.y > 0) bone = bone.mul(-1); o.foot[i] = k.add(bone.mul(0.37)).sub(h);
            }
            return o;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { StickCraft.LOG.warn("Epic Fight's moves don't work on a stick figure", e); efPlayer = null; return null; }
    }

    // ---- things that Flywheel draws (Create's wheels and shafts): they have to be told who is in front of the cut

    private static Method flyGet, flyBlocks, flyAdd, flyRemove;
    static { try { Class<?> c = Class.forName("dev.engine_room.flywheel.api.visualization.VisualizationManager"), v = Class.forName("dev.engine_room.flywheel.api.visualization.VisualManager"); flyGet = c.getMethod("get", net.minecraft.world.level.LevelAccessor.class); flyBlocks = c.getMethod("blockEntities"); flyAdd = v.getMethod("queueAdd", Object.class); flyRemove = v.getMethod("queueRemove", Object.class); } catch (ReflectiveOperationException | LinkageError e) { flyGet = null; } }
    /** The cut moved: along that way (1 or -1 in x or z), everything between the two lanes comes or goes. */
    static void moved(net.minecraft.client.multiplayer.ClientLevel l, int px, int pz, int d, int fx, int fz, int from, int to) {
        if (flyGet == null) return;
        try {
            Object m = flyGet.invoke(null, l); if (m == null) return; Object b = flyBlocks.invoke(m);
            for (int cx = px - d; cx <= px + d; cx++) for (int cz = pz - d; cz <= pz + d; cz++) {
                var c = l.getChunkSource().getChunk(cx, cz, false); if (c == null) continue;
                for (var e : c.getBlockEntities().values()) { int at = e.getBlockPos().getX() * fx + e.getBlockPos().getZ() * fz; if (at >= Math.min(from, to) && at < Math.max(from, to)) (to > from ? flyRemove : flyAdd).invoke(b, e); }
            }
        } catch (ReflectiveOperationException | RuntimeException e) { flyGet = null; }
    }
    /** How the player being drawn holds things, left and right, after everybody had a say; null when nobody was asked. */
    static HumanoidModel.ArmPose[] holds;
    /** Others that take over how a player looks (morphs and the like) get their turn first. Not Epic Fight: its moves are ours already. */
    static boolean asks() { return efPlayer == null; }

    // ---- somebody who's a wolf now: Woodwalkers, Remorphed, Identity

    private static Method shape;
    static {
        for (String[] n : new String[][]{{"dev.tocraft.walkers.api.PlayerShape", "getCurrentShape"}, {"tocraft.walkers.api.PlayerShape", "getCurrentShape"}, {"draylar.identity.api.PlayerIdentity", "getIdentity"}})
            try { shape = Class.forName(n[0]).getMethod(n[1], net.minecraft.world.entity.player.Player.class); break; } catch (ReflectiveOperationException | LinkageError e) { /* not there */ }
    }
    /** Then that mod draws them. */
    static boolean shaped(AbstractClientPlayer p) { try { return shape != null && shape.invoke(null, p) != null; } catch (ReflectiveOperationException | RuntimeException e) { shape = null; return false; } }

    // ---- shaders

    private static Method shading; private static Object iris;
    static { try { Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi"); iris = c.getMethod("getInstance").invoke(null); shading = c.getMethod("isShaderPackInUse"); } catch (ReflectiveOperationException | LinkageError e) { shading = null; } }
    /** Then light and shadow are somebody else's job, and they need to know how round things are. */
    static boolean shaders() { try { return shading != null && (boolean) shading.invoke(iris); } catch (ReflectiveOperationException e) { shading = null; return false; } }

    // ---- Player Animation Library, the younger relative of Player Animator

    private static Class<?> palPlayer; private static Method palGet, palActive, palBone; private static java.lang.reflect.Constructor<?> palNew; private static final Method[] palAt = new Method[6];
    static {
        try {
            palPlayer = Class.forName("com.zigythebird.playeranim.accessors.IAnimatedPlayer"); palGet = palPlayer.getMethod("playerAnimLib$getAnimManager"); palActive = palGet.getReturnType().getMethod("isActive");
            Class<?> b = Class.forName("com.zigythebird.playeranimcore.bones.PlayerAnimBone"); palNew = b.getConstructor(String.class); palBone = palGet.getReturnType().getMethod("get3DTransform", b); String[] n = {"getPosX", "getPosY", "getPosZ", "getRotX", "getRotY", "getRotZ"}; for (int i = 0; i < 6; i++) palAt[i] = b.getMethod(n[i]);
        } catch (ReflectiveOperationException | LinkageError e) { if (palActive == null) palPlayer = null; else palBone = null; }
    }
    private static boolean pal(LivingEntity p) { try { if (palPlayer == null || !palPlayer.isInstance(p)) return false; Object m = palGet.invoke(p); return m != null && (boolean) palActive.invoke(m); } catch (ReflectiveOperationException | RuntimeException e) { palPlayer = null; return false; } }
    private static boolean palItem(LivingEntity p, boolean left, PoseStack ps) {
        if (!pal(p)) return false; if (palBone == null) return true;
        try {
            Object b = palNew.newInstance(left ? "left_item" : "right_item"); palBone.invoke(palGet.invoke(p), b); float[] v = new float[6]; for (int i = 0; i < 6; i++) v[i] = ((Number) palAt[i].invoke(b)).floatValue();
            ps.translate(-v[0] / 16, -v[2] / 16, v[1] / 16); ps.mulPose(Axis.ZP.rotation(-v[4])); ps.mulPose(Axis.YP.rotation(-v[5])); ps.mulPose(Axis.XP.rotation(-v[3]));
        } catch (ReflectiveOperationException | RuntimeException e) { palBone = null; }
        return true;
    }

    static boolean moving(LivingEntity p) { return pal(p) || old(p); }
    private static boolean old(LivingEntity p) { try { return animated != null && animated.isInstance(p) && (boolean) active.invoke(get.invoke(p)); } catch (ReflectiveOperationException e) { animated = null; return false; } }
    /** In the view through your own eyes, a mod wants your arms drawn the way others see them. */
    static boolean armsOnly() { try { return pass != null && (boolean) pass.invoke(null); } catch (ReflectiveOperationException e) { return false; } }

    private static V3 v(Matrix4f m, double x, double y, double z) { Vector3f o = m.transformPosition(new Vector3f((float) x / 16, (float) y / 16, (float) z / 16)); return new V3(o.x, o.y, o.z); }
    private static V3 d(Matrix4f m, double x, double y, double z) { Vector3f o = m.transformDirection(new Vector3f((float) x, (float) y, (float) z)); return new V3(o.x, o.y, o.z).norm(); }
    private static Matrix4f of(PoseStack ps, ModelPart p) { ps.pushPose(); p.translateAndRotate(ps); Matrix4f m = new Matrix4f(ps.last().pose()); ps.popPose(); return m; }

    /** Where that mod has them now, in the skeleton's space. Null if it can't be told. */
    // ---- who decides: StickCraft's own moves, unless another mod really does something (an attack, a spell, a roll, an emote, a gun)

    private static java.lang.reflect.Field neaConfig, neaSmooth;
    static { try { neaConfig = Class.forName("dev.tr7zw.notenoughanimations.versionless.NEABaseMod").getField("config"); neaSmooth = neaConfig.getType().getField("enableAnimationSmoothing"); } catch (ReflectiveOperationException | LinkageError e) { neaSmooth = null; } }
    /** Not Enough Animations lets arms and legs lag behind, which looks like a move and isn't one. Returns how it was. */
    private static boolean smooth(boolean on) { if (neaSmooth == null) return false; try { Object c = neaConfig.get(null); if (c == null) return false; boolean was = neaSmooth.getBoolean(c); neaSmooth.setBoolean(c, on); return was; } catch (ReflectiveOperationException e) { neaSmooth = null; return false; } }

    private static java.lang.reflect.Field layers; private static Method right, layerActive; private static java.util.List<java.lang.reflect.Field> idles; private static java.lang.reflect.Field idleBase, attack, attackBase;
    private static boolean attacks(AbstractClientPlayer p) { try { return attack != null && (boolean) layerActive.invoke(attackBase.get(attack.get(p))); } catch (ReflectiveOperationException | RuntimeException e) { return false; } }
    /** Is the only thing that's going on a way of standing there with a weapon (Better Combat)? */
    private static boolean onlyIdle(AbstractClientPlayer p) {
        if (!old(p) || pal(p)) return false;
        try {
            Object stack = get.invoke(p);
            if (idles == null) {
                idles = new java.util.ArrayList<>(); Class<?> a = Class.forName("dev.kosmx.playerAnim.api.layered.AnimationStack"); layers = a.getDeclaredField("layers"); layers.setAccessible(true);
                right = Class.forName("dev.kosmx.playerAnim.core.util.Pair").getMethod("getRight"); layerActive = Class.forName("dev.kosmx.playerAnim.api.layered.IAnimation").getMethod("isActive");
                for (var f : AbstractClientPlayer.class.getDeclaredFields()) if (f.getType().getSimpleName().equals("PoseSubStack")) { f.setAccessible(true); idles.add(f); idleBase = f.getType().getField("base"); } else if (f.getType().getSimpleName().equals("AttackAnimationSubStack")) { f.setAccessible(true); attackBase = f.getType().getField("base"); attack = f; }
            }
            if (idles.isEmpty()) return false;
            java.util.Set<Object> idle = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()); for (var f : idles) { Object o = f.get(p); if (o != null) idle.add(idleBase.get(o)); }
            for (Object l : (java.util.List<?>) layers.get(field(stack))) { Object a = right.invoke(l); if (!idle.contains(a) && (boolean) layerActive.invoke(a)) return false; }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) { StickCraft.LOG.warn("Can't tell Better Combat's stances from its attacks", e); idles = java.util.List.of(); return false; }
    }
    /** What holds the layers: the stack itself, or the thing around it. */
    private static Object field(Object o) throws ReflectiveOperationException {
        if (layers.getDeclaringClass().isInstance(o)) return o;
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) for (var f : c.getDeclaredFields()) if (layers.getDeclaringClass().isAssignableFrom(f.getType()) || f.getType().getSimpleName().equals("IAnimation")) { f.setAccessible(true); Object v = f.get(o); if (layers.getDeclaringClass().isInstance(v)) return v; }
        throw new NoSuchFieldException("layers of " + o.getClass());
    }

    private static Method carryData, carrying;
    static { try { carryData = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager").getMethod("getCarryData", net.minecraft.world.entity.player.Player.class); carrying = carryData.getReturnType().getMethod("isCarrying"); } catch (ReflectiveOperationException | LinkageError e) { carrying = null; } }
    private static boolean carries(AbstractClientPlayer p) { try { return carrying != null && (boolean) carrying.invoke(carryData.invoke(null, p)); } catch (ReflectiveOperationException | RuntimeException e) { carrying = null; return false; } }
    private static boolean special(AbstractClientPlayer p) { for (var h : net.minecraft.world.InteractionHand.values()) { var s = p.getItemInHand(h); if (!s.isEmpty() && !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("minecraft")) return true; } return false; }

    static StickRig.Pose pose(AbstractClientPlayer p, float pt, float yaw) {
        var who = dev.stickcraft.Config.OTHER_MOVES.get(); if (who == dev.stickcraft.Config.Moves.OURS) return null;
        boolean was = smooth(false); try { return pose(p, pt, yaw, who == dev.stickcraft.Config.Moves.THEIRS); } finally { if (was) smooth(true); }
    }
    private static StickRig.Pose pose(AbstractClientPlayer p, float pt, float yaw, boolean every) {
        if (epic(p)) return epicPose(p, pt);
        boolean theirs = moving(p);
        if (theirs && !every && onlyIdle(p)) return null;
        boolean special = every || special(p), carries = !theirs && carries(p);
        if (!theirs && (p.isSleeping() || p.deathTime > 0 || p.isFallFlying() || p.isAutoSpinAttack() || p.getSwimAmount(pt) > 0 || p.isInvisible() || p.isCrouching() && p.isInWater())) return null;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return null;
        PlayerModel<AbstractClientPlayer> m = pr.getModel();
        try {
            Extras.reset(m); pr.setModelProperties(p); if (holds != null) { m.leftArmPose = holds[0]; m.rightArmPose = holds[1]; }
            float walk = Math.min(1, p.walkAnimation.speed(pt)), at = p.walkAnimation.position(pt), bob = p.tickCount + pt, pitch = Mth.lerp(pt, p.xRotO, p.getXRot()), head = Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - yaw);
            if (pal(p)) pr.setupRotations(p, new PoseStack(), bob, yaw, pt, 1); // its animations move on there
            m.attackTime = p.getAttackAnim(pt); m.riding = p.isPassenger(); m.young = false;
            m.prepareMobModel(p, at, walk, pt); m.setupAnim(p, at, walk, bob, head, pitch);
            PoseStack ps = new PoseStack(); ps.mulPose(Axis.YP.rotationDegrees(yaw)); pr.setupRotations(p, ps, bob, yaw, pt, 1); ps.scale(-0.9375f, -0.9375f, 0.9375f); ps.translate(0, -1.501f, 0);
            Matrix4f all = ps.last().pose(), body = of(ps, m.body), h = of(ps, m.head), ra = of(ps, m.rightArm), la = of(ps, m.leftArm), rl = of(ps, m.rightLeg), ll = of(ps, m.leftLeg);
            StickRig.Pose o = new StickRig.Pose();
            o.neck = v(body, 0, 0, 0); o.left = d(body, 1, 0, 0); o.up = d(h, 0, -1, 0); o.face = d(h, 0, 0, -1);
            V3 hl = v(ll, 0, 0, 0), hr = v(rl, 0, 0, 0); o.hip = hl.lerp(hr, 0.5);
            o.hand[0] = v(la, 1, 10, 0).sub(v(body, 1.5, 2, 0)); o.hand[1] = v(ra, -1, 10, 0).sub(v(body, -1.5, 2, 0)); o.aim[0] = d(la, 0, 1, 0); o.aim[1] = d(ra, 0, 1, 0); o.grip[0] = d(la, 0, 0, 1); o.grip[1] = d(ra, 0, 0, 1); // 1.5, not 5: a player's shoulders are wide, ours aren't
            o.foot[0] = v(ll, 0, 12, 0).sub(hl); o.foot[1] = v(rl, 0, 12, 0).sub(hr);
            // the legs only count if they do something else than walk
            double swing = Mth.cos(at * 0.6662f) * 1.4f * walk; Vector3f up = all.transformDirection(new Vector3f(0, -1, 0)).normalize();
            boolean sit = p.isPassenger(); double lr = sit ? -1.414 : swing, ll0 = sit ? -1.414 : -swing, lim = theirs ? 0.12 : 0.3;
            o.legs = Math.abs(m.rightLeg.xRot - lr) > lim || Math.abs(m.leftLeg.xRot - ll0) > lim || Math.abs(m.rightLeg.zRot) > lim || Math.abs(m.leftLeg.zRot) > lim || Math.abs(m.leftLeg.z) > 4.5 || up.y < 0.97 || Math.abs(v(all, 0, 24, 0).y) > (theirs ? 0.06 : 0.15);
            if (theirs) {
                // aiming, casting, playing a lute: that's for the arms. Attacks, rolls and emotes are for all of you
                if (!every && special && !p.swinging && p.getAttackAnim(pt) <= 0 && !attacks(p) && up.y > 0.85 && Math.abs(v(all, 0, 24, 0).y) < 0.25) o.legs = o.body = false;
                return o;
            }
            // no mod that says so itself: but is this still how the game would hold it?
            if (!every) o.legs = false; // walking, running, jumping, sitting: nobody does that for us
            o.soft = !every; o.body = o.legs; boolean any = o.legs;
            for (int i = 0; i < 2; i++) {
                var hold = i == 0 ? m.leftArmPose : m.rightArmPose; ModelPart part = i == 0 ? m.leftArm : m.rightArm; double s = i == 0 ? -1 : 1;
                if (carries) o.arm[i] = true;
                else if (hold.ordinal() > 9 || hold.ordinal() > 1 && hold != usual(p, i == 0)) o.arm[i] = true; // a way of holding that the game doesn't have, or wouldn't use now
                else if (hold.ordinal() > 1 || p.isUsingItem() || m.attackTime > 0) o.arm[i] = o.legs;
                else {
                    double x = Math.cos(at * 0.6662 + (i == 0 ? 0 : Math.PI)) * walk - (sit ? Math.PI / 5 : 0); if (hold.ordinal() == 1) x = x * 0.5 - Math.PI / 10; if (p.isCrouching()) x += 0.4;
                    Vector3f usual = new Vector3f(0, 1, 0).rotate(new org.joml.Quaternionf().rotationZYX((float) (s * (Math.cos(bob * 0.09) * 0.05 + 0.05)), 0, (float) (x + s * Math.sin(bob * 0.067) * 0.05))), is = new Vector3f(0, 1, 0).rotate(new org.joml.Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
                    o.arm[i] = every ? o.legs || usual.dot(is) < 0.86 : special && usual.dot(is) < 0.75 && is.y < 0.62; // raised, not just swinging
                }
                any |= o.arm[i];
            }
            return any ? o : null;
        } catch (RuntimeException | LinkageError e) { StickCraft.LOG.warn("Another mod's moves don't work on a stick figure", e); animated = null; return null; }
        finally { Extras.reset(m); }
    }

    /** How the game itself would hold what's in this hand, apart from empty and just holding it. */
    private static HumanoidModel.ArmPose usual(AbstractClientPlayer p, boolean left) {
        var hand = (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) == left ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND;
        var s = p.getItemInHand(hand);
        if (p.isUsingItem() && p.getUsedItemHand() == hand) return switch (s.getUseAnimation()) {
            case BLOCK -> HumanoidModel.ArmPose.BLOCK; case BOW -> HumanoidModel.ArmPose.BOW_AND_ARROW; case SPEAR -> HumanoidModel.ArmPose.THROW_SPEAR; case CROSSBOW -> HumanoidModel.ArmPose.CROSSBOW_CHARGE;
            case SPYGLASS -> HumanoidModel.ArmPose.SPYGLASS; case TOOT_HORN -> HumanoidModel.ArmPose.TOOT_HORN; case BRUSH -> HumanoidModel.ArmPose.BRUSH; default -> HumanoidModel.ArmPose.ITEM; };
        return s.getItem() instanceof net.minecraft.world.item.CrossbowItem && net.minecraft.world.item.CrossbowItem.isCharged(s) ? HumanoidModel.ArmPose.CROSSBOW_HOLD : HumanoidModel.ArmPose.ITEM;
    }

    /** Some moves turn what you hold, too. */
    static void item(LivingEntity p, boolean left, PoseStack ps) {
        if (palItem(p, left, ps) || transform == null || !old(p)) return;
        try {
            Object a = get.invoke(p), at = transform.invoke(a, left ? "leftItem" : "rightItem", kinds[0], zero), r = transform.invoke(a, left ? "leftItem" : "rightItem", kinds[1], zero);
            ps.translate((float) gx.invoke(at) / 16, (float) gy.invoke(at) / 16, (float) gz.invoke(at) / 16);
            ps.mulPose(Axis.ZP.rotation((float) gz.invoke(r))); ps.mulPose(Axis.YP.rotation((float) gy.invoke(r))); ps.mulPose(Axis.XP.rotation((float) gx.invoke(r)));
        } catch (ReflectiveOperationException | ClassCastException e) { transform = null; }
    }
}
