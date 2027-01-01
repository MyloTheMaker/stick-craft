package dev.stickcraft;

import dev.stickcraft.entity.Rival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/** A little house that looks drawn: white paper with black lines. Somebody guards what's inside. */
public class SketchHut extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, StickCraft.id("chests/sketch_hut"));
    public SketchHut() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        WorldGenLevel l = c.level(); BlockPos o = c.origin(); int lo = 999, hi = -999;
        for (int x = -3; x <= 3; x += 3) for (int z = -3; z <= 3; z += 3) { int y = l.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX() + x, o.getZ() + z); lo = Math.min(lo, y); hi = Math.max(hi, y); }
        BlockPos at = o.atY(hi);
        if (hi - lo > 2 || !l.getFluidState(at.below()).isEmpty() || !l.getBlockState(at.below()).isSolid()) return false;
        BlockState paper = Blocks.WHITE_CONCRETE.defaultBlockState(), line = Blocks.BLACK_CONCRETE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            boolean ex = Math.abs(x) == 3, ez = Math.abs(z) == 3;
            for (int y = lo - hi - 1; y < 0; y++) set(l, at.offset(x, y, z), y == -1 ? paper : line);
            for (int y = 0; y < 5; y++) set(l, at.offset(x, y, z), ex && ez ? line : ex || ez ? y == 0 || y == 4 ? line : y == 2 && (x == 0 || z == 0) && !(z == -3) ? Blocks.GLASS.defaultBlockState() : paper : y == 4 ? paper : air);
        }
        for (int k = 0; k < 4; k++) for (int x = -3; x <= 3; x++) for (int s = -1; s <= 1; s += 2) { int z = s * (3 - k); set(l, at.offset(x, 5 + k, z), Math.abs(x) == 3 || k == 3 ? line : paper); if (Math.abs(x) == 3) for (int q = -2 + k; q <= 2 - k; q++) set(l, at.offset(x, 5 + k, q), paper); } // a roof
        for (int y = 0; y < 3; y++) { set(l, at.offset(0, y, -3), y < 2 ? air : line); for (int s = -1; s <= 1; s += 2) set(l, at.offset(s, y, -3), line); } // the door
        set(l, at.offset(0, 3, 0), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        set(l, at.offset(2, 0, 2), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)); RandomizableContainer.setBlockEntityLootTable(l, c.random(), at.offset(2, 0, 2), LOOT);
        set(l, at.offset(-2, 0, 2), StickCraft.COMPUTER.get().defaultBlockState()); set(l, at.offset(-2, 0, -1), Blocks.CRAFTING_TABLE.defaultBlockState());
        for (int i = 0; i < 2; i++) { Rival r = StickCraft.RIVAL.get().create(l.getLevel()); if (r == null) break; r.moveTo(at.getX() + i - 0.0, at.getY(), at.getZ() + 0.5, 180, 0); r.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null); r.setPersistenceRequired(); l.addFreshEntity(r); }
        return true;
    }
    private void set(WorldGenLevel l, BlockPos at, BlockState s) { l.setBlock(at, s, 2); }
}
