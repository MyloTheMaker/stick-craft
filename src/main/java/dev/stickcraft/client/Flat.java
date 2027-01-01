package dev.stickcraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.stickcraft.StickCraft;
import net.minecraft.client.CameraType;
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
 * world is there behind it. A and D walk along, W and S step to the next lane, the mouse moves a crosshair.
 */
@EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT)
public final class Flat {
    private Flat() {}
    /** Kept between games. */
    private static Boolean wanted;
    // read while chunks are being built on other threads
    private static volatile boolean on;
    private static volatile int fx, fz, lane; // which way the camera looks, and how far along that your lane is

    private static double cx, cy, far = 15; // the crosshair, from -1 to 1 across the height
    private static CameraType before; private static int shift;
    private static Vec3 eye;

    public static boolean on() { return on; }
    /** Nearer to the camera than your lane. */
    /** What falls on the cut. Shader packs take anything less than full daylight for a cave. */
    public static int light() { return Theirs.shaders() ? 15 : 11; }
    public static int glow() { return Theirs.shaders() ? 8 : 0; }
    public static boolean hides(int x, int z) { return on && x * fx + z * fz < lane; }

    // ---- out of the desktop: always from the side, and with blocks as big as the desktop's

    private static boolean force; private static double blocks; private static double push; private static long came;
    static void out(int side, double high, double wide) { force = true; blocks = high; push = side * high * wide * 0.46; came = System.nanoTime(); eye = null; cx = side * 0.3; cy = 0; if (on) stop(Minecraft.getInstance()); }
    static void in() { force = false; }

    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/stickcraft-view.txt"); }
    private static boolean wanted() { if (wanted == null) { wanted = true; try { wanted = !Files.readString(file()).trim().equals("3d"); } catch (Exception e) { /* the first time */ } } return wanted; }
    static void toggle() {
        wanted = !(force || wanted()); force = false;
        try { Files.createDirectories(file().getParent()); Files.writeString(file(), wanted ? "2.5d" : "3d"); } catch (Exception e) { StickCraft.LOG.warn("Couldn't keep your view", e); }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.translatable(wanted ? "stickcraft.view.flat" : "stickcraft.view.normal"), true);
    }

    private static void start(Minecraft mc, LocalPlayer p) {
        Direction d = p.getDirection();
        fx = d.getStepX(); fz = d.getStepZ(); lane = p.getBlockX() * fx + p.getBlockZ() * fz; if (!force) cx = 0.3; cy = 0;
        before = mc.options.getCameraType(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        on = true; mc.levelRenderer.allChanged();
    }
    private static void stop(Minecraft mc) { on = false; if (before != null) mc.options.setCameraType(before); before = null; if (mc.level != null) mc.levelRenderer.allChanged(); }

    /** To the right on the screen. */
    static Vec3 right() { return new Vec3(-fz, 0, fx); }

    @SubscribeEvent(priority = EventPriority.HIGHEST) static void before(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        boolean now = (force || wanted()) && ClientNet.of(p) != null && !p.isSpectator();
        if (now && !on) start(mc, p); else if (!now && on) stop(mc);
        if (!on || mc.isPaused()) return;
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (p.getBlockX() * fx + p.getBlockZ() * fz != lane && shift == 0) { // moved from outside: a teleport, a portal
            double off = p.getX() * fx + p.getZ() * fz - (lane + middle());
            if (Math.abs(off) > 1.2) { int to = p.getBlockX() * fx + p.getBlockZ() * fz; change(mc, to); }
        }
        face(mc, p);
        mc.gameRenderer.pick(1); // what you're about to hit is what the crosshair says now
    }
    /** Where the middle of a block is, counted along the camera's look. */
    private static double middle() { return fx + fz > 0 ? 0.5 : -0.5; }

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

    /** Looks at the crosshair, which is in your lane. */
    private static void face(Minecraft mc, LocalPlayer p) {
        Vec3 at = aim(mc);
        if (at == null) return;
        boolean busy = mc.options.keyAttack.isDown() || mc.options.keyUse.isDown() || p.isUsingItem();
        Vec3 d = at.subtract(p.getEyePosition()); double side = d.dot(right());
        int walk = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0);
        int dir = !busy && walk != 0 && mc.screen == null ? walk : side >= 0 ? 1 : -1;
        Vec3 r = right().scale(dir);
        float yaw = (float) Math.toDegrees(Math.atan2(-r.x, r.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.max(0.05, Math.abs(side))));
        if (!busy && dir * side < 0) pitch = 0;
        p.setYRot(p.yRotO + Mth.wrapDegrees(yaw - p.yRotO)); p.setXRot(Mth.clamp(pitch, -90, 90)); p.yHeadRot = p.getYRot();
    }

    private static Vec3 aim(Minecraft mc) {
        if (eye == null) return null;
        double k = Math.tan(Math.toRadians(FOV / 2));
        Vec3 f = Vec3.directionFromRotation(tilt(), yaw()), r = right(), u = r.cross(f);
        Vec3 ray = f.add(r.scale(cx * k)).add(u.scale(cy * k));
        double along = ray.x * fx + ray.z * fz, goal = lane * 1.0 + middle() + (fx + fz > 0 ? 0 : 1) - (eye.x * fx + eye.z * fz);
        return eye.add(ray.scale(goal / along));
    }
    private static final double FOV = 38;
    private static float tilt() { return dev.stickcraft.Config.VIEW_TILT.get(); }
    private static long seen;
    private static float yaw() { return (float) Math.toDegrees(Math.atan2(-fx, fz)); }
    /** Your lane's middle, in the world. */
    private static double center() { return lane * (double) (fx + fz) + 0.5; }

    @SubscribeEvent static void input(MovementInputUpdateEvent e) {
        if (!on || !(e.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return;
        var in = e.getInput(); Minecraft mc = Minecraft.getInstance();
        float walk = (in.right ? 1 : 0) - (in.left ? 1 : 0), slow = in.shiftKeyDown && p.isCrouching() ? (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SNEAKING_SPEED) : 1;
        boolean w = mc.options.keyUp.consumeClick(), s = mc.options.keyDown.consumeClick(); // even the quickest tap
        while (mc.options.keyUp.consumeClick() || mc.options.keyDown.consumeClick()) { /* one step at a time */ }
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        in.forwardImpulse = walk * (float) Math.signum(Math.round(look.dot(right()))) * slow; in.leftImpulse = 0;
        if (shift > 0) shift--;
        if ((w || s) && mc.screen == null) { // the next lane, if there's room: up a block too
            int to = lane + (w ? 1 : -1); Vec3 by = new Vec3(fx, 0, fz).scale(w ? 1 : -1); AABB box = p.getBoundingBox().move(by).deflate(0.02);
            double up = mc.level.noCollision(p, box) ? 0 : mc.level.noCollision(p, box.move(0, 1.01, 0)) ? 1.01 : -1;
            if (up >= 0) { if (up > 0) p.setPos(p.getX(), p.getY() + up, p.getZ()); shift = 8; change(mc, to); p.playSound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.15f, 1.8f); }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) static void after(ClientTickEvent.Post e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!on || p == null || Minecraft.getInstance().isPaused() || p.isPassenger()) return;
        // kept in the middle of the lane
        double is = fx != 0 ? p.getX() : p.getZ(), off = center() - is; Vec3 v = p.getDeltaMovement();
        double step = Mth.clamp(off * 0.6, -0.35, 0.35);
        p.setDeltaMovement(fx != 0 ? step : v.x, v.y, fx != 0 ? v.z : step);
    }

    /** True if the mouse was for the crosshair. */
    public static boolean mouse(Entity e, double dx, double dy) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || e != mc.player) return false;
        double wide = mc.getWindow().getWidth() / (double) mc.getWindow().getHeight();
        cx = Mth.clamp(cx + dx * 0.0028, -wide * 0.98, wide * 0.98); cy = Mth.clamp(cy - dy * 0.0028, -0.98, 0.98);
        return true;
    }

    @SubscribeEvent static void angles(ViewportEvent.ComputeCameraAngles e) { if (on) { e.setYaw(yaw()); e.setPitch(tilt()); e.setRoll(0); } }
    public static void place(net.minecraft.client.Camera camera, Entity p, float pt) {
        if (!on || p == null) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 at = p.getPosition(pt), f = Vec3.directionFromRotation(tilt(), yaw()); long now = System.nanoTime(); double dt = Math.min(0.1, (now - seen) / 1e9); seen = now;
        double want = force ? Math.max(8, Math.min(40, blocks / 2 / Math.tan(Math.toRadians(FOV / 2)))) : dev.stickcraft.Config.VIEW_DISTANCE.get() + (mc.player != null ? (mc.player.getScale() - 1) * 7 : 0) + Math.min(6, p.getDeltaMovement().length() * 5);
        if (force && eye == null) far = want;
        far += (want - far) * (1 - Math.exp(-dt * 1.8));
        Vec3 to = new Vec3(at.x, at.y + 1.3 * (mc.player == null ? 1 : mc.player.getScale()), at.z).subtract(f.scale(far)).add(right().scale(cx * 1.2)).add(0, cy * 0.9, 0);
        double slow = force ? Math.min(11, 1.5 + (now - came) / 1e9 * 4) : 11; // glides in from the edge you came through
        eye = eye == null ? to.add(right().scale(force ? push : 0)) : eye.distanceToSqr(to) > 1600 ? to : eye.lerp(to, 1 - Math.exp(-dt * slow));
        camera.setPosition(eye);
    }
    @SubscribeEvent static void fov(ViewportEvent.ComputeFov e) { if (on && e.usedConfiguredFov()) e.setFOV(FOV); }

    @SubscribeEvent static void crosshair(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.options.hideGui || mc.screen != null) return;
        var g = e.getGuiGraphics(); double h = g.guiHeight() / 2.0;
        RenderSystem.enableBlend();
        g.blitSprite(ResourceLocation.withDefaultNamespace("hud/crosshair"), (int) (g.guiWidth() / 2.0 + cx * h) - 7, (int) (h - cy * h) - 7, 15, 15);
    }
    @SubscribeEvent static void leave(ClientPlayerNetworkEvent.LoggingOut e) { if (on) stop(Minecraft.getInstance()); eye = null; }
}
