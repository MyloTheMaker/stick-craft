package dev.stickcraft.item;

import dev.stickcraft.Sticks;
import dev.stickcraft.entity.NoteShot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shoots notes; look up for higher ones. Keep a steady beat and every eighth shot is a drop. */
public class NoteBlaster extends Item {
    public NoteBlaster(Properties p) { super(p); }
    private static final Map<UUID, long[]> BEAT = new HashMap<>(); // last shot, last gap, groove
    private static final int[] SCALE = {0, 3, 5, 7, 10, 12, 15, 17, 19, 22, 24};

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        if (l instanceof ServerLevel sl) {
            long now = l.getGameTime();
            long[] b = BEAT.computeIfAbsent(p.getUUID(), k -> new long[3]);
            long gap = now - b[0];
            b[2] = gap <= 16 && Math.abs(gap - b[1]) <= 1 ? b[2] + 1 : 0;
            b[1] = gap; b[0] = now;
            int step = Math.max(0, Math.min(10, Math.round((40 - p.getXRot()) / 80 * 10))), pitch = SCALE[step];
            boolean big = b[2] >= 7;
            if (big) { b[2] = 0; drop(sl, p); }
            NoteShot n = new NoteShot(sl, p, pitch, big ? 9 : 4 + Math.min(3, b[2] * 0.5f));
            n.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 1.9f, 0.4f);
            sl.addFreshEntity(n);
            sl.playSound(null, p.blockPosition(), (big ? SoundEvents.NOTE_BLOCK_PLING : SoundEvents.NOTE_BLOCK_BIT).value(), SoundSource.PLAYERS, 1.5f, (float) Math.pow(2, (pitch - 12) / 12.0));
            if (b[2] > 0) p.displayClientMessage(Component.literal("\u266A".repeat((int) b[2]) + "\u00B7".repeat((int) Math.max(0, 7 - b[2]))).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h));
        }
        p.getCooldowns().addCooldown(this, 2);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    private static void drop(ServerLevel l, Player p) {
        Vec3 from = p.getEyePosition(), look = p.getLookAngle();
        for (int i = 1; i < 14; i++) { Vec3 v = from.add(look.scale(i)); l.sendParticles(ParticleTypes.SONIC_BOOM, v.x, v.y, v.z, 1, 0, 0, 0, 0); }
        l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 3, 0.6f);
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(look.scale(14)).inflate(2), e -> Sticks.foe(p, e))) {
            Vec3 d = e.getEyePosition().subtract(from);
            if (d.normalize().dot(look) > 0.9) { e.hurt(l.damageSources().sonicBoom(p), 8); Sticks.fling(e, look.scale(1.2).add(0, 0.5, 0)); }
        }
    }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable("item.stickcraft.note_blaster.about").withStyle(ChatFormatting.GRAY)); }
}
