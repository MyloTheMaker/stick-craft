package dev.stickcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Powers have to be earned: first a feat, then pixels. They stay with you when you die. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Powers {
    private Powers() {}
    public static final int FIRE = 0, FROST = 1, GUST = 2, LIGHTNING = 3, COUNT = 4;
    public static final String[] NAMES = {"fire", "frost", "gust", "lightning"};
    public static final int[] COST = {24, 24, 16, 40};
    private static final int[] WAIT = {18, 30, 24, 50};

    // bits 0 to 3: the feat is done; 4 to 7: learned
    private static CompoundTag data(Player p) {
        CompoundTag all = p.getPersistentData(), kept = all.getCompound(Player.PERSISTED_NBT_TAG);
        all.put(Player.PERSISTED_NBT_TAG, kept);
        CompoundTag mine = kept.getCompound(StickCraft.ID);
        kept.put(StickCraft.ID, mine);
        return mine;
    }
    public static int bits(Player p) { return data(p).getInt("powers"); }
    public static boolean feat(int bits, int i) { return (bits >> i & 1) != 0; }
    public static boolean knows(int bits, int i) { return (bits >> i + 4 & 1) != 0; }
    /** -1 = none. */
    public static int active(Player p) { CompoundTag d = data(p); int a = d.contains("active") ? d.getInt("active") : -1; return a >= 0 && a < COUNT && knows(bits(p), a) ? a : -1; }

    public static void sync(ServerPlayer p) { PacketDistributor.sendToPlayer(p, new Net.Known(bits(p), active(p))); Sticks.resend(p); }

    public static void did(ServerPlayer p, int i) {
        if (feat(bits(p), i)) return;
        data(p).putInt("powers", bits(p) | 1 << i);
        p.displayClientMessage(Component.translatable("stickcraft.power.ready", Component.translatable("stickcraft.power." + NAMES[i]), COST[i]).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1);
        sync(p);
    }

    /** Learns it if it can be learned, and switches it on, or off if it was on. */
    public static void choose(ServerPlayer p, int i) {
        if (i < 0 || i >= COUNT) return;
        int b = bits(p);
        if (!knows(b, i)) {
            if (!feat(b, i) && !p.getAbilities().instabuild) return;
            if (!p.getAbilities().instabuild) {
                if (p.getInventory().countItem(StickCraft.PIXEL.get()) < COST[i]) { p.displayClientMessage(Component.translatable("stickcraft.power.pixels", COST[i]), true); return; }
                p.getInventory().clearOrCountMatchingItems(s -> s.is(StickCraft.PIXEL.get()), COST[i], p.inventoryMenu.getCraftSlots());
            }
            data(p).putInt("powers", b | 1 << i | 1 << i + 4);
            data(p).putInt("active", i);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 1);
        } else data(p).putInt("active", active(p) == i ? -1 : i);
        sync(p);
    }

    private static final java.util.Map<java.util.UUID, Long> LAST = new java.util.HashMap<>();
    /** The blast. False if there's no power on, or not yet again. */
    public static boolean use(ServerPlayer p) {
        int a = active(p);
        long now = p.level().getGameTime();
        if (a < 0 || Sticks.look(p) == null || now - LAST.getOrDefault(p.getUUID(), -999L) < WAIT[a] && now >= LAST.get(p.getUUID())) return false;
        LAST.put(p.getUUID(), now);
        Net.show(p, Net.CAST, a);
        ServerLevel l = p.serverLevel();
        Vec3 look = p.getLookAngle();
        switch (a) {
            case FIRE -> { cone(l, p, ParticleTypes.FLAME, SoundEvents.BLAZE_SHOOT, 8, 0.8); for (LivingEntity e : ahead(l, p, 8, 0.8)) { e.igniteForSeconds(5); e.hurt(l.damageSources().playerAttack(p), 6); } }
            case FROST -> { cone(l, p, ParticleTypes.SNOWFLAKE, SoundEvents.PLAYER_HURT_FREEZE, 9, 0.75); for (LivingEntity e : ahead(l, p, 9, 0.75)) { e.hurt(l.damageSources().playerAttack(p), 4); e.setTicksFrozen(260); e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 5)); } }
            case GUST -> { cone(l, p, ParticleTypes.CLOUD, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 9, 0.6); for (LivingEntity e : ahead(l, p, 9, 0.6)) Sticks.fling(e, look.scale(1.5).add(0, 0.55, 0)); if (look.y < -0.5) { Sticks.fling(p, new Vec3(look.x * -0.6, 1.15, look.z * -0.6)); p.resetFallDistance(); } }
            default -> {
                Vec3 v = new Vec3(look.x, Math.max(0.12, look.y), look.z).normalize().scale(2.3);
                Sticks.fling(p, v); p.resetFallDistance();
                l.playSound(null, p.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1, 1.5f);
                java.util.Set<Integer> done = new java.util.HashSet<>(); int[] n = {0};
                Later.every(0, () -> {
                    l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(0.5), p.getZ(), 16, 0.4, 0.6, 0.4, 0.5);
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(1.6), e -> Sticks.foe(p, e))) if (done.add(e.getId())) { e.hurt(l.damageSources().playerAttack(p), 9); Sticks.fling(e, new Vec3(0, 0.6, 0)); }
                    return ++n[0] > 8 || !p.isAlive();
                });
            }
        }
        return true;
    }
    private static java.util.List<LivingEntity> ahead(ServerLevel l, Player p, double reach, double dot) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye.add(look.scale(reach))).inflate(2.5), e -> { Vec3 d = e.getBoundingBox().getCenter().subtract(eye); return d.length() < reach + 1 && d.normalize().dot(look) > dot && p.hasLineOfSight(e) && Sticks.foe(p, e); });
    }
    private static void cone(ServerLevel l, Player p, ParticleOptions what, SoundEvent sound, double reach, double dot) {
        Vec3 from = p.getEyePosition().add(0, -0.3, 0), look = p.getLookAngle();
        l.playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1, 1);
        for (int i = 0; i < 70; i++) { double w = (1 - dot) * 0.9; Vec3 v = look.add((l.random.nextDouble() - 0.5) * w * 2, (l.random.nextDouble() - 0.5) * w * 2, (l.random.nextDouble() - 0.5) * w * 2).scale(0.25 + l.random.nextDouble() * 0.5); l.sendParticles(what, from.x + look.x * 0.6, from.y + look.y * 0.6, from.z + look.z * 0.6, 0, v.x, v.y, v.z, 1); }
    }

    /** Hits carry the power that's on. */
    static void punch(ServerPlayer p, LivingEntity e) {
        switch (active(p)) {
            case FIRE -> e.igniteForSeconds(3);
            case FROST -> { e.setTicksFrozen(Math.max(e.getTicksFrozen(), 200)); e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1)); }
            case LIGHTNING -> p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(0.5), e.getZ(), 8, 0.3, 0.4, 0.3, 0.4);
            default -> {}
        }
    }

    @SubscribeEvent static void kill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (e.getEntity().getType() == EntityType.BLAZE) did(p, FIRE);
        if (e.getEntity().getType() == EntityType.STRAY) did(p, FROST);
        if (e.getEntity().getType() == StickCraft.TYRANT.get()) did(p, LIGHTNING);
    }
}
