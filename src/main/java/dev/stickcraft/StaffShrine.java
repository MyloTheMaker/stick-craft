package dev.stickcraft;

import dev.stickcraft.entity.Duelist;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/** An old round floor with four pillars, each with a block on top, where people once dueled with staffs. Some still do. */
public class StaffShrine extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, StickCraft.id("chests/staff_shrine"));
    private static final Block[] TOPS = {Blocks.MAGMA_BLOCK, Blocks.BLUE_ICE, Blocks.SLIME_BLOCK, Blocks.GOLD_BLOCK, Blocks.LAPIS_BLOCK, Blocks.NOTE_BLOCK, Blocks.GLOWSTONE, Blocks.COPPER_BLOCK, Blocks.BONE_BLOCK};
    public StaffShrine() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        WorldGenLevel l = c.level(); BlockPos o = c.origin(); var r = c.random(); int lo = 999, hi = -999;
        for (int x = -6; x <= 6; x += 6) for (int z = -6; z <= 6; z += 6) { int y = l.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX() + x, o.getZ() + z); lo = Math.min(lo, y); hi = Math.max(hi, y); }
        BlockPos at = o.atY(hi);
        if (hi - lo > 3 || !l.getFluidState(at.below()).isEmpty() || !l.getBlockState(at.below()).isSolid()) return false;
        Block[] floor = {Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.POLISHED_ANDESITE};
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            double d = Math.hypot(x, z); if (d > 7.3) continue;
            for (int y = lo - hi - 1; y < 0; y++) set(l, at.offset(x, y, z), d > 6.3 ? Blocks.CHISELED_STONE_BRICKS : d > 2 && d < 3 ? Blocks.CRIMSON_PLANKS : floor[r.nextInt(floor.length)]);
            for (int y = 0; y < 6; y++) set(l, at.offset(x, y, z), Blocks.AIR);
        }
        for (int i = 0; i < 4; i++) { int x = (i & 1) == 0 ? -4 : 4, z = (i & 2) == 0 ? -4 : 4, high = 2 + r.nextInt(3); for (int y = 0; y < high; y++) set(l, at.offset(x, y, z), y == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.CRIMSON_FENCE); set(l, at.offset(x, high, z), TOPS[r.nextInt(TOPS.length)]); }
        set(l, at.below(), Blocks.LODESTONE); set(l, at, Blocks.CHEST); RandomizableContainer.setBlockEntityLootTable(l, r, at, LOOT);
        Duelist e = StickCraft.DUELIST.get().create(l.getLevel());
        if (e != null) { e.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + 0.5, 90, 0); e.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null); e.setPersistenceRequired(); l.addFreshEntity(e); }
        return true;
    }
    private void set(WorldGenLevel l, BlockPos at, Block b) { l.setBlock(at, b.defaultBlockState(), 2); }
}
