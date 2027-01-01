package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Your own parkour: flips, wall runs, wall jumps, slides, dashes and ground slams. */
final class Moves {
    private Moves() {}
    private static boolean wasJump, wasSneak, pounding;
    private static int air, jumps, dashWait, slide, run, jumpWait;

    private static void show(LocalPlayer p, int what, StickRig.Move m) { ClientNet.act(what, m.ordinal()); Anim.of(p).start(what, m.ordinal()); }

    static void tick(LocalPlayer p) {
        boolean jump = p.input.jumping, sneak = p.input.shiftKeyDown, jumped = jump && !wasJump, sneaked = sneak && !wasSneak;
        wasJump = jump; wasSneak = sneak;
        boolean dash = false; while (ClientEvents.DASH.consumeClick()) dash = true;
        dashWait--; jumpWait--;
        ClientNet.Seen s = ClientNet.of(p);
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof dev.stickcraft.item.InkLine) { air = 1; jumps = 1; return; }
        if (s == null || !s.look().moves || !dev.stickcraft.Config.is(dev.stickcraft.Config.PARKOUR) || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying || p.isSpectator() || p.isInWater() || p.isInLava() || p.onClimbable() || !p.isAlive()) { air = 0; pounding = false; return; }

        Vec3 v = p.getDeltaMovement(), look = Vec3.directionFromRotation(0, p.getYRot());
        if (p.onGround()) {
            if (pounding) { pounding = false; ClientNet.act(Net.SLAM, 0); }
            air = 0; jumps = 1; run = 0;
        } else air++;

        if (dash && dashWait <= 0) {
            dashWait = 22;
            Vec3 side = new Vec3(look.z, 0, -look.x), d = look.scale(p.input.forwardImpulse).add(side.scale(p.input.leftImpulse));
            d = d.lengthSqr() < 0.01 ? look : d.normalize();
            p.setDeltaMovement(d.x * 1.25, Math.max(0.16, v.y * 0.2), d.z * 1.25);
            show(p, Net.MOVE, StickRig.Move.DASH); p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.6f);
            return;
        }
        if (slide > 0) { slide--; if (p.onGround()) p.setDeltaMovement(v.x * 1.55, v.y, v.z * 1.55); if (jumped) slide = 0; }
        if (sneaked && p.onGround() && p.isSprinting() && slide == 0) {
            slide = 9; p.setDeltaMovement(look.x * 0.85, v.y, look.z * 0.85);
            show(p, Net.MOVE, StickRig.Move.SLIDE); p.playSound(SoundEvents.SAND_STEP, 0.7f, 0.8f);
        }
        if (p.onGround()) return;
        if (sneaked && air > 3 && !pounding && p.getXRot() > 40) { pounding = true; p.setDeltaMovement(0, -1.7, 0); show(p, Net.MOVE, StickRig.Move.POUND); return; }
        if (pounding) { p.setDeltaMovement(0, Math.min(v.y, -1.5), 0); return; }

        Direction wall = null;
        for (Direction d : Direction.Plane.HORIZONTAL) if (!p.level().noCollision(p, p.getBoundingBox().contract(0, 0.9, 0).move(d.getStepX() * 0.12, 0.2, d.getStepZ() * 0.12))) { if (wall == null || look.dot(Vec3.atLowerCornerOf(d.getNormal())) > look.dot(Vec3.atLowerCornerOf(wall.getNormal()))) wall = d; }
        if (wall != null && air > 2) {
            Vec3 n = Vec3.atLowerCornerOf(wall.getNormal());
            double facing = look.dot(n), speed = v.horizontalDistance();
            if (jumped && jumpWait <= 0) { // off the wall
                jumpWait = 4; Vec3 along = look.subtract(n.scale(facing)).scale(0.42);
                p.setDeltaMovement(along.x - n.x * 0.42, 0.58, along.z - n.z * 0.42); jumps = 1; run = 0;
                show(p, Net.MOVE, StickRig.Move.FLIP); p.playSound(SoundEvents.STONE_HIT, 0.8f, 1.1f); return;
            }
            if (Math.abs(facing) < 0.75 && p.input.forwardImpulse > 0 && (p.isSprinting() || speed > 0.2) && run < 36 && !sneak) { // along it
                run++;
                Vec3 along = look.subtract(n.scale(facing)).normalize().scale(Math.max(0.3, Math.min(0.42, speed + 0.03)));
                p.setDeltaMovement(along.x + n.x * 0.03, run < 9 ? Math.max(v.y, 0.1) : run < 24 ? 0.0 : -0.09, along.z + n.z * 0.03);
                boolean left = look.z * n.x - look.x * n.z > 0;
                if (run % 4 == 1) show(p, Net.WALL, left ? StickRig.Move.WALL_LEFT : StickRig.Move.WALL_RIGHT);
                if (run % 5 == 0) p.playSound(SoundEvents.STONE_STEP, 0.5f, 1.3f);
                return;
            }
            if (facing > 0.6 && p.input.forwardImpulse > 0 && v.y < -0.1) { // hanging on
                p.setDeltaMovement(v.x * 0.5, -0.1, v.z * 0.5);
                if (p.tickCount % 4 == 0) show(p, Net.WALL, StickRig.Move.CLING);
                return;
            }
        }
        // in creative a second jump starts flying, as always
        if (jumped && air > 2 && jumps > 0 && !p.getAbilities().mayfly) {
            jumps--; p.setDeltaMovement(v.x * 1.15 + look.x * p.input.forwardImpulse * 0.12, 0.52, v.z * 1.15 + look.z * p.input.forwardImpulse * 0.12);
            show(p, Net.MOVE, StickRig.Move.FLIP); p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.3f, 1.9f);
        }
    }
}
