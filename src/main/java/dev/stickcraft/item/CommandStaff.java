package dev.stickcraft.item;

import dev.stickcraft.Later;
import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.entity.Crew;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Dropped by the Sketch Tyrant: bends the rules of the world around you. */
public class CommandStaff extends ModeItem {
    public CommandStaff(Properties p) { super(p, "barrage", "lightning", "levitate", "freeze", "giant", "clones"); }
    @Override public boolean isFoil(ItemStack s) { return true; }

    @Override protected InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s) {
        int m = mode(s);
        if (l instanceof ServerLevel sl) cast(sl, p, m, aim(p, 40));
        p.getCooldowns().addCooldown(this, new int[]{25, 30, 70, 120, 500, 300}[m]);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    static Vec3 aim(LivingEntity e, double reach) {
        Vec3 eye = e.getEyePosition(), to = eye.add(e.getLookAngle().scale(reach));
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(e.level(), e, eye, to, e.getBoundingBox().expandTowards(e.getLookAngle().scale(reach)).inflate(1), q -> q instanceof LivingEntity && q.isPickable(), 0.3f);
        Vec3 b = e.level().clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getLocation();
        return hit != null && hit.getLocation().distanceTo(eye) < b.distanceTo(eye) ? hit.getEntity().position() : b;
    }

    /** The Tyrant uses these too. */
    public static void cast(ServerLevel l, LivingEntity by, int mode, Vec3 at) {
        l.playSound(null, by.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, by.getSoundSource(), 1, 1.2f);
        l.sendParticles(ParticleTypes.ENCHANT, by.getX(), by.getY(1.1), by.getZ(), 30, 0.4, 0.4, 0.4, 0.6);
        switch (mode) {
            case 0 -> { for (int i = 0; i < 5; i++) { int n = i; Later.in(i * 3, () -> hurl(l, by, at, n)); } }
            case 1 -> { for (int i = 0; i < 3; i++) { int n = i; Later.in(i * 5, () -> {
                LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
                if (b == null) return;
                double a = n * 2.1, r = n == 0 ? 0 : 2.2; // no fires: the bolt is for show, the damage is ours
                b.moveTo(at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r); b.setVisualOnly(true); l.addFreshEntity(b);
                for (LivingEntity e : near(l, by, b.position(), 2.5)) { e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), 6); }
            }); } }
            case 2 -> { List<LivingEntity> es = near(l, by, by.position(), 12); for (LivingEntity e : es) { e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 24, 9)); }
                Later.in(26, () -> { for (LivingEntity e : es) if (e.isAlive()) { e.removeEffect(MobEffects.LEVITATION); e.setDeltaMovement(0, -2.6, 0); e.hurtMarked = true; e.fallDistance = Math.max(e.fallDistance, 9); } }); }
            case 3 -> { for (LivingEntity e : near(l, by, by.position(), 16)) { e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 50)); e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 9)); e.setTicksFrozen(300); l.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY(0.5), e.getZ(), 20, 0.3, 0.6, 0.3, 0.02); } l.playSound(null, by.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, by.getSoundSource(), 1, 0.8f); }
            case 4 -> giant(by, 400);
            default -> { if (by instanceof Player p) for (int i = 0; i < 3; i++) { double a = i * 2.1; Crew c = Crew.doodle(l, p, by.position().add(Math.cos(a) * 1.5, 0.2, Math.sin(a) * 1.5)); c.copy(p); l.addFreshEntity(c); } }
        }
    }

    private static List<LivingEntity> near(ServerLevel l, LivingEntity by, Vec3 at, double r) { return l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(r), e -> e.position().distanceTo(at) <= r + 1 && Sticks.foe(by, e)); }

    /** Tears a copy of the ground out and throws it. The ground itself stays, and the block breaks where it lands. */
    private static void hurl(ServerLevel l, LivingEntity by, Vec3 at, int n) {
        if (!by.isAlive()) return;
        double a = n * 1.256 + by.getYRot(); Vec3 from = by.position().add(Math.cos(a) * 1.8, by.getBbHeight() + 0.6, Math.sin(a) * 1.8);
        BlockPos under = BlockPos.containing(from.x, by.getY() - 0.5, from.z);
        BlockState s = l.getBlockState(under);
        if (s.isAir() || s.hasBlockEntity() || !s.isCollisionShapeFullBlock(l, under)) s = Blocks.COBBLESTONE.defaultBlockState();
        Hurled.launch(l, by, s, from, at);
        l.playSound(null, by.blockPosition(), SoundEvents.STONE_BREAK, by.getSoundSource(), 1, 0.7f);
    }

    public static void giant(LivingEntity e, int ticks) {
        mod(e, Attributes.SCALE, "giant_scale", 1.6); mod(e, Attributes.STEP_HEIGHT, "giant_step", 1); mod(e, Attributes.ATTACK_DAMAGE, "giant_damage", 6); mod(e, Attributes.ENTITY_INTERACTION_RANGE, "giant_reach", 3); mod(e, Attributes.JUMP_STRENGTH, "giant_jump", 0.2);
        Later.in(ticks, () -> { for (var a : List.of(Attributes.SCALE, Attributes.STEP_HEIGHT, Attributes.ATTACK_DAMAGE, Attributes.ENTITY_INTERACTION_RANGE, Attributes.JUMP_STRENGTH)) { var i = e.getAttribute(a); if (i != null) for (String n : new String[]{"giant_scale", "giant_step", "giant_damage", "giant_reach", "giant_jump"}) i.removeModifier(StickCraft.id(n)); } });
    }
    private static void mod(LivingEntity e, net.minecraft.core.Holder<Attribute> a, String name, double v) { var i = e.getAttribute(a); if (i != null) i.addOrUpdateTransientModifier(new AttributeModifier(StickCraft.id(name), v, AttributeModifier.Operation.ADD_VALUE)); }
}
