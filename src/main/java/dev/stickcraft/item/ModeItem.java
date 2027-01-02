package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A tool with several modes: sneak and use it for the next one. */
public abstract class ModeItem extends Item {
    private final String[] modes;
    protected ModeItem(Properties p, String... modes) { super(p); this.modes = modes; }

    public int mode(ItemStack s) { return Math.floorMod(s.getOrDefault(StickCraft.MODE.get(), 0), modes.length); }
    public String key(int mode) { return modes[mode]; }
    public int modes() { return modes.length; }
    private Component modeName(ItemStack s) { return Component.translatable("stickcraft.mode." + modes[mode(s)]); }

    protected abstract InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s);

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        if (!p.isSecondaryUseActive()) return act(l, p, h, s);
        s.set(StickCraft.MODE.get(), (mode(s) + 1) % modes.length);
        if (l.isClientSide) p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 1.4f);
        else p.displayClientMessage(Component.empty().append(modeName(s).copy().withStyle(ChatFormatting.GOLD)).append(" - ").append(Component.translatable("stickcraft.mode." + modes[mode(s)] + ".about")), true);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    @Override public Component getName(ItemStack s) { return super.getName(s).copy().append(" (").append(modeName(s)).append(")"); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) {
        for (int i = 0; i < modes.length; i++) out.add(Component.literal(i == mode(s) ? "> " : "  ").append(Component.translatable("stickcraft.mode." + modes[i])).append(": ").append(Component.translatable("stickcraft.mode." + modes[i] + ".about")).withStyle(i == mode(s) ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        out.add(Component.translatable("stickcraft.switch").withStyle(ChatFormatting.DARK_GRAY));
    }
}
