package dev.stickcraft.item;

import dev.stickcraft.StickCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class FileItem extends BlockItem {
    public FileItem(Block b, Properties p) { super(b, p); }
    public static ItemStack of(FileRef f) { ItemStack s = new ItemStack(StickCraft.FILE_ITEM.get()); s.set(StickCraft.FILE.get(), f); return s; }
    @Override public Component getName(ItemStack s) { FileRef f = s.get(StickCraft.FILE.get()); return f == null ? super.getName(s) : Component.literal(f.name()); }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag t) { out.add(Component.translatable("stickcraft.file.about").withStyle(ChatFormatting.GRAY)); }
}
