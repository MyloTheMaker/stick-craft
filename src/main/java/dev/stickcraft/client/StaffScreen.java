package dev.stickcraft.client;

import dev.stickcraft.Net;
import dev.stickcraft.StickCraft;
import dev.stickcraft.item.BlockStaff;
import dev.stickcraft.item.CommandStaff;
import dev.stickcraft.item.GoldStaff;
import dev.stickcraft.item.Staffs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** A staff's powers, and the block in its holder. */
final class StaffScreen extends Screen {
    private static final Map<String, Item> ICON = Map.ofEntries(Map.entry("barrage", Items.COBBLESTONE), Map.entry("lightning", Items.LIGHTNING_ROD), Map.entry("levitate", Items.SHULKER_SHELL), Map.entry("freeze", Items.PACKED_ICE), Map.entry("giant", Items.RED_MUSHROOM), Map.entry("clones", Items.ARMOR_STAND), Map.entry("fireball", Items.FIRE_CHARGE), Map.entry("arrows", Items.ARROW), Map.entry("hold", Items.LEAD), Map.entry("push", Items.WIND_CHARGE), Map.entry("raise", Items.BRICK_WALL), Map.entry("shield", Items.SHIELD), Map.entry("blink", Items.ENDER_PEARL), Map.entry("bless", Items.GOLDEN_APPLE), Map.entry("curse", Items.FERMENTED_SPIDER_EYE), Map.entry("build", Items.SCAFFOLDING),
        Map.entry("beam", Items.END_ROD), Map.entry("worlds", Items.GRASS_BLOCK), Map.entry("hole", Items.ENDER_EYE), Map.entry("meteors", Items.MAGMA_BLOCK), Map.entry("stop", Items.CLOCK), Map.entry("shatter", Items.MACE), Map.entry("warp", Items.CHORUS_FRUIT), Map.entry("flames", Items.BLAZE_POWDER), Map.entry("ghast", Items.GHAST_TEAR), Map.entry("eruption", Items.LAVA_BUCKET), Map.entry("inferno", Items.CAMPFIRE), Map.entry("seekers", Items.SHULKER_SHELL), Map.entry("warpshort", Items.ENDER_PEARL), Map.entry("breath", Items.DRAGON_BREATH), Map.entry("gravity", Items.FEATHER), Map.entry("wave", Items.WATER_BUCKET), Map.entry("bubble", Items.PUFFERFISH), Map.entry("tridents", Items.TRIDENT), Map.entry("whirlpool", Items.NAUTILUS_SHELL),
        Map.entry("place", Items.BRICKS), Map.entry("area", Items.STRUCTURE_BLOCK), Map.entry("delete", Items.LAVA_BUCKET), Map.entry("copy", Items.WRITABLE_BOOK), Map.entry("command", Items.COMMAND_BLOCK), Map.entry("heal", Items.ENCHANTED_GOLDEN_APPLE), Map.entry("flight", Items.ELYTRA), Map.entry("god", Items.TOTEM_OF_UNDYING), Map.entry("creative", Items.CRAFTING_TABLE), Map.entry("time", Items.DAYLIGHT_DETECTOR), Map.entry("weather", Items.WATER_BUCKET), Map.entry("freezeall", Items.BLUE_ICE), Map.entry("purge", Items.ZOMBIE_HEAD), Map.entry("undo", Items.RECOVERY_COMPASS));
    private static final int T = 22, WIDE = 14;
    private static String typed = "";
    private final InteractionHand hand; private EditBox search, command; private int from, x0, y0, blocksAt, high; private List<Block> blocks = List.of();
    StaffScreen(InteractionHand h) { super(Component.translatable("stickcraft.staff.powers")); hand = h; }

    private ItemStack staff() { return minecraft.player.getItemInHand(hand); }
    private CommandStaff powers() { return staff().getItem() instanceof CommandStaff c ? c : null; }
    private boolean gold() { return staff().getItem() instanceof GoldStaff && GoldStaff.allowed(minecraft.player); }
    private void tell(int what, String text) { PacketDistributor.sendToServer(new Net.Staff(hand == InteractionHand.OFF_HAND, what, text)); minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1)); }
    private int rows() { return gold() ? 3 : 2; }

    @Override protected void init() {
        int p = powers() == null ? 0 : (powers().modes() + WIDE - 1) / WIDE; boolean g = gold();
        high = 14 + p * T + 28 + 12 + (g ? 20 : 0) + rows() * T + (g ? 24 : 0);
        x0 = width / 2 - WIDE * T / 2; y0 = Math.max(4, height / 2 - high / 2); blocksAt = y0 + 14 + p * T + 28 + 12 + (g ? 20 : 0);
        if (g) {
            String was = search == null ? "" : search.getValue();
            search = addRenderableWidget(new EditBox(font, x0, blocksAt - 19, WIDE * T - 2, 16, Component.translatable("stickcraft.staff.search"))); search.setHint(Component.translatable("stickcraft.staff.search")); search.setValue(was); search.setResponder(s -> { from = 0; find(); });
            command = addRenderableWidget(new EditBox(font, x0, blocksAt + rows() * T + 4, WIDE * T - 2, 16, Component.translatable("stickcraft.staff.command"))); command.setMaxLength(250); command.setHint(Component.translatable("stickcraft.staff.command")); command.setValue(typed); command.setResponder(s -> typed = s);
        }
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("stickcraft.look"), b -> { if (command != null) tell(3, command.getValue()); minecraft.setScreen(new StaffLookScreen(hand, this)); }).bounds(x0 + WIDE * T - 60, y0 - 3, 60, 15).build());
        find();
    }
    private void find() {
        Set<Block> all = new LinkedHashSet<>();
        if (gold()) {
            String q = search.getValue().toLowerCase(Locale.ROOT).trim(); all.add(Blocks.AIR);
            for (Block b : BuiltInRegistries.BLOCK) if (b.asItem() != Items.AIR && (q.isEmpty() || BuiltInRegistries.BLOCK.getKey(b).toString().contains(q.replace(' ', '_')) || b.getName().getString().toLowerCase(Locale.ROOT).contains(q))) all.add(b);
        } else {
            if (Staffs.inside(staff()) != Blocks.AIR) all.add(Blocks.AIR);
            for (int i = 0; i < minecraft.player.getInventory().getContainerSize(); i++) { ItemStack s = minecraft.player.getInventory().getItem(i); if (Staffs.fits(s) && ((BlockItem) s.getItem()).getBlock() != Staffs.inside(staff())) all.add(((BlockItem) s.getItem()).getBlock()); }
        }
        blocks = new ArrayList<>(all);
    }
    @Override public void tick() {
        if (!Staffs.is(staff())) { onClose(); return; }
        int n = blocks.size(); boolean had = powers() != null; if (!gold()) find();
        if (n != blocks.size() || had != shown) { shown = had; rebuildWidgets(); }
    }
    private boolean shown;

    private int power(double mx, double my) { CommandStaff c = powers(); if (c == null || mx < x0 || my < y0 + 14) return -1; int i = (int) (mx - x0) / T + (int) (my - y0 - 14) / T * WIDE; return (mx - x0) / T < WIDE && i < c.modes() ? i : -1; }
    private int block(double mx, double my) { if (mx < x0 || my < blocksAt || mx >= x0 + WIDE * T || my >= blocksAt + rows() * T) return -1; int i = from * WIDE + (int) (mx - x0) / T + (int) (my - blocksAt) / T * WIDE; return i < blocks.size() ? i : -1; }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        int p = power(mx, my), b = block(mx, my);
        if (p >= 0) { tell(1, "" + p); onClose(); return true; }
        if (b >= 0) { Block q = blocks.get(b); tell(gold() && button == 1 ? 2 : 0, q == Blocks.AIR && !(gold() && button == 1) ? "" : BuiltInRegistries.BLOCK.getKey(q).toString()); return true; }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) { from = Math.max(0, Math.min((blocks.size() - 1) / WIDE - rows() + 1, from - (int) Math.signum(sy))); return true; }

    private void tile(GuiGraphics g, int x, int y, ItemStack i, boolean on, boolean over) {
        g.fill(x, y, x + T - 1, y + T - 1, on ? 0xD0A87818 : over ? 0xC0606060 : 0xA0383838);
        g.renderItem(i, x + 2, y + 2);
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); g.fill(x0 - 8, y0 - 6, x0 + WIDE * T + 7, y0 + high + 6, 0xC0101014); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); ItemStack s = staff(); if (!Staffs.is(s)) return;
        g.drawCenteredString(font, s.getHoverName(), width / 2, y0 + 2, 0xFFD35A);
        CommandStaff c = powers(); int over = power(mx, my), b = block(mx, my), line = y0 + 16;
        if (c != null) {
            for (int i = 0; i < c.modes(); i++) tile(g, x0 + i % WIDE * T, y0 + 14 + i / WIDE * T, new ItemStack(ICON.getOrDefault(c.key(i), Items.NETHER_STAR)), c.mode(s) == i, over == i);
            line += (c.modes() + WIDE - 1) / WIDE * T; String k = "stickcraft.mode." + c.key(over >= 0 ? over : c.mode(s));
            g.drawString(font, Component.translatable(k), x0, line, 0xFFFFFF); g.drawString(font, Component.translatable(k + ".about"), x0, line + 11, 0xC4C4C4);
        } else if (b < 0) { Block in = Staffs.inside(s); g.drawWordWrap(font, Component.translatable(in == Blocks.AIR ? "stickcraft.staff.empty" : BlockStaff.kind(in).key()), x0, line, WIDE * T, 0xC4C4C4); }
        if (b >= 0 && over < 0) { // what it would do
            Block q = blocks.get(b); g.fill(x0 - 2, line - 2, x0 + WIDE * T, line + 21, 0xF0101010); boolean out = q == Blocks.AIR && !gold();
            g.drawString(font, out ? Component.translatable("stickcraft.staff.out") : q.getName(), x0, line, 0xFFFFFF); if (!gold() && !out) g.drawString(font, q == Blocks.COMMAND_BLOCK ? new ItemStack(StickCraft.STAFF.get()).getHoverName() : q instanceof dev.stickcraft.item.CoreBlock k ? StickCraft.STAFFS[k.world].get().getDescription() : Component.translatable(BlockStaff.kind(q).key()), x0, line + 11, 0xC4C4C4);
            else if (gold()) g.drawString(font, Component.translatable("stickcraft.staff.pick"), x0, line + 11, 0xC4C4C4);
        }
        int y = blocksAt - (gold() ? 31 : 12); g.drawString(font, gold() ? Component.translatable("stickcraft.staff.building", GoldStaff.builds(s).getName()) : Component.translatable("stickcraft.staff.inside"), x0, y, 0xFFD35A);
        for (int i = from * WIDE; i < Math.min(blocks.size(), (from + rows()) * WIDE); i++) { Block q = blocks.get(i); tile(g, x0 + i % WIDE * T, blocksAt + (i / WIDE - from) * T, q == Blocks.AIR ? new ItemStack(Items.BARRIER) : new ItemStack(q), gold() && (q == Staffs.inside(s) || q == GoldStaff.builds(s)), b == i); }
        if (blocks.isEmpty() || blocks.size() == 1 && blocks.get(0) == Blocks.AIR && !gold()) g.drawString(font, Component.translatable("stickcraft.staff.none"), x0 + (blocks.isEmpty() ? 0 : T + 6), blocksAt + 7, 0xC4C4C4);
    }
    @Override public void onClose() { if (command != null) tell(3, command.getValue()); super.onClose(); }
    @Override public boolean isPauseScreen() { return false; }
}
