package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** What's in the holder of a staff, and how it gets there. */
public final class Staffs {
    private Staffs() {}
    public static boolean is(ItemStack s) { return s.getItem() instanceof BlockStaff || s.getItem() instanceof CommandStaff; }
    /** Air if it's empty. */
    public static Block inside(ItemStack s) {
        Block b = s.get(StickCraft.INSIDE.get());
        if (b != null) return b;
        if (s.getItem() instanceof UltimateWeapon) return StickCraft.CORE.get();
        return s.getItem() instanceof CommandStaff ? Blocks.COMMAND_BLOCK : s.getItem() instanceof ChanceStaff ? StickCraft.CHANCE.get() : Blocks.AIR;
    }
    public static boolean fits(ItemStack s) { return s.getItem() instanceof BlockItem b && !b.getBlock().defaultBlockState().isAir() && s.getComponentsPatch().isEmpty(); }
    public static ItemAttributeModifiers.Builder hits(double damage, double speed) {
        return ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed - 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(StickCraft.id("staff_reach"), 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }

    /** From the staff's screen. what: 0 = this block goes in (nothing: what's in there comes out), 1 = this power, 2 = build with this block, 3 = this is my command. */
    public static void set(ServerPlayer p, InteractionHand h, int what, String text) {
        ItemStack s = p.getItemInHand(h);
        if (!is(s) || p.isSpectator() || !p.isAlive()) return;
        boolean gold = s.getItem() instanceof GoldStaff;
        if (gold && !GoldStaff.allowed(p)) { GoldStaff.sorry(p); return; }
        switch (what) {
            case 0 -> { Block b = block(text); if (b != null) put(p, h, b); }
            case 1 -> { if (s.getItem() instanceof CommandStaff c) try { int m = Integer.parseInt(text); if (m >= 0 && m < c.modes()) s.set(StickCraft.MODE.get(), m); } catch (NumberFormatException e) { /* not from our screen */ } }
            case 2 -> { Block b = block(text); if (gold && b != null) s.set(StickCraft.BUILDS.get(), b); }
            case 3 -> { if (gold) GoldStaff.command(p, text); }
            default -> {}
        }
    }
    private static Block block(String id) {
        if (id.isEmpty()) return Blocks.AIR;
        ResourceLocation r = ResourceLocation.tryParse(id); return r == null ? null : BuiltInRegistries.BLOCK.getOptional(r).orElse(null);
    }

    /** Takes the block from your inventory, and gives back the one that was in there. The staff becomes whatever that makes it. */
    public static boolean put(ServerPlayer p, InteractionHand h, Block b) {
        ItemStack s = p.getItemInHand(h); Block was = inside(s);
        if (was == b) return false;
        boolean free = p.getAbilities().instabuild;
        if (s.getItem() instanceof GoldStaff) { if (b == Blocks.AIR) s.remove(StickCraft.INSIDE.get()); else s.set(StickCraft.INSIDE.get(), b); click(p); return true; }
        if (b != Blocks.AIR) {
            ItemStack from = null;
            for (int i = 0; i < p.getInventory().getContainerSize() && from == null; i++) { ItemStack q = p.getInventory().getItem(i); if (q != s && fits(q) && ((BlockItem) q.getItem()).getBlock() == b) from = q; }
            if (from == null) return false; // not even for free: there are blocks nobody should get this way
            if (!free) from.shrink(1);
        }
        Item to = b == Blocks.COMMAND_BLOCK ? StickCraft.STAFF.get() : b == StickCraft.CORE.get() ? StickCraft.ULTIMATE.get() : StickCraft.BLOCK_STAFF.get();
        ItemStack n = s.transmuteCopy(to); n.remove(StickCraft.MODE.get()); n.remove(StickCraft.INSIDE.get());
        if (to == StickCraft.BLOCK_STAFF.get() && b != Blocks.AIR) n.set(StickCraft.INSIDE.get(), b);
        p.setItemInHand(h, n); click(p);
        if (!free && was != Blocks.AIR) { ItemStack back = new ItemStack(was); if (!back.isEmpty() && !p.getInventory().add(back)) p.drop(back, false); }
        return true;
    }
    private static void click(ServerPlayer p) { p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 1, 0.9f); }
}
