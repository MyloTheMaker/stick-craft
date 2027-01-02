package dev.stickcraft.item;

import dev.stickcraft.Later;
import dev.stickcraft.Moods;
import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Things like those in the shorts: for music, lessons, rides and nonsense. */
public final class Props {
    private Props() {}
    /** Says what it's for. */
    public static class Told extends Item {
        public Told(Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY)); }
        InteractionResultHolder<ItemStack> done(Level l, Player p, InteractionHand h, int wait, int wear) { ItemStack s = p.getItemInHand(h); if (!l.isClientSide && wear > 0) s.hurtAndBreak(wear, p, LivingEntity.getSlotForHand(h)); p.getCooldowns().addCooldown(this, wait); return InteractionResultHolder.sidedSuccess(s, l.isClientSide); }
    }
    private static boolean pay(Player p, Item i, int n) {
        if (p.getAbilities().instabuild) return true;
        if (p.getInventory().countItem(i) < n) { p.displayClientMessage(Component.translatable("stickcraft.props.needs", n, i.getDescription()), true); return false; }
        p.getInventory().clearOrCountMatchingItems(q -> q.is(i), n, p.inventoryMenu.getCraftSlots()); return true;
    }

    /** As long as it plays, nobody around wants to fight. Not even the Warden. */
    public static class Flute extends Told {
        private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};
        public Flute(Properties p) { super(p); }
        @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }
        @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.EAT; }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { p.startUsingItem(h); return InteractionResultHolder.consume(p.getItemInHand(h)); }
        @Override public void onUseTick(Level l, LivingEntity e, ItemStack s, int left) {
            int t = getUseDuration(s, e) - left; if (!(l instanceof ServerLevel sl) || t % 7 != 0) return;
            int n = SCALE[Math.floorMod(Math.round((40 - e.getXRot()) / 80 * 10) + new int[]{0, 2, 1, 3, 2, 4, 1, 0}[t / 7 % 8], SCALE.length)];
            sl.playSound(null, e.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1, (float) Math.pow(2, (n - 12) / 12.0)); sl.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY(1) + 0.2, e.getZ(), 0, n / 24.0, 0, 0, 1);
            if (t % 21 == 0) { calm(sl, e); if (e instanceof Player p && t % 140 == 0) s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(p.getUsedItemHand())); }
        }
        public static void calm(ServerLevel l, LivingEntity by) { for (Mob m : l.getEntitiesOfClass(Mob.class, by.getBoundingBox().inflate(14), m -> m instanceof Enemy && !(m instanceof dev.stickcraft.entity.Tyrant))) { Moods.forget(m); m.addEffect(new MobEffectInstance(Moods.CALM, 100, 0, true, false)); } }
    }

    /** Class starts: the monsters around you learn to behave, and stand up for you. */
    public static class Bell extends Told {
        public Bell(Properties p) { super(p); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (l instanceof ServerLevel sl) { sl.playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2, 1.2f); p.displayClientMessage(Component.translatable("stickcraft.props.class", ring(sl, p)), true); }
            return done(l, p, h, 900, 1);
        }
        public static int ring(ServerLevel l, LivingEntity by) {
            var es = l.getEntitiesOfClass(Mob.class, by.getBoundingBox().inflate(12), m -> m instanceof Enemy && m.getMaxHealth() <= 60 && !Moods.boss(m)); int n = 0;
            for (Mob m : es) { if (n++ >= 8) break; m.removeEffect(Moods.CALM); m.addEffect(new MobEffectInstance(Moods.STUDENT, 1200)); m.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 1200, 0, true, false)); l.sendParticles(ParticleTypes.ENCHANT, m.getX(), m.getY(1), m.getZ(), 30, 0.3, 0.3, 0.3, 0.4); }
            return Math.min(n, 8);
        }
    }

    /** Get on anything, and steer it. */
    public static class Reins extends Told {
        public Reins(Properties p) { super(p); }
        private InteractionResult mount(ItemStack s, Player p, LivingEntity e, InteractionHand h) {
            if (!(e instanceof Mob m) || Moods.boss(m) || m.isVehicle() || p.isPassenger() || p.isSecondaryUseActive()) return InteractionResult.PASS;
            if (!p.level().isClientSide && p.startRiding(m, true)) { m.setPersistenceRequired(); p.level().playSound(null, m.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1, 1); s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h)); }
            return InteractionResult.sidedSuccess(p.level().isClientSide);
        }
        /** Out of its mouth, not through its head. */
        public static void spit(ServerLevel l, Player p, Mob m, Vec3 at, double r, float hurt) { Vec3 c = m.getBoundingBox().getCenter(), d = at.subtract(c).normalize(); Spells.fireball(l, p, c.add(d.scale(m.getBbWidth() * 0.75 + 1.4)), at, r, hurt); }
        @Override public InteractionResult interactLivingEntity(ItemStack s, Player p, LivingEntity e, InteractionHand h) { return mount(s, p, e, h); }
        /** From afar it catches them; on a ghast it makes it spit. */
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (p.getVehicle() instanceof Mob m) { if (l instanceof ServerLevel sl) { if (m instanceof net.minecraft.world.entity.monster.Ghast) { sl.playSound(null, m.blockPosition(), SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1, 1); spit(sl, p, m, CommandStaff.aim(p, 40), 3.5, 10); } else if (m instanceof net.minecraft.world.entity.monster.Blaze) spit(sl, p, m, CommandStaff.aim(p, 40), 2, 6); else return InteractionResultHolder.pass(p.getItemInHand(h)); } return done(l, p, h, 25, 0); }
            if (!(l instanceof ServerLevel sl)) return InteractionResultHolder.success(p.getItemInHand(h));
            LivingEntity e = Spells.target(sl, p, 20);
            if (!(e instanceof Mob)) { Vec3 at = CommandStaff.aim(p, 20); e = sl.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(at, at).inflate(3.5), m -> p.hasLineOfSight(m)).stream().min(java.util.Comparator.comparingDouble(m -> m.getBoundingBox().distanceToSqr(at))).orElse(null); } // nearly is good enough
            if (!(e instanceof Mob) || Moods.boss(e)) return InteractionResultHolder.fail(p.getItemInHand(h));
            Vec3 from = Spells.hand(p), to = e.getEyePosition(); double d = from.distanceTo(to); for (double x = 0; x < d; x += 0.4) { Vec3 v = from.lerp(to, x / d); sl.sendParticles(ParticleTypes.CRIT, v.x, v.y, v.z, 1, 0, 0, 0, 0); }
            mount(p.getItemInHand(h), p, e, h); return done(l, p, h, 10, 0);
        }
    }

    /** Shoots whatever you can eat. Friends get better from it, the others get hurt. */
    public static class Cannon extends Told {
        public Cannon(Properties p) { super(p); }
        private static boolean ammo(ItemStack s, Player p) { return s.getFoodProperties(p) != null && s.getMaxStackSize() > 1; }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            ItemStack a = h == InteractionHand.MAIN_HAND && ammo(p.getOffhandItem(), p) ? p.getOffhandItem() : ItemStack.EMPTY;
            for (int i = 0; i < p.getInventory().getContainerSize() && a.isEmpty(); i++) if (ammo(p.getInventory().getItem(i), p)) a = p.getInventory().getItem(i);
            if (a.isEmpty() && p.getAbilities().instabuild) a = new ItemStack(Items.POTATO);
            if (a.isEmpty()) { if (!l.isClientSide) p.displayClientMessage(Component.translatable("stickcraft.props.hungry"), true); return InteractionResultHolder.fail(p.getItemInHand(h)); }
            if (l instanceof ServerLevel sl) { ItemStack one = a.copyWithCount(1); if (!p.getAbilities().instabuild) a.shrink(1); shoot(sl, p, one); }
            return done(l, p, h, 5, 1);
        }
        public static void shoot(ServerLevel l, LivingEntity p, ItemStack one) {
            var food = one.getFoodProperties(p); int fills = food == null ? 1 : food.nutrition(); boolean hot = one.is(Items.BAKED_POTATO);
            Vec3 look = p.getLookAngle(), at = Spells.hand(p); ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, one); e.setNeverPickUp(); e.setNoGravity(true); Vec3[] v = {look.scale(1.5)}; e.setDeltaMovement(v[0]); l.addFreshEntity(e); int[] n = {0};
            l.playSound(null, p.blockPosition(), SoundEvents.DISPENSER_LAUNCH, p.getSoundSource(), 1, 0.7f); l.playSound(null, p.blockPosition(), SoundEvents.CHICKEN_EGG, p.getSoundSource(), 1, 0.6f); l.sendParticles(ParticleTypes.CLOUD, at.x + look.x, at.y + look.y, at.z + look.z, 6, 0.1, 0.1, 0.1, 0.03);
            Later.every(0, () -> {
                if (e.isRemoved()) return true;
                LivingEntity hit = l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().expandTowards(v[0]).inflate(0.3), q -> q != p && q.isAlive() && !q.isSpectator()).stream().findFirst().orElse(null);
                if (hit != null) {
                    if (Sticks.foe(p, hit) && !(hit instanceof net.minecraft.world.entity.animal.Animal)) { hit.invulnerableTime = 0; hit.hurt(l.damageSources().mobProjectile(e, p), 4 + fills * 0.6f); Sticks.fling(hit, v[0].scale(0.25).add(0, 0.15, 0)); }
                    else { hit.heal(fills); if (hit instanceof Player q) q.getFoodData().eat(fills, 0.5f); l.sendParticles(ParticleTypes.HEART, hit.getX(), hit.getY(1), hit.getZ(), 2, 0.3, 0.1, 0.3, 0); }
                }
                if (hit == null && ++n[0] < 50 && !(n[0] > 1 && (e.horizontalCollision || e.verticalCollision))) { v[0] = v[0].add(0, -0.03, 0); e.setDeltaMovement(v[0]); e.hurtMarked = true; return false; }
                l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, one), e.getX(), e.getY(), e.getZ(), 14, 0.15, 0.15, 0.15, 0.12); l.playSound(null, e.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, p.getSoundSource(), 0.8f, 1.3f); if (hot) Spells.boom(l, p, e.position(), 2.5, 6); e.discard(); return true;
            });
        }
    }

    /** Chords that hit everyone ahead. In time, the fourth one brings the house down. */
    public static class Guitar extends Told {
        private static final int[][] CHORDS = {{0, 4, 7}, {5, 9, 12}, {7, 11, 14}, {9, 12, 16}}; private static final Map<UUID, long[]> BEAT = new HashMap<>();
        public Guitar(Properties p) { super(p); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (l instanceof ServerLevel sl) { long now = l.getGameTime(); long[] b = BEAT.computeIfAbsent(p.getUUID(), k -> new long[2]); b[1] = now - b[0] < 22 ? b[1] + 1 : 0; b[0] = now; play(sl, p, (int) (b[1] % 4)); }
            return done(l, p, h, 9, 1);
        }
        public static void play(ServerLevel l, LivingEntity by, int beat) {
            for (int n : CHORDS[beat]) { float pitch = (float) Math.pow(2, (n - 6) / 12.0); l.playSound(null, by.blockPosition(), SoundEvents.NOTE_BLOCK_GUITAR.value(), by.getSoundSource(), 1.4f, pitch); if (beat == 3) l.playSound(null, by.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), by.getSoundSource(), 0.8f, pitch); }
            Vec3 look = by.getLookAngle(), eye = by.getEyePosition(); boolean big = beat == 3; double reach = big ? 11 : 6.5;
            for (int i = 1; i <= reach; i++) { Vec3 v = eye.add(look.scale(i)); for (int k = 0; k < 3; k++) l.sendParticles(ParticleTypes.NOTE, v.x, v.y + (k - 1) * i * 0.14, v.z, 0, (beat * 6 + k * 2 + i) % 24 / 24.0, 0, 0, 1); if (big && i % 3 == 0) l.sendParticles(ParticleTypes.SONIC_BOOM, v.x, v.y, v.z, 1, 0, 0, 0, 0); }
            for (LivingEntity e : Spells.near(l, by, eye.add(look.scale(reach / 2)), reach / 2 + 1)) { if (e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) < 0.55) continue; e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), big ? 11 : 5); Sticks.fling(e, look.scale(big ? 1.3 : 0.35).add(0, big ? 0.55 : 0.15, 0)); }
        }
    }

    /** Grows out of the wand and withers by itself. */
    public static class WartWand extends Told {
        public WartWand(Properties p) { super(p); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { if (l instanceof ServerLevel sl && p.mayBuild()) grow(sl, p, p.isSecondaryUseActive()); return done(l, p, h, 30, 1); }
        public static void grow(ServerLevel l, Player p, boolean wall) {
            Vec3 d = p.getLookAngle(); BlockPos o = p.blockPosition(); boolean x = Math.abs(d.x) >= Math.abs(d.z); int s = (x ? d.x : d.z) > 0 ? 1 : -1; double slope = Math.max(-1, Math.min(1, d.y / Math.max(0.2, Math.hypot(d.x, d.z))));
            for (int i = 0; i < (wall ? 15 : 14); i++) {
                int k = i; Later.in(wall ? i / 3 : i, () -> {
                    BlockPos at = wall ? o.offset(x ? 2 * s : k % 3 - 1, k / 3, x ? k % 3 - 1 : 2 * s) : o.offset(x ? (k + 1) * s : 0, (int) Math.round(slope * k) - 1, x ? 0 : (k + 1) * s);
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at).inflate(0.4), e -> Sticks.foe(p, e))) { e.hurt(l.damageSources().playerAttack(p), 6); Sticks.fling(e, new Vec3(x ? s * 0.4 : 0, 0.6, x ? 0 : s * 0.4)); }
                    if (!l.getBlockState(at).canBeReplaced() || !l.getFluidState(at).isEmpty() || !l.mayInteract(p, at) || !l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at)).isEmpty()) return;
                    l.setBlock(at, StickCraft.WART.get().defaultBlockState(), 3); l.playSound(null, at, SoundEvents.NETHER_WART_PLANTED, SoundSource.PLAYERS, 1, 0.8f + k * 0.03f);
                });
            }
        }
    }
    public static class Wart extends Block {
        public Wart(Properties p) { super(p); }
        @Override protected void onPlace(BlockState s, Level l, BlockPos at, BlockState was, boolean moved) { l.scheduleTick(at, this, 200 + l.random.nextInt(30)); }
        @Override protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) { l.destroyBlock(at, false); }
    }

    /** Anything that could be in a chest anywhere. */
    public static class Orb extends Told {
        private static final String[] FROM = {"simple_dungeon", "abandoned_mineshaft", "desert_pyramid", "jungle_temple", "nether_bridge", "bastion_other", "end_city_treasure", "woodland_mansion", "buried_treasure", "shipwreck_treasure", "ancient_city", "stronghold_corridor", "ruined_portal", "pillager_outpost", "village/village_weaponsmith"};
        public Orb(Properties p) { super(p); }
        @Override public boolean isFoil(ItemStack s) { return true; }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (l instanceof ServerLevel sl) { if (!pay(p, StickCraft.PIXEL.get(), 6)) return InteractionResultHolder.fail(p.getItemInHand(h)); wonder(sl, p); }
            else if (!p.getAbilities().instabuild && p.getInventory().countItem(StickCraft.PIXEL.get()) < 6) return InteractionResultHolder.fail(p.getItemInHand(h));
            return done(l, p, h, 30, 1);
        }
        public static ItemStack wonder(ServerLevel l, Player p) {
            ItemStack got = ItemStack.EMPTY;
            for (int i = 0; i < 6 && got.isEmpty(); i++) { LootTable t = l.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("chests/" + FROM[l.random.nextInt(FROM.length)]))); var all = t.getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, p.position()).withLuck(p.getLuck()).create(LootContextParamSets.CHEST)); if (!all.isEmpty()) got = all.get(l.random.nextInt(all.size())); }
            Vec3 d = p.getLookAngle(), at = Spells.hand(p).add(d.scale(0.8)); l.sendParticles(ParticleTypes.PORTAL, at.x, at.y, at.z, 40, 0.2, 0.2, 0.2, 0.6); l.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.06); l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.3f);
            if (!got.isEmpty()) { ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, got); e.setDeltaMovement(d.x * 0.15, 0.25, d.z * 0.15); e.setPickUpDelay(15); l.addFreshEntity(e); } return got;
        }
    }

    /** Nothing in the hat... */
    public static class Hat extends Told {
        public Hat(Properties p) { super(p); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { if (l instanceof ServerLevel sl) trick(sl, p, sl.random.nextInt(20)); return done(l, p, h, 30, 1); }
        public static void trick(ServerLevel l, Player p, int n) {
            Vec3 d = p.getLookAngle(), at = Spells.hand(p).add(d.scale(0.9)); l.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.03); l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1, 1.5f);
            if (n < 12) { Rabbit r = EntityType.RABBIT.create(l); if (r == null) return; r.moveTo(at.x, at.y, at.z, p.getYRot(), 0); r.setVariant(n == 0 ? Rabbit.Variant.EVIL : Rabbit.Variant.values()[n % 6]); l.addFreshEntity(r); r.setDeltaMovement(d.scale(0.5).add(0, 0.35, 0)); if (n == 0) p.displayClientMessage(Component.translatable("stickcraft.props.bunny").withStyle(ChatFormatting.RED), true); }
            else if (n < 15) { for (int i = 0; i < 3; i++) { var c = EntityType.PARROT.create(l); if (c == null) return; c.moveTo(at.x, at.y + i * 0.3, at.z, p.getYRot(), 0); c.setVariant(net.minecraft.world.entity.animal.Parrot.Variant.byId(l.random.nextInt(5))); l.addFreshEntity(c); c.setDeltaMovement(d.scale(0.4).add(0, 0.3, 0)); } }
            else { Item[] f = {Items.POPPY, Items.DANDELION, Items.BLUE_ORCHID, Items.ALLIUM, Items.CARROT, Items.ORANGE_TULIP, Items.CAKE}; ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, new ItemStack(f[l.random.nextInt(f.length)], 1)); e.setDeltaMovement(d.scale(0.25).add(0, 0.25, 0)); l.addFreshEntity(e); }
        }
    }

    /** Crafting, just by thinking about it. */
    public static class Cap extends Told implements net.minecraft.world.item.Equipable {
        public Cap(Properties p) { super(p); }
        @Override public net.minecraft.world.entity.EquipmentSlot getEquipmentSlot() { return net.minecraft.world.entity.EquipmentSlot.HEAD; }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (p.isSecondaryUseActive()) return swapWithEquipmentSlot(this, l, p, h);
            if (!l.isClientSide) think(p); return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
        }
        public static void think(Player p) { p.openMenu(new SimpleMenuProvider((id, inv, q) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(q.level(), q.blockPosition())) { @Override public boolean stillValid(Player w) { return w.isAlive(); } }, Component.translatable("container.crafting"))); }
    }

    public static class Feather extends Told {
        public Feather(Properties p) { super(p); }
        @Override public InteractionResult interactLivingEntity(ItemStack s, Player p, LivingEntity e, InteractionHand h) {
            if (p.getCooldowns().isOnCooldown(this) || Moods.boss(e) || e instanceof Player q && !p.canHarmPlayer(q)) return InteractionResult.PASS;
            if (!p.level().isClientSide) { e.addEffect(new MobEffectInstance(Moods.TICKLED, e instanceof Player ? 30 : 80, 0, true, false)); p.level().playSound(null, e.blockPosition(), SoundEvents.FOX_SNIFF, SoundSource.PLAYERS, 1, 1.7f); p.level().playSound(null, e.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.PLAYERS, 0.5f, 2); s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(h)); }
            p.getCooldowns().addCooldown(this, 30); return InteractionResult.sidedSuccess(p.level().isClientSide);
        }
    }
}
