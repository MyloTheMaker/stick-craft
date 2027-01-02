package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.entity.Crew;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.List;

/** Smaller things. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Gear {
    private Gear() {}
    private static Component about(String n) { return Component.translatable("item.stickcraft." + n + ".about").withStyle(ChatFormatting.GRAY); }

    public static class GrappleHook extends Item {
        public GrappleHook(Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(about("grapple_hook")); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            ItemStack s = p.getItemInHand(h);
            if (l instanceof ServerLevel sl) {
                Vec3 eye = p.getEyePosition(), at; LivingEntity e = Spells.target(sl, p, 48);
                if (e != null && (Sticks.foe(p, e) || !(e instanceof Player))) { at = e.getEyePosition(); Vec3 d = p.position().subtract(e.position()); Sticks.fling(e, d.scale(Math.min(0.24, 2.6 / Math.max(1, d.length()))).add(0, 0.35, 0)); }
                else {
                    var b = l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); if (b.getType() == HitResult.Type.MISS) return InteractionResultHolder.fail(s);
                    at = b.getLocation(); Vec3 d = at.subtract(p.position()); double k = d.length(); p.setDeltaMovement(d.scale(Math.min(0.26, 2.9 / Math.max(1, k))).add(0, 0.28 + Math.max(0, d.y) * 0.02, 0)); p.hurtMarked = true; p.resetFallDistance();
                }
                Vec3 from = Spells.hand(p); double k = from.distanceTo(at); for (double x = 0; x < k; x += 0.5) { Vec3 v = from.lerp(at, x / k); sl.sendParticles(ParticleTypes.CRIT, v.x, v.y, v.z, 1, 0, 0, 0, 0); }
                sl.playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1, 1.3f); s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h));
            }
            p.getCooldowns().addCooldown(this, 20); return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
        }
        /** Being pulled along, you don't fall hard. */
        @Override public void inventoryTick(ItemStack s, Level l, Entity e, int i, boolean sel) { if (sel && e.fallDistance > 4) e.fallDistance = 4; }
    }

    public static class MelonSword extends SwordItem {
        public MelonSword(Tier t, Properties p) { super(t, p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(about("melon_sword")); }
    }
    /** A totem in your hands goes first. */
    @SubscribeEvent(priority = EventPriority.HIGH) static void death(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Player p) || p.level().isClientSide || e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Item i = StickCraft.MELON_SWORD.get(); if (!p.isHolding(i) || p.getCooldowns().isOnCooldown(i)) return;
        e.setCanceled(true); p.setHealth(6); p.getCooldowns().addCooldown(i, 6000);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 1)); p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 3)); p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY(0.5), p.getZ(), 80, 0.4, 0.8, 0.4, 0.4); p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1, 1);
    }

    public static class PowderRod extends Item {
        public PowderRod(Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(about("powder_rod")); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            ItemStack s = p.getItemInHand(h); if (l instanceof ServerLevel sl) { Spells.fireball(sl, p, CommandStaff.aim(p, 32), 2, 5); s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h)); }
            p.getCooldowns().addCooldown(this, 20); return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
        }
        @Override public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity by) { e.igniteForSeconds(3); return true; }
        @Override public void postHurtEnemy(ItemStack s, LivingEntity e, LivingEntity by) { s.hurtAndBreak(1, by, EquipmentSlot.MAINHAND); }
    }

    public static class Screwdriver extends Item {
        public Screwdriver(Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(about("screwdriver")); }
        @Override public InteractionResult useOn(UseOnContext c) {
            Level l = c.getLevel(); BlockPos at = c.getClickedPos(); BlockState s = l.getBlockState(at), n = turned(l, at, s); Player p = c.getPlayer();
            if (n == null || p == null || !p.mayBuild() || !l.mayInteract(p, at)) return InteractionResult.PASS;
            if (!l.isClientSide) { l.setBlock(at, n, 3); l.neighborChanged(at, n.getBlock(), at); l.playSound(null, at, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 1, 1.2f); c.getItemInHand().hurtAndBreak(1, p, LivingEntity.getSlotForHand(c.getHand())); }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        /** Null if it doesn't turn: what's made of two halves would come apart. */
        static BlockState turned(Level l, BlockPos at, BlockState s) {
            if (s.hasProperty(BlockStateProperties.BED_PART) || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.EXTENDED) && s.getValue(BlockStateProperties.EXTENDED) || s.hasProperty(BlockStateProperties.CHEST_TYPE) && s.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE || s.getDestroySpeed(l, at) < 0) return null;
            BlockState n = s.hasProperty(BlockStateProperties.FACING) ? s.setValue(BlockStateProperties.FACING, Direction.from3DDataValue((s.getValue(BlockStateProperties.FACING).get3DDataValue() + 1) % 6)) : s.hasProperty(BlockStateProperties.AXIS) ? s.cycle(BlockStateProperties.AXIS) : s.rotate(l, at, Rotation.CLOCKWISE_90);
            return n == s || !n.canSurvive(l, at) ? null : n;
        }
    }

    public static class Crown extends Item implements Equipable {
        public Crown(Properties p) { super(p); }
        @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { return swapWithEquipmentSlot(this, l, p, h); }
        @Override public boolean makesPiglinsNeutral(ItemStack s, LivingEntity e) { return true; }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(about("crown")); }
        @Override public void inventoryTick(ItemStack s, Level l, Entity e, int i, boolean sel) {
            if (l.isClientSide || l.getGameTime() % 40 != 0 || !(e instanceof Player p) || p.getItemBySlot(EquipmentSlot.HEAD) != s) return;
            for (Crew c : l.getEntitiesOfClass(Crew.class, p.getBoundingBox().inflate(24), c -> p.getUUID().equals(c.getOwnerUUID()))) { c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 1, true, false)); c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0, true, false)); }
        }
    }

    public static class Tomatoes extends CropBlock {
        public Tomatoes(Properties p) { super(p); }
        @Override protected ItemLike getBaseSeedId() { return StickCraft.TOMATO_SEEDS.get(); }
    }
}
