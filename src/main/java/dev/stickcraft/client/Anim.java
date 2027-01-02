package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.item.ChanceStaff;
import dev.stickcraft.item.ModeItem;
import dev.stickcraft.item.NoteBlaster;
import dev.stickcraft.item.Staffs;
import dev.stickcraft.item.Stylus;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/** Watches an entity and tells its skeleton what's going on. */
final class Anim {
    static final Map<Integer, Anim> ALL = new HashMap<>();
    static Anim of(Entity e) { return ALL.computeIfAbsent(e.getId(), k -> new Anim()); }

    final StickRig rig = new StickRig();
    final StickRig.In in = new StickRig.In();
    private long last;
    private double now, moveAt = -99, castAt = -99, emoteAt, hitAt = -99, swingEnd = -99;
    private StickRig.Move move = StickRig.Move.NONE;
    private int emote = -1, combo = -1; private float lastSwing;
    private final Map<Long, Double> ground = new HashMap<>(); private long groundTime = -1;
    float yaw;

    void start(int what, int arg) {
        if (what == Net.MOVE || what == Net.WALL) { StickRig.Move m = StickRig.Move.values()[Math.floorMod(arg, StickRig.Move.values().length)]; if (m != move || what == Net.MOVE) in.moveTime = 0; move = m; moveAt = now; emote = -1; }
        if (what == Net.EMOTE) { emote = arg; emoteAt = now; }
        if (what == Net.CAST) { castAt = now; hitAt = now; }
    }
    boolean fighting() { return now - hitAt < 3; }
    boolean emoting() { return emote >= 0; }

    private double keep(StickRig.Move m) { return switch (m) { case FLIP -> 0.5; case DASH -> 0.28; case SLIDE -> 0.6; case POUND -> 3; case WALL_LEFT, WALL_RIGHT, CLING -> 0.35; default -> 0; }; }

    void update(LivingEntity e, StickProfile p, float pt) {
        long t = System.nanoTime();
        double dt = last == 0 ? 0.016 : Math.min(0.1, (t - last) / 1e9);
        last = t;
        if (Minecraft.getInstance().isPaused()) return;
        now += dt;
        yaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        if (e.getPose() == Pose.SLEEPING && e.getBedOrientation() != null) yaw = e.getBedOrientation().getOpposite().toYRot();
        double a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a), sc = e.getScale() * p.tall / 100.0;
        Vec3 v = new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo).scale(20 / sc);
        if (v.lengthSqr() > 120 * 120 || e.isPassenger()) v = Vec3.ZERO;
        in.time = now + e.getId() * 0.37; in.forward = v.x * fx + v.z * fz; in.side = v.x * fz - v.z * fx; in.vy = v.y;
        boolean fly = e instanceof Player q && q.getAbilities().flying;
        in.ground = e.onGround() || e.isPassenger() || e.isInWater() && !e.isSwimming() || fly && Math.abs(v.y) < 1;
        in.fly = fly ? Staffs.flight(e.getMainHandItem(), v.horizontalDistance()) : 0; if (in.fly > 0) in.ground = true;
        in.headYaw = -Math.toRadians(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - yaw));
        in.headPitch = Math.toRadians(Mth.lerp(pt, e.xRotO, e.getXRot()));
        in.crouch = e.isCrouching();

        // moves that were announced, then what can be seen
        boolean on = now - moveAt < keep(move);
        if (move == StickRig.Move.POUND && e.onGround() && now - moveAt > 0.15) on = false;
        in.moveTime = now - moveAt;
        if (!on) move = StickRig.Move.NONE;
        in.move = on ? move : e.getPose() == Pose.SLEEPING ? StickRig.Move.SLEEP : e.isPassenger() ? StickRig.Move.RIDE : e.isFallFlying() || e.isAutoSpinAttack() ? StickRig.Move.DASH : e.isVisuallySwimming() && e.isInWater() ? StickRig.Move.SWIM : e.isVisuallyCrawling() ? StickRig.Move.CRAWL : e.onClimbable() && !e.onGround() ? StickRig.Move.CLIMB : StickRig.Move.NONE;

        // swinging: one after another is a combo, without a break it's digging
        float s = e.getAttackAnim(pt);
        ItemStack main = e.getMainHandItem();
        boolean weapon = !main.isEmpty() && !(main.getItem() instanceof net.minecraft.world.item.BlockItem);
        boolean mining = e == Minecraft.getInstance().player && Minecraft.getInstance().options.keyAttack.isDown() && Minecraft.getInstance().hitResult != null && Minecraft.getInstance().hitResult.getType() == HitResult.Type.BLOCK;
        if (s > 0 && s < lastSwing - 0.01f || s > 0 && lastSwing == 0) {
            if (mining || now - swingEnd < 0.03 && !(e instanceof Mob)) combo = weapon ? 2 : (combo + 1) % 2; else { combo = now - swingEnd < 1 ? (combo + 1) % 4 : 0; hitAt = now; }
        }
        if (s > 0) swingEnd = now;
        lastSwing = s;
        in.attack = s > 0 ? combo : -1; in.attackT = s; in.weapon = weapon;
        in.leftHanded = e.getMainArm() == HumanoidArm.LEFT;
        in.holdRight = !(in.leftHanded ? e.getOffhandItem() : main).isEmpty(); in.holdLeft = !(in.leftHanded ? main : e.getOffhandItem()).isEmpty();

        in.use = StickRig.Use.NONE; in.useT = 0;
        if (now - castAt < 0.55) in.use = e instanceof dev.stickcraft.entity.Tyrant ? StickRig.Use.RAISE : StickRig.Use.POINT;
        else if (e.isUsingItem()) {
            UseAnim u = e.getUseItem().getUseAnimation();
            in.useT = Math.min(1, e.getTicksUsingItem() / 18.0);
            in.use = switch (u) { case BOW, CROSSBOW -> StickRig.Use.BOW; case EAT, DRINK -> StickRig.Use.EAT; case BLOCK -> StickRig.Use.BLOCK; case SPEAR -> StickRig.Use.RAISE; default -> StickRig.Use.POINT; };
        } else if (main.getItem() instanceof Stylus || main.getItem() instanceof NoteBlaster) in.use = StickRig.Use.POINT;
        else if (main.is(net.minecraft.world.item.Items.CROSSBOW) && net.minecraft.world.item.CrossbowItem.isCharged(main)) in.use = StickRig.Use.BOW;

        if (e instanceof Player && e.isVehicle()) { in.use = StickRig.Use.CARRY; in.holdRight = in.holdLeft = false; }
        if (emote >= 0 && (Math.hypot(in.forward, in.side) > 0.6 && !(e instanceof Mob) || !e.onGround() && emote != 6 && emote != 5 && emote != 11 && emote != 18 || emote == 6 && now - emoteAt > 0.7 || s > 0 || e instanceof Mob && emote != 2 && now - emoteAt > 2.5)) emote = -1;
        in.emote = emote; in.emoteT = now - emoteAt;
        in.hurt = e.hurtTime / 10.0; in.dead = e.deathTime > 0 ? (e.deathTime + pt) / 20.0 : 0;
        if (in.hurt > 0.5) hitAt = now;
        boolean tool = main.getItem() instanceof ModeItem || main.getItem() instanceof ChanceStaff;
        in.fight = (fighting() || e instanceof Mob m && m.isAggressive()) && !tool;
        in.tired = e.getHealth() < e.getMaxHealth() * 0.3;
        in.floor = e.onGround() && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position()) < 900 ? (x, z) -> floor(e, x * sc, z * sc, fx, fz, pt) / sc : null;
        boolean other = false;
        if (e instanceof net.minecraft.client.player.AbstractClientPlayer q && emote < 0) { var o = Theirs.pose(q, pt, yaw); if (o == null || !o.soft) softFor = 0; else if ((softFor += dt) < 0.15) o = null; if (o != null) { other = true; rig.other = o; if (o.body) in.attack = -1; } }
        rig.follow = Mth.clamp(rig.follow + (other ? dt : -dt) * 9, 0, 1);
        rig.update(p, in, dt);
        if (FILM != null && e == Minecraft.getInstance().player) FILM.printf(java.util.Locale.ROOT, "%.4f %.4f %.3f %.4f %.4f %.4f %.3f %.1f%n", now, dt, rig.follow, rig.foot[0].z, rig.foot[1].z, rig.hip.y, in.forward, yaw);
    }
    /** For the test machines: where the feet are, every frame. */
    private static final java.io.PrintStream FILM = film();
    private static java.io.PrintStream film() { String f = System.getProperty("stickcraft.film"); try { return f == null ? null : new java.io.PrintStream(new java.io.FileOutputStream(f), true); } catch (java.io.IOException e) { return null; } }

    private double softFor;

    private double floor(LivingEntity e, double x, double z, double fx, double fz, float pt) {
        if (e.level().getGameTime() != groundTime) { groundTime = e.level().getGameTime(); ground.clear(); }
        double wx = Mth.lerp(pt, e.xo, e.getX()) + x * fz + z * fx, wz = Mth.lerp(pt, e.zo, e.getZ()) - x * fx + z * fz, y = e.getY();
        long key = (long) Math.floor(wx * 8) << 32 ^ (long) Math.floor(wz * 8) & 0xFFFFFFFFL;
        return ground.computeIfAbsent(key, k -> {
            double best = -2;
            for (int b = Mth.floor(y + 1.2); b >= Mth.floor(y - 1.3); b--) {
                BlockPos at = BlockPos.containing(wx, b, wz);
                VoxelShape s = e.level().getBlockState(at).getCollisionShape(e.level(), at);
                if (s.isEmpty()) continue;
                for (AABB q : s.toAabbs()) if (wx - at.getX() >= q.minX && wx - at.getX() <= q.maxX && wz - at.getZ() >= q.minZ && wz - at.getZ() <= q.maxZ && at.getY() + q.maxY - y < 1.3) best = Math.max(best, at.getY() + q.maxY - y);
                if (best > -2) break;
            }
            return best;
        });
    }
}
