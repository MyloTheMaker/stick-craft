package dev.stickcraft.item;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A line drawn from your hand to wherever you point, and you swing from it. */
public class InkLine extends Item {
    private static final double REACH = 36;
    /** Where it's fixed, and how long it is. One for each side: a single player game has both in one program. */
    private static final Map<UUID, double[]> HERE = new HashMap<>(), SERVER = new HashMap<>();
    public InkLine(Properties p) { super(p); }

    private static Vec3 aim(LivingEntity e) {
        Vec3 eye = e.getEyePosition(); BlockHitResult h = e.level().clip(new ClipContext(eye, eye.add(e.getLookAngle().scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
        return h.getType() == HitResult.Type.MISS ? null : h.getLocation();
    }
    /** Where somebody's line ends, if they're holding on to one. */
    public static Vec3 end(Player p) {
        if (!p.isUsingItem() || !(p.getUseItem().getItem() instanceof InkLine)) { HERE.remove(p.getUUID()); return null; }
        double[] a = HERE.get(p.getUUID());
        if (a == null) { Vec3 v = aim(p); if (v == null) return null; HERE.put(p.getUUID(), a = new double[]{v.x, v.y, v.z, v.distanceTo(p.getEyePosition())}); }
        return new Vec3(a[0], a[1], a[2]);
    }

    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.NONE; }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable("item.stickcraft.ink_line.about").withStyle(net.minecraft.ChatFormatting.GRAY)); }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h); Vec3 v = aim(p);
        if (v == null) return InteractionResultHolder.fail(s);
        (l.isClientSide ? HERE : SERVER).put(p.getUUID(), new double[]{v.x, v.y, v.z, Math.max(2, v.distanceTo(p.getEyePosition()) * 0.92)});
        p.startUsingItem(h); p.playSound(SoundEvents.BRUSH_GENERIC, 1, 1.4f);
        if (!l.isClientSide) s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h));
        return InteractionResultHolder.consume(s);
    }
    @Override public void onUseTick(Level l, LivingEntity e, ItemStack s, int left) {
        e.resetFallDistance(); if (!(e instanceof Player p)) return;
        double[] a = (l.isClientSide ? HERE : SERVER).get(p.getUUID()); if (a == null) return;
        Vec3 to = new Vec3(a[0], a[1], a[2]).subtract(p.getEyePosition()); double d = to.length();
        if (d > REACH * 1.6) { p.stopUsingItem(); return; }
        if (!p.isLocalPlayer()) return; // everybody moves themselves
        a[3] = Math.max(2, a[3] - (p.isShiftKeyDown() ? -0.25 : 0.11));
        Vec3 v = p.getDeltaMovement(), n = to.scale(1 / Math.max(0.1, d));
        if (d > a[3]) { double out = -v.dot(n); if (out > 0) v = v.add(n.scale(out)); v = v.add(n.scale(Math.min(0.28, (d - a[3]) * 0.22))); }
        if (!p.onGround()) v = v.add(p.getLookAngle().multiply(1, 0, 1).scale(0.022)).scale(1.006);
        p.setDeltaMovement(v.length() > 2.2 ? v.normalize().scale(2.2) : v);
    }
    @Override public void releaseUsing(ItemStack s, Level l, LivingEntity e, int left) { (l.isClientSide ? HERE : SERVER).remove(e.getUUID()); if (e instanceof Player p && p.isLocalPlayer() && !p.onGround()) p.setDeltaMovement(p.getDeltaMovement().multiply(1.12, 1.05, 1.12).add(0, 0.14, 0)); }
    @Override public void inventoryTick(ItemStack s, Level l, Entity e, int i, boolean sel) { if (!sel && e instanceof Player p && !p.isUsingItem()) (l.isClientSide ? HERE : SERVER).remove(p.getUUID()); }
}
