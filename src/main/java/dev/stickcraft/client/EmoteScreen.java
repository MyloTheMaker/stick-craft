package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.rig.StickRig;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class EmoteScreen extends Screen {
    EmoteScreen() { super(Component.translatable("key.stickcraft.emote")); }
    @Override protected void init() {
        for (int i = 0; i < StickRig.EMOTES.length; i++) {
            int n = i; double a = 2 * Math.PI * i / StickRig.EMOTES.length;
            addRenderableWidget(Button.builder(Component.literal((i < 9 ? i + 1 + " " : "") + StickRig.EMOTES[i]), b -> go(n)).bounds((int) (width / 2 + Math.sin(a) * 126) - 40, (int) (height / 2 - Math.cos(a) * 92) - 10, 80, 20).build());
        }
    }
    private void go(int n) { ClientNet.act(Net.EMOTE, n); Anim.of(minecraft.player).start(Net.EMOTE, n); onClose(); }
    @Override public boolean keyPressed(int k, int s, int m) { if (k >= 49 && k <= 57 && k - 49 < StickRig.EMOTES.length) { go(k - 49); return true; } if (ClientEvents.EMOTE.matches(k, s)) { onClose(); return true; } return super.keyPressed(k, s, m); }
    @Override public void renderBackground(net.minecraft.client.gui.GuiGraphics g, int x, int y, float pt) {}
    @Override public boolean isPauseScreen() { return false; }
}
