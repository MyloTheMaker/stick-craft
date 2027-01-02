package dev.stickcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** The world is played in lanes, one block wide. Mobs come to the lane of the player who's nearest to them, and stay in it. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Lanes {
    private Lanes() {}
    /** How far along the lane and how far behind it or in front of it mobs notice. */
    private static final double LONG = 32, DEEP = 16;
    /** Whoever sees the world from the east or the west: their lanes go from north to south. */
    private static final Map<UUID, Boolean> SIDEWAYS = new HashMap<>();
    /** A lane: along x at this z, or along z at this x; and who it belongs to. */
    public record Lane(boolean alongX, double at, UUID whose) {
        double off(Vec3 p) { return at - (alongX ? p.z : p.x); }
        Vec3 by(double d) { return alongX ? new Vec3(0, 0, d) : new Vec3(d, 0, 0); }
        /** Is this block out of the lane, and not on the way to it either? */
        public boolean apart(Vec3 from, int x, int z) { double b = (alongX ? z : x) + 0.5, me = Mth.floor(alongX ? from.z : from.x) + 0.5; return b < Math.min(at, me) - 0.1 || b > Math.max(at, me) + 0.1; }
    }
    private static final Map<Mob, Lane> OF = new WeakHashMap<>();

    /** The lane this mob keeps to, or null. Only on the server. */
    public static Lane of(Mob m) { return m.level().isClientSide ? null : OF.get(m); }
    /** For the tests. */
    public static void put(Mob m, Lane l) { OF.put(m, l); }
    static void looks(ServerPlayer p, int arg) { if (arg == 1) SIDEWAYS.put(p.getUUID(), true); else SIDEWAYS.remove(p.getUUID()); }
    @SubscribeEvent static void left(PlayerEvent.PlayerLoggedOutEvent e) { SIDEWAYS.remove(e.getEntity().getUUID()); }
    static void clear() { SIDEWAYS.clear(); OF.clear(); }

    static Lane lane(ServerPlayer p) { boolean x = !SIDEWAYS.containsKey(p.getUUID()); return new Lane(x, Mth.floor(x ? p.getZ() : p.getX()) + 0.5, p.getUUID()); }
    private static boolean free(Mob m) { return m instanceof EnderDragon || m instanceof Shulker || m.isNoAi() || m.isPassenger() || m.isSleeping() || m.isLeashed() || !m.isAlive(); }

    private static Lane find(Mob m, Lane was) {
        if (!Config.is(Config.MOB_LANES) || free(m)) return null;
        Lane best = null; double least = 1e9;
        for (ServerPlayer p : ((ServerLevel) m.level()).players()) {
            if (!p.isAlive() || p.isSpectator() || DeskServer.away(p)) continue;
            Lane l = lane(p); Vec3 d = p.position().subtract(m.position());
            if (Math.abs(l.alongX ? d.x : d.z) > LONG || Math.abs(l.alongX ? d.z : d.x) > DEEP || Math.abs(d.y) > DEEP) continue;
            double far = d.length() - (m.getTarget() == p ? 24 : was != null && p.getUUID().equals(was.whose) ? 4 : 0); // no changing one's mind all the time
            if (far < least) { least = far; best = l; }
        }
        return best;
    }

    @SubscribeEvent static void tick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Mob m) || m.level().isClientSide) return;
        Lane l = OF.get(m);
        if (m.tickCount % 10 == m.getId() % 10) { l = find(m, l); if (l == null) OF.remove(m); else OF.put(m, l); }
        if (l != null) { if (free(m)) OF.remove(m); else pull(m, l); }
    }

    /** A step towards the lane, if there's a way: never through a wall, over a cliff or into lava. */
    public static void pull(Mob m, Lane l) {
        double off = l.off(m.position()); Vec3 v = m.getDeltaMovement();
        if (Math.abs(off) < 0.75) m.setDeltaMovement(l.alongX ? new Vec3(v.x, v.y, 0) : new Vec3(0, v.y, v.z)); // there: nothing takes it out again
        if (Math.abs(off) < 0.01) return;
        boolean flies = m instanceof FlyingMob || m instanceof FlyingAnimal || m.isNoGravity() || m.isInWater();
        Vec3 step = l.by(Mth.clamp(off * 0.3, -0.16, 0.16)), ahead = l.by(Math.signum(off) * Math.min(Math.abs(off), 0.16 + m.getBbWidth() / 2));
        if (!flies && Math.abs(off) > 0.5 && !safe(m, m.position().add(ahead))) return;
        AABB to = m.getBoundingBox().deflate(1e-4).move(step);
        if (m.noPhysics || m.level().noCollision(m, to)) m.setPos(m.position().add(step));
        else if (!flies && m.onGround() && m.level().noCollision(m, m.getBoundingBox().deflate(1e-4).move(ahead).move(0, 1.05, 0))) m.getJumpControl().jump(); // a block high: over it
    }
    private static boolean safe(Mob m, Vec3 p) {
        BlockPos at = BlockPos.containing(p.x, p.y + 0.1, p.z);
        for (int i = 0; i <= 4; i++) {
            BlockPos q = at.below(i); var s = m.level().getBlockState(q);
            if (s.getFluidState().is(FluidTags.LAVA) && !m.fireImmune()) return false;
            if (s.getFluidState().is(FluidTags.WATER)) return i <= 1 || m.canBreatheUnderwater();
            if (!s.getCollisionShape(m.level(), q).isEmpty()) return !s.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK) && !s.is(net.minecraft.world.level.block.Blocks.CACTUS);
        }
        return !m.onGround(); // nothing for four blocks
    }
}
