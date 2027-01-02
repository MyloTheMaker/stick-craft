package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A world in a box in a box in a box. Put it into a staff for the Ultimate Weapon. */
public class CoreBlock extends Block implements EntityBlock {
    /** 0: all of them; else see WorldStaff. */
    public final int world;
    public CoreBlock(Properties p, int world) { super(p); this.world = world; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos at, BlockState s) { return new Entity(at, s); }
    /** Only there to be drawn. */
    public static class Entity extends BlockEntity { public Entity(BlockPos at, BlockState s) { super(StickCraft.CORE_ENTITY.get(), at, s); } }
}
