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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The server's side of desktop mode. Blocks put on the desktop are taken out of the real inventory and written down in a ledger, and only
 * what is in the ledger comes back, so nothing can be made up. Out in the world you are simply playing: there is nothing special about that.
 */
@EventBusSubscriber(modid = StickCraft.ID)
public final class DeskServer {
    private DeskServer() {}
    public static final int PLACE = 0, USE = 1, GIVE = 2, SWAP = 3, LOST = 4, FILE = 5, GO = 6, BACK = 7, DID = 8, OPEN = 9;

    private static final class Out { Vec3 from, surface; ServerPlayer diver; net.minecraft.world.level.Level above; boolean out; int files; }
    private static final Map<UUID, Out> OUT = new HashMap<>();

    static void start(ServerPlayer p) { Out o = new Out(); o.from = p.position(); OUT.put(p.getUUID(), o); }
    static void stop(ServerPlayer p) { OUT.remove(p.getUUID()); }
    static void clear() { OUT.clear(); }
    /** On the desktop, and not out in the world. */
    static boolean away(ServerPlayer p) { Out o = OUT.get(p.getUUID()); return o != null && !o.out; }

    /** While you're on the desktop, whoever stands where you left them is safe. */
    @SubscribeEvent static void safe(LivingIncomingDamageEvent e) { if (e.getEntity() instanceof ServerPlayer p) { Out o = OUT.get(p.getUUID()); if (o != null && !o.out && o.from.distanceToSqr(p.position()) < 1 && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true); } }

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
                if (m.what() == PLACE) { if (!(s.getItem() instanceof BlockItem)) break; CompoundTag l = ledger(p); if (s.getComponentsPatch().isEmpty()) l.putInt(m.id(), l.getInt(m.id()) + 1); else { ListTag k = l.getList(SPECIAL, Tag.TAG_COMPOUND); k.add(s.copyWithCount(1).save(p.registryAccess())); l.put(SPECIAL, k); } }
                s.shrink(1);
            }
            case GIVE -> {
                CompoundTag l = ledger(p); int want = Math.max(0, m.slot()); ListTag k = l.getList(SPECIAL, Tag.TAG_COMPOUND);
                for (int q = k.size() - 1; q >= 0 && want > 0; q--) if (k.getCompound(q).getString("id").equals(m.id())) { ItemStack t = ItemStack.parseOptional(p.registryAccess(), k.getCompound(q)); k.remove(q); want--; if (!t.isEmpty()) add(p, t); }
                if (k.isEmpty()) l.remove(SPECIAL);
                int have = l.getInt(m.id()), n = Math.min(have, want); Item i = item(m.id());
                if (n <= 0 || i == null) break;
                if (n == have) l.remove(m.id()); else l.putInt(m.id(), have - n);
                while (n > 0) { int m1 = Math.min(n, i.getDefaultMaxStackSize()); add(p, new ItemStack(i, m1)); n -= m1; }
            }
            case SWAP -> { int b = m.at().getX(); if (m.slot() < 0 || m.slot() > 8 || b < 0 || b >= 36) break; ItemStack t = p.getInventory().getItem(b); p.getInventory().setItem(b, s); p.getInventory().setItem(m.slot(), t); }
            case LOST -> { CompoundTag l = ledger(p); for (Tag t : l.getList(SPECIAL, Tag.TAG_COMPOUND)) { ItemStack k = ItemStack.parseOptional(p.registryAccess(), (CompoundTag) t); if (!k.isEmpty()) add(p, k); } l.remove(SPECIAL); for (String id : java.util.Set.copyOf(l.getAllKeys())) { Item i = item(id); int n = l.getInt(id); l.remove(id); while (i != null && n > 0) { int k = Math.min(n, i.getDefaultMaxStackSize()); add(p, new ItemStack(i, k)); n -= k; } } }
            case FILE -> { String n = m.id().length() > 64 ? m.id().substring(0, 64) : m.id(); if (n.isBlank() || o.files++ >= 512) break; ItemStack f = FileItem.of(new FileRef(n, p.getUUID())); if (!p.getInventory().contains(f)) add(p, f); }
            case GO -> PacketDistributor.sendToPlayer(p, new Net.Went(go(p, m.slot(), o)));
            case BACK -> { up(p, o); o.out = false; o.from = p.position(); p.resetFallDistance(); }
            case OPEN -> table(p, m.id());
            case DID -> { if (!java.util.List.of("icon", "caves", "edge", "shatter", "throw", "program", "coins").contains(m.id())) break; var a = p.server.getAdvancements().get(StickCraft.id("desktop_" + m.id())); if (a != null) p.getAdvancements().award(a, "it"); }
            default -> {}
        }
        p.inventoryMenu.broadcastChanges();
    }

    /** In the ledger: blocks with something in them, each as it was. */
    private static final String SPECIAL = "#special";

    /** Out of the screen and into the world: where you stand, or for 0 down into the nearest cave. */
    private static boolean go(ServerPlayer p, int side, Out o) {
        if (!Config.is(Config.DESKTOP_WORLD) || p.isPassenger() && side == 0) return false;
        if (side == 0) {
            BlockPos at = cave(p.serverLevel(), p.blockPosition()); if (at == null) return false;
            if (o.surface == null) { o.surface = p.position(); o.diver = p; o.above = p.level(); }
            to(p, Vec3.atBottomCenterOf(at));
        } else up(p, o);
        o.out = true; return true;
    }
    /** From the caves to where you dug in, unless you died or went somewhere else altogether since (then that's where you are). */
    private static void up(ServerPlayer p, Out o) { if (o.surface != null && o.diver == p && p.isAlive() && p.level() == o.above) to(p, o.surface); o.surface = null; o.diver = null; o.above = null; }
    private static void to(ServerPlayer p, Vec3 v) { p.stopRiding(); p.teleportTo(v.x, v.y, v.z); p.resetFallDistance(); }
    /** Somewhere dark with room to stand and some space around, as near as can be. */
    private static BlockPos cave(ServerLevel l, BlockPos from) {
        BlockPos best = null; double least = 1e9; BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -40; x <= 40; x += 2) for (int z = -40; z <= 40; z += 2) {
            int wx = from.getX() + x, wz = from.getZ() + z; if (!l.hasChunk(wx >> 4, wz >> 4)) continue;
            int air = 0;
            for (int y = Math.min(from.getY() - 2, l.getMaxBuildHeight() - 1); y > l.getMinBuildHeight(); y--) {
                BlockState s = l.getBlockState(at.set(wx, y, wz));
                if (s.getFluidState().isEmpty() && s.getCollisionShape(l, at).isEmpty()) { air++; continue; }
                if (air >= 2 && s.isFaceSturdy(l, at, Direction.UP) && !s.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) {
                    BlockPos stand = new BlockPos(wx, y + 1, wz); double far = Math.hypot(x, z) + Math.abs(from.getY() - y) * 0.25;
                    if (far < least && l.getBrightness(net.minecraft.world.level.LightLayer.SKY, stand) < 4 && room(l, stand) > 60) { least = far; best = stand; }
                }
                air = 0;
            }
        }
        return best;
    }
    private static int room(ServerLevel l, BlockPos at) { int n = 0; for (BlockPos q : BlockPos.betweenClosed(at.offset(-4, 0, -4), at.offset(4, 3, 4))) if (l.getBlockState(q).isAir()) n++; return n; }

    /** Blocks that stand on your desktop and work there too: those that keep nothing inside. */
    private static void table(ServerPlayer p, String id) {
        if (!p.getAbilities().instabuild && ledger(p).getInt(id) <= 0) return;
        var no = net.minecraft.world.inventory.ContainerLevelAccess.NULL;
        net.minecraft.world.inventory.MenuConstructor c = switch (id) {
            case "minecraft:crafting_table" -> (n, i, q) -> new net.minecraft.world.inventory.CraftingMenu(n, i, no);
            case "minecraft:stonecutter" -> (n, i, q) -> new net.minecraft.world.inventory.StonecutterMenu(n, i, no);
            case "minecraft:smithing_table" -> (n, i, q) -> new net.minecraft.world.inventory.SmithingMenu(n, i, no);
            case "minecraft:loom" -> (n, i, q) -> new net.minecraft.world.inventory.LoomMenu(n, i, no);
            case "minecraft:cartography_table" -> (n, i, q) -> new net.minecraft.world.inventory.CartographyTableMenu(n, i, no);
            case "minecraft:grindstone" -> (n, i, q) -> new net.minecraft.world.inventory.GrindstoneMenu(n, i, no);
            case "minecraft:ender_chest" -> (n, i, q) -> net.minecraft.world.inventory.ChestMenu.threeRows(n, i, q.getEnderChestInventory());
            default -> null;
        };
        Item i = item(id); if (c != null && i != null) p.openMenu(new net.minecraft.world.SimpleMenuProvider(c, i.getDescription()));
    }
}
