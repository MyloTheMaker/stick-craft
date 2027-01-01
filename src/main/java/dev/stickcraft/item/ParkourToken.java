package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** An endless parkour course that draws itself ahead of you and rubs itself out behind you. */
public class ParkourToken extends Item {
    public ParkourToken(Properties p) { super(p); }

    private static final class Run { ServerLevel level; Vec3 back; final Deque<BlockPos> blocks = new ArrayDeque<>(); int score; double way; }
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final Map<UUID, Integer> BEST = new HashMap<>();

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        if (p instanceof ServerPlayer sp) { if (RUNS.containsKey(p.getUUID())) stop(sp, true); else start(sp); }
        p.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
    }

    public static boolean start(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos at = p.blockPosition().above(24);
        if (at.getY() > l.getMaxBuildHeight() - 40) at = at.atY(l.getMaxBuildHeight() - 40);
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(6, 4, 6))) if (!l.getBlockState(q).isAir()) { p.displayClientMessage(Component.translatable("stickcraft.parkour.room"), true); return false; }
        Run r = new Run(); r.level = l; r.back = p.position(); r.way = Math.toRadians(p.getYRot() + 90);
        RUNS.put(p.getUUID(), r);
        put(r, at); next(r); next(r);
        p.teleportTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5); p.resetFallDistance(); p.setDeltaMovement(Vec3.ZERO);
        p.displayClientMessage(Component.translatable("stickcraft.parkour.go"), true);
        return true;
    }

    private static void put(Run r, BlockPos at) {
        r.blocks.addLast(at.immutable());
        r.level.setBlock(at, StickCraft.INK.get().defaultBlockState().setValue(InkBlock.COLOR, r.blocks.size() == 1 ? 0 : (r.score + r.blocks.size()) % 15).setValue(InkBlock.FADES, false), 3);
        r.level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
    }
    /** Never farther than an ordinary running jump. */
    private static void next(Run r) {
        RandomSource n = r.level.random; BlockPos from = r.blocks.getLast();
        for (int i = 0; i < 30; i++) {
            int up = n.nextInt(4) == 0 ? -1 : n.nextInt(3) == 0 ? 1 : 0;
            double a = r.way + (n.nextDouble() - 0.5) * (i < 20 ? 1.3 : 6), d = up == 1 ? 2 + n.nextDouble() * 1.3 : 2.4 + n.nextDouble() * Math.min(1.6, 0.8 + r.score * 0.03);
            BlockPos to = BlockPos.containing(from.getX() + 0.5 + Math.cos(a) * d, from.getY() + up + 0.5, from.getZ() + 0.5 + Math.sin(a) * d);
            if (r.blocks.contains(to) || to.getY() > r.level.getMaxBuildHeight() - 5 || to.getY() < r.back.y + 8 || to.equals(from)) continue;
            boolean room = true; for (int y = 0; y < 4; y++) room &= r.level.getBlockState(to.above(y)).isAir();
            if (!room) continue;
            r.way = a; put(r, to); return;
        }
    }

    public static void tick(MinecraftServer s) {
        for (UUID id : java.util.List.copyOf(RUNS.keySet())) {
            Run r = RUNS.get(id);
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null || p.level() != r.level || !p.isAlive()) { clean(r); RUNS.remove(id); continue; }
            int i = 0, on = -1;
            for (BlockPos b : r.blocks) { if (p.onGround() && Math.abs(p.getX() - b.getX() - 0.5) < 0.85 && Math.abs(p.getZ() - b.getZ() - 0.5) < 0.85 && Math.abs(p.getY() - b.getY() - 1) < 0.2) on = i; i++; }
            while (on-- > 0) {
                r.score++; BlockPos old = r.blocks.removeFirst();
                if (r.level.getBlockState(old).getBlock() instanceof InkBlock) r.level.removeBlock(old, false);
                next(r);
                r.level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, (float) Math.pow(2, (new int[]{0, 2, 4, 7, 9, 12}[r.score % 6] - 6) / 12.0));
                p.displayClientMessage(Component.translatable("stickcraft.parkour.score", r.score).withStyle(ChatFormatting.AQUA), true);
            }
            double low = 1e9; for (BlockPos b : r.blocks) low = Math.min(low, b.getY());
            if (p.getY() < low - 3) stop(p, true);
        }
    }

    public static int score(Player p) { Run r = RUNS.get(p.getUUID()); return r == null ? -1 : r.score; }
    public static BlockPos ahead(Player p) { Run r = RUNS.get(p.getUUID()); return r == null ? null : r.blocks.stream().skip(1).findFirst().orElse(null); }
    private static void clean(Run r) { for (BlockPos b : r.blocks) if (r.level.getBlockState(b).getBlock() instanceof InkBlock) r.level.removeBlock(b, false); }
    public static void stop(ServerPlayer p, boolean back) {
        Run r = RUNS.remove(p.getUUID());
        if (r == null) return;
        clean(r);
        p.teleportTo(r.level, r.back.x, r.back.y, r.back.z, p.getYRot(), p.getXRot()); p.resetFallDistance();
        if (!back) return;
        int best = Math.max(r.score, BEST.getOrDefault(p.getUUID(), 0)); BEST.put(p.getUUID(), best);
        p.displayClientMessage(Component.translatable("stickcraft.parkour.end", r.score, best).withStyle(ChatFormatting.GOLD), false);
        if (r.score >= 15) dev.stickcraft.Powers.did(p, dev.stickcraft.Powers.GUST);
        if (r.score >= 10) { ItemStack s = new ItemStack(StickCraft.PIXEL.get(), Math.min(32, r.score / 5)); if (!p.getInventory().add(s)) p.drop(s, false); }
    }
    public static void clear() { RUNS.clear(); BEST.clear(); }
}
