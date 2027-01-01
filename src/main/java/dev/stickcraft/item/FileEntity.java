package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FileEntity extends BlockEntity {
    public FileRef file;
    public FileEntity(BlockPos at, BlockState s) { super(StickCraft.FILE_ENTITY.get(), at, s); }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); if (file != null) FileRef.CODEC.encodeStart(NbtOps.INSTANCE, file).result().ifPresent(n -> t.put("File", n)); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); file = t.contains("File") ? FileRef.CODEC.parse(NbtOps.INSTANCE, t.get("File")).result().orElse(null) : null; }
    @Override protected void applyImplicitComponents(DataComponentInput in) { super.applyImplicitComponents(in); file = in.get(StickCraft.FILE.get()); }
    @Override protected void collectImplicitComponents(DataComponentMap.Builder b) { super.collectImplicitComponents(b); if (file != null) b.set(StickCraft.FILE.get(), file); }
    @Override public void removeComponentsFromTag(CompoundTag t) { t.remove("File"); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { return saveWithoutMetadata(r); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
