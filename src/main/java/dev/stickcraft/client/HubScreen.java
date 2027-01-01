package dev.stickcraft.client;

import dev.stickcraft.StickCraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/** Everything StickCraft, behind one key. */
final class HubScreen extends Screen {
    private static final String[] WHAT = {"design", "powers", "emotes", "desktop", "guide", "settings"};
    private ItemStack[] icons;
    HubScreen() { super(Component.literal("StickCraft")); }
    private int x(int i) { return width / 2 - 158 + i % 3 * 108; }
    private int y(int i) { return height / 2 - 52 + i / 3 * 60; }
    @Override protected void init() {
        icons = new ItemStack[]{StickCraft.STYLUS.toStack(), new ItemStack(Items.BLAZE_POWDER), new ItemStack(Items.JUKEBOX), StickCraft.COMPUTER_ITEM.toStack(), new ItemStack(Items.BOOK), new ItemStack(Items.COMPARATOR)};
        Runnable[] go = {() -> minecraft.setScreen(new EditorScreen()), () -> minecraft.setScreen(new PowersScreen()), () -> minecraft.setScreen(new EmoteScreen()), DesktopLink::open, () -> minecraft.setScreen(new GuideScreen(this)), () -> minecraft.setScreen(new ConfigurationScreen(ClientMod.container, this))};
        for (int i = 0; i < WHAT.length; i++) { int n = i; addRenderableWidget(Button.builder(Component.empty(), b -> go[n].run()).bounds(x(i), y(i), 100, 52).build()); }
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 78, 0xFFFFFF);
        for (int i = 0; i < WHAT.length; i++) { g.renderItem(icons[i], x(i) + 42, y(i) + 9); g.drawCenteredString(font, Component.translatable("stickcraft.hub." + WHAT[i]), x(i) + 50, y(i) + 33, 0xFFFFFF); }
    }
    @Override public boolean keyPressed(int k, int s, int m) { if (ClientEvents.EDIT.matches(k, s)) { onClose(); return true; } return super.keyPressed(k, s, m); }
    @Override public boolean isPauseScreen() { return false; }
}
