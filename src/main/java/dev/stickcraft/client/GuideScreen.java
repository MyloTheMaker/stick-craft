package dev.stickcraft.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A short guide, a page at a time. */
final class GuideScreen extends Screen {
    private static final String[] PAGES = {"start", "moves", "tools", "powers", "world", "desktop"};
    private static int page; private final Screen back;
    GuideScreen(Screen back) { super(Component.translatable("stickcraft.hub.guide")); this.back = back; }
    private int left() { return width / 2 - 160; }
    @Override protected void init() {
        for (int i = 0; i < PAGES.length; i++) { int n = i; Button b = Button.builder(Component.translatable("stickcraft.guide." + PAGES[i]), q -> { page = n; rebuildWidgets(); }).bounds(left(), height / 2 - 76 + i * 23, 84, 20).build(); b.active = page != i; addRenderableWidget(b); }
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose()).bounds(width / 2 - 50, height / 2 + 84, 100, 20).build());
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); int x = left() + 92, y = height / 2 - 76;
        g.fill(x, y, x + 232, y + 148, 0xA0101010); g.drawString(font, Component.translatable("stickcraft.guide." + PAGES[page]), x + 8, y + 8, 0xFFD35A);
        Component[] k = {ClientEvents.EDIT.getTranslatedKeyMessage(), ClientEvents.DASH.getTranslatedKeyMessage(), ClientEvents.GRAB.getTranslatedKeyMessage(), ClientEvents.POWER.getTranslatedKeyMessage(), ClientEvents.EMOTE.getTranslatedKeyMessage(), ClientEvents.VIEW.getTranslatedKeyMessage(), ClientEvents.DESKTOP.getTranslatedKeyMessage()};
        int at = y + 24; for (String s : Component.translatable("stickcraft.guide." + PAGES[page] + ".text", (Object[]) k).getString().split("\n")) { g.drawWordWrap(font, Component.literal(s), x + 8, at, 216, 0xD8D8D8); at += font.wordWrapHeight(s, 216) + 5; }
    }
    @Override public void onClose() { minecraft.setScreen(back); }
    @Override public boolean isPauseScreen() { return false; }
}
