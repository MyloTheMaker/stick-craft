package dev.stickcraft.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A staff with the Ultimate Core in it. Whoever holds it can fly (see its attributes). */
public class UltimateWeapon extends CommandStaff {
    private static final String[] POWERS = {"beam", "worlds", "hole", "meteors", "stop", "shatter", "warp", "shield"};
    private static final int[] WAIT = {20, 80, 200, 140, 400, 60, 12, 260};
    public UltimateWeapon(Properties p) { super(p, POWERS); }

    @Override protected InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s) {
        int m = mode(s);
        if (m == 0) { p.startUsingItem(h); return InteractionResultHolder.consume(s); }
        if (l instanceof ServerLevel sl && !power(sl, p, m, aim(p, 40))) return InteractionResultHolder.fail(s);
        if (l instanceof ServerLevel sl && m != 6 && m != 4) Staffs.echo(sl, p, s, () -> power(sl, p, m, aim(p, 40)));
        Staffs.rest(p, s, WAIT[m]);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }
    public static boolean power(ServerLevel l, LivingEntity by, int m, Vec3 at) {
        switch (m) {
            case 0 -> Spells.ray(l, by, 48, 5, Spells.glow(by, ParticleTypes.END_ROD), true);
            case 1 -> Spells.worlds(l, by);
            case 2 -> Spells.hole(l, by, at);
            case 3 -> Spells.meteors(l, by, at);
            case 4 -> Spells.stop(l, by, 120);
            case 5 -> { dev.stickcraft.Sticks.slam(by, 9, 16); Spells.push(l, by, 9, 0); }
            case 6 -> { return by instanceof ServerPlayer p && Spells.blink(p, 48); }
            default -> Spells.shield(l, by, 200);
        }
        return true;
    }
    @Override public void onUseTick(Level l, LivingEntity e, ItemStack s, int left) {
        if (!(l instanceof ServerLevel sl) || mode(s) != 0) return;
        int t = getUseDuration(s, e) - left;
        if (t % 3 == 0) power(sl, e, 0, null);
        if (t % 12 == 0) sl.playSound(null, e.blockPosition(), SoundEvents.BEACON_AMBIENT, e.getSoundSource(), 1.5f, 1.9f);
        if (t >= 100) { e.stopUsingItem(); if (e instanceof Player p) p.getCooldowns().addCooldown(this, 60); }
    }
    @Override public void releaseUsing(ItemStack s, Level l, LivingEntity e, int left) { if (mode(s) == 0 && e instanceof Player p) p.getCooldowns().addCooldown(this, WAIT[0]); }
}
