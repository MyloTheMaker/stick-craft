package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.Powers;
import dev.stickcraft.StickCraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Learn powers, and pick the one that's on. */
final class PowersScreen extends Screen {
    private static final Item[] ICON = {Items.BLAZE_POWDER, Items.POWDER_SNOW_BUCKET, Items.WIND_CHARGE, Items.LIGHTNING_ROD, Items.ENDER_PEARL, Items.MACE};
    private final Button[] buttons = new Button[Powers.COUNT];
    PowersScreen() { super(Component.translatable("key.stickcraft.powers")); }
    private int top(int i) { return height / 2 - 96 + i * 33; }

    @Override protected void init() {
        for (int i = 0; i < Powers.COUNT; i++) { int n = i; buttons[i] = addRenderableWidget(Button.builder(Component.empty(), b -> ClientNet.act(Net.CHOOSE, n)).bounds(width / 2 + 60, top(i) + 5, 92, 20).build()); }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 50, height / 2 + 104, 100, 20).build());
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        int bits = ClientNet.powers; boolean free = minecraft.player.getAbilities().instabuild; int have = minecraft.player.getInventory().countItem(StickCraft.PIXEL.get());
        for (int i = 0; i < Powers.COUNT; i++) {
            boolean knows = Powers.knows(bits, i), feat = Powers.feat(bits, i) || free;
            buttons[i].active = knows || feat && (free || have >= Powers.COST[i]);
            buttons[i].setMessage(Component.translatable(knows ? ClientNet.active == i ? "stickcraft.power.on" : "stickcraft.power.off" : feat ? "stickcraft.power.learn" : "stickcraft.power.locked", Powers.COST[i]));
        }
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 110, 0xFFFFFF);
        for (int i = 0; i < Powers.COUNT; i++) {
            int x = width / 2 - 160, y = top(i); boolean knows = Powers.knows(bits, i), feat = Powers.feat(bits, i) || free;
            g.fill(x, y, x + 320, y + 31, ClientNet.active == i ? 0x90705020 : 0x90101010);
            g.renderItem(new ItemStack(ICON[i]), x + 8, y + 7);
            g.drawString(font, Component.translatable("stickcraft.power." + Powers.NAMES[i]), x + 32, y + 3, knows ? 0xFFD35A : 0xDDDDDD);
            g.drawWordWrap(font, Component.translatable("stickcraft.power." + Powers.NAMES[i] + (knows || feat ? ".about" : ".feat")), x + 32, y + 13, 184, 0xA8A8A8);
        }
        for (Button b : buttons) b.render(g, mx, my, pt);
    }
    @Override public boolean isPauseScreen() { return false; }
}
