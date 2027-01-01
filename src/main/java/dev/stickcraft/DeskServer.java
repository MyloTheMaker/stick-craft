package dev.stickcraft;

import dev.stickcraft.item.FileItem;
import dev.stickcraft.item.FileRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The server's side of desktop mode. Blocks put on the desktop are taken out of the real inventory and written down in a ledger, and only
 * what is in the ledger comes back, so nothing can be made up. Out in the world, digging and placing are done here, for real.
 */
@EventBusSubscriber(modid = StickCraft.ID)
public final class DeskServer {
    private DeskServer() {}
    public static final int PLACE = 0, USE = 1, GIVE = 2, SWAP = 3, LOST = 4, FILE = 5, DIG = 6, PUT = 7, TAP = 8, EMERGE = 9, HIT = 10, DID = 11;
    /** As far as you can go from your player that way. */
    private static final int FAR = 200;

    private static final class Out { Vec3 from; long next, hit; int files; }
    private static final Map<UUID, Out> OUT = new HashMap<>();

    static void start(ServerPlayer p) { Out o = new Out(); o.from = p.position(); OUT.put(p.getUUID(), o); }
    static void stop(ServerPlayer p) { OUT.remove(p.getUUID()); }
    static void clear() { OUT.clear(); }

    /** While you're on the desktop, whoever stands where you left them is safe. */
    @SubscribeEvent static void safe(LivingIncomingDamageEvent e) { if (e.getEntity() instanceof ServerPlayer p) { Out o = OUT.get(p.getUUID()); if (o != null && o.from.distanceToSqr(p.position()) < 1 && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true); } }

    private static CompoundTag ledger(Player p) {
        CompoundTag all = p.getPersistentData(), kept = all.getCompound(Player.PERSISTED_NBT_TAG); all.put(Player.PERSISTED_NBT_TAG, kept);
        CompoundTag mine = kept.getCompound(StickCraft.ID); kept.put(StickCraft.ID, mine);
        CompoundTag l = mine.getCompound("desktop"); mine.put("desktop", l);
        return l;
    }
    private static void add(ServerPlayer p, ItemStack s) { if (!p.getInventory().add(s) && !s.isEmpty()) p.drop(s, false); }
    private static Item item(String id) { ResourceLocation r = ResourceLocation.tryParse(id); return r == null ? null : BuiltInRegistries.ITEM.getOptional(r).orElse(null); }

    public static void handle(ServerPlayer p, Net.Desk m) {
        Out o = OUT.get(p.getUUID());
        if (o == null || !p.isAlive() || p.isSpectator()) return;
        boolean creative = p.getAbilities().instabuild;
        ItemStack s = m.slot() >= 0 && m.slot() < 36 ? p.getInventory().getItem(m.slot()) : ItemStack.EMPTY;
        switch (m.what()) {
            case PLACE, USE -> {
                if (creative || s.isEmpty() || !BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(m.id())) break;
                if (m.what() == PLACE) { if (!(s.getItem() instanceof BlockItem) || !s.getComponentsPatch().isEmpty()) break; CompoundTag l = ledger(p); l.putInt(m.id(), l.getInt(m.id()) + 1); }
                s.shrink(1);
            }
            case GIVE -> {
                CompoundTag l = ledger(p); int have = l.getInt(m.id()), n = Math.min(have, Math.max(0, m.slot())); Item i = item(m.id());
                if (n <= 0 || i == null) break;
                if (n == have) l.remove(m.id()); else l.putInt(m.id(), have - n);
                while (n > 0) { int k = Math.min(n, i.getDefaultMaxStackSize()); add(p, new ItemStack(i, k)); n -= k; }
            }
            case SWAP -> { int b = m.at().getX(); if (m.slot() < 0 || m.slot() > 8 || b < 0 || b >= 36) break; ItemStack t = p.getInventory().getItem(b); p.getInventory().setItem(b, s); p.getInventory().setItem(m.slot(), t); }
            case LOST -> { CompoundTag l = ledger(p); for (String id : java.util.Set.copyOf(l.getAllKeys())) { Item i = item(id); int n = l.getInt(id); l.remove(id); while (i != null && n > 0) { int k = Math.min(n, i.getDefaultMaxStackSize()); add(p, new ItemStack(i, k)); n -= k; } } }
            case FILE -> { String n = m.id().length() > 64 ? m.id().substring(0, 64) : m.id(); if (n.isBlank() || o.files++ >= 512) break; ItemStack f = FileItem.of(new FileRef(n, p.getUUID())); if (!p.getInventory().contains(f)) add(p, f); }
            case DIG, PUT, TAP -> world(p, m, s, o);
            case HIT -> hit(p, m, s, o);
            case DID -> { if (!java.util.List.of("icon", "caves", "edge", "shatter", "throw", "program", "coins").contains(m.id())) break; var a = p.server.getAdvancements().get(StickCraft.id("desktop_" + m.id())); if (a != null) p.getAdvancements().award(a, "it"); }
            case EMERGE -> {
                if (!Config.is(Config.DESKTOP_WORLD)) break;
                Vec3 to = Vec3.atBottomCenterOf(m.at());
                if (!reach(p, m.at()) || to.distanceTo(p.position()) > FAR || !p.serverLevel().noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) break;
                p.stopRiding(); p.teleportTo(to.x, to.y, to.z); p.resetFallDistance(); o.from = to;
            }
            default -> {}
        }
        p.inventoryMenu.broadcastChanges();
    }

    /** Somebody in your line, hit with what you hold out there. */
    private static void hit(ServerPlayer p, Net.Desk m, ItemStack s, Out o) {
        long now = System.currentTimeMillis(); net.minecraft.world.entity.Entity e = p.serverLevel().getEntity(m.at().getX());
        if (!Config.is(Config.DESKTOP_WORLD) || now < o.hit || e == p || !(e instanceof net.minecraft.world.entity.LivingEntity t) || !t.isAlive() || !t.isAttackable() || !reach(p, e.blockPosition()) || e instanceof Player q && !p.canHarmPlayer(q)) return;
        o.hit = now + 260; double[] d = {1};
        s.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (a, f) -> { if (a.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) d[0] += f.amount(); });
        if (t.hurt(p.damageSources().playerAttack(p), (float) d[0])) { t.knockback(0.5, p.getX() < t.getX() ? -1 : 1, 0); if (!s.isEmpty()) s.hurtEnemy(t, p); }
    }

    private static boolean reach(ServerPlayer p, BlockPos at) { return p.serverLevel().isLoaded(at) && !p.serverLevel().isOutsideBuildHeight(at) && Math.abs(at.getX() - p.getBlockX()) <= FAR && Math.abs(at.getZ() - p.getBlockZ()) <= 2; }

    private static void world(ServerPlayer p, Net.Desk m, ItemStack s, Out o) {
        ServerLevel l = p.serverLevel(); BlockPos at = m.at();
        if (!Config.is(Config.DESKTOP_WORLD) || !reach(p, at) || !p.mayBuild() || p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE || !l.mayInteract(p, at)) return;
        BlockState b = l.getBlockState(at); long now = System.currentTimeMillis();
        if (m.what() == DIG) {
            float hard = b.getDestroySpeed(l, at);
            if (b.isAir() || hard < 0 && !p.getAbilities().instabuild || now < o.next) return;
            if (!p.getAbilities().instabuild) o.next = now + (long) Math.min(900, hard * 120); // no faster than digging would be
            int was = p.getInventory().selected;
            if (m.slot() >= 0 && m.slot() < 9) p.getInventory().selected = m.slot();
            boolean done; try { done = p.gameMode.destroyBlock(at); } finally { p.getInventory().selected = was; }
            if (done) Later.in(1, () -> { for (ItemEntity i : l.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.5), q -> q.getAge() < 10)) { ItemStack t = i.getItem().copy(); p.getInventory().add(t); if (t.isEmpty()) i.discard(); else i.setItem(t); } p.inventoryMenu.broadcastChanges(); });
        } else if (m.what() == PUT) {
            if (!(s.getItem() instanceof BlockItem i) || !b.canBeReplaced()) return;
            // from your side, so that stairs and logs turn the way you'd expect
            s.useOn(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, s, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false))); // the whole way, so that other mods can say no
        } else {
            Block k = b.getBlock();
            if (k instanceof DoorBlock || k instanceof TrapDoorBlock || k instanceof FenceGateBlock || k instanceof LeverBlock || k instanceof ButtonBlock || k instanceof NoteBlock) p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        }
    }
}
