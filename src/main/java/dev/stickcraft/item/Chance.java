package dev.stickcraft.item;

import dev.stickcraft.Later;
import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.entity.Crew;
import dev.stickcraft.entity.Rival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What comes out of chance blocks and the chance staff. Anything. */
public final class Chance {
    private Chance() {}
    private interface Outcome { void run(ServerLevel l, Player p, Vec3 at, RandomSource r); }

    private static void drop(ServerLevel l, Vec3 at, ItemLike i, int n) {
        for (int k = 0; k < Math.min(n, 8); k++) { ItemEntity e = new ItemEntity(l, at.x, at.y + 0.4, at.z, new ItemStack(i, Math.max(1, n / 8))); e.setDeltaMovement((l.random.nextDouble() - 0.5) * 0.35, 0.35, (l.random.nextDouble() - 0.5) * 0.35); l.addFreshEntity(e); }
    }
    private static <T extends Entity> T spawn(ServerLevel l, EntityType<T> t, Vec3 at) { return t.spawn(l, BlockPos.containing(at), MobSpawnType.EVENT); }

    private static final Outcome[] ALL = {
        (l, p, at, r) -> drop(l, at, Items.DIAMOND, 3 + r.nextInt(5)),
        (l, p, at, r) -> drop(l, at, StickCraft.PIXEL.get(), 8 + r.nextInt(16)),
        (l, p, at, r) -> drop(l, at, Items.GOLDEN_APPLE, 2),
        (l, p, at, r) -> drop(l, at, new ItemLike[]{Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.BOW, Items.TRIDENT, Items.ELYTRA, Items.TOTEM_OF_UNDYING}[r.nextInt(6)], 1),
        (l, p, at, r) -> drop(l, at, Items.COOKED_CHICKEN, 24),
        (l, p, at, r) -> { for (int i = 0; i < 12; i++) { int n = i; Later.in(i * 3, () -> drop(l, at.add(0, n * 0.1, 0), Items.EMERALD, 1)); } },
        (l, p, at, r) -> { for (int i = 0; i < 3; i++) { PrimedTnt t = new PrimedTnt(l, at.x, at.y + 0.5, at.z, p); t.setDeltaMovement((r.nextDouble() - 0.5) * 0.5, 0.5, (r.nextDouble() - 0.5) * 0.5); t.setFuse(50 + i * 8); l.addFreshEntity(t); } },
        (l, p, at, r) -> { for (int i = 0; i < 3; i++) spawn(l, StickCraft.RIVAL.get(), at); },
        (l, p, at, r) -> { for (int i = 0; i < 10; i++) spawn(l, EntityType.CHICKEN, at); },
        (l, p, at, r) -> { Entity c = spawn(l, EntityType.CREEPER, at); var b = EntityType.LIGHTNING_BOLT.create(l); if (b != null && c != null) { b.moveTo(at); b.setVisualOnly(true); l.addFreshEntity(b); c.setCustomName(Component.literal("Surprise!")); } },
        (l, p, at, r) -> { for (int i = 0; i < 4; i++) { Crew c = Crew.doodle(l, p, at.add(r.nextDouble() - 0.5, 0.3, r.nextDouble() - 0.5)); l.addFreshEntity(c); } },
        (l, p, at, r) -> { Crew c = spawn(l, StickCraft.CREW.get(), at); if (c != null) c.join(p); },
        (l, p, at, r) -> CommandStaff.giant(p, 600),
        (l, p, at, r) -> { Sticks.fling(p, new Vec3(0, 2.4, 0)); p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 240)); },
        (l, p, at, r) -> { p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 900, 2)); p.addEffect(new MobEffectInstance(MobEffects.JUMP, 900, 2)); p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 900, 2)); },
        (l, p, at, r) -> { BlockPos b = BlockPos.containing(at); for (int y = 0; y < 8; y++) Stylus.ink(l, p, b.above(y)); for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) Stylus.ink(l, p, b.offset(a, 8, c)); drop(l, at.add(0, 9, 0), Items.NETHERITE_SCRAP, 2); },
        (l, p, at, r) -> { for (int i = 0; i < 14; i++) { int n = i; Later.in(i * 2, () -> { l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1, (float) Math.pow(2, (new int[]{0, 4, 7, 12, 16, 19, 24}[n % 7] - 12) / 12.0)); l.sendParticles(ParticleTypes.NOTE, at.x, at.y + 1 + n * 0.1, at.z, 0, n / 14.0, 0, 0, 1); }); } drop(l, at, Items.MUSIC_DISC_PIGSTEP, 1); },
        (l, p, at, r) -> { for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(10), e -> Sticks.foe(p, e))) Sticks.fling(e, new Vec3(0, 1.3, 0)); },
        (l, p, at, r) -> { BlockPos b = BlockPos.containing(at); if (l.getBlockState(b).canBeReplaced() && l.mayInteract(p, b)) l.setBlock(b, Blocks.CAKE.defaultBlockState(), 3); },
        (l, p, at, r) -> { Rival v = spawn(l, StickCraft.RIVAL.get(), at); if (v != null) { CommandStaff.giant(v, 2400); v.setCustomName(Component.literal("Big Trouble")); } }
    };

    public static int count() { return ALL.length; }
    public static void roll(ServerLevel l, Player p, Vec3 at, int which) {
        l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 0.5, at.z, 25, 0.3, 0.3, 0.3, 0.3);
        l.playSound(null, BlockPos.containing(at), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 1.5f);
        ALL[Math.floorMod(which, ALL.length)].run(l, p, at, l.random);
    }
}
