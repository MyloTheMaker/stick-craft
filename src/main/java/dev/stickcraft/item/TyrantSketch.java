package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Use it on the ground, with some room around you. */
public class TyrantSketch extends Item {
    public TyrantSketch(Properties p) { super(p); }
    @Override public boolean isFoil(net.minecraft.world.item.ItemStack s) { return true; }
    @Override public InteractionResult useOn(UseOnContext c) {
        if (c.getLevel() instanceof ServerLevel l) {
            if (StickCraft.TYRANT.get().spawn(l, c.getClickedPos().relative(c.getClickedFace()), MobSpawnType.EVENT) == null) return InteractionResult.FAIL;
            if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild) c.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }
}
