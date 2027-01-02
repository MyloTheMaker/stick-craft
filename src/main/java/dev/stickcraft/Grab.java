package dev.stickcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Bare hands: lift a mob or a block over your head, carry it about and throw it. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Grab {
    private Grab() {}
    private static final Map<UUID, Entity> HELD = new HashMap<>();
    public static Entity held(Player p) { return HELD.get(p.getUUID()); }

    /** Takes what you look at, or throws what you have; sneaking puts it down. */
    static void use(ServerPlayer p) {
        Entity had = HELD.get(p.getUUID());
        if (had != null) { let(p, !p.isShiftKeyDown()); return; }
        if (Sticks.look(p) == null || !Config.is(Config.GRABBING) || p.isPassenger() || p.isVehicle() || !p.isAlive() || p.isSpectator()) return;
        Entity e = find(p); if (e == null) return;
        if (!e.startRiding(p, true)) return;
        HELD.put(p.getUUID(), e); tell(p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7f, 0.7f);
    }
    private static void tell(ServerPlayer p) { if (p.connection != null) p.connection.send(new ClientboundSetPassengersPacket(p)); } // the others are told by themselves

    private static Entity find(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); double reach = p.entityInteractionRange() + 0.5;
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(reach));
        BlockHitResult b = l.clip(new ClipContext(eye, far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        EntityHitResult h = ProjectileUtil.getEntityHitResult(l, p, eye, b.getType() == HitResult.Type.MISS ? far : b.getLocation(), p.getBoundingBox().expandTowards(p.getLookAngle().scale(reach)).inflate(1), e -> e instanceof Mob m && liftable(m), 0.3f);
        if (h != null) return h.getEntity();
        if (b.getType() == HitResult.Type.MISS || !p.mayBuild() || p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) return null;
        BlockPos at = b.getBlockPos(); BlockState s = l.getBlockState(at); float hard = s.getDestroySpeed(l, at);
        if (hard < 0 || hard > 5 || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.getCollisionShape(l, at).isEmpty() || !l.mayInteract(p, at)) return null;
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, at, s, p)).isCanceled()) return null;
        FallingBlockEntity f = FallingBlockEntity.fall(l, at, s); f.setNoGravity(true); f.dropItem = true;
        return f;
    }
    /** Nothing too big, no bosses, and nobody who's being ridden or led. */
    private static boolean liftable(Mob m) { return m.isAlive() && !m.isPassenger() && !m.isVehicle() && !m.isLeashed() && m.getBbWidth() <= 1.5 && m.getBbHeight() <= 2.3 && m.getMaxHealth() <= 60 && !(m instanceof dev.stickcraft.entity.Tyrant); }

    static void let(ServerPlayer p, boolean hurl) {
        Entity e = HELD.remove(p.getUUID()); if (e == null || e.isRemoved()) return;
        e.stopRiding(); tell(p); e.setNoGravity(false);
        Vec3 look = p.getLookAngle(), from = hurl ? p.getEyePosition().add(look.scale(0.9)).subtract(0, e.getBbHeight() * 0.4, 0) : p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(1.1));
        if (!p.serverLevel().noCollision(e, e.getType().getDimensions().makeBoundingBox(from))) from = p.position().add(0, hurl ? p.getBbHeight() + 0.1 : 0, 0);
        e.moveTo(from.x, from.y, from.z, e.getYRot(), e.getXRot());
        if (e instanceof FallingBlockEntity f) { f.time = 1; f.setHurtsEntities(2, 24); }
        e.setDeltaMovement(hurl ? look.scale(1.45).add(0, 0.22, 0).add(p.getDeltaMovement().multiply(1, 0, 1)) : Vec3.ZERO); e.hasImpulse = true; e.hurtMarked = true; e.setOnGround(false);
        if (!hurl) return;
        ServerLevel l = p.serverLevel(); l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 0.8f); Net.show(p, Net.CAST, 0);
        int[] t = {0, e.tickCount, 0}; Vec3[] was = {e.getDeltaMovement()};
        Later.every(0, () -> { // until it hits something
            if (e.isRemoved() || ++t[2] > 1200) return true; if (e.tickCount == t[1]) return false; t[1] = e.tickCount; // it stands still where nothing is loaded yet
            if (++t[0] > 60) return true;
            for (LivingEntity o : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(0.35), q -> q != e && Sticks.foe(p, q))) { o.hurt(l.damageSources().playerAttack(p), 7); Sticks.fling(o, was[0].scale(0.5).add(0, 0.3, 0)); crash(l, p, e); return true; }
            if (t[0] > 1 && (e.horizontalCollision || e.onGround())) { if (was[0].length() > 0.2) crash(l, p, e); return true; }
            if (!e.onGround() && !e.horizontalCollision) was[0] = e.getDeltaMovement(); return false; // as fast as it was before it hit
        });
    }
    private static void crash(ServerLevel l, ServerPlayer p, Entity e) { l.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.5), e.getZ(), 16, 0.3, 0.3, 0.3, 0.3); l.playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1, 0.8f); if (e instanceof LivingEntity v && Sticks.foe(p, v)) v.hurt(l.damageSources().playerAttack(p), 6); }

    static void tick(net.minecraft.server.MinecraftServer s) {
        for (UUID id : java.util.List.copyOf(HELD.keySet())) {
            Entity e = HELD.get(id); ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null) { if (!(e.getVehicle() instanceof Player)) HELD.remove(id); continue; }
            if (e.isRemoved() || e.getVehicle() != p) { HELD.remove(id); tell(p); e.setNoGravity(false); continue; }
            if (!p.isAlive() || p.isSpectator() || Sticks.look(p) == null) { let(p, false); continue; }
            if (e instanceof FallingBlockEntity f) f.time = 1;
            if (e instanceof Mob m) m.setTarget(null);
            if (e instanceof net.minecraft.world.entity.animal.Chicken && !p.onGround()) { p.resetFallDistance(); p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 12, 0, true, false)); } // it flaps for both of you
        }
    }
    static void drop(ServerPlayer p) { let(p, false); }
    static void clear() { HELD.clear(); }

    /** What you hold over your head can't hit you. */
    @SubscribeEvent static void held(LivingIncomingDamageEvent e) { if (e.getEntity() instanceof Player p && e.getSource().getEntity() != null && e.getSource().getEntity() == HELD.get(p.getUUID())) e.setCanceled(true); }
}
