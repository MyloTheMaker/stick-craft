package dev.stickcraft.client;

import dev.stickcraft.Powers;
import dev.stickcraft.StickCraft;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Where you design your stick figure: pick from pictures on the left, see it move on the right. */
final class EditorScreen extends Screen {
    private static final String[] TABS = {"Body", "Face", "Clothes", "Moves", "Colors", "Wardrobe"}, SHOWS = {"Stand", "Walk", "Run", "Fight", "Jump", "Fall"};
    private static final int WIDE = 240;
    private static int tab, show, which; private static final int[] sub = new int[6];
    private StickProfile p = ClientNet.mine.copy();
    private final StickRig rig = new StickRig(), calm = new StickRig(); private final StickRig[] many = new StickRig[32];
    private final StickRig.In in = new StickRig.In(), quiet = new StickRig.In();
    private long last = System.nanoTime(); private double time, spin = 0.6;
    private EditBox box; private String note = ""; private int y, scroll; private boolean drawing; private int brush = -1;
    private final Deque<String> undo = new ArrayDeque<>(); private String now = p.code();
    private final List<String> kept = new ArrayList<>();

    EditorScreen() { super(Component.translatable("stickcraft.editor")); load(); }
    private int left() { return Math.max(4, width / 2 - 212); }
    private static Component t(String s) { return Component.literal(s); }
    private static boolean fire() { return Powers.knows(ClientNet.powers, Powers.FIRE); }

    // ---- what there is to pick

    /** middle, span, turn: what the little pictures show. */
    private record Pick(String name, String[] of, IntSupplier get, IntConsumer set, double middle, double span, double turn) {}
    private Pick[] picks() {
        return switch (tab) {
            case 1 -> new Pick[]{new Pick("Head", StickProfile.HEADS, () -> p.headShape, v -> p.headShape = v, 1.78, 0.85, 0.5), new Pick("Hair", StickProfile.HAIRS, () -> p.hair, v -> p.hair = v, 1.72, 1.1, 0.75), new Pick("Eyes", StickProfile.EYES, () -> p.eyes, v -> p.eyes = v, 1.74, 0.62, 0.35),
                new Pick("Mouth", StickProfile.MOUTHS, () -> p.mouth, v -> p.mouth = v, 1.71, 0.62, 0.35), new Pick("Extra", StickProfile.FACES, () -> p.face, v -> p.face = v, 1.74, 0.72, 0.5)};
            case 2 -> new Pick[]{new Pick("Hat", StickProfile.HATS, () -> p.hat, v -> p.hat = v, 1.9, 1.0, 0.5), new Pick("Back", StickProfile.BACKS, () -> p.back, v -> p.back = v, 1.25, 1.75, 2.4), new Pick("Wear", StickProfile.WEARS, () -> p.wear, v -> p.wear = v, 1.2, 1.1, 0.5),
                new Pick("Hands", StickProfile.GLOVES, () -> p.gloves, v -> p.gloves = v, 1.1, 1.0, 0.5), new Pick("Shoes", StickProfile.SHOES, () -> p.shoes, v -> p.shoes = v, 0.25, 0.85, 0.7)};
            case 3 -> new Pick[]{new Pick("Run", StickProfile.RUNS, () -> p.run, v -> p.run = v, 1, 2.3, 1.2), new Pick("Stand", StickProfile.STANCES, () -> p.stance, v -> p.stance = v, 1, 2.3, 0.5), new Pick("Trail", StickProfile.TRAILS, () -> p.trail, v -> p.trail = v, 1, 2.3, 1.2), new Pick("Finish", StickProfile.FINISHES, () -> p.finish, v -> p.finish = v, 1, 2.3, 0.5)};
            case 5 -> new Pick[]{new Pick("Ready-made", StickProfile.PRESET_NAMES, () -> -1, v -> p = StickProfile.preset(v), 1.05, 2.5, 0.5), new Pick("Yours", kept.stream().map(s -> "").toArray(String[]::new), () -> kept.indexOf(now), v -> { StickProfile q = StickProfile.parse(kept.get(v)); if (q != null) p = q; }, 1.05, 2.5, 0.5), new Pick("Share", new String[0], () -> -1, v -> {}, 1, 1, 0)};
            default -> new Pick[0];
        };
    }
    private Pick pick() { Pick[] a = picks(); return a.length == 0 ? null : a[Math.min(sub[tab], a.length - 1)]; }
    private int top, tw = 46, th = 46;
    private int rows() { return Math.max(1, (height - 32 - top) / (th + 2)); }
    private int lines() { Pick k = pick(); return k == null ? 0 : (k.of.length + 4) / 5; }
    private int tile(double mx, double my) {
        Pick k = pick(); if (k == null || drawing) return -1;
        int c = (int) Math.floor((mx - left()) / (tw + 2)), r = (int) Math.floor((my - top) / (th + 2)), i = (r + scroll) * 5 + c; return c >= 0 && c < 5 && r >= 0 && r < rows() && i < k.of.length ? i : -1;
    }
    private StickProfile as(Pick k, int i) { // me, if I picked that
        if (tab == 5) { if (sub[5] == 0) return StickProfile.preset(i); StickProfile q = StickProfile.parse(kept.get(i)); return q == null ? new StickProfile() : q; }
        StickProfile was = p; p = p.copy(); k.set.accept(i); StickProfile o = p; p = was; return o;
    }

    // ----

    @Override protected void init() {
        int x = left(); if (sub[5] == 1 && kept.isEmpty() && tab == 5) note = "Nothing kept yet";
        int all = 0, tx = x; for (String s : TABS) all += font.width(s); int pad = (WIDE - all) / TABS.length;
        for (int i = 0; i < TABS.length; i++) { int n = i, wide = font.width(TABS[i]) + pad; Button b = Button.builder(t(TABS[i]), q -> { tab = n; scroll = 0; drawing = false; note = ""; rebuildWidgets(); }).bounds(tx, 20, wide - 1, 18).build(); tx += wide; b.active = tab != i; addRenderableWidget(b); }
        y = 41; Pick[] a = picks(); int cw = a.length == 0 ? 0 : WIDE / a.length;
        for (int i = 0; i < a.length; i++) { int n = i; Button b = Button.builder(t(a[i].name), q -> { sub[tab] = n; scroll = 0; drawing = false; note = ""; rebuildWidgets(); }).bounds(x + i * cw, y, cw - 1, 16).build(); b.active = sub[tab] != i; addRenderableWidget(b); }
        if (a.length > 0) y += 19;
        switch (tab) {
            case 0 -> {
                slide("Height", 75, 125, () -> p.tall, v -> p.tall = v, 0); slide("Thickness", 40, 220, () -> p.thick, v -> p.thick = v, 1); slide("Head", 50, 200, () -> p.head, v -> p.head = v, 0); slide("Neck", 0, 100, () -> p.neck, v -> p.neck = v, 1);
                slide("Torso", 60, 150, () -> p.torso, v -> p.torso = v, 0); slide("Shoulders", 0, 100, () -> p.shoulders, v -> p.shoulders = v, 1); slide("Arms", 60, 170, () -> p.arms, v -> p.arms = v, 0); slide("Hands", 50, 250, () -> p.hands, v -> p.hands = v, 1);
                slide("Legs", 60, 150, () -> p.legs, v -> p.legs = v, 0); slide("Feet", 50, 250, () -> p.feet, v -> p.feet = v, 1); slide("Bounce", 0, 100, () -> p.bounce, v -> p.bounce = v, 0); toggle("Outline", () -> p.outline, v -> p.outline = v, 1);
            }
            case 1 -> { if (sub[1] == 2) { slide("Eye size", 50, 200, () -> p.eyeSize, v -> p.eyeSize = v, 0); if (p.eyes == 13) { addRenderableWidget(Button.builder(t(drawing ? "Done drawing" : "Draw them"), q -> { drawing = !drawing; rebuildWidgets(); }).bounds(x + 121, y, 119, 18).build()); y += 21; } else toggle("Blinking", () -> p.blink, v -> p.blink = v, 1); } }
            case 2 -> { if (sub[2] == 0) { slide("Hat size", 80, 160, () -> p.hatSize, v -> p.hatSize = v, 0); y += 21; } else { toggle("Armor", () -> p.armor, v -> p.armor = v, 0); toggle("Backpacks etc.", () -> p.extras, v -> p.extras = v, 1); } }
            case 3 -> { toggle("Parkour moves", () -> p.moves, v -> p.moves = v, 0); y += 21; }
            case 4 -> colors(x);
            default -> { if (sub[5] == 1) { addRenderableWidget(Button.builder(t("Keep this one"), q -> { kept.remove(p.code()); kept.add(0, p.code()); while (kept.size() > 40) kept.remove(40); store(); note = "Kept. Right click one to throw it out"; rebuildWidgets(); }).bounds(x, y, 119, 18).build()); y += 21; } if (sub[5] == 2) share(x); }
        }
        top = y + 1; scroll = Math.max(0, Math.min(scroll, lines() - rows()));
        if (drawing) {
            addRenderableWidget(Button.builder(t("Empty"), q -> java.util.Arrays.fill(p.drawn, 0)).bounds(x + 178, top, 60, 18).build());
            addRenderableWidget(Button.builder(t("Mirror"), q -> { for (int i = 0; i < 12; i++) { int l = p.drawn[i] & 0b111111000000, o = 0; for (int k = 0; k < 6; k++) if ((l >> 11 - k & 1) != 0) o |= 1 << k; p.drawn[i] = l | o; } }).bounds(x + 178, top + 21, 60, 18).build());
        }
        int by = height - 24;
        addRenderableWidget(Button.builder(t("Random"), q -> { p = StickProfile.random(new Random()); if (!fire() && p.trail == 5) p.trail = 1; drawing = false; rebuildWidgets(); }).bounds(x, by, 59, 20).build());
        addRenderableWidget(Button.builder(t("Undo"), q -> back()).bounds(x + 60, by, 59, 20).build());
        addRenderableWidget(Button.builder(t("Cancel"), q -> onClose()).bounds(x + 120, by, 59, 20).build());
        addRenderableWidget(Button.builder(t("Done"), q -> { ClientNet.mine = p.clamp(); ClientNet.save(); onClose(); }).bounds(x + 180, by, 59, 20).build());
        addRenderableWidget(Button.builder(t("Show: " + SHOWS[show]), q -> { show = (show + 1) % SHOWS.length; rebuildWidgets(); }).bounds(mid() - 50, by, 100, 20).build());
    }
    private int mid() { int l = left() + WIDE + 4; return l + Math.min(170, width - l - 4) / 2; }

    private void slide(String name, int lo, int hi, IntSupplier get, IntConsumer set, int col) {
        addRenderableWidget(new AbstractSliderButton(left() + col * 121, y, 119, 18, t(name + ": " + get.getAsInt() + "%"), (get.getAsInt() - lo) / (double) (hi - lo)) {
            @Override protected void updateMessage() { setMessage(t(name + ": " + get.getAsInt() + "%")); }
            @Override protected void applyValue() { set.accept((int) Math.round(lo + value * (hi - lo))); }
        }); if (col == 1) y += 21;
    }
    private void toggle(String name, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set, int col) {
        addRenderableWidget(Button.builder(t(name + ": " + (get.getAsBoolean() ? "On" : "Off")), q -> { set.accept(!get.getAsBoolean()); q.setMessage(t(name + ": " + (get.getAsBoolean() ? "On" : "Off"))); }).bounds(left() + col * 121, y, 119, 18).build()); if (col == 1) y += 21;
    }

    // ---- colors

    private static final String[] OF = {"Body", "Eyes, mouth", "Second", "Head", "Arms", "Legs", "Hands, feet", "Hair", "Hat", "Back", "Clothes", "Face extra"};
    private static final int[] QUICK = {0x1B1B22, 0xFFFFFF, 0x8A8A98, 0xD93A3A, 0xE2802E, 0xFFC83D, 0x6FBF4A, 0x19B5A5, 0x3E8BFF, 0x7A3FD0, 0xF26DB0, 0x6A4326};
    private void colors(int x) {
        for (int i = 0; i < 12; i++) { int n = i; Button b = Button.builder(t("   " + OF[i]), q -> { which = n; rebuildWidgets(); }).bounds(x + i % 3 * 80, y + i / 3 * 18, 79, 17).build(); b.active = which != i; addRenderableWidget(b); }
        y += 74; float[] h = hsb(); hsb("Hue", h, 0); hsb("Saturation", h, 1); hsb("Brightness", h, 2);
        box = new EditBox(font, x + 1, y + 1, 78, 16, t("Color code")); box.setMaxLength(7); box.setValue(String.format("#%06X", get()));
        box.setResponder(s -> { try { if (s.length() == 7) set(Integer.parseInt(s.substring(1), 16)); } catch (NumberFormatException e) { /* still typing */ } }); addRenderableWidget(box);
        Button b = Button.builder(t(which < 6 ? "Same as the body" : "Same as the second"), q -> { p.paint[which - 3] = -1; rebuildWidgets(); }).bounds(x + 82, y, 157, 18).build(); b.active = which > 2 && p.paint[which - 3] >= 0; addRenderableWidget(b); y += 21;
    }
    private int get(int i) { return i == 0 ? p.color : i == 1 ? p.accent : i == 2 ? p.item : p.paint[i - 3] >= 0 ? p.paint[i - 3] : i < 6 ? p.color : p.item; }
    private int get() { return get(which); }
    private void set(int c) { if (which == 0) p.color = c; else if (which == 1) p.accent = c; else if (which == 2) p.item = c; else p.paint[which - 3] = c; }
    private float[] hsb() { int c = get(); return Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null); }
    private void hsb(String name, float[] h, int i) {
        addRenderableWidget(new AbstractSliderButton(left(), y, WIDE - 1, 16, t(name + ": " + Math.round(h[i] * 100) + "%"), h[i]) {
            @Override protected void updateMessage() { setMessage(t(name + ": " + Math.round(value * 100) + "%")); }
            @Override protected void applyValue() { h[i] = (float) value; set(Color.HSBtoRGB(h[0], h[1], h[2]) & 0xFFFFFF); if (box != null) box.setValue(String.format("#%06X", get())); }
        }); y += 18;
    }

    // ---- sharing and keeping

    private void share(int x) {
        box = new EditBox(font, x + 1, y + 1, WIDE - 3, 18, t("Share code")); box.setMaxLength(160); box.setValue(p.code()); addRenderableWidget(box); y += 23;
        addRenderableWidget(Button.builder(t("Copy"), q -> { minecraft.keyboardHandler.setClipboard(p.code()); note = "Copied. Send it to a friend!"; }).bounds(x, y, 119, 18).build());
        addRenderableWidget(Button.builder(t("Use code"), q -> { String s = box.getValue().equals(p.code()) ? minecraft.keyboardHandler.getClipboard() : box.getValue(); StickProfile n = StickProfile.parse(s); if (n == null) note = "That's not a stick code"; else { p = n; note = ""; rebuildWidgets(); } }).bounds(x + 121, y, 119, 18).build()); y += 25;
        toggle("Be a stick figure", () -> p.enabled, v -> p.enabled = v, 0);
    }
    private Path file() { return net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("config/stickcraft-wardrobe.txt"); }
    private void load() { try { for (String s : Files.readAllLines(file())) if (StickProfile.parse(s) != null) kept.add(s.trim()); } catch (Exception e) { /* nothing kept yet */ } }
    private void store() { try { Files.createDirectories(file().getParent()); Files.write(file(), kept); } catch (Exception e) { StickCraft.LOG.warn("Couldn't keep your wardrobe", e); } }
    private void back() { if (undo.isEmpty()) return; now = undo.pop(); p = StickProfile.parse(now); drawing = false; rebuildWidgets(); }

    // ---- hands on

    private boolean dot(double mx, double my, boolean first) {
        int c = (int) Math.floor((mx - left()) / 14), r = (int) Math.floor((my - top) / 14); if (!drawing || c < 0 || r < 0 || c > 11 || r > 11) return false;
        int bit = 1 << 11 - c; if (first) brush = (p.drawn[r] & bit) != 0 ? 0 : 1; if (brush == 1) p.drawn[r] |= bit; else p.drawn[r] &= ~bit; return true;
    }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (dot(mx, my, true)) return true;
        int i = tile(mx, my);
        if (i >= 0) {
            if (tab == 5 && sub[5] == 1 && b == 1) { kept.remove(i); store(); rebuildWidgets(); return true; }
            if (tab == 3 && sub[3] == 2 && i == 5 && !fire()) { note = "Flames: earn the Fire power first"; return true; }
            pick().set.accept(i); note = ""; minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1)); rebuildWidgets(); return true;
        }
        if (tab == 4) for (int k = 0; k < QUICK.length; k++) if (mx >= left() + k * 20 && mx < left() + k * 20 + 18 && my >= y && my < y + 14) { set(QUICK[k]); rebuildWidgets(); return true; }
        return super.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseReleased(double x, double yy, int b) { brush = -1; return super.mouseReleased(x, yy, b); }
    @Override public boolean mouseDragged(double x, double yy, int b, double dx, double dy) { if (brush >= 0) { dot(x, yy, false); return true; } if (x > left() + WIDE + 2 && getFocused() == null | !isDragging()) { spin += dx * 0.02; return true; } return super.mouseDragged(x, yy, b, dx, dy); }
    @Override public boolean mouseScrolled(double x, double yy, double a, double d) { int s = Math.max(0, Math.min(scroll - (int) Math.signum(d), lines() - rows())); if (s != scroll) { scroll = s; return true; } return super.mouseScrolled(x, yy, a, d); }
    @Override public boolean keyPressed(int k, int s, int m) { if (k == 90 && hasControlDown() && !(getFocused() instanceof EditBox)) { back(); return true; } return super.keyPressed(k, s, m); }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        long at = System.nanoTime(); double dt = Math.min(0.05, (at - last) / 1e9); last = at; time += dt;
        if (!isDragging() && brush < 0) { String c = p.code(); if (!c.equals(now)) { undo.push(now); if (undo.size() > 100) undo.removeLast(); now = c; } }
        g.drawCenteredString(font, title, width / 2, 7, 0xFFFFFF); int x = left(), over = tile(mx, my); Pick k = pick();
        quiet.time = time; calm.update(p, quiet, dt);
        if (k != null && !drawing) for (int r = 0; r < rows(); r++) for (int c = 0; c < 5; c++) {
            int i = (r + scroll) * 5 + c; if (i >= k.of.length) break;
            int tx = x + c * (tw + 2), ty = top + r * (th + 2); StickProfile q = as(k, i); StickRig use = calm; boolean own = tab == 3 && sub[3] < 3 || tab == 5;
            if (own) { if (many[i % 32] == null) many[i % 32] = new StickRig(); use = many[i % 32]; in.time = time + i; in.ground = true; in.vy = 0; in.attack = -1; in.fight = false; in.move = StickRig.Move.NONE; in.forward = tab == 3 && sub[3] != 1 ? 5.2 : 0; use.update(q, in, dt); }
            boolean locked = tab == 3 && sub[3] == 2 && i == 5 && !fire();
            Tiles.frame(g, tx, ty, tw, th, k.get.getAsInt() == i, over == i); Tiles.figure(g, q, use, time, tx + 1, ty + 1, tw - 2, th - (k.of[i].isEmpty() ? 2 : 9), k.middle * (k.span < 2 && tab != 5 && k.middle > 1 ? (calm.head.y + 0.02) / 1.76 : 1), k.span, k.turn);
            if (!k.of[i].isEmpty()) Tiles.label(g, font, locked ? k.of[i] + " (locked)" : k.of[i], tx, ty + th - 7, tw, locked ? 0xFF8888 : 0xFFFFFF);
        }
        if (k != null && !drawing && lines() > rows()) { int h = rows() * (th + 2) - 2, b = Math.max(10, h * rows() / lines()), o = (h - b) * scroll / Math.max(1, lines() - rows()); g.fill(x + WIDE + 1, top, x + WIDE + 3, top + h, 0x60000000); g.fill(x + WIDE + 1, top + o, x + WIDE + 3, top + o + b, 0xC0FFFFFF); }
        if (drawing) { for (int r = 0; r < 12; r++) for (int c = 0; c < 12; c++) { boolean on = (p.drawn[r] >> 11 - c & 1) != 0; g.fill(x + c * 14, top + r * 14, x + c * 14 + 13, top + r * 14 + 13, on ? 0xFF000000 | p.accent : 0x60FFFFFF & (0xFF000000 | p.color) | 0x50000000); } }
        if (tab == 4) { for (int i = 0; i < 12; i++) { int sx = x + i % 3 * 80 + 4, sy = y - 149 + i / 3 * 18 + 4; g.pose().pushPose(); g.pose().translate(0, 0, 10); g.fill(sx, sy, sx + 9, sy + 9, 0xFF000000); g.fill(sx + 1, sy + 1, sx + 8, sy + 8, 0xFF000000 | get(i)); g.pose().popPose(); } for (int i = 0; i < QUICK.length; i++) { g.fill(x + i * 20, y, x + i * 20 + 18, y + 14, 0xFF000000); g.fill(x + i * 20 + 1, y + 1, x + i * 20 + 17, y + 13, 0xFF000000 | QUICK[i]); } }
        if (!note.isEmpty()) g.drawCenteredString(font, note, mid(), 44, 0xFFE08A);
        // the big one
        double c = time % 2.2;
        in.time = time; in.ground = true; in.forward = show == 1 ? 2.6 : show == 2 ? 5.6 : 0; in.vy = 0; in.attack = -1; in.fight = show == 3; in.move = StickRig.Move.NONE; in.headPitch = 0;
        if (show == 3) { double a = time * 2.2; if (a % 6 < 4) { in.attack = (int) (a % 6); in.attackT = a % 1; } }
        if (show == 4) { double a = time % 1.4; in.forward = 3; in.ground = a > 0.85; in.vy = in.ground ? 0 : 9 - a * 22; if (a > 0.3 && a < 0.8) { in.move = StickRig.Move.FLIP; in.moveTime = a - 0.3; } }
        if (show == 5) { in.ground = c > 0.9; in.vy = in.ground ? 0 : -c * 26; }
        rig.update(p, in, dt);
        int l = x + WIDE + 6, w = Math.min(170, width - l - 4), t = 40, b = height - 30; double sp = 2.75;
        g.fill(l, t, l + w, b, 0x50000000); g.fill(l + w / 6, b - 9, l + w - w / 6, b - 8, 0x80FFFFFF);
        double fit = Math.max(sp, sp * (b - t) / Math.max(1, w * 1.55)); Tiles.figure(g, p, rig, time, l, t, w, b - t, fit / 2 - 0.05 - 9 * fit / (b - t) + 0.05, fit / (p.tall / 100.0), spin);
    }
    @Override public boolean isPauseScreen() { return false; }
}
