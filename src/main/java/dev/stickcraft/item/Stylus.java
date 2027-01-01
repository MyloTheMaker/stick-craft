package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.entity.Crew;
import dev.stickcraft.entity.Tyrant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The animator's pen: draws solid lines in the air, rubs them out, picks things up, fills drawings with real blocks and brings doodles to life. */
public class Stylus extends ModeItem {
    public static final int DRAW = 0, ERASE = 1, GRAB = 2, FILL = 3, DOODLE = 4;
    public Stylus(Properties p) { super(p, "draw", "erase", "grab", "fill", "doodle"); }

    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Entity> HELD = new HashMap<>();

    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.NONE; }

    /** Where the tip of the pen is: on whatever you look at, or this far away in the air. */
    private static Vec3 tip(LivingEntity e, double reach, boolean before) {
        Vec3 eye = e.getEyePosition(), look = e.getLookAngle();
        BlockHitResult h = e.level().clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, e));
        if (h.getType() == HitResult.Type.MISS) return eye.add(look.scale(Math.min(reach, 4.5)));
        return before ? h.getLocation().add(Vec3.atLowerCornerOf(h.getDirection().getNormal()).scale(0.3)) : h.getLocation().subtract(Vec3.atLowerCornerOf(h.getDirection().getNormal()).scale(0.3));
    }

    @Override protected InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s) {
        int m = mode(s);
        LAST.remove(p.getUUID());
        if (m == FILL) { if (l instanceof ServerLevel sl) fill(sl, p, s, h); return InteractionResultHolder.sidedSuccess(s, l.isClientSide); }
        if (m == DOODLE) {
            if (l instanceof ServerLevel sl) {
                Vec3 at = tip(p, 8, true);
                Crew c = Crew.doodle(sl, p, at);
                sl.addFreshEntity(c);
                sl.playSound(null, p.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1, 1.3f);
                wear(s, p, h, 20); p.getCooldowns().addCooldown(this, 120);
            }
            return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
        }
        if (m == GRAB && l instanceof ServerLevel sl) { Entity e = pick(sl, p); if (e == null) return InteractionResultHolder.fail(s); HELD.put(p.getUUID(), e); wear(s, p, h, 2); }
        p.startUsingItem(h);
        return InteractionResultHolder.consume(s);
    }

    private static void wear(ItemStack s, LivingEntity p, InteractionHand h, int n) { s.hurtAndBreak(n, p, LivingEntity.getSlotForHand(h)); }

    @Override public void onUseTick(Level l, LivingEntity e, ItemStack s, int left) {
        if (!(l instanceof ServerLevel sl) || !(e instanceof Player p)) return;
        int m = mode(s);
        if (m == GRAB) { carry(p); return; }
        if (m > ERASE) return;
        Vec3 now = tip(p, m == DRAW ? 6 : 24, m == DRAW), was = LAST.getOrDefault(p.getUUID(), now);
        LAST.put(p.getUUID(), now);
        int n = (int) Math.min(48, Math.ceil(now.distanceTo(was) * 3)) + 1, done = 0;
        for (int i = 0; i <= n; i++) {
            Vec3 v = was.lerp(now, i / (double) n);
            BlockPos at = BlockPos.containing(v);
            if (m == DRAW) { if (ink(sl, p, at)) done++; }
            else for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) if (l.getBlockState(q).getBlock() instanceof InkBlock) { l.removeBlock(q, false); done++; }
        }
        if (done == 0) return;
        sl.playSound(null, BlockPos.containing(now), m == DRAW ? SoundEvents.BRUSH_GENERIC : SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.5f, 1.2f + l.random.nextFloat() * 0.3f);
        wear(s, p, p.getUsedItemHand(), 1);
    }

    /** One dot of ink, where there's room. */
    public static boolean ink(ServerLevel l, Player p, BlockPos at) {
        if (!l.getBlockState(at).canBeReplaced() || !l.mayInteract(p, at) || !p.mayBuild() || l.isOutsideBuildHeight(at)) return false;
        if (!l.getEntitiesOfClass(LivingEntity.class, new AABB(at)).isEmpty()) return false;
        return l.setBlock(at, StickCraft.INK.get().defaultBlockState().setValue(InkBlock.COLOR, InkBlock.nearest(Sticks.color(p))).setValue(InkBlock.FADES, !p.getAbilities().instabuild), 3);
    }

    private static Entity pick(ServerLevel l, Player p) {
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(24));
        BlockHitResult b = l.clip(new ClipContext(eye, far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        EntityHitResult h = ProjectileUtil.getEntityHitResult(l, p, eye, b.getType() == HitResult.Type.MISS ? far : b.getLocation(), p.getBoundingBox().expandTowards(p.getLookAngle().scale(24)).inflate(1), e -> !(e instanceof Player) && !(e instanceof Tyrant) && e.isPickable() && !e.isPassenger(), 0.4f);
        if (h != null) return h.getEntity();
        if (b.getType() == HitResult.Type.MISS) return null;
        BlockPos at = b.getBlockPos();
        BlockState s = l.getBlockState(at);
        if (s.getDestroySpeed(l, at) < 0 || s.hasBlockEntity() || !l.mayInteract(p, at) || !p.mayBuild()) return null;
        FallingBlockEntity f = FallingBlockEntity.fall(l, at, s);
        f.setNoGravity(true);
        return f;
    }

    private static void carry(Player p) {
        Entity e = HELD.get(p.getUUID());
        if (e == null || e.isRemoved() || e.level() != p.level()) { HELD.remove(p.getUUID()); p.stopUsingItem(); return; }
        Vec3 want = p.getEyePosition().add(p.getLookAngle().scale(4 + e.getBbWidth())).subtract(0, e.getBbHeight() / 2, 0), v = want.subtract(e.position()).scale(0.45);
        e.setDeltaMovement(v.length() > 2 ? v.normalize().scale(2) : v);
        e.hasImpulse = true; e.hurtMarked = true; e.resetFallDistance();
        if (e instanceof FallingBlockEntity f) f.time = 1;
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(0.5), e.getZ(), 2, 0.3, 0.3, 0.3, 0.02);
    }
    @Override public void releaseUsing(ItemStack s, Level l, LivingEntity e, int left) {
        if (!(l instanceof ServerLevel) || !(e instanceof Player p)) return;
        Entity h = HELD.get(p.getUUID());
        drop(p);
        if (h != null && !h.isRemoved()) { h.setDeltaMovement(h.getDeltaMovement().scale(0.6).add(p.getLookAngle().scale(1.1))); h.hasImpulse = true; h.hurtMarked = true; }
    }
    public static void drop(Player p) { LAST.remove(p.getUUID()); Entity e = HELD.remove(p.getUUID()); if (e instanceof FallingBlockEntity f) { f.setNoGravity(false); f.time = 1; } }

    /** Turns the drawing you point at into the blocks in your other hand. */
    private static void fill(ServerLevel l, Player p, ItemStack s, InteractionHand h) {
        ItemStack with = p.getItemInHand(h == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        BlockPos start = BlockPos.containing(tip(p, 24, false));
        if (!(l.getBlockState(start).getBlock() instanceof InkBlock)) { p.displayClientMessage(Component.translatable("stickcraft.fill.aim"), true); return; }
        boolean block = with.getItem() instanceof BlockItem;
        if (!block && !with.isEmpty()) { p.displayClientMessage(Component.translatable("stickcraft.fill.block"), true); return; }
        // with an empty hand it only takes on your color
        BlockState to = block ? ((BlockItem) with.getItem()).getBlock().defaultBlockState() : null;
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(); Set<BlockPos> seen = new HashSet<>();
        todo.add(start); seen.add(start);
        int n = 0;
        while (!todo.isEmpty() && n < 512 && !(block && with.isEmpty())) {
            BlockPos at = todo.poll();
            BlockState old = l.getBlockState(at);
            l.setBlock(at, to != null ? to : old.setValue(InkBlock.COLOR, InkBlock.nearest(Sticks.color(p))), 3); n++;
            if (block && !p.getAbilities().instabuild) with.shrink(1);
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) if (l.getBlockState(q).getBlock() instanceof InkBlock && seen.add(q.immutable())) todo.add(q.immutable());
        }
        l.playSound(null, start, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1, 1.2f);
        wear(s, p, h, 5);
    }
}
