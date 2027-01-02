package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** For whoever runs the world: all the powers without the waiting, and tools for the world itself. In anybody else's hands it's only a stick. */
public class GoldStaff extends CommandStaff {
    private static final String[] TOOLS = {"place", "area", "delete", "copy", "command", "heal", "flight", "god", "creative", "time", "weather", "freezeall", "purge", "undo"};
    public static final int PLACE = COUNT, AREA = COUNT + 1, DELETE = COUNT + 2, COPY = COUNT + 3, COMMAND = COUNT + 4, HEAL = COUNT + 5, FLY = COUNT + 6, GOD = COUNT + 7, CREATIVE = COUNT + 8, TIME = COUNT + 9, WEATHER = COUNT + 10, FREEZE = COUNT + 11, PURGE = COUNT + 12, UNDO = COUNT + 13;
    private static final int MOST = 32768;
    private record Was(BlockPos at, BlockState state, CompoundTag data) {}
    private record Change(ServerLevel in, List<Was> blocks) {}
    private record Corner(ServerLevel in, BlockPos at) {}
    private static final Map<UUID, Deque<Change>> DONE = new HashMap<>();
    private static final Map<UUID, Corner> CORNERS = new HashMap<>();
    public static void clear() { DONE.clear(); CORNERS.clear(); }

    public GoldStaff(Properties p) { super(p, and(TOOLS)); }
    public static boolean allowed(Player p) { return p.hasPermissions(2); }
    static void sorry(Player p) { p.displayClientMessage(Component.translatable("stickcraft.staff.admins").withStyle(ChatFormatting.RED), true); }

    @Override protected InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s) {
        if (!(p instanceof ServerPlayer sp)) return mode(s) < COUNT && allowed(p) ? fight(l, p, h, s, mode(s), 4) : InteractionResultHolder.success(s);
        if (!allowed(p)) { sorry(p); return InteractionResultHolder.fail(s); }
        if (mode(s) < COUNT) return fight(l, p, h, s, mode(s), 4);
        tool(sp, h, s, mode(s)); p.getCooldowns().addCooldown(this, 4);
        return InteractionResultHolder.consume(s);
    }
    private static void say(ServerPlayer p, String what, Object... about) { p.displayClientMessage(Component.translatable("stickcraft.gold." + what, about), true); }
    public static Block builds(ItemStack s) { return s.getOrDefault(StickCraft.BUILDS.get(), Blocks.STONE); }

    private static BlockHitResult look(ServerPlayer p) { Vec3 eye = p.getEyePosition(); return p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(64)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p)); }

    /** Nobody asks here whether they may: act and Staffs.set do. */
    public static void tool(ServerPlayer p, InteractionHand h, ItemStack s, int m) {
        ServerLevel l = p.serverLevel(); BlockHitResult hit = look(p); boolean miss = hit.getType() == HitResult.Type.MISS; BlockPos at = hit.getBlockPos();
        if (m == PLACE) {
            if (miss) at = BlockPos.containing(p.getEyePosition().add(p.getLookAngle().scale(5))); else if (!l.getBlockState(at).canBeReplaced()) at = at.relative(hit.getDirection());
            BlockState b = builds(s).defaultBlockState();
            if (!b.getCollisionShape(l, at).isEmpty() && p.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(at))) return; // not into yourself
            change(p, List.of(at), b); l.playSound(null, at, b.getSoundType().getPlaceSound(), SoundSource.PLAYERS, 1, 0.9f);
        } else if (m == AREA) {
            if (miss) at = BlockPos.containing(p.getEyePosition().add(p.getLookAngle().scale(5)));
            Corner c = CORNERS.remove(p.getUUID());
            if (c == null || c.in != l) { CORNERS.put(p.getUUID(), new Corner(l, at)); say(p, "corner", at.toShortString()); l.sendParticles(ParticleTypes.WAX_ON, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0); return; }
            fill(p, c.at, at, builds(s));
        } else if (m == DELETE) {
            LivingEntity e = Spells.target(l, p, 64);
            if (e instanceof Player) return; // people stay
            if (e != null) { l.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 20, 0.3, 0.5, 0.3, 0.02); e.discard(); l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1, 1.4f); return; }
            if (!miss) { l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, l.getBlockState(at)), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 24, 0.3, 0.3, 0.3, 0); change(p, List.of(at), Blocks.AIR.defaultBlockState()); }
        } else if (m == COPY) {
            ItemStack o = p.getItemInHand(h == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!o.isEmpty()) { ItemStack c = o.copyWithCount(o.getMaxStackSize()); if (!p.getInventory().add(c)) p.drop(c, false); l.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.2f); }
            else if (!miss) { Block b = l.getBlockState(at).getBlock(); s.set(StickCraft.BUILDS.get(), b); p.displayClientMessage(Component.translatable("stickcraft.staff.building", b.getName()), true); }
        } else if (m == COMMAND) {
            String c = kept(p).getString("stickcraft_command");
            if (c.isBlank()) { say(p, "nocommand"); return; }
            LivingEntity e = Spells.target(l, p, 64); Vec3 v = e != null ? e.position() : hit.getLocation();
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPosition(v), c); // with your own rights, no more
        } else if (m == HEAL) { say(p, "healed", Spells.bless(l, p, 32, true));
        } else if (m == FLY) {
            var a = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT); if (a == null) return; var id = StickCraft.id("golden_flight"); boolean had = a.hasModifier(id);
            if (had) a.removeModifier(id); else a.addPermanentModifier(new AttributeModifier(id, 1, AttributeModifier.Operation.ADD_VALUE)); say(p, had ? "flyoff" : "flyon");
        } else if (m == GOD) { boolean on = !p.getAbilities().invulnerable; p.getAbilities().invulnerable = on; p.onUpdateAbilities(); say(p, on ? "godon" : "godoff");
        } else if (m == CREATIVE) { p.setGameMode(p.gameMode.isCreative() ? GameType.SURVIVAL : GameType.CREATIVE); p.displayClientMessage(p.gameMode.getGameModeForPlayer().getLongDisplayName(), true);
        } else if (m == TIME) { ServerLevel o = p.server.overworld(); long t = o.getDayTime(), day = t - Math.floorMod(t, 24000L); o.setDayTime(Math.floorMod(t, 24000L) < 12500 ? day + 14000 : day + 25000);
        } else if (m == WEATHER) { ServerLevel o = p.server.overworld(); if (o.isThundering()) o.setWeatherParameters(12000, 0, false, false); else if (o.isRaining()) o.setWeatherParameters(0, 12000, true, true); else o.setWeatherParameters(0, 12000, true, false);
        } else if (m == FREEZE) { var t = p.server.tickRateManager(); t.setFrozen(!t.isFrozen()); say(p, t.isFrozen() ? "stopped" : "runs");
        } else if (m == PURGE) {
            int n = 0; for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(64), e -> e instanceof Enemy && e.isAlive())) { l.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 8, 0.3, 0.5, 0.3, 0.02); e.discard(); n++; } say(p, "purged", n);
        } else if (m == UNDO) undo(p);
    }

    public static void fill(ServerPlayer p, BlockPos a, BlockPos b, Block what) {
        long n = (Math.abs(a.getX() - b.getX()) + 1L) * (Math.abs(a.getY() - b.getY()) + 1L) * (Math.abs(a.getZ() - b.getZ()) + 1L);
        if (n > MOST) { say(p, "big", n, MOST); return; }
        List<BlockPos> all = new ArrayList<>(); for (BlockPos q : BlockPos.betweenClosed(a, b)) all.add(q.immutable());
        say(p, "filled", change(p, all, what.defaultBlockState()));
    }
    private static int change(ServerPlayer p, List<BlockPos> where, BlockState to) {
        ServerLevel l = p.serverLevel(); List<Was> was = new ArrayList<>();
        for (BlockPos q : where) {
            BlockState s = l.getBlockState(q); if (s == to || l.isOutsideBuildHeight(q) || !l.isLoaded(q)) continue;
            var e = l.getBlockEntity(q); was.add(new Was(q.immutable(), s, e == null ? null : e.saveWithFullMetadata(l.registryAccess())));
            if (e instanceof net.minecraft.world.Clearable c) c.clearContent(); // it's all kept for undoing, so nothing falls out
            l.setBlock(q, to, where.size() > 1 ? 2 | 16 : 3);
        }
        if (was.isEmpty()) return 0;
        Deque<Change> d = DONE.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>()); d.push(new Change(l, was)); while (d.size() > 12) d.removeLast();
        return was.size();
    }
    public static void undo(ServerPlayer p) {
        Deque<Change> d = DONE.get(p.getUUID()); if (d == null || d.isEmpty()) { say(p, "nothing"); return; }
        Change c = d.pop();
        for (Was w : c.blocks) {
            if (c.in.getBlockEntity(w.at) instanceof net.minecraft.world.Clearable q) q.clearContent();
            c.in.setBlock(w.at, w.state, 2 | 16); if (w.data == null) continue; var e = c.in.getBlockEntity(w.at); if (e != null) { e.loadWithComponents(w.data, c.in.registryAccess()); e.setChanged(); c.in.sendBlockUpdated(w.at, w.state, w.state, 3); }
        }
        say(p, "undone", c.blocks.size());
    }
    /** What stays with somebody who dies. */
    private static CompoundTag kept(Player p) { CompoundTag all = p.getPersistentData(), k = all.getCompound(Player.PERSISTED_NBT_TAG); all.put(Player.PERSISTED_NBT_TAG, k); return k; }
    static void command(ServerPlayer p, String c) { kept(p).putString("stickcraft_command", c.length() > 250 ? c.substring(0, 250) : c); }
}
