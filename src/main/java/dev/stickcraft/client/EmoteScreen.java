package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Every emote, being done. */
final class EmoteScreen extends Screen {
    private static final int W = 54, H = 48;
    private final StickRig[] rigs = new StickRig[StickRig.EMOTES.length]; private final StickRig.In in = new StickRig.In(); private double time; private long last = System.nanoTime();
    EmoteScreen() { super(Component.translatable("key.stickcraft.emote")); }
    private int cols() { return Math.max(4, Math.min(7, (width - 20) / (W + 3))); }
    private int x(int i) { return width / 2 - cols() * (W + 3) / 2 + i % cols() * (W + 3); }
    private int y(int i) { return height / 2 - ((StickRig.EMOTES.length - 1) / cols() + 1) * (H + 3) / 2 + i / cols() * (H + 3); }
    private int at(double mx, double my) { for (int i = 0; i < rigs.length; i++) if (mx >= x(i) && my >= y(i) && mx < x(i) + W && my < y(i) + H) return i; return -1; }
    private void go(int n) { ClientNet.act(Net.EMOTE, n); Anim.of(minecraft.player).start(Net.EMOTE, n); onClose(); }
    @Override public boolean mouseClicked(double x, double y, int b) { int n = at(x, y); if (n >= 0) { go(n); return true; } return super.mouseClicked(x, y, b); }
    @Override public boolean keyPressed(int k, int s, int m) { if (k >= 49 && k <= 57) { go(k - 49); return true; } if (ClientEvents.EMOTE.matches(k, s)) { onClose(); return true; } return super.keyPressed(k, s, m); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.nanoTime(); double dt = Math.min(0.05, (now - last) / 1e9); last = now; time += dt; int over = at(mx, my);
        for (int i = 0; i < rigs.length; i++) {
            if (rigs[i] == null) rigs[i] = new StickRig();
            in.time = time + i; in.emote = i; in.emoteT = i == 6 ? time % 1.6 : i == 10 ? time % 3 : time; rigs[i].update(ClientNet.mine, in, dt);
            Tiles.frame(g, x(i), y(i), W, H, false, i == over); Tiles.figure(g, ClientNet.mine, rigs[i], time, x(i), y(i), W, H - 8, i == 6 ? 1.1 : 0.95, 2.3, 0.6);
            Tiles.label(g, font, (i < 9 ? i + 1 + " " : "") + StickRig.EMOTES[i], x(i), y(i) + H - 7, W, 0xFFFFFF);
        }
    }
    @Override public boolean isPauseScreen() { return false; }
}
