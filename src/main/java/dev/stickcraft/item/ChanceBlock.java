package dev.stickcraft.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ChanceBlock extends Block {
    public ChanceBlock(Properties p) { super(p); }
    @Override public BlockState playerWillDestroy(Level l, BlockPos at, BlockState s, Player p) {
        BlockState out = super.playerWillDestroy(l, at, s, p);
        if (l instanceof ServerLevel sl) dev.stickcraft.Later.in(0, () -> Chance.roll(sl, p, Vec3.atBottomCenterOf(at), sl.random.nextInt(Chance.count())));
        return out;
    }
}
