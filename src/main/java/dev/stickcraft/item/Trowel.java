package dev.stickcraft.item;

import dev.stickcraft.Later;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Builds as fast as they do: bridges, stairs, walls, towers and shelters out of the blocks in your other hand or hotbar. */
public class Trowel extends ModeItem {
    public Trowel(Properties p) { super(p, "bridge", "stairs", "wall", "tower", "shelter"); }

    @Override protected InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s) {
        if (l instanceof ServerLevel sl) {
            if (blocks(p, h).isEmpty()) { p.displayClientMessage(Component.translatable("stickcraft.trowel.none"), true); return InteractionResultHolder.fail(s); }
            Iterator<BlockPos> todo = plan(p, mode(s)).iterator();
            int per = mode(s) == 4 ? 3 : mode(s) == 2 ? 2 : 1;
            boolean tower = mode(s) == 3;
            Later.every(0, () -> {
                for (int i = 0; i < per; i++) {
                    if (!todo.hasNext() || !p.isAlive() || p.level() != sl) return true;
                    BlockPos at = todo.next();
                    ItemStack b = blocks(p, h);
                    if (b.isEmpty()) return true;
                    if (tower && p.getBoundingBox().intersects(new AABB(at))) { p.teleportTo(p.getX(), at.getY() + 1.02, p.getZ()); p.resetFallDistance(); }
                    if (!sl.getBlockState(at).canBeReplaced() || !sl.mayInteract(p, at) || !p.mayBuild() || sl.isOutsideBuildHeight(at) || !sl.getEntitiesOfClass(LivingEntity.class, new AABB(at).deflate(0.01)).isEmpty()) { if (!tower) continue; else if (!sl.getBlockState(at).canBeReplaced()) return true; else continue; }
                    BlockState st = ((BlockItem) b.getItem()).getBlock().defaultBlockState();
                    sl.setBlock(at, st, 3);
                    sl.playSound(null, at, st.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 0.9f + sl.random.nextFloat() * 0.3f);
                    if (!p.getAbilities().instabuild) b.shrink(1);
                }
                return !todo.hasNext();
            });
        }
        p.getCooldowns().addCooldown(this, 12);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    private static boolean good(ItemStack s) { return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !b.getBlock().defaultBlockState().hasBlockEntity(); }
    private static ItemStack blocks(Player p, InteractionHand h) {
        ItemStack o = p.getItemInHand(h == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (good(o)) return o;
        for (int i = 0; i < 9; i++) if (good(p.getInventory().getItem(i))) return p.getInventory().getItem(i);
        return ItemStack.EMPTY;
    }

    public static List<BlockPos> plan(Player p, int mode) {
        List<BlockPos> out = new ArrayList<>();
        Direction d = p.getDirection(), side = d.getClockWise();
        BlockPos feet = p.blockPosition(), under = feet.below();
        switch (mode) {
            case 0 -> { for (int i = 0; i <= 16; i++) out.add(under.relative(d, i)); }
            case 1 -> { for (int i = 1; i <= 12; i++) for (int w = -1; w <= 0; w++) out.add(feet.relative(d, i).above(i - 1).relative(side, w)); }
            case 2 -> { for (int y = 0; y < 4; y++) for (int w = -3; w <= 3; w++) out.add(feet.relative(d, 2).relative(side, w).above(y)); }
            case 3 -> { for (int y = 0; y < 8; y++) out.add(feet.above(y)); }
            default -> {
                for (int y = 0; y < 3; y++) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { boolean wall = Math.abs(a) == 2 || Math.abs(b) == 2, door = b == 2 && a == 0 && y < 2; if (wall && !door) out.add(feet.relative(side, a).relative(d, b).above(y)); }
                for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) out.add(feet.relative(side, a).relative(d, b).above(3));
            }
        }
        return out;
    }
}
