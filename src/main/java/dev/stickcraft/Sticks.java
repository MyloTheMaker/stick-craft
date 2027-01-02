package dev.stickcraft;

import dev.stickcraft.item.ParkourToken;
import dev.stickcraft.item.Stylus;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Who is a stick figure, and what that lets them do. Server side. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Sticks {
    private Sticks() {}

    private static final class State { StickProfile look; String code = ""; int combo; long lastHit = -100, lastSlam = -100, lastFling = -100, desktop = -1; }
    private static final Map<UUID, State> ALL = new HashMap<>();
    private static State of(Player p) { return ALL.computeIfAbsent(p.getUUID(), k -> new State()); }

    /** Null for an ordinary player. */
    public static StickProfile look(Player p) { State s = ALL.get(p.getUUID()); return s == null ? null : s.look; }
    public static int color(Player p) { StickProfile l = look(p); return l == null ? 0x19B5A5 : l.color; }

    public static void setLook(ServerPlayer p, String code) {
        StickProfile l = StickProfile.parse(code);
        State s = of(p);
        if (l != null && l.trail == 5 && !Powers.knows(Powers.bits(p), Powers.FIRE)) l.trail = 0; // flames have to be earned
        s.look = l != null && l.enabled ? l : null;
        s.code = s.look == null ? "" : l.code();
        resend(p);
    }
    static void resend(ServerPlayer p) { PacketDistributor.sendToAllPlayers(new Net.Look(p.getUUID(), of(p).code, Powers.active(p))); }

    public static void act(ServerPlayer p, int what, int arg) {
        State s = of(p);
        long now = p.level().getGameTime();
        switch (what) {
            case Net.MOVE, Net.WALL -> {
                if (s.look == null || !s.look.moves || !Config.is(Config.PARKOUR) || arg < 0 || arg > 20) return;
                p.resetFallDistance();
                Net.show(p, what, arg);
                if (what == Net.MOVE) p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 4, 0.2, 0.05, 0.2, 0.02);
            }
            case Net.EMOTE -> { if (arg >= -1 && arg < dev.stickcraft.rig.StickRig.EMOTES.length) Net.show(p, what, arg); }
            case Net.SLAM -> { if (s.look != null && s.look.moves && Config.is(Config.PARKOUR) && now - s.lastSlam > 15) { s.lastSlam = now; p.resetFallDistance(); slam(p, 4, 7); } }
            case Net.GRAB -> Grab.use(p);
            case Net.VIEW -> Lanes.looks(p, arg);
            case Net.POWER -> Powers.use(p);
            case Net.CHOOSE -> Powers.choose(p, arg);
            case Net.DESKTOP -> { s.desktop = System.currentTimeMillis(); DeskServer.start(p); }
            case Net.REWARD -> { // what was earned on the desktop: no more than could be for the time it took
                if (s.desktop < 0) return;
                int most = (int) Math.min(64, (System.currentTimeMillis() - s.desktop) / 2500);
                s.desktop = -1; DeskServer.stop(p);
                int n = Config.is(Config.DESKTOP_REWARDS) ? Math.max(0, Math.min(arg, most)) : 0;
                if (n > 0) { ItemStack st = new ItemStack(StickCraft.PIXEL.get(), n); if (!p.getInventory().add(st)) p.drop(st, false); p.displayClientMessage(Component.translatable("stickcraft.reward", n), false); }
            }
            default -> {}
        }
    }

    public static void slam(LivingEntity by, double radius, float damage) {
        ServerLevel l = (ServerLevel) by.level();
        l.sendParticles(ParticleTypes.EXPLOSION, by.getX(), by.getY() + 0.2, by.getZ(), 6, radius / 2, 0.1, radius / 2, 0);
        l.playSound(null, by.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, by.getSoundSource(), 1, 1);
        int n = 0;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, by.getBoundingBox().inflate(radius, 1.5, radius), e -> foe(by, e))) {
            if (++n == 3 && by instanceof ServerPlayer sp) Powers.did(sp, Powers.QUAKE);
            e.hurt(by instanceof Player p ? l.damageSources().playerAttack(p) : l.damageSources().mobAttack(by), damage);
            fling(e, e.position().subtract(by.position()).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.55, 0));
        }
    }

    /** Could by want to hurt it: not itself, not its friends. */
    public static boolean foe(LivingEntity by, LivingEntity e) {
        if (e == by || !e.isAlive() || e.isSpectator() || by.isAlliedTo(e) || e.isPassengerOfSameVehicle(by)) return false;
        UUID his = e instanceof net.minecraft.world.entity.TamableAnimal t ? t.getOwnerUUID() : null, mine = by instanceof net.minecraft.world.entity.TamableAnimal t ? t.getOwnerUUID() : null;
        if (his != null && (his.equals(by.getUUID()) || his.equals(mine)) || mine != null && mine.equals(e.getUUID())) return false;
        if (by instanceof Player && e instanceof Player q) return ((Player) by).canHarmPlayer(q);
        return !(by instanceof net.minecraft.world.entity.monster.Monster && e instanceof net.minecraft.world.entity.monster.Monster);
    }

    public static void fling(LivingEntity e, Vec3 v) {
        double k = 1 - Math.min(1, e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
        e.setDeltaMovement(e.getDeltaMovement().scale(0.3).add(v.scale(k)));
        e.hasImpulse = true; e.hurtMarked = true;
    }

    /** Every fourth hit in a row sends them flying; sticks also hit harder with their bare hands. */
    @SubscribeEvent static void hit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || !e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        State s = of(p);
        if (s.look == null) return;
        long now = p.level().getGameTime();
        if (p.getMainHandItem().isEmpty()) e.setAmount(e.getAmount() + (Config.SERVER.isLoaded() ? Config.FIST_BONUS.get() : 3));
        Powers.punch(p, e.getEntity());
        if (now == s.lastHit || now - s.lastFling < 3) return; // the same swing
        s.combo = now - s.lastHit < 30 ? s.combo + 1 : 0;
        s.lastHit = now;
        if (s.combo % 4 == 3) {
            e.setAmount(e.getAmount() * 1.5f);
            s.lastFling = now;
            LivingEntity t = e.getEntity();
            Vec3 look = p.getLookAngle();
            Later.in(0, () -> { if (t.isAlive() && foe(p, t)) fling(t, new Vec3(look.x * 0.5, 0.75, look.z * 0.5)); });
            p.serverLevel().sendParticles(ParticleTypes.CRIT, t.getX(), t.getY(0.6), t.getZ(), 20, 0.3, 0.3, 0.3, 0.4);
            p.level().playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, 0.9f);
        }
    }

    /** They know how to roll. */
    @SubscribeEvent static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && look(p) != null && look(p).moves) { e.setDistance(Math.max(0, e.getDistance() - 5)); e.setDamageMultiplier(e.getDamageMultiplier() * 0.5f); }
    }

    @SubscribeEvent static void join(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) for (ServerPlayer o : p.server.getPlayerList().getPlayers()) PacketDistributor.sendToPlayer(p, new Net.Look(o.getUUID(), of(o).code, Powers.active(o)));
        if (e.getEntity() instanceof ServerPlayer p) Powers.sync(p);
    }
    @SubscribeEvent static void quit(PlayerEvent.PlayerLoggedOutEvent e) { ALL.remove(e.getEntity().getUUID()); if (e.getEntity() instanceof ServerPlayer p) { Stylus.drop(p); Grab.drop(p); ParkourToken.stop(p, false); DeskServer.stop(p); } }
    @SubscribeEvent static void tick(ServerTickEvent.Post e) { Later.tick(); Grab.tick(e.getServer()); ParkourToken.tick(e.getServer()); }
    @SubscribeEvent static void stopped(ServerStoppedEvent e) { ALL.clear(); Grab.clear(); Later.clear(); ParkourToken.clear(); DeskServer.clear(); Lanes.clear(); dev.stickcraft.item.GoldStaff.clear(); }
}
