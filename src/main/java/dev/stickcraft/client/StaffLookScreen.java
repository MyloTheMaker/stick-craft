package dev.stickcraft.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import dev.stickcraft.Net;
import dev.stickcraft.item.StaffLook;
import dev.stickcraft.item.Staffs;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.awt.Color;

/** The colors of a staff, and how you fly with it: try it out on the left. */
final class StaffLookScreen extends Screen {
    private static final String[] PART = {"rod", "holder", "glow"};
    private static int part;
    private final InteractionHand hand; private final Screen back; private StaffLook look; private ItemStack shown; private EditBox box; private int x, y0; private boolean typing;
    private final StickRig rig = new StickRig(); private final StickRig.In in = new StickRig.In(); private double time; private long last = System.nanoTime();
    StaffLookScreen(InteractionHand h, Screen back) { super(Component.translatable("stickcraft.look")); hand = h; this.back = back; }
    private static Component t(String k) { return Component.translatable("stickcraft.look." + k); }
    private void use(StaffLook l) { look = l; shown.set(dev.stickcraft.StickCraft.LOOK.get(), l); }
    private float[] hsb() { int c = look.get(part) < 0 ? 0xFFFFFF : look.get(part); return Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null); }

    @Override protected void init() {
        if (look == null) { shown = minecraft.player.getItemInHand(hand).copy(); look = Staffs.look(shown); }
        x = width / 2 - 30; y0 = Math.max(4, height / 2 - 104); int y = y0 + 16;
        for (int i = 0; i < 3; i++) { int n = i; Button b = Button.builder(t(PART[i]), q -> { part = n; rebuildWidgets(); }).bounds(x + i * 64, y, 62, 18).build(); b.active = part != i; addRenderableWidget(b); }
        y += 22 + 40; float[] h = hsb(); // the small squares go in between, see render
        for (int i = 0; i < 3; i++) { int n = i; String k = new String[]{"hue", "saturation", "brightness"}[i];
            addRenderableWidget(new AbstractSliderButton(x, y, 190, 15, Component.empty(), h[i]) {
                { updateMessage(); }
                @Override protected void updateMessage() { setMessage(Component.empty().append(t(k)).append(": " + Math.round(value * 100) + "%")); }
                @Override protected void applyValue() { h[n] = (float) value; if (n > 0 && h[2] == 0) h[2] = 0.01f; use(look.with(part, Color.HSBtoRGB(h[0], h[1], h[2]) & 0xFFFFFF)); tell(); }
            }); y += 16; }
        box = addRenderableWidget(new EditBox(font, x + 1, y + 2, 60, 14, t("code"))); box.setMaxLength(7); tell(); box.setResponder(s -> { if (typing || s.length() != 7 || !s.startsWith("#")) return; try { use(look.with(part, Integer.parseInt(s.substring(1), 16))); } catch (NumberFormatException e) { /* still typing */ } });
        Button as = addRenderableWidget(Button.builder(t("made"), b -> { use(look.with(part, -1)); rebuildWidgets(); }).bounds(x + 66, y, 124, 18).build()); as.active = look.get(part) >= 0; y += 21;
        addRenderableWidget(Button.builder(named("finish", StaffLook.FINISH[look.finish()]), b -> { use(new StaffLook(look.rod(), look.holder(), look.glow(), (look.finish() + 1) % StaffLook.FINISH.length, look.flight())); rebuildWidgets(); }).bounds(x, y, 190, 18).build()); y += 20;
        addRenderableWidget(Button.builder(named("flight", StaffLook.FLIGHT[look.flight()]), b -> { use(new StaffLook(look.rod(), look.holder(), look.glow(), look.finish(), (look.flight() + 1) % StaffLook.FLIGHT.length)); rebuildWidgets(); }).bounds(x, y, 190, 18).build()); y += 22;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x, y, 190, 18).build());
    }
    private static Component named(String k, String v) { return Component.empty().append(t(k)).append(": ").append(t(k + "." + v)); }
    private void tell() { if (box == null) return; typing = true; box.setValue(look.get(part) < 0 ? "" : String.format("#%06X", look.get(part))); typing = false; }
    private int dye(double mx, double my) { int i = (int) Math.floor((mx - x) / 23.75), j = (int) Math.floor((my - y0 - 38) / 19); return i >= 0 && i < 8 && j >= 0 && j < 2 ? i + j * 8 : -1; }
    @Override public boolean mouseClicked(double mx, double my, int b) { int i = dye(mx, my); if (i >= 0) { use(look.with(part, DyeColor.byId(i).getTextureDiffuseColor() & 0xFFFFFF)); rebuildWidgets(); return true; } return super.mouseClicked(mx, my, b); }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); g.fill(x - 168, y0 - 2, x + 198, y0 + 212, 0xC0101014); g.fill(x - 162, y0 + 14, x - 8, y0 + 206, 0xA0303844); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); g.drawCenteredString(font, shown.getHoverName(), width / 2 + 15, y0 + 3, 0xFFD35A);
        int over = dye(mx, my);
        for (int i = 0; i < 16; i++) { int a = x + (int) (i % 8 * 23.75), b = y0 + 38 + i / 8 * 19, c = DyeColor.byId(i).getTextureDiffuseColor() | 0xFF000000; g.fill(a, b, a + 22, b + 17, over == i || look.get(part) == (c & 0xFFFFFF) ? 0xFFFFFFFF : 0xFF000000); g.fill(a + 1, b + 1, a + 21, b + 16, c); }
        long now = System.nanoTime(); double dt = Math.min(0.05, (now - last) / 1e9); last = now; time += dt;
        double cycle = time % 12, v = cycle < 3 ? 0 : cycle < 7 ? 9 : cycle < 10 ? 20 : 4; // slow, fast, very fast
        in.time = time; in.forward += (v - in.forward) * dt * 2; in.vy = 1.6 * Math.sin(time * 0.9) * Math.min(1, in.forward / 6); in.holdRight = in.weapon = true; in.fly = Staffs.flight(shown, in.forward); rig.update(ClientNet.mine, in, dt);
        int px = x - 162, py = y0 + 14, w = 154, h = 192; float s = h / 3.3f; var ps = g.pose();
        g.enableScissor(px, py, px + w, py + h); ps.pushPose(); ps.translate(px + w / 2f, py + h / 2f + 0.95f * s, 150); ps.scale(s, -s, s); ps.mulPose(Axis.YP.rotation((float) Math.toRadians(68))); Lighting.setupForEntityInInventory();
        StickDraw.draw(ps, g.bufferSource(), ClientNet.mine, rig, time, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
        ps.pushPose(); StickDraw.flown(ps, g.bufferSource(), rig, 1, shown, LightTexture.FULL_BRIGHT); ps.popPose();
        g.flush(); ps.popPose(); Lighting.setupFor3DItems(); g.disableScissor();
    }
    @Override public void onClose() { PacketDistributor.sendToServer(new Net.Staff(hand == InteractionHand.OFF_HAND, 4, look.code())); minecraft.player.getItemInHand(hand).set(dev.stickcraft.StickCraft.LOOK.get(), look); minecraft.setScreen(back); }
    @Override public boolean isPauseScreen() { return false; }
}
