package dev.stickcraft.item;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An icon from your desktop, standing in the world. Use it to look into the file. */
public class FileBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<FileBlock> CODEC = simpleCodec(FileBlock::new);
    private static final VoxelShape X = box(6, 0, 0, 10, 16, 16), Z = box(0, 0, 6, 16, 16, 10);
    public FileBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return s.getValue(FACING).getAxis() == Direction.Axis.X ? X : Z; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos at, BlockState s) { return new FileEntity(at, s); }
    @Override public ItemStack getCloneItemStack(LevelReader l, BlockPos at, BlockState s) { return l.getBlockEntity(at) instanceof FileEntity f && f.file != null ? FileItem.of(f.file) : super.getCloneItemStack(l, at, s); }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos at, Player p, BlockHitResult h) {
        if (!(l.getBlockEntity(at) instanceof FileEntity f) || f.file == null) return InteractionResult.PASS;
        if (l.isClientSide) dev.stickcraft.client.ClientNet.openFile(f.file);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
