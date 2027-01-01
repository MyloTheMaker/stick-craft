package dev.stickcraft.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import dev.stickcraft.Powers;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.util.Random;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Where you design your stick figure. */
final class EditorScreen extends Screen {
    private static final String[] TABS = {"Body", "Style", "Colors", "Share"}, SHOWS = {"Stand", "Walk", "Run", "Fight", "Jump", "Fall"};
    private static int tab, show = 2, which;
    private StickProfile p = ClientNet.mine.copy();
    private final StickRig rig = new StickRig();
    private final StickRig.In in = new StickRig.In();
    private long last = System.nanoTime(); private double time, spin = 0.9;
    private EditBox box; private String note = "";
    private int y;

    EditorScreen() { super(Component.translatable("stickcraft.editor")); }
    private int left() { return Math.max(8, width / 2 - 200); }
    private static Component t(String s) { return Component.literal(s); }

    @Override protected void init() {
        int x = left(), w = 200;
        for (int i = 0; i < TABS.length; i++) { int n = i; Button b = Button.builder(t(TABS[i]), q -> { tab = n; rebuildWidgets(); }).bounds(x + i * 51, 24, 48, 20).build(); b.active = tab != i; addRenderableWidget(b); }
        y = 50;
        switch (tab) {
            case 0 -> {
                slide("Head size", 50, 200, () -> p.head, v -> p.head = v); slide("Thickness", 40, 220, () -> p.thick, v -> p.thick = v); slide("Torso", 60, 150, () -> p.torso, v -> p.torso = v);
                slide("Arms", 60, 170, () -> p.arms, v -> p.arms = v); slide("Legs", 60, 150, () -> p.legs, v -> p.legs = v); slide("Shoulders", 0, 100, () -> p.shoulders, v -> p.shoulders = v); slide("Bounciness", 0, 100, () -> p.bounce, v -> p.bounce = v);
            }
            case 1 -> {
                pick("Head", StickProfile.HEADS, () -> p.headShape, v -> p.headShape = v); pick("Eyes", StickProfile.EYES, () -> p.eyes, v -> p.eyes = v); pick("Hat", StickProfile.HATS, () -> p.hat, v -> p.hat = v); pick("Back", StickProfile.BACKS, () -> p.back, v -> p.back = v);
                pick("Run", StickProfile.RUNS, () -> p.run, v -> p.run = v); pick("Trail", StickProfile.TRAILS, () -> p.trail, v -> p.trail = v); pick("Finish", StickProfile.FINISHES, () -> p.finish, v -> p.finish = v);
            }
            case 2 -> {
                String[] of = {"Body", "Eyes and outline", "Hat, back and tips"};
                addRenderableWidget(Button.builder(t("Color of: " + of[which]), q -> { which = (which + 1) % 3; rebuildWidgets(); }).bounds(x, y, w, 20).build()); y += 23;
                float[] h = hsb();
                hsb("Hue", h, 0); hsb("Saturation", h, 1); hsb("Brightness", h, 2);
                box = new EditBox(font, x + 1, y + 1, w - 2, 18, t("Color code")); box.setMaxLength(7); box.setValue(String.format("#%06X", get()));
                box.setResponder(s -> { try { if (s.length() == 7) { set(Integer.parseInt(s.substring(1), 16)); } } catch (NumberFormatException e) { /* still typing */ } }); addRenderableWidget(box); y += 23;
                pick("Outline", new String[]{"Off", "On"}, () -> p.outline ? 1 : 0, v -> p.outline = v == 1);
            }
            default -> {
                box = new EditBox(font, x + 1, y + 1, w - 2, 18, t("Share code")); box.setMaxLength(120); box.setValue(p.code()); addRenderableWidget(box); y += 23;
                addRenderableWidget(Button.builder(t("Copy"), q -> { minecraft.keyboardHandler.setClipboard(p.code()); note = "Copied. Send it to a friend!"; }).bounds(x, y, 98, 20).build());
                addRenderableWidget(Button.builder(t("Use code"), q -> { String s = box.getValue().equals(p.code()) ? minecraft.keyboardHandler.getClipboard() : box.getValue(); StickProfile n = StickProfile.parse(s); if (n == null) note = "That's not a stick code"; else { p = n; note = ""; rebuildWidgets(); } }).bounds(x + 102, y, 98, 20).build()); y += 23;
                for (int i = 0; i < StickProfile.PRESET_NAMES.length; i++) { int n = i; addRenderableWidget(Button.builder(t(StickProfile.PRESET_NAMES[i]), q -> { p = StickProfile.preset(n); rebuildWidgets(); }).bounds(x + i % 2 * 102, y + i / 2 * 22, 98, 20).build()); }
                y += 92;
                pick("Be a stick figure", new String[]{"Off", "On"}, () -> p.enabled ? 1 : 0, v -> p.enabled = v == 1);
            }
        }
        if (tab == 0) pick("Parkour moves", new String[]{"Off", "On"}, () -> p.moves ? 1 : 0, v -> p.moves = v == 1);
        int by = height - 26, mid = x + 300;
        addRenderableWidget(Button.builder(t("Random"), q -> { p = StickProfile.random(new Random()); if (!fire() && p.trail == 5) p.trail = 1; rebuildWidgets(); }).bounds(x, by, 64, 20).build());
        addRenderableWidget(Button.builder(t("Cancel"), q -> onClose()).bounds(x + 68, by, 64, 20).build());
        addRenderableWidget(Button.builder(t("Done"), q -> { ClientNet.mine = p.clamp(); ClientNet.save(); onClose(); }).bounds(x + 136, by, 64, 20).build());
        addRenderableWidget(Button.builder(t("Show: " + SHOWS[show]), q -> { show = (show + 1) % SHOWS.length; rebuildWidgets(); }).bounds(mid - 75, by, 72, 20).build());
        addRenderableWidget(Button.builder(t("To the desktop"), q -> { ClientNet.mine = p.clamp(); ClientNet.save(); DesktopLink.open(); }).bounds(mid + 1, by, 90, 20).build());
    }
    private static boolean fire() { return Powers.knows(ClientNet.powers, Powers.FIRE); }

    private void slide(String name, int lo, int hi, IntSupplier get, IntConsumer set) {
        addRenderableWidget(new AbstractSliderButton(left(), y, 200, 20, t(name + ": " + get.getAsInt() + "%"), (get.getAsInt() - lo) / (double) (hi - lo)) {
            @Override protected void updateMessage() { setMessage(t(name + ": " + get.getAsInt() + "%")); }
            @Override protected void applyValue() { set.accept((int) Math.round(lo + value * (hi - lo))); }
        }); y += 23;
    }
    private void pick(String name, String[] of, IntSupplier get, IntConsumer set) {
        int x = left(); Button[] mid = new Button[1];
        IntConsumer go = d -> { int v = Math.floorMod(get.getAsInt() + d, of.length); if (name.equals("Trail") && v == 5 && !fire()) v = Math.floorMod(v + d, of.length); set.accept(v); mid[0].setMessage(t(name + ": " + of[get.getAsInt()])); };
        addRenderableWidget(Button.builder(t("<"), q -> go.accept(-1)).bounds(x, y, 20, 20).build());
        addRenderableWidget(mid[0] = Button.builder(t(name + ": " + of[get.getAsInt()]), q -> go.accept(1)).bounds(x + 22, y, 156, 20).build());
        addRenderableWidget(Button.builder(t(">"), q -> go.accept(1)).bounds(x + 180, y, 20, 20).build());
        if (name.equals("Trail") && !fire()) mid[0].setTooltip(Tooltip.create(Component.translatable("stickcraft.editor.flames")));
        y += 23;
    }
    private int get() { return which == 0 ? p.color : which == 1 ? p.accent : p.item; }
    private void set(int c) { if (which == 0) p.color = c; else if (which == 1) p.accent = c; else p.item = c; }
    private float[] hsb() { int c = get(); return Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null); }
    private void hsb(String name, float[] h, int i) {
        addRenderableWidget(new AbstractSliderButton(left(), y, 200, 20, t(name + ": " + Math.round(h[i] * 100) + "%"), h[i]) {
            @Override protected void updateMessage() { setMessage(t(name + ": " + Math.round(value * 100) + "%")); }
            @Override protected void applyValue() { h[i] = (float) value; set(Color.HSBtoRGB(h[0], h[1], h[2]) & 0xFFFFFF); if (box != null) box.setValue(String.format("#%06X", get())); }
        }); y += 23;
    }

    @Override public boolean mouseDragged(double x, double yy, int b, double dx, double dy) { if (x > left() + 206) { spin += dx * 0.02; return true; } return super.mouseDragged(x, yy, b, dx, dy); }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, 9, 0xFFFFFF);
        if (tab == 3 && !note.isEmpty()) g.drawCenteredString(font, note, left() + 100, height - 40, 0xFFE08A);
        long now = System.nanoTime(); double dt = Math.min(0.05, (now - last) / 1e9); last = now; time += dt;
        double c = time % 2.2;
        in.time = time; in.ground = true; in.forward = show == 1 ? 2.6 : show == 2 ? 5.6 : 0; in.vy = 0; in.attack = -1; in.fight = show == 3; in.move = StickRig.Move.NONE; in.headPitch = 0;
        if (show == 3) { double a = time * 2.2; if (a % 6 < 4) { in.attack = (int) (a % 6); in.attackT = a % 1; } }
        if (show == 4) { double a = time % 1.4; in.forward = 3; in.ground = a > 0.85; in.vy = in.ground ? 0 : 9 - a * 22; if (a > 0.3 && a < 0.8) { in.move = StickRig.Move.FLIP; in.moveTime = a - 0.3; } }
        if (show == 5) { in.ground = c > 0.9; in.vy = in.ground ? 0 : -c * 26; }
        rig.update(p, in, dt);
        int cx = left() + 308, bottom = height - 52; double s = (bottom - 50) / 2.25;
        g.fill(cx - 90, 46, cx + 90, bottom + 18, 0x50000000); g.fill(cx - 60, bottom + 1, cx + 60, bottom + 2, 0x80FFFFFF);
        var ps = g.pose(); ps.pushPose();
        ps.translate(cx, bottom, 150); ps.scale((float) s, (float) -s, (float) s); ps.mulPose(Axis.YP.rotation((float) spin));
        Lighting.setupForEntityInInventory();
        StickDraw.draw(ps, g.bufferSource(), p, rig, time, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
        g.flush(); ps.popPose(); Lighting.setupFor3DItems();
    }
    @Override public boolean isPauseScreen() { return false; }
}
