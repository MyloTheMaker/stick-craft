package dev.stickcraft.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A chance block on a stick: the surprise happens where you point. */
public class ChanceStaff extends Item {
    public ChanceStaff(Properties p) { super(p); }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        if (p.isSecondaryUseActive()) { if (l.isClientSide) dev.stickcraft.client.ClientNet.openStaff(h); return InteractionResultHolder.sidedSuccess(s, l.isClientSide); }
        if (l instanceof ServerLevel sl) {
            Vec3 at = CommandStaff.aim(p, 24), from = p.getEyePosition().subtract(0, 0.3, 0);
            for (int i = 1; i < 20; i++) { Vec3 v = from.lerp(at, i / 20.0); sl.sendParticles(ParticleTypes.WAX_ON, v.x, v.y, v.z, 1, 0.05, 0.05, 0.05, 0); }
            Chance.roll(sl, p, at, sl.random.nextInt(Chance.count()));
            s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h));
        }
        p.getCooldowns().addCooldown(this, 60);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }
}
