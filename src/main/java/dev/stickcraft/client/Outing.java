package dev.stickcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stickcraft.Config;
import dev.stickcraft.DeskServer;
import dev.stickcraft.StickCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Out of the screen: behind your desktop is the real game. Its window slides over the desktop without a frame, seen from the side and with a
 * block as big as an icon, so you don't notice the change, and whatever is out there works, because nothing about it is a copy.
 */
@EventBusSubscriber(modid = StickCraft.ID, value = Dist.CLIENT)
final class Outing {
    private Outing() {}
    private static boolean out, waiting, panel; private static int side; private static int[] at = new int[4]; private static double blocks; private static long since; private static int frames;
    /** The way back, and whether you've been away from it. */
    private static Vec3 hole; private static ResourceKey<Level> where; private static boolean armed;
    /** You'd rather play in the game's window meanwhile. */
    static boolean both;

    static boolean out() { return out; }

    /** The desktop: "OUT side x y w h blocks", in real pixels and how many blocks fit in the height. */
    static void leave(String[] v) {
        if (out || waiting || returning) return;
        if (!Config.is(Config.DESKTOP_WORLD)) { DesktopLink.send("NOPE\tThis server keeps its world to itself"); return; }
        side = Integer.parseInt(v[1]); for (int i = 0; i < 4; i++) at[i] = Integer.parseInt(v[2 + i]); blocks = Double.parseDouble(v[6]);
        waiting = true; since = System.currentTimeMillis(); DesktopLink.op(DeskServer.GO, side, BlockPos.ZERO, "");
    }
    static void went(boolean ok) {
        if (!waiting) return;
        waiting = false; Minecraft mc = Minecraft.getInstance();
        if (!ok || mc.player == null) { DesktopLink.send("NOPE\t"); return; }
        out = true; both = panel = false; frames = 0; since = System.currentTimeMillis(); hole = null; armed = false;
        Flat.out(side, blocks, at[2] / (double) Math.max(1, at[3])); mc.setScreen(null); GameWindow.cover(at[0], at[1], at[2], at[3]);
    }
    /** Back onto the desktop. */
    static void back() {
        if (!out) return;
        Minecraft mc = Minecraft.getInstance(); out = false; hole = null; DesktopLink.op(DeskServer.BACK, 0, BlockPos.ZERO, "");
        returning = true; since = System.currentTimeMillis(); mc.mouseHandler.releaseMouse(); GameWindow.handOver(); DesktopLink.send("BACK\t" + side);
    }
    /** The view stays as it is until the desktop is in front of it. */
    private static boolean returning;
    static void seen() { if (!returning) return; returning = false; GameWindow.hide(); Flat.in(); Minecraft.getInstance().setScreen(new DesktopLink.Away()); }
    /** The desktop is gone. */
    static void end() { ended = System.currentTimeMillis(); boolean was = out || returning; returning = false; out = waiting = panel = both = false; hole = null; using = -1; if (was) Flat.in(); GameWindow.end(); }

    // ---- using what you hold, for real, while you're on the desktop

    private static int using = -1;
    static void use(int slot, boolean on) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player; if (p == null || mc.gameMode == null || out) return;
        if (!on) { using = -1; if (p.isUsingItem()) mc.gameMode.releaseUsingItem(p); return; }
        if (slot < 0 || slot > 8 || p.isUsingItem()) return;
        p.getInventory().selected = slot; using = slot; p.setXRot(0); var r = mc.gameMode.useItem(p, InteractionHand.MAIN_HAND); if (r.shouldSwing()) p.swing(InteractionHand.MAIN_HAND);
    }
    static void inventory() { Minecraft mc = Minecraft.getInstance(); if (mc.player == null || out) return; if (mc.gameMode.isServerControlledInventory()) mc.player.sendOpenInventory(); else mc.setScreen(new InventoryScreen(mc.player)); }

    // ----

    /** Nothing may stop the world just because you're looking at your desktop. */
    @SubscribeEvent static void opening(ScreenEvent.Opening e) { if (DesktopLink.running() && !out && !both && e.getNewScreen() instanceof PauseScreen && !Minecraft.getInstance().isWindowActive() || ended > 0 && System.currentTimeMillis() - ended < 3000 && e.getNewScreen() instanceof PauseScreen && !Minecraft.getInstance().isWindowActive()) e.setCanceled(true); }
    /** Coming home, the window needs a moment to be in front again. */
    private static long ended;

    @SubscribeEvent static void frame(RenderFrameEvent.Post e) {
        if (out && frames >= 0 && (GameWindow.is(at[2], at[3]) ? ++frames > 4 : System.currentTimeMillis() - since > 1500)) { frames = -1; DesktopLink.send("GONE"); Minecraft.getInstance().mouseHandler.grabMouse(); }
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player; if (p == null || mc.level == null || !DesktopLink.running()) return;
        if (waiting && System.currentTimeMillis() - since > 4000) { waiting = false; DesktopLink.send("NOPE\tThe world doesn't answer"); }
        if (returning) { if (System.currentTimeMillis() - since > 2000) seen(); return; }
        if (!out) {
            Screen s = mc.screen;
            if (s == null && !both) { mc.setScreen(new DesktopLink.Away()); s = mc.screen; }
            boolean show = s != null && !(s instanceof DesktopLink.Away) && !both;
            if (show && !panel) { StickCraft.LOG.debug("Showing {}", s); panel = true; GameWindow.normal(); DesktopLink.send("PANEL"); } // a chest, a backpack, a book: the game shows it
            else if (!show && panel) { panel = false; GameWindow.handOver(); GameWindow.hide(); DesktopLink.send("PLAY"); }
            return;
        }
        if (frames >= 0) return;
        if (hole == null) { where = mc.level.dimension(); hole = p.position().subtract(Flat.right().scale((side == 0 ? 1 : side) * 1.6)); p.displayClientMessage(Component.translatable("stickcraft.out", ClientEvents.DESKTOP.getTranslatedKeyMessage()), true); return; }
        if (mc.level.dimension() != where || !p.isAlive()) return;
        double far = Math.hypot(p.getX() - hole.x, p.getZ() - hole.z); if (far > 1.3) armed = true;
        if (armed && far < 0.7 && Math.abs(p.getY() - hole.y) < 1.5) back();
    }

    /** The hole you came through. */
    @SubscribeEvent static void draw(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!out || hole == null || mc.level == null || mc.level.dimension() != where || e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Vec3 c = hole.subtract(e.getCamera().getPosition()), r = Flat.right(), n = new Vec3(-r.z, 0, r.x); var src = mc.renderBuffers().bufferSource(); VertexConsumer v = src.getBuffer(RenderType.entityTranslucentEmissive(StickDraw.WHITE)); PoseStack.Pose q = e.getPoseStack().last();
        double t = (mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false)) / 12.0;
        for (int k = 0; k < 2; k++) for (int i = 0; i < 9; i++) { // jagged, like the glass it broke through
            double y0 = i * 0.25, y1 = y0 + 0.25, a0 = jag(i, k, t), a1 = jag(i + 1, k, t); int alpha = k == 0 ? 90 : 190;
            double[][] z = {{-a0, y0}, {a0, y0}, {a1, y1}, {-a1, y1}};
            for (double[] o : z) v.addVertex(q, (float) (c.x + r.x * o[0] + n.x * 0.01 * k), (float) (c.y + o[1]), (float) (c.z + r.z * o[0] + n.z * 0.01 * k)).setColor(200, 232, 255, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(q, 0, 1, 0);
        }
        src.endBatch();
    }
    private static double jag(int i, int k, double t) { if (i == 0 || i == 9) return 0.06; return (k == 0 ? 0.55 : 0.36) * Math.sin(Math.PI * i / 9.0) + (i * 37 % 5 - 2) * 0.035 + Math.sin(t + i) * 0.015; }
}
