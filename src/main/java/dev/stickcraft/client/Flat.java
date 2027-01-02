package dev.stickcraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.stickcraft.StickCraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The 2.5D view: you live in one lane of blocks, seen from the side. Whatever is nearer than that lane isn't drawn at all, and the rest of the
 * world is there behind it. A and D walk along, W and S step to the next lane, the mouse moves a crosshair. There is no other view: whoever plays,
 * plays like this. The world can be turned a quarter, so that every wall can be seen from the front.
 */
@EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT)
public final class Flat {
    private Flat() {}
    /** Which way is into the screen: north unless it was turned. Kept between games. */
    private static Direction into;
    // read while chunks are being built on other threads
    private static volatile boolean on;
    private static volatile int fx, fz, lane; // which way the camera looks, and how far along that your lane is

    private static double cx, cy, far = 15; // the crosshair, from -1 to 1 across the height
    private static int shift;
    private static Vec3 eye;

    public static boolean on() { return on; }
    /** What falls on the cut. Shader packs take anything less than full daylight for a cave. */
    public static int light() { return Theirs.shaders() ? 15 : 11; }
    public static int glow() { return Theirs.shaders() ? 8 : 0; }
    /** Nearer to the camera than your lane. */
    public static boolean hides(int x, int z) { int s = x * fx + z * fz; return on && s < lane && s > lane - 2048; } // some mods keep their ships' blocks at the far end of the world
    /** The same for what moves. But what stands a few steps in front of you and can see you is there: it could hit you. */
    public static boolean hides(Entity e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!on || p == null || e == p || e.getRootVehicle() == p.getRootVehicle()) return false;
        double back = e.getX() * fx + e.getZ() * fz + e.getBbWidth() / 2, near = mid() - 0.5;
        return back < near && (back < near - 7 || e.level() != p.level() || !p.hasLineOfSight(e));
    }

    // ---- out of the desktop: always from the side, and with blocks as big as the desktop's

    private static boolean force; private static double blocks; private static double push; private static long came;
    static void out(int side, double high, double wide) { force = true; blocks = high; push = side * high * wide * 0.46; came = System.nanoTime(); eye = null; cx = side * 0.3; cy = 0; if (on) stop(Minecraft.getInstance()); }
    static void in() { force = false; }

    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/stickcraft-view.txt"); }
    private static Direction into() {
        if (into == null) { into = Direction.NORTH; try { Direction d = Direction.byName(Files.readString(file()).trim()); if (d != null && d.getAxis().isHorizontal()) into = d; } catch (Exception e) { /* the first time */ } }
        return into;
    }
    /** A quarter turn: what was to the right is now behind. */
    static void turn() {
        Minecraft mc = Minecraft.getInstance(); if (!on || force || mc.player == null) return;
        into = into().getClockWise();
        try { Files.createDirectories(file().getParent()); Files.writeString(file(), into.getName()); } catch (Exception e) { StickCraft.LOG.warn("Couldn't keep your view", e); }
        start(mc, mc.player); eye = null;
        mc.player.displayClientMessage(Component.translatable("stickcraft.view.turned", Component.translatable("stickcraft.view." + into.getName())), true);
    }

    private static void start(Minecraft mc, LocalPlayer p) {
        Direction d = into();
        fx = d.getStepX(); fz = d.getStepZ(); lane = p.getBlockX() * fx + p.getBlockZ() * fz; if (!force) cx = 0.3; cy = 0; shift = 0;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        on = true; mc.levelRenderer.allChanged(); ClientNet.act(dev.stickcraft.Net.VIEW, fx != 0 ? 1 : 0); // mobs keep to lanes, too
    }
    private static void stop(Minecraft mc) { on = false; mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.level != null) mc.levelRenderer.allChanged(); }

    /** To the right on the screen. */
    static Vec3 right() { return new Vec3(-fz, 0, fx); }

    @SubscribeEvent(priority = EventPriority.HIGHEST) static void before(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        if (!on) start(mc, p);
        OtherViews.quiet(p.tickCount);
        if (mc.isPaused()) return;
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        Entity who = p.getControlledVehicle() != null ? p.getControlledVehicle() : p; int at = who.getBlockX() * fx + who.getBlockZ() * fz;
        if (at != lane && shift == 0 && Math.abs(deep(who.position()) - mid()) > 1.2) change(mc, at); // moved from outside: a teleport, a portal
        drive(mc, ride != null && ride == p.getControlledVehicle() && !plane(ride) && mc.screen == null && (mc.options.keyLeft.isDown() != mc.options.keyRight.isDown() || stick != 0));
        face(mc, p);
        if (mc.getCameraEntity() == p) mc.gameRenderer.pick(1); // what you're about to hit is what the crosshair says now
    }
    /** Left and right also mean go: for what other mods drive with W, it's held down meanwhile. Planes do that by themselves, and W is down for them. */
    private static void drive(Minecraft mc, boolean go) {
        if (go == driving) return; driving = go; var k = mc.options.keyUp.getKey();
        KeyMapping.set(k, go || k.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM && com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow().getWindow(), k.getValue()));
    }
    private static boolean driving;
    private static boolean plane(Entity e) { for (Class<?> c = e.getClass(); c != null; c = c.getSuperclass()) if (c.getSimpleName().equals("AirplaneEntity")) return true; return false; }
    /** Where the middle of a block is, counted along the camera's look. */
    private static double middle() { return fx + fz > 0 ? 0.5 : -0.5; }
    private static double mid() { return lane + middle(); }
    private static double deep(Vec3 v) { return v.x * fx + v.z * fz; }

    private static void change(Minecraft mc, int to) {
        int from = lane; lane = to;
        // what shows in the cut, and what was next to it, has to be drawn anew
        int d = mc.options.getEffectiveRenderDistance(), px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
        if (Math.abs(to - from) > 2) { mc.levelRenderer.allChanged(); return; }
        for (int l = Math.min(from, to) - 2; l <= Math.max(from, to) + 1; l++) {
            int s = (fx + fz > 0 ? l : -l) >> 4; if (l > Math.min(from, to) - 2 && ((fx + fz > 0 ? l - 1 : -(l - 1)) >> 4) == s) continue;
            for (int k = -d; k <= d; k++) for (int y = mc.level.getMinSection(); y < mc.level.getMaxSection(); y++) mc.levelRenderer.setSectionDirty(fx != 0 ? s : px + k, y, fx != 0 ? pz + k : s);
        }
        Theirs.moved(mc.level, px, pz, d, fx, fz, from, to);
    }

    /** Looks at what's under the crosshair: in your lane, on the wall behind it, or somebody close by. */
    private static void face(Minecraft mc, LocalPlayer p) {
        Vec3 at = aim(mc, p);
        if (at == null) return;
        boolean busy = mc.options.keyAttack.isDown() || mc.options.keyUse.isDown() || p.isUsingItem();
        Vec3 d = at.subtract(p.getEyePosition()); double side = d.dot(right()), in = deep(d);
        int walk = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0); if (walk == 0) walk = stick;
        float yaw, pitch;
        if (!busy && walk != 0 && mc.screen == null) { // where you go, and up or down with the crosshair if it's on that side
            Vec3 r = right().scale(walk); yaw = angle(r); pitch = walk * side < 0 ? 0 : (float) -Math.toDegrees(Math.atan2(d.y, Math.max(0.05, Math.abs(side))));
        } else {
            if (Math.abs(side) < 0.05 && Math.abs(in) < 0.05) side = 0.05; // straight up or down
            yaw = angle(right().scale(side).add(fx * in, 0, fz * in)); pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(side, in)));
        }
        p.setYRot(p.yRotO + Mth.wrapDegrees(yaw - p.yRotO)); p.setXRot(Mth.clamp(pitch, -90, 90)); p.yHeadRot = p.getYRot();
    }
    private static float angle(Vec3 v) { return (float) Math.toDegrees(Math.atan2(-v.x, v.z)); }

    private static Vec3 aim(Minecraft mc, LocalPlayer p) {
        if (eye == null) return null;
        double k = half;
        Vec3 f = Vec3.directionFromRotation(tilt(), yaw()), r = right(), u = r.cross(f);
        Vec3 ray = f.add(r.scale(cx * k)).add(u.scale(cy * k));
        double along = deep(ray), from = deep(eye), mid = mid();
        java.util.function.DoubleFunction<Vec3> at = s -> eye.add(ray.scale((s - from) / along));
        // blocks: what's in the lane, or else the front of what's right behind it
        Vec3 near = at.apply(mid - 0.499), back = at.apply(mid + 0.52), there = at.apply(mid);
        var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(near, back, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        boolean block = hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
        if (block) { there = hit.getLocation(); double off = mid - deep(there); if (hit.getBlockPos().getX() * fx + hit.getBlockPos().getZ() * fz == lane) there = there.add(fx * off, 0, fz * off); }
        // somebody there? also a few steps behind your lane or in front of it
        Vec3 a = at.apply(mid - 7.5), b = block ? hit.getLocation() : at.apply(mid + 3.5), best = null; double least = 1e9;
        for (Entity e : mc.level.getEntities(p, new AABB(a, b).inflate(1.5), q -> q.isPickable() && !q.isSpectator() && q.getRootVehicle() != p.getRootVehicle() && !hides(q))) {
            var c = e.getBoundingBox().inflate(e.getPickRadius() + 0.1).clip(a, b); if (c.isEmpty()) continue;
            double far = c.get().distanceToSqr(eye); if (far < least) { least = far; double off = deep(e.position()) - deep(c.get()); best = c.get().add(fx * off, 0, fz * off); }
        }
        if (best != null && Math.abs(deep(best) - mid) > 0.6 && mc.level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), best, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) best = null; // not through a wall
        return best != null ? best : there;
    }

    /** Things with a front show it to you: furnaces, chests, machines. Sneaking, they go sideways like everything else. */
    @SubscribeEvent(priority = EventPriority.LOWEST) static void using(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player;
        if (!on || !e.isUseItem() || e.isCanceled() || p == null || p.isShiftKeyDown() || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult h) || h.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return;
        if (!(p.getItemInHand(e.getHand()).getItem() instanceof net.minecraft.world.item.BlockItem i)) return;
        var b = i.getBlock(); var s = b.defaultBlockState();
        if (!(b instanceof net.minecraft.world.level.block.EntityBlock) || b instanceof net.minecraft.world.level.block.BedBlock || !s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) && !s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.ROTATION_16)) return;
        p.setYRot(p.yRotO + Mth.wrapDegrees(yaw() - p.yRotO)); p.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(p.getYRot(), p.getXRot(), p.onGround())); // the next tick looks at the crosshair again
    }
    /** Where your ears are. */
    public static Vec3 ears(Vec3 camera) { Entity e = Minecraft.getInstance().getCameraEntity(); return on && e != null ? e.getEyePosition() : camera; }
    private static final double FOV = 38;
    /** Half the height of the picture, one block away: as it's really drawn, whoever zooms. */
    private static double half = Math.tan(Math.toRadians(FOV / 2));
    @SubscribeEvent static void lens(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) { if (on && e.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY && e.getProjectionMatrix().m11() > 0.1f) half = 1 / e.getProjectionMatrix().m11(); }
    /** Some mods look through your eyes for a moment, to zoom for instance. Here they look from the side, too. */
    @SubscribeEvent(priority = EventPriority.LOWEST) static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) { var o = Minecraft.getInstance().options; if (on && o.getCameraType() != CameraType.THIRD_PERSON_BACK) o.setCameraType(CameraType.THIRD_PERSON_BACK); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hand(net.neoforged.neoforge.client.event.RenderHandEvent e) { if (on) e.setCanceled(true); }
    private static double asked;
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void fovFirst(ViewportEvent.ComputeFov e) { asked = e.getFOV(); }
    private static float tilt() { return dev.stickcraft.Config.VIEW_TILT.get(); }
    private static long seen;
    private static float yaw() { return (float) Math.toDegrees(Math.atan2(-fx, fz)); }
    /** Your lane's middle, in the world. */
    private static double center() { return lane * (double) (fx + fz) + 0.5; }

    @SubscribeEvent(priority = EventPriority.LOWEST) static void input(MovementInputUpdateEvent e) {
        if (!on || !(e.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return;
        var in = e.getInput(); Minecraft mc = Minecraft.getInstance();
        float walk = (in.right ? 1 : 0) - (in.left ? 1 : 0), slow = in.shiftKeyDown && p.isCrouching() ? (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SNEAKING_SPEED) : 1;
        boolean upNow = in.up && !wasUp, downNow = in.down && !wasDown; wasUp = in.up; wasDown = in.down; stick = mc.options.keyRight.isDown() || mc.options.keyLeft.isDown() ? 0 : (int) walk; // a controller has no keys to press
        Entity v = p.getControlledVehicle(); boolean own = v != null && !(v instanceof net.minecraft.world.entity.LivingEntity), boat = v instanceof net.minecraft.world.entity.vehicle.Boat;
        if (own && !(v instanceof net.minecraft.world.entity.vehicle.AbstractMinecart)) { // it goes where you point it: left is left and right is right
            if (walk != 0) heading = walk; else if (ride != v) heading = right().dot(Vec3.directionFromRotation(0, v.getYRot())) < 0 ? -1 : 1;
            ride = v; in.left = in.right = false; if (boat) { in.up = walk != 0; in.down = false; }
            if (!boat) { in.forwardImpulse = (in.up ? 1 : 0) - (in.down ? 1 : 0); in.leftImpulse = 0; if (walk != 0 && !in.up && !in.down) { in.up = true; in.forwardImpulse = 1; } return; } // W and S are its own: up and down, faster and slower
        } else ride = null;
        boolean w = mc.options.keyUp.consumeClick() | upNow && !boat, s = mc.options.keyDown.consumeClick() | downNow && !boat; // even the quickest tap
        while (mc.options.keyUp.consumeClick() || mc.options.keyDown.consumeClick()) { /* one step at a time */ }
        double a = Math.toRadians(p.getYRot()); Vec3 to = right().scale(walk); // to the side, wherever you look
        in.forwardImpulse = tidy(to.dot(new Vec3(-Math.sin(a), 0, Math.cos(a)))) * slow; in.leftImpulse = tidy(to.dot(new Vec3(Math.cos(a), 0, Math.sin(a)))) * slow;
        if (boat) { in.forwardImpulse = Math.abs(walk); in.leftImpulse = 0; }
        if (shift > 0) shift--;
        if ((w || s) && mc.screen == null && (v != null || !p.isPassenger())) { // the next lane, if there's room: up a block too
            Entity who = v == null ? p : v; int next = lane + (w ? 1 : -1); Vec3 by = new Vec3(fx, 0, fz).scale(w ? 1 : -1); AABB box = who.getBoundingBox().move(by).deflate(0.02);
            double up = p.isSpectator() || mc.level.noCollision(who, box) ? 0 : mc.level.noCollision(who, box.move(0, 1.01, 0)) ? 1.01 : -1;
            if (up >= 0) { if (up > 0) who.setPos(who.getX(), who.getY() + up, who.getZ()); shift = 8; change(mc, next); p.playSound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.15f, 1.8f); }
        }
    }
    private static float tidy(double v) { return Math.abs(v) < 0.02 ? 0 : (float) v; }
    private static Entity ride; private static double heading = 1; private static boolean wasUp, wasDown; private static int stick;

    @SubscribeEvent(priority = EventPriority.LOWEST) static void after(ClientTickEvent.Post e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!on || p == null || Minecraft.getInstance().isPaused()) return;
        Entity v = p.getControlledVehicle(), who = v == null ? p : v;
        if (v == null && p.isPassenger() || v instanceof net.minecraft.world.entity.vehicle.AbstractMinecart) return; // goes its own way, and the view goes along
        if (ride != null && ride == v) { float to = angle(right().scale(heading)); v.setYRot(v.getYRot() + Mth.clamp(Mth.wrapDegrees(to - v.getYRot()), -24, 24)); }
        // kept in the middle of the lane
        double is = fx != 0 ? who.getX() : who.getZ(), off = center() - is; Vec3 m = who.getDeltaMovement();
        double step = Mth.clamp(off * 0.6, -0.35, 0.35);
        who.setDeltaMovement(fx != 0 ? step : m.x, m.y, fx != 0 ? m.z : step);
    }

    /** True if the mouse was for the crosshair. */
    public static boolean mouse(Entity e, double dx, double dy) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || e != mc.player) return false;
        double wide = mc.getWindow().getWidth() / (double) mc.getWindow().getHeight();
        cx = Mth.clamp(cx + dx * 0.0028, -wide * 0.98, wide * 0.98); cy = Mth.clamp(cy - dy * 0.0028, -0.98, 0.98);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) static void angles(ViewportEvent.ComputeCameraAngles e) { if (on) { place(e.getCamera(), e.getCamera().getEntity(), (float) e.getPartialTick()); e.setYaw(yaw()); e.setPitch(tilt()); e.setRoll(0); } }
    public static void place(net.minecraft.client.Camera camera, Entity p, float pt) {
        if (!on || p == null) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 at = p.getPosition(pt), f = Vec3.directionFromRotation(tilt(), yaw()); long now = System.nanoTime(); double dt = Math.min(0.1, (now - seen) / 1e9); seen = now;
        double want = force ? Math.max(8, Math.min(40, blocks / 2 / Math.tan(Math.toRadians(FOV / 2)))) : dev.stickcraft.Config.VIEW_DISTANCE.get() + (mc.player != null ? (mc.player.getScale() - 1) * 7 : 0) + Math.min(6, p.getDeltaMovement().length() * 5) + Math.min(14, p.getRootVehicle() == p ? 0 : p.getRootVehicle().getBbWidth() * 1.6);
        if (!force && mc.player != null && mc.player.isScoping()) want *= 1.9; // a spyglass shows more of the world
        if (force && eye == null) far = want;
        far += (want - far) * (1 - Math.exp(-dt * 1.8));
        Vec3 to = new Vec3(at.x, at.y + 1.3 * (mc.player == null ? 1 : mc.player.getScale()), at.z).subtract(f.scale(far)).add(right().scale(cx * 1.2)).add(0, cy * 0.9, 0);
        double slow = force ? Math.min(11, 1.5 + (now - came) / 1e9 * 4) : 11; // glides in from the edge you came through
        eye = eye == null ? to.add(right().scale(force ? push : 0)) : eye.distanceToSqr(to) > 1600 ? to : eye.lerp(to, 1 - Math.exp(-dt * slow));
        camera.setPosition(eye);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void fov(ViewportEvent.ComputeFov e) { if (on && e.usedConfiguredFov()) e.setFOV(FOV * (asked > 1 ? Mth.clamp(e.getFOV() / asked, 0.02, 1.5) : 1)); } // zooming mods zoom

    @SubscribeEvent static void crosshair(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.options.hideGui || mc.screen != null) return;
        var g = e.getGuiGraphics(); double h = g.guiHeight() / 2.0;
        RenderSystem.enableBlend();
        g.blitSprite(ResourceLocation.withDefaultNamespace("hud/crosshair"), (int) (g.guiWidth() / 2.0 + cx * h) - 7, (int) (h - cy * h) - 7, 15, 15);
    }
    /** What other mods draw around the middle of the screen belongs around the crosshair. */
    private static boolean moved;
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void cross(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) {
        if (!on || !e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR)) return;
        double h = e.getGuiGraphics().guiHeight() / 2.0; e.getGuiGraphics().pose().pushPose(); e.getGuiGraphics().pose().translate(cx * h, -cy * h, 0); moved = true;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true) static void crossed(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) { if (moved) { moved = false; e.getGuiGraphics().pose().popPose(); e.setCanceled(true); } }

    @SubscribeEvent static void leave(ClientPlayerNetworkEvent.LoggingOut e) { if (on) stop(Minecraft.getInstance()); eye = null; }
}
