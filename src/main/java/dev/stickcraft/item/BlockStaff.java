package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

/** A staff with any block at all in its holder, also those of other mods. What it does depends on the block. */
public class BlockStaff extends Item {
    public enum Kind {
        TNT(40), ANVIL(60), MAGMA(20), BONE(8), LAPIS(8), REDSTONE(200), GOLD(400), NETHERITE(60), DIAMOND(24), EMERALD(1200), ICE(120), SLIME(16), SPONGE(16), LIGHT(200), OBSIDIAN(260), NOTE(30), DISPENSER(24), BEACON(30), CHANCE(60), BLINK(20), THROW(14);
        final int wait; Kind(int w) { wait = w; }
        public String key() { return "stickcraft.inside." + name().toLowerCase(Locale.ROOT); }
    }
    public BlockStaff(Properties p) { super(p); }

    public static Kind kind(Block b) {
        BlockState s = b.defaultBlockState();
        if (b == Blocks.TNT) return Kind.TNT;
        if (s.is(BlockTags.ANVIL)) return Kind.ANVIL;
        if (b == Blocks.MAGMA_BLOCK || s.is(BlockTags.CAMPFIRES)) return Kind.MAGMA;
        if (b == Blocks.BONE_BLOCK || b == Blocks.GRASS_BLOCK || b == Blocks.MOSS_BLOCK || s.is(BlockTags.LEAVES)) return Kind.BONE;
        if (b == Blocks.LAPIS_BLOCK) return Kind.LAPIS;
        if (b == Blocks.REDSTONE_BLOCK) return Kind.REDSTONE;
        if (b == Blocks.GOLD_BLOCK) return Kind.GOLD;
        if (b == Blocks.NETHERITE_BLOCK) return Kind.NETHERITE;
        if (b == Blocks.DIAMOND_BLOCK || b == Blocks.AMETHYST_BLOCK) return Kind.DIAMOND;
        if (b == Blocks.EMERALD_BLOCK) return Kind.EMERALD;
        if (s.is(BlockTags.ICE) || b == Blocks.SNOW_BLOCK || b == Blocks.BLUE_ICE) return Kind.ICE;
        if (b == Blocks.SLIME_BLOCK || b == Blocks.HAY_BLOCK) return Kind.SLIME;
        if (b == Blocks.SPONGE || b == Blocks.WET_SPONGE) return Kind.SPONGE;
        if (b == Blocks.OBSIDIAN) return Kind.OBSIDIAN;
        if (b == Blocks.NOTE_BLOCK || b == Blocks.JUKEBOX || b == Blocks.SCULK_SHRIEKER) return Kind.NOTE;
        if (b == Blocks.DISPENSER || b == Blocks.DROPPER || b == Blocks.TARGET) return Kind.DISPENSER;
        if (b == Blocks.BEACON) return Kind.BEACON;
        if (b == StickCraft.CHANCE.get()) return Kind.CHANCE;
        if (b == Blocks.END_STONE || b == Blocks.PURPUR_BLOCK || b == Blocks.CRYING_OBSIDIAN || b == Blocks.RESPAWN_ANCHOR) return Kind.BLINK;
        return s.getLightEmission() >= 14 ? Kind.LIGHT : Kind.THROW;
    }
    private static float hard(Block b) { float h = b.defaultBlockState().getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); return h < 0 ? 12 : Math.min(h, 12); }

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h); Block b = Staffs.inside(s);
        if (p.isSecondaryUseActive() || b == Blocks.AIR) { if (l.isClientSide) dev.stickcraft.client.ClientNet.openStaff(h); return InteractionResultHolder.sidedSuccess(s, l.isClientSide); }
        if (l instanceof ServerLevel sl && !power(sl, p, b, CommandStaff.aim(p, 32))) return InteractionResultHolder.fail(s);
        p.getCooldowns().addCooldown(this, kind(b).wait);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    private static void give(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> m, int ticks, int level) { e.addEffect(new MobEffectInstance(m, ticks, level)); }
    /** Takes one of these, unless it's free anyway. */
    private static boolean pay(Player p, ItemLike i) {
        if (p.getAbilities().instabuild || p.getInventory().clearOrCountMatchingItems(q -> q.is(i.asItem()), 1, p.inventoryMenu.getCraftSlots()) > 0) return true;
        p.displayClientMessage(Component.translatable("stickcraft.staff.needs", i.asItem().getDescription()), true); return false;
    }

    /** False if nothing came of it. */
    public static boolean power(ServerLevel l, Player p, Block b, Vec3 at) {
        l.playSound(null, p.blockPosition(), b.defaultBlockState().getSoundType().getPlaceSound(), SoundSource.PLAYERS, 0.8f, 0.7f);
        switch (kind(b)) {
            case TNT -> { Vec3 f = Spells.hand(p), v = p.getLookAngle().scale(1.25).add(0, 0.2, 0); PrimedTnt t = new PrimedTnt(l, f.x, f.y, f.z, p); t.setDeltaMovement(v); t.setFuse(45); l.addFreshEntity(t); l.playSound(null, p.blockPosition(), SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 1, 1); }
            case ANVIL -> { for (int i = 0; i < 3; i++) { int n = i; dev.stickcraft.Later.in(i * 5, () -> Hurled.launch(l, p, b.defaultBlockState(), at.add((n - 1) * 1.1, 9, 0), at.add((n - 1) * 1.1, 0, 0), 12, v -> l.playSound(null, BlockPos.containing(v), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 0.9f))); } }
            case MAGMA -> Spells.fireball(l, p, at, 2.5, 7);
            case BONE -> {
                Vec3 eye = p.getEyePosition(); var hit = l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(16)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p)); BlockPos o = hit.getBlockPos(); boolean any = false;
                if (!p.mayBuild()) return false;
                for (BlockPos q : BlockPos.betweenClosed(o.offset(-1, 0, -1), o.offset(1, 0, 1))) if (l.mayInteract(p, q) && BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), l, q, p)) { l.levelEvent(1505, q, 15); any = true; }
                return any;
            }
            case LAPIS -> { if (!pay(p, Items.LAPIS_LAZULI)) return false; ExperienceOrb.award(l, p.position().add(p.getLookAngle().scale(1.5)), 5); }
            case REDSTONE -> { give(p, MobEffects.MOVEMENT_SPEED, 240, 2); give(p, MobEffects.DIG_SPEED, 240, 1); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(0.5), p.getZ(), 24, 0.4, 0.6, 0.4, 0.3); }
            case GOLD -> { give(p, MobEffects.ABSORPTION, 600, 2); l.sendParticles(ParticleTypes.WAX_ON, p.getX(), p.getY(0.5), p.getZ(), 30, 0.5, 0.7, 0.5, 2); }
            case NETHERITE -> Sticks.slam(p, 5, 10);
            case DIAMOND -> { for (int i = -1; i <= 1; i++) Hurled.launch(l, p, b.defaultBlockState(), Spells.hand(p).add(0, i * 0.5 + 0.5, 0), at.add(0, i * 0.6 + 0.5, 0), 8, null); }
            case EMERALD -> { give(p, MobEffects.HERO_OF_THE_VILLAGE, 1200, 1); l.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY(0.5), p.getZ(), 24, 0.5, 0.7, 0.5, 0); }
            case ICE -> CommandStaff.cast(l, p, 3, at);
            case SLIME -> { Sticks.fling(p, new Vec3(p.getLookAngle().x * 0.5, 1.35, p.getLookAngle().z * 0.5)); give(p, MobEffects.SLOW_FALLING, 70, 0); p.resetFallDistance(); l.playSound(null, p.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1, 1); }
            case SPONGE -> {
                int n = 0; if (!p.mayBuild()) return false;
                for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(at).offset(-5, -5, -5), BlockPos.containing(at).offset(5, 5, 5))) if (l.getBlockState(q).getBlock() instanceof LiquidBlock && l.getFluidState(q).is(FluidTags.WATER) && l.mayInteract(p, q)) { l.setBlock(q, Blocks.AIR.defaultBlockState(), 3); n++; }
                if (n == 0) return false; l.playSound(null, BlockPos.containing(at), SoundEvents.SPONGE_ABSORB, SoundSource.PLAYERS, 1, 1);
            }
            case LIGHT -> { give(p, MobEffects.NIGHT_VISION, 1200, 0); for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32), e -> e != p)) give(e, MobEffects.GLOWING, 300, 0); }
            case OBSIDIAN -> Spells.shield(l, p, 160);
            case NOTE -> { Spells.ray(l, p, 20, 9, ParticleTypes.NOTE, false); l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6f, 1.5f); }
            case DISPENSER -> { if (!pay(p, Items.ARROW)) return false; Spells.arrows(l, p, 5); }
            case BEACON -> { Spells.ray(l, p, 40, 10, ParticleTypes.END_ROD, false); l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1, 1.6f); }
            case CHANCE -> { if (!pay(p, StickCraft.PIXEL.get())) return false; Chance.roll(l, p, at, l.random.nextInt(Chance.count())); }
            case BLINK -> { return p instanceof ServerPlayer sp && Spells.blink(sp, 20); }
            default -> Hurled.launch(l, p, b.defaultBlockState(), Spells.hand(p), at, 4 + hard(b) * 0.7f, null);
        }
        return true;
    }

    /** Some help just by being held. */
    @Override public void inventoryTick(ItemStack s, Level l, Entity e, int slot, boolean sel) {
        if (l.isClientSide || !(e instanceof Player p) || l.getGameTime() % 20 != 0 || !sel && p.getOffhandItem() != s) return;
        switch (kind(Staffs.inside(s))) {
            case MAGMA -> p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 50, 0, true, false));
            case GOLD -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 0, true, false));
            case NETHERITE -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 1, true, false));
            case BEACON -> { if (!p.hasEffect(MobEffects.REGENERATION)) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 110, 0, true, false)); }
            default -> {}
        }
    }
    @Override public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity by) {
        switch (kind(Staffs.inside(s))) {
            case MAGMA -> e.igniteForSeconds(5);
            case ICE -> { e.setTicksFrozen(260); give(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 2); }
            case SLIME -> Sticks.fling(e, by.getLookAngle().multiply(1, 0, 1).scale(1.3).add(0, 0.5, 0));
            case ANVIL, NETHERITE, OBSIDIAN -> give(e, MobEffects.MOVEMENT_SLOWDOWN, 30, 3);
            case LIGHT -> give(e, MobEffects.GLOWING, 100, 0);
            default -> {}
        }
        return true;
    }

    @Override public Component getName(ItemStack s) { Block b = Staffs.inside(s); return b == Blocks.AIR ? super.getName(s) : Component.translatable("item.stickcraft.staff.of", b.getName()); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) {
        Block b = Staffs.inside(s);
        if (b == Blocks.AIR) { out.add(Component.translatable("stickcraft.staff.empty").withStyle(ChatFormatting.GRAY)); return; }
        out.add(Component.translatable(kind(b).key()).withStyle(ChatFormatting.GOLD)); out.add(Component.translatable("stickcraft.staff.open").withStyle(ChatFormatting.DARK_GRAY));
    }
}
