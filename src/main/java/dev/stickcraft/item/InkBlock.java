package dev.stickcraft.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Something drawn in the air. It fades after a minute, unless it was drawn in creative. */
public class InkBlock extends Block {
    public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 15);
    public static final BooleanProperty FADES = BooleanProperty.create("fades");
    public static final int[] COLORS = {0xF5F5F5, 0xFF7A1A, 0xC53BD0, 0x45C8FF, 0xFFD012, 0x7CD61E, 0xFF7FB0, 0x4A4D52, 0xA3A7AA, 0x19B5A5, 0x7A3FD0, 0x3652E0, 0x7B4A28, 0x3E8A22, 0xE02418, 0x15151A};

    public InkBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(COLOR, 0).setValue(FADES, false)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(COLOR, FADES); }

    /** The nearest one there is. */
    public static int nearest(int rgb) {
        int best = 0; double d = 1e9;
        for (int i = 0; i < 16; i++) { int c = COLORS[i]; double q = Math.pow((c >> 16 & 255) - (rgb >> 16 & 255), 2) + Math.pow((c >> 8 & 255) - (rgb >> 8 & 255), 2) + Math.pow((c & 255) - (rgb & 255), 2); if (q < d) { d = q; best = i; } }
        return best;
    }

    @Override protected void onPlace(BlockState s, net.minecraft.world.level.Level l, BlockPos at, BlockState old, boolean moved) { if (s.getValue(FADES) && !old.is(this)) l.scheduleTick(at, this, 1200 + l.random.nextInt(60)); }
    @Override protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        if (!s.getValue(FADES)) return;
        l.removeBlock(at, false);
        l.sendParticles(ParticleTypes.SQUID_INK, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.01);
    }
}
