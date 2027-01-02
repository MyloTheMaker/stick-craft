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
import java.util.Set;

/** A staff with any block at all in its holder, also those of other mods. What it does depends on the block. */
public class BlockStaff extends Item {
    public enum Kind {
        TNT(40), ANVIL(60), MAGMA(20), BONE(8), LAPIS(8), REDSTONE(200), GOLD(400), NETHERITE(60), DIAMOND(24), EMERALD(1200), ICE(120), SLIME(16), SPONGE(16), LIGHT(200), OBSIDIAN(260), NOTE(30), DISPENSER(24), BEACON(30), CHANCE(60), BLINK(20), HONEY(50), CACTUS(30), WOOL(40), GLASS(20), SCULK(160), COPPER(50), IRON(30), PISTON(24), WEB(70), PUMPKIN(160), CAKE(200), BOOKS(600), THROW(14);
        final int wait; Kind(int w) { wait = w; }
        public String key() { return "stickcraft.inside." + name().toLowerCase(Locale.ROOT); }
    }
    public BlockStaff(Properties p) { super(p); }
    @Override public int getEnchantmentValue(ItemStack s) { return 15; }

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
        if (b == Blocks.HONEY_BLOCK || b == Blocks.HONEYCOMB_BLOCK) return Kind.HONEY;
        if (b == Blocks.CACTUS || b == Blocks.POINTED_DRIPSTONE || b == Blocks.DRIPSTONE_BLOCK) return Kind.CACTUS;
        if (s.is(BlockTags.WOOL)) return Kind.WOOL;
        if (s.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS)) return Kind.GLASS;
        if (b == Blocks.SCULK || b == Blocks.SCULK_CATALYST || b == Blocks.SCULK_SENSOR) return Kind.SCULK;
        if (b == Blocks.COPPER_BLOCK || b == Blocks.CUT_COPPER || b == Blocks.LIGHTNING_ROD) return Kind.COPPER;
        if (b == Blocks.IRON_BLOCK || b == Blocks.LODESTONE || b == Blocks.HOPPER) return Kind.IRON;
        if (b == Blocks.PISTON || b == Blocks.STICKY_PISTON) return Kind.PISTON;
        if (b == Blocks.COBWEB) return Kind.WEB;
        if (b == Blocks.PUMPKIN || b == Blocks.CARVED_PUMPKIN || b == Blocks.JACK_O_LANTERN) return Kind.PUMPKIN;
        if (b == Blocks.CAKE || b == Blocks.MELON) return Kind.CAKE;
        if (b == Blocks.BOOKSHELF || b == Blocks.CHISELED_BOOKSHELF || b == Blocks.ENCHANTING_TABLE) return Kind.BOOKS;
        return s.getLightEmission() >= 14 ? Kind.LIGHT : Kind.THROW;
    }
    private static float hard(Block b) { float h = b.defaultBlockState().getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); return h < 0 ? 12 : Math.min(h, 12); }

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h); Block b = Staffs.inside(s);
        if (p.isSecondaryUseActive() || b == Blocks.AIR) { if (l.isClientSide) dev.stickcraft.client.ClientNet.openStaff(h); return InteractionResultHolder.sidedSuccess(s, l.isClientSide); }
        if (l instanceof ServerLevel sl && !power(sl, p, b, CommandStaff.aim(p, 32))) return InteractionResultHolder.fail(s);
        if (l instanceof ServerLevel sl && Set.of(Kind.MAGMA, Kind.DIAMOND, Kind.ICE, Kind.NOTE, Kind.BEACON, Kind.ANVIL, Kind.GLASS, Kind.COPPER, Kind.THROW, Kind.CACTUS, Kind.NETHERITE).contains(kind(b))) Staffs.echo(sl, p, s, () -> power(sl, p, b, CommandStaff.aim(p, 32)));
        Staffs.rest(p, s, kind(b).wait);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    private static void give(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> m, int ticks, int level) { e.addEffect(new MobEffectInstance(m, ticks, level)); }
    /** Takes one of these, unless it's free anyway. */
    private static boolean pay(Player p, ItemLike i) {
        if (p.getAbilities().instabuild || p.getInventory().clearOrCountMatchingItems(q -> q.is(i.asItem()), 1, p.inventoryMenu.getCraftSlots()) > 0) return true;
        p.displayClientMessage(Component.translatable("stickcraft.staff.needs", i.asItem().getDescription()), true); return false;
    }

    /** For mobs: whatever of it is a weapon. */
    public static void fight(ServerLevel l, LivingEntity by, Block b, Vec3 at) {
        switch (kind(b)) {
            case MAGMA -> Spells.fireball(l, by, at, 2.5, 6);
            case ICE -> Hurled.launch(l, by, b.defaultBlockState(), Spells.hand(by), at, 5, v -> { for (LivingEntity e : Spells.near(l, by, v, 2)) { give(e, MobEffects.MOVEMENT_SLOWDOWN, 50, 1); e.setTicksFrozen(180); } });
            case NOTE, BEACON -> { Spells.ray(l, by, 20, 6, ParticleTypes.NOTE, false); l.playSound(null, by.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, by.getSoundSource(), 0.6f, 1.5f); }
            case DISPENSER -> Spells.arrows(l, by, 3);
            case NETHERITE -> { if (at.distanceTo(by.position()) < 5) Sticks.slam(by, 4, 6); else Hurled.launch(l, by, b.defaultBlockState(), Spells.hand(by), at, 7, null); }
            case DIAMOND -> { for (int i = -1; i <= 1; i++) Hurled.launch(l, by, b.defaultBlockState(), Spells.hand(by).add(0, i * 0.5 + 0.5, 0), at.add(0, i * 0.6, 0), 5, null); }
            case COPPER -> chain(l, by, at, 5); case GLASS -> shards(l, by, at, 2); case WEB -> web(l, by, at); case CACTUS -> needles(l, by);
            default -> Hurled.launch(l, by, b.defaultBlockState(), Spells.hand(by), at, 4 + hard(b) * 0.4f, null);
        }
    }
    /** From one to the next. */
    private static void chain(ServerLevel l, LivingEntity by, Vec3 at, float hurt) {
        Vec3 from = Spells.hand(by), to = at; Set<LivingEntity> hit = new java.util.LinkedHashSet<>();
        for (int i = 0; i < 6; i++) {
            Vec3 t = to; LivingEntity e = Spells.near(l, by, t, i == 0 ? 3 : 7).stream().filter(q -> !hit.contains(q)).min(java.util.Comparator.comparingDouble(q -> q.position().distanceTo(t))).orElse(null);
            Vec3 end = e == null ? t : e.getBoundingBox().getCenter(); if (e == null && i > 0) break;
            double d = from.distanceTo(end); for (double x = 0; x < d; x += 0.25) { Vec3 v = from.lerp(end, x / d); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.x + (l.random.nextDouble() - 0.5) * 0.25, v.y + (l.random.nextDouble() - 0.5) * 0.25, v.z, 1, 0, 0, 0, 0); }
            if (e == null) break; hit.add(e); e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), hurt); from = to = end;
        }
        l.playSound(null, by.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), by.getSoundSource(), 0.5f, 1.7f);
    }
    private static void shards(ServerLevel l, LivingEntity by, Vec3 at, float hurt) { for (int i = -2; i <= 2; i++) Hurled.launch(l, by, Blocks.GLASS_PANE.defaultBlockState(), Spells.hand(by), at.add(0, i * 0.9, 0), hurt + 2, null); l.playSound(null, by.blockPosition(), SoundEvents.GLASS_BREAK, by.getSoundSource(), 1, 0.8f); }
    private static void web(ServerLevel l, LivingEntity by, Vec3 at) { for (LivingEntity e : Spells.near(l, by, at, 4)) { give(e, MobEffects.MOVEMENT_SLOWDOWN, 120, 5); give(e, MobEffects.WEAVING, 120, 0); l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), e.getX(), e.getY(0.5), e.getZ(), 40, 0.4, 0.7, 0.4, 0); } l.playSound(null, BlockPos.containing(at), SoundEvents.SPIDER_AMBIENT, by.getSoundSource(), 1, 0.7f); }
    private static void needles(ServerLevel l, LivingEntity by) {
        for (int i = 0; i < 32; i++) { double a = i * Math.PI / 16; l.sendParticles(ParticleTypes.CRIT, by.getX(), by.getY(0.6), by.getZ(), 0, Math.cos(a), 0.1, Math.sin(a), 1.6); }
        for (LivingEntity e : Spells.near(l, by, by.position(), 5)) { e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), 7); } l.playSound(null, by.blockPosition(), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, by.getSoundSource(), 1, 0.8f);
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
            case BEACON -> { Spells.ray(l, p, 40, 10, Spells.glow(p, ParticleTypes.END_ROD), false); l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1, 1.6f); }
            case CHANCE -> { if (!pay(p, StickCraft.PIXEL.get())) return false; Chance.roll(l, p, at, l.random.nextInt(Chance.count())); }
            case BLINK -> { return p instanceof ServerPlayer sp && Spells.blink(sp, 20); }
            case HONEY -> { for (LivingEntity e : Spells.near(l, p, at, 6)) { give(e, MobEffects.MOVEMENT_SLOWDOWN, 140, 3); give(e, MobEffects.JUMP, 140, 200); l.sendParticles(ParticleTypes.FALLING_HONEY, e.getX(), e.getY(0.7), e.getZ(), 20, 0.4, 0.5, 0.4, 0); } l.playSound(null, BlockPos.containing(at), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1, 0.8f); }
            case CACTUS -> needles(l, p);
            case WOOL -> { give(p, MobEffects.SLOW_FALLING, 200, 0); p.resetFallDistance(); l.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 30, 0.6, 0.1, 0.6, 0.02); if (!p.onGround()) Sticks.fling(p, new Vec3(0, 0.55, 0)); }
            case GLASS -> shards(l, p, at, 4);
            case SCULK -> { Spells.ray(l, p, 24, 16, ParticleTypes.SCULK_SOUL, false); for (LivingEntity e : Spells.near(l, p, at, 8)) give(e, MobEffects.DARKNESS, 160, 0); l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1, 0.8f); }
            case COPPER -> chain(l, p, at, 8);
            case IRON -> { // a magnet
                for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(16), e -> e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof ExperienceOrb || e instanceof LivingEntity m && Sticks.foe(p, m) && m.getArmorValue() > 0)) { Vec3 d = p.position().add(0, 0.5, 0).subtract(e.position()); e.setDeltaMovement(d.scale(Math.min(0.22, 1.9 / Math.max(1, d.length()))).add(0, 0.2, 0)); e.hurtMarked = true; }
                l.playSound(null, p.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 1);
            }
            case PISTON -> { LivingEntity e = Spells.target(l, p, 7); if (e == null || !Sticks.foe(p, e)) return false; e.hurt(l.damageSources().playerAttack(p), 8); Sticks.fling(e, p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.6).add(0, 0.5, 0)); l.playSound(null, p.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1, 1.1f); }
            case WEB -> web(l, p, at);
            case PUMPKIN -> { for (LivingEntity e : Spells.near(l, p, p.position(), 12)) { if (e instanceof net.minecraft.world.entity.PathfinderMob m && e.getMaxHealth() <= 100) { Vec3 a = m.position().add(m.position().subtract(p.position()).normalize().scale(14)); m.setTarget(null); m.getNavigation().moveTo(a.x, a.y, a.z, 1.6); give(m, MobEffects.WEAKNESS, 160, 3); } l.sendParticles(ParticleTypes.ANGRY_VILLAGER, e.getX(), e.getY(1.1), e.getZ(), 3, 0.3, 0.1, 0.3, 0); } l.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_SCREAM, SoundSource.PLAYERS, 0.7f, 0.7f); }
            case CAKE -> { for (LivingEntity e : Spells.friends(l, p, 8)) { if (e instanceof Player q) q.getFoodData().eat(5, 0.4f); else e.heal(5); l.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY(0.8), e.getZ(), 8, 0.4, 0.4, 0.4, 0); } l.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1, 1); }
            case BOOKS -> { ItemStack o = p.getOffhandItem(); if (!o.isDamaged()) { p.displayClientMessage(Component.translatable("stickcraft.staff.mend"), true); return false; } if (!pay(p, Items.LAPIS_LAZULI)) return false; o.setDamageValue(o.getDamageValue() - Math.max(40, o.getMaxDamage() / 6)); l.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY(1.1), p.getZ(), 50, 0.5, 0.5, 0.5, 0.5); l.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1, 1); }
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
