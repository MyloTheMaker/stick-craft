package dev.stickcraft.entity;

import dev.stickcraft.Net;
import dev.stickcraft.StickCraft;
import dev.stickcraft.item.BlockStaff;
import dev.stickcraft.item.Staffs;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A rival who found a staff, with some block in it, and knows how to use it. */
public class Duelist extends Rival {
    public static final Block[] BLOCKS = {Blocks.MAGMA_BLOCK, Blocks.ICE, Blocks.NOTE_BLOCK, Blocks.DISPENSER, Blocks.NETHERITE_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.COPPER_BLOCK, Blocks.GLASS, Blocks.COBWEB, Blocks.CACTUS, Blocks.OAK_LOG, Blocks.STONE};
    private int wait = 50;
    public Duelist(EntityType<? extends Duelist> t, Level l) { super(t, l); xpReward = 25; }
    public static AttributeSupplier.Builder attributes() { return Rival.attributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ARMOR, 4).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.3); }

    @Override protected void dress() {
        Block b = BLOCKS[random.nextInt(BLOCKS.length)]; int c = b.defaultMapColor().col;
        StickProfile p = StickProfile.of(new int[]{0x24203A, 0x3A1E2C, 0x1E2F3A}[random.nextInt(3)], c == 0 ? 0xDDDDDD : c, random.nextInt(3), new int[]{0, 3, 4}[random.nextInt(3)], random.nextInt(3), 2, random.nextInt(2)); p.item = c == 0 ? 0xDDDDDD : c; p.thick = 105; look(p);
        ItemStack s = new ItemStack(StickCraft.BLOCK_STAFF.get()); s.set(StickCraft.INSIDE.get(), b); setItemSlot(EquipmentSlot.MAINHAND, s); setDropChance(EquipmentSlot.MAINHAND, 0.2f);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep(); LivingEntity t = getTarget();
        if (t == null || --wait > 0 || !hasLineOfSight(t) || distanceTo(t) > 18 || !(getMainHandItem().getItem() instanceof BlockStaff)) return;
        wait = 50 + random.nextInt(40); Vec3 to = t.getBoundingBox().getCenter(); lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, to); Net.show(this, Net.CAST, 0); BlockStaff.fight((ServerLevel) level(), this, Staffs.inside(getMainHandItem()), to);
    }
}
