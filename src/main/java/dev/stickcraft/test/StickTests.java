package dev.stickcraft.test;

import com.mojang.authlib.GameProfile;
import dev.stickcraft.DeskServer;
import dev.stickcraft.Net;
import dev.stickcraft.Powers;
import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.entity.Crew;
import dev.stickcraft.entity.Rival;
import dev.stickcraft.entity.Tyrant;
import dev.stickcraft.item.Chance;
import dev.stickcraft.item.CommandStaff;
import dev.stickcraft.item.InkBlock;
import dev.stickcraft.item.ParkourToken;
import dev.stickcraft.item.Stylus;
import dev.stickcraft.item.Trowel;
import dev.stickcraft.rig.StickProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Random;
import java.util.UUID;

/** Server-side checks, run by the build (gradlew runGameTestServer). They do nothing in a normal game. */
@GameTestHolder(StickCraft.ID)
@PrefixGameTestTemplate(false)
public final class StickTests {
    private StickTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "stick"));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 1.5));
        p.moveTo(at.x, at.y, at.z, 0, 0);
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        Sticks.setLook(p, new StickProfile().code());
        return p;
    }
    private static ItemStack tool(net.minecraft.world.item.Item i, int mode) { ItemStack s = new ItemStack(i); s.set(StickCraft.MODE.get(), mode); return s; }
    private static int ink(GameTestHelper h) { int n = 0; for (BlockPos q : BlockPos.betweenClosed(h.absolutePos(new BlockPos(-2, 0, -2)), h.absolutePos(new BlockPos(10, 9, 12)))) if (h.getLevel().getBlockState(q).getBlock() instanceof InkBlock) n++; return n; }

    @GameTest(template = "empty") public static void codes(GameTestHelper h) {
        Random r = new Random(1);
        for (int i = 0; i < 300; i++) { String c = StickProfile.random(r).code(); h.assertTrue(c.equals(StickProfile.parse(c).code()), "code changed: " + c); }
        StickProfile old = StickProfile.parse("STICK-AXo_0P_SP__IPWp0ZGRkFgAAAwIBBAAAAw"); h.assertTrue(old != null && old.hat == 3 && old.back == 2 && old.color == 0x7A3FD0, "a code from an earlier version is lost");
        StickProfile full = StickProfile.random(r); full.eyes = 13; java.util.Arrays.fill(full.paint, 0x123456); h.assertTrue(full.code().length() <= 160 && full.code().equals(StickProfile.parse(full.code()).code()), "the longest code doesn't fit");
        h.assertTrue(StickProfile.parse("STICK-!!") == null && StickProfile.parse("") == null, "rubbish was taken for a code");
        h.succeed();
    }
    @GameTest(template = "empty") public static void flamesAreLocked(GameTestHelper h) {
        ServerPlayer p = player(h);
        StickProfile l = new StickProfile(); l.trail = 5;
        Sticks.setLook(p, l.code()); h.assertTrue(Sticks.look(p).trail == 0, "flames without the power");
        Powers.choose(p, Powers.FIRE); h.assertTrue(!Powers.knows(Powers.bits(p), Powers.FIRE), "learned without the feat");
        Powers.did(p, Powers.FIRE); Powers.choose(p, Powers.FIRE); h.assertTrue(!Powers.knows(Powers.bits(p), Powers.FIRE), "learned for free");
        p.getInventory().add(new ItemStack(StickCraft.PIXEL.get(), 30)); Powers.choose(p, Powers.FIRE);
        h.assertTrue(Powers.active(p) == Powers.FIRE && p.getInventory().countItem(StickCraft.PIXEL.get()) == 6, "didn't learn it properly");
        Sticks.setLook(p, l.code()); h.assertTrue(Sticks.look(p).trail == 5, "still no flames");
        LivingEntity z = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 5)); float was = z.getHealth();
        h.assertTrue(Powers.use(p), "no blast"); h.assertTrue(z.getHealth() < was && z.isOnFire(), "the blast missed");
        h.succeed();
    }
    @GameTest(template = "empty") public static void pen(GameTestHelper h) {
        ServerPlayer p = player(h); ItemStack s = tool(StickCraft.STYLUS.get(), Stylus.DRAW);
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
        StickCraft.STYLUS.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        for (int i = 0; i < 10; i++) { p.setYRot(-40 + i * 8); p.setXRot(-10); s.getItem().onUseTick(h.getLevel(), p, s, 100); }
        int n = ink(h); h.assertTrue(n >= 4, "only " + n + " ink");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BRICKS, 64)); p.setItemInHand(InteractionHand.MAIN_HAND, s = tool(StickCraft.STYLUS.get(), Stylus.FILL));
        p.setYRot(0); p.setXRot(-10); s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(ink(h) < n && p.getOffhandItem().getCount() < 64, "fill did nothing: " + ink(h));
        h.succeed();
    }
    @GameTest(template = "empty") public static void trowel(GameTestHelper h) {
        ServerPlayer p = player(h); p.setItemInHand(InteractionHand.MAIN_HAND, tool(StickCraft.TROWEL.get(), 2)); p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COBBLESTONE, 64));
        h.assertTrue(Trowel.plan(p, 0).size() == 17, "bridge plan");
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.succeedWhen(() -> h.assertTrue(p.getOffhandItem().getCount() == 64 - 28, "wall: " + p.getOffhandItem().getCount() + " left"));
    }
    @GameTest(template = "empty") public static void combo(GameTestHelper h) {
        ServerPlayer p = player(h); LivingEntity z = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(4, 2, 3));
        for (int i = 0; i < 4; i++) h.runAfterDelay(1 + i * 12, () -> { z.invulnerableTime = 0; z.hurt(h.getLevel().damageSources().playerAttack(p), 1); });
        h.runAfterDelay(45, () -> { h.assertTrue(z.getHealth() <= 100 - 4 * 4, "fists too weak: " + z.getHealth()); h.succeed(); });
    }
    @GameTest(template = "empty") public static void staff(GameTestHelper h) {
        ServerPlayer p = player(h); Rival r = h.spawnWithNoFreeWill(StickCraft.RIVAL.get(), new BlockPos(4, 2, 6));
        h.assertTrue(StickProfile.parse(r.look()) != null, "rival has no look");
        for (int m = 0; m < StickCraft.STAFF.get().modes(); m++) CommandStaff.cast(h.getLevel(), p, m, r.position());
        h.assertTrue(p.getScale() > 2, "not a giant"); float was = r.getHealth();
        h.succeedWhen(() -> h.assertTrue(r.getHealth() < was, "nothing hit it"));
    }
    /** Every block there is, in and out again, and everything they do. */
    @GameTest(template = "empty", timeoutTicks = 300) public static void anyBlock(GameTestHelper h) {
        ServerPlayer p = player(h); var hand = InteractionHand.MAIN_HAND; p.setItemInHand(hand, new ItemStack(StickCraft.BLOCK_STAFF.get()));
        h.assertTrue(!dev.stickcraft.item.Staffs.put(p, hand, Blocks.TNT), "a block out of nowhere");
        net.minecraft.world.level.block.Block last = Blocks.AIR; int n = 0;
        for (var b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (!(b.asItem() instanceof net.minecraft.world.item.BlockItem bi) || bi.getBlock() != b || b.defaultBlockState().isAir()) continue;
            p.getInventory().setItem(20, new ItemStack(b));
            h.assertTrue(dev.stickcraft.item.Staffs.put(p, hand, b), "won't go in: " + b); ItemStack s = p.getMainHandItem();
            h.assertTrue(dev.stickcraft.item.Staffs.inside(s) == b, "it's not in there: " + b); h.assertTrue(last == Blocks.AIR || p.getInventory().countItem(last.asItem()) >= 1, "lost: " + last);
            h.assertTrue(s.is(b == Blocks.COMMAND_BLOCK ? StickCraft.STAFF.get() : b instanceof dev.stickcraft.item.CoreBlock k ? StickCraft.STAFFS[k.world].get() : StickCraft.BLOCK_STAFF.get()), "the wrong staff for " + b);
            dev.stickcraft.item.BlockStaff.kind(b); s.getHoverName(); last = b; p.getInventory().clearOrCountMatchingItems(q -> !dev.stickcraft.item.Staffs.is(q), -1, p.inventoryMenu.getCraftSlots()); last = Blocks.AIR; n++;
        }
        h.assertTrue(n > 900, "only " + n + " blocks"); h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 300) public static void blockPowers(GameTestHelper h) {
        ServerPlayer p = player(h); Rival r = h.spawnWithNoFreeWill(StickCraft.RIVAL.get(), new BlockPos(4, 2, 6)); r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); r.setHealth(400);
        for (var i : java.util.List.of(Items.LAPIS_LAZULI, Items.ARROW, StickCraft.PIXEL.get())) p.getInventory().add(new ItemStack(i, 9));
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE); worn.setDamageValue(200); p.setItemInHand(InteractionHand.OFF_HAND, worn);
        java.util.Set<dev.stickcraft.item.BlockStaff.Kind> done = new java.util.HashSet<>(); done.add(dev.stickcraft.item.BlockStaff.Kind.TNT); done.add(dev.stickcraft.item.BlockStaff.Kind.CHANCE); // those leave a mess
        for (var b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) if (!b.defaultBlockState().isAir() && done.add(dev.stickcraft.item.BlockStaff.kind(b))) dev.stickcraft.item.BlockStaff.power(h.getLevel(), p, b, r.position());
        h.assertTrue(done.size() == dev.stickcraft.item.BlockStaff.Kind.values().length, "some do nothing: " + done);
        h.assertTrue(p.getInventory().countItem(Items.ARROW) == 8 && p.getInventory().countItem(Items.LAPIS_LAZULI) == 7, "didn't pay");
        h.assertTrue(worn.getDamageValue() < 200, "the books mended nothing");
        for (int w = 1; w < 4; w++) for (int m = 0; m < 4; m++) if (w * 10 + m != 21) dev.stickcraft.item.WorldStaff.power(h.getLevel(), p, w, m, r.position());
        for (int m = 0; m < StickCraft.ULTIMATE.get().modes(); m++) if (m != 6) dev.stickcraft.item.UltimateWeapon.power(h.getLevel(), p, m, r.position());
        h.runAfterDelay(140, () -> { h.assertTrue(r.getHealth() < 360, "they hardly felt it: " + r.getHealth()); r.discard(); h.succeed(); });
    }
    @GameTest(template = "empty") public static void staffLooks(GameTestHelper h) {
        ServerPlayer p = player(h); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StickCraft.BLOCK_STAFF.get())); var look = new dev.stickcraft.item.StaffLook(0x123456, -1, 0xFF00AA, 1, 3);
        dev.stickcraft.item.Staffs.set(p, InteractionHand.MAIN_HAND, 4, look.code()); h.assertTrue(look.equals(dev.stickcraft.item.Staffs.look(p.getMainHandItem())), "the color didn't take");
        p.getInventory().add(new ItemStack(StickCraft.NETHER_CORE.get())); dev.stickcraft.item.Staffs.put(p, InteractionHand.MAIN_HAND, StickCraft.NETHER_CORE.get());
        h.assertTrue(p.getMainHandItem().is(StickCraft.NETHER_STAFF.get()) && look.equals(dev.stickcraft.item.Staffs.look(p.getMainHandItem())), "the color went with the block");
        ItemStack s = p.getMainHandItem(); var back = ItemStack.parseOptional(h.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) s.save(h.getLevel().registryAccess())); h.assertTrue(ItemStack.isSameItemSameComponents(s, back), "not kept");
        for (String n : new String[]{"quick_hands", "echo", "skyborne"}) { var e = h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, StickCraft.id(n))); h.assertTrue(e.value().canEnchant(s), n + " doesn't go on"); s.enchant(e, 1); }
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 300) public static void duel(GameTestHelper h) {
        var d = h.spawn(StickCraft.DUELIST.get(), new BlockPos(2, 2, 4)); LivingEntity z = h.spawnWithNoFreeWill(StickCraft.CREW.get(), new BlockPos(6, 2, 4)); z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300); z.setHealth(300);
        h.assertTrue(d.getMainHandItem().is(StickCraft.BLOCK_STAFF.get()), "no staff"); for (var b : dev.stickcraft.entity.Duelist.BLOCKS) dev.stickcraft.item.BlockStaff.fight(h.getLevel(), d, b, z.getBoundingBox().getCenter());
        h.runAfterDelay(60, () -> { h.assertTrue(z.getHealth() < 280, "a weak duelist: " + z.getHealth()); z.discard(); d.discard(); h.succeed(); });
    }
    @GameTest(template = "empty", timeoutTicks = 200) public static void mixup(GameTestHelper h) {
        LivingEntity z = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 3)); z.setCustomName(net.minecraft.network.chat.Component.literal("Bob")); z.setHealth(11); var id = z.getUUID();
        z.addEffect(new net.minecraft.world.effect.MobEffectInstance(dev.stickcraft.Moods.MIXUP, 60));
        h.runAfterDelay(10, () -> { h.assertTrue(z.isRemoved(), "still there"); h.assertTrue(h.getLevel().getEntity(id) == null, "twice"); });
        h.runAfterDelay(110, () -> { h.assertTrue(h.getLevel().getEntity(id) instanceof net.minecraft.world.entity.monster.Husk b && b.getHealth() == 11 && b.hasCustomName() && !b.hasEffect(dev.stickcraft.Moods.MIXUP), "didn't come back the way it was"); h.getLevel().getEntity(id).discard(); h.succeed(); });
    }
    @GameTest(template = "empty", timeoutTicks = 260) public static void school(GameTestHelper h) {
        ServerPlayer p = player(h); var a = h.spawn(EntityType.HUSK, new BlockPos(3, 2, 3)); a.setTarget(p); h.assertTrue(dev.stickcraft.item.Props.Bell.ring(h.getLevel(), p) >= 1, "nobody came"); a.setTarget(p); h.assertTrue(a.getTarget() == null, "attacks the teacher");
        var b = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 4)); h.runAfterDelay(150, () -> { h.assertTrue(b.getHealth() < b.getMaxHealth(), "learned nothing"); dev.stickcraft.item.Props.Flute.calm(h.getLevel(), p); h.assertTrue(a.getTarget() == null && a.hasEffect(dev.stickcraft.Moods.CALM), "not calm"); a.discard(); b.discard(); h.succeed(); });
    }
    @GameTest(template = "empty", timeoutTicks = 300) public static void props(GameTestHelper h) {
        ServerPlayer p = player(h); var l = h.getLevel(); int got = 0;
        for (int i = 0; i < 40; i++) if (!dev.stickcraft.item.Props.Orb.wonder(l, p).isEmpty()) got++; h.assertTrue(got > 35, "the orb gave " + got);
        for (int i = 0; i < 20; i++) dev.stickcraft.item.Props.Hat.trick(l, p, i); h.assertTrue(h.getEntities(EntityType.RABBIT).size() >= 8, "no rabbits");
        for (var e : l.getEntities(p, p.getBoundingBox().inflate(20), e -> e instanceof net.minecraft.world.entity.animal.Animal || e instanceof net.minecraft.world.entity.item.ItemEntity)) e.discard();
        Rival r = h.spawnWithNoFreeWill(StickCraft.RIVAL.get(), new BlockPos(4, 2, 6)); r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); r.setHealth(200); p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, r.getBoundingBox().getCenter());
        dev.stickcraft.item.Props.Cannon.shoot(l, p, new ItemStack(Items.POTATO)); dev.stickcraft.item.Props.Guitar.play(l, p, 3); dev.stickcraft.item.Props.WartWand.grow(l, p, true);
        h.runAfterDelay(20, () -> { h.assertTrue(r.getHealth() < 190, "all harmless: " + r.getHealth()); h.assertTrue(l.getBlockStates(p.getBoundingBox().inflate(5)).anyMatch(s -> s.is(StickCraft.WART.get())), "nothing grew"); });
        h.runAfterDelay(270, () -> { h.assertTrue(l.getBlockStates(p.getBoundingBox().inflate(6)).noneMatch(s -> s.is(StickCraft.WART.get())), "it's still there"); r.discard(); h.succeed(); });
    }
    @GameTest(template = "empty", timeoutTicks = 100) public static void ghastRider(GameTestHelper h) {
        ServerPlayer p = player(h); var g = h.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(2, 5, 4)); var z = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 4));
        dev.stickcraft.item.Props.Reins.spit(h.getLevel(), p, g, z.position().add(0, 1, 0), 3.5, 10); h.runAfterDelay(50, () -> { float left = z.getHealth(); g.discard(); z.discard(); h.assertTrue(left < 15, "missed: " + left); h.succeed(); });
    }
    @GameTest(template = "empty") public static void brewing(GameTestHelper h) {
        var b = h.getLevel().potionBrewing(); var in = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.AWKWARD);
        ItemStack m = b.mix(new ItemStack(Items.EGG), in); h.assertTrue(m.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(dev.stickcraft.Moods.P_MIXUP), "no mix-up"); h.assertTrue(b.mix(new ItemStack(Items.AMETHYST_SHARD), m).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(dev.stickcraft.Moods.P_AWAKE), "no awakening"); h.succeed();
    }
    @GameTest(template = "empty") public static void openList(GameTestHelper h) {
        var mine = dev.stickcraft.open.Listing.mine(); h.assertTrue(mine.containsKey("stickcraft") && !mine.containsKey("minecraft"), "my mods: " + mine);
        var l = new dev.stickcraft.open.Listing("0123456789abcdef", "a-b.eu.e4mc.link", "My \u00a7cWorld\n", "Tester", "survival", true, false, mine, 5); var r = dev.stickcraft.open.Listing.read(l.write(), 5);
        h.assertTrue(r != null && r.title().equals("My World") && r.against(mine).none(), "came back as " + r);
        var other = new java.util.TreeMap<>(mine); other.put("create", "0001"); other.put("stickcraft", "ffff"); other.remove("nothing"); var d = new dev.stickcraft.open.Listing(l.id(), l.address(), "x", "Tester", "survival", true, false, other, 5).against(mine);
        h.assertTrue(d.missing().equals(java.util.List.of("create")) && d.other().equals(java.util.List.of("stickcraft")) && d.extra().isEmpty(), "differs by " + d);
        for (String bad : new String[]{"", "{}", "[]", "{\"id\":\"zz\"}", l.write().replace("a-b.eu.e4mc.link", "evil.example.com"), l.write().replace("a-b.eu.e4mc.link", "127.0.0.1"), l.write().replace("Tester", "a b"), l.write().replace("survival", "op")}) h.assertTrue(dev.stickcraft.open.Listing.read(bad, 5) == null, "took " + bad);
        var shut = dev.stickcraft.open.Listing.read(new dev.stickcraft.open.Listing(l.id(), "", "", "", "", false, true, java.util.Map.of(), 0).write(), 9); h.assertTrue(dev.stickcraft.open.Listing.newest(java.util.List.of(r, shut), 10).isEmpty() && dev.stickcraft.open.Listing.newest(java.util.List.of(r), 10).size() == 1 && dev.stickcraft.open.Listing.newest(java.util.List.of(r), 900).isEmpty(), "closed worlds stay");
        var many = new java.util.TreeMap<String, String>(); for (int i = 0; i < 200; i++) many.put("some_mod_" + Integer.toString(i * 7919, 36), dev.stickcraft.open.Listing.mark("1." + i)); h.assertTrue(dev.stickcraft.open.Listing.pack(many).length() < 3600, "a big pack doesn't fit: " + dev.stickcraft.open.Listing.pack(many).length()); h.succeed();
    }
    @GameTest(template = "empty") public static void openDoor(GameTestHelper h) {
        var s = h.getLevel().getServer(); var who = new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-4000-8000-0000000000aa"), "Stranger");
        var near = new java.net.InetSocketAddress("127.0.0.1", 1);
        var far = new java.net.SocketAddress() {};
        dev.stickcraft.open.Door.open(s, true); h.assertTrue(dev.stickcraft.open.Door.knock(s, near, who) == null, "a neighbour has to ask");
        h.assertTrue(dev.stickcraft.open.Door.knock(s, far, who) != null && dev.stickcraft.open.Door.knock(s, new java.net.InetSocketAddress("8.8.8.8", 1), who) != null, "a stranger just walks in"); dev.stickcraft.open.Door.let(who); h.assertTrue(dev.stickcraft.open.Door.knock(s, far, who) == null, "let in, but still outside");
        dev.stickcraft.open.Door.block(who.getId(), "Stranger", true); h.assertTrue(dev.stickcraft.open.Door.knock(s, near, who) != null, "blocked people come in"); dev.stickcraft.open.Door.close(); h.assertTrue(dev.stickcraft.open.Door.knock(s, near, who) == null, "the door is closed but still guarded");
        dev.stickcraft.open.Door.block(who.getId(), "Stranger", false); h.assertTrue(!dev.stickcraft.open.Door.blocked().containsKey(who.getId().toString()), "still blocked"); h.succeed();
    }
    @GameTest(template = "empty") public static void goldenStaff(GameTestHelper h) {
        ServerPlayer p = player(h); var G = StickCraft.GOLD_STAFF.get(); BlockPos a = h.absolutePos(new BlockPos(2, 3, 5)), b = h.absolutePos(new BlockPos(4, 5, 6));
        ItemStack s = tool(G, dev.stickcraft.item.GoldStaff.PURGE); p.setItemInHand(InteractionHand.MAIN_HAND, s); LivingEntity z = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2));
        h.assertTrue(!p.hasPermissions(2), "the test player is an admin"); G.use(h.getLevel(), p, InteractionHand.MAIN_HAND); h.assertTrue(z.isAlive(), "anyone can use it");
        dev.stickcraft.item.Staffs.set(p, InteractionHand.MAIN_HAND, 0, "minecraft:tnt"); h.assertTrue(dev.stickcraft.item.Staffs.inside(s) == Blocks.COMMAND_BLOCK, "anyone can change it");
        h.setBlock(new BlockPos(3, 4, 5), Blocks.CHEST); ((net.minecraft.world.Container) h.getBlockEntity(new BlockPos(3, 4, 5))).setItem(3, new ItemStack(Items.DIAMOND, 7));
        dev.stickcraft.item.GoldStaff.fill(p, a, b, Blocks.BRICKS); h.assertBlockPresent(Blocks.BRICKS, new BlockPos(3, 4, 5)); h.assertBlockPresent(Blocks.BRICKS, new BlockPos(4, 5, 6));
        dev.stickcraft.item.GoldStaff.undo(p); h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 5, 6)); h.assertTrue(h.getBlockEntity(new BlockPos(3, 4, 5)) instanceof net.minecraft.world.Container c && c.getItem(3).getCount() == 7, "the chest didn't come back");
        h.assertTrue(h.getEntities(EntityType.ITEM).isEmpty(), "something fell out"); z.discard(); h.succeed();
    }
    @GameTest(template = "empty") public static void lastSlice(GameTestHelper h) {
        ServerPlayer p = player(h); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StickCraft.MELON_SWORD.get())); p.setHealth(1);
        var e = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, h.getLevel().damageSources().magic()); net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(e); h.assertTrue(e.isCanceled() && p.getHealth() > 5, "it didn't save anyone");
        var f = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, h.getLevel().damageSources().magic()); net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(f); h.assertTrue(!f.isCanceled(), "twice in a row"); h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 200) public static void chances(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (int i = 0; i < Chance.count(); i++) Chance.roll(h.getLevel(), p, h.absoluteVec(new Vec3(4, 3, 5)), i);
        h.runAfterDelay(20, () -> { for (var e : h.getLevel().getEntities(null, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(4, 2, 4))).inflate(14))) if (!(e instanceof ServerPlayer) && !(e instanceof net.minecraft.world.entity.animal.IronGolem)) e.discard(); h.succeed(); });
    }
    @GameTest(template = "empty") public static void crew(GameTestHelper h) {
        ServerPlayer p = player(h); Crew c = h.spawn(StickCraft.CREW.get(), new BlockPos(4, 2, 4));
        h.assertTrue(StickProfile.parse(c.look()) != null, "no look");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT)); c.mobInteract(p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.getUUID().equals(c.getOwnerUUID()) && p.getMainHandItem().isEmpty() && !Sticks.foe(p, c) && !Sticks.foe(c, p), "not hired");
        h.getLevel().addFreshEntity(Crew.doodle(h.getLevel(), p, c.position())); h.succeed();
    }
    @GameTest(template = "empty") public static void parkour(GameTestHelper h) {
        ServerPlayer p = player(h); h.assertTrue(ParkourToken.start(p), "no start"); BlockPos b = ParkourToken.ahead(p);
        h.assertTrue(b != null && Math.sqrt(b.distSqr(p.blockPosition().above(24))) < 5.2, "next one is too far"); ParkourToken.stop(p, true); h.assertTrue(ParkourToken.score(p) == -1, "still going"); h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 300) public static void tyrant(GameTestHelper h) {
        player(h); Tyrant t = h.spawn(StickCraft.TYRANT.get(), new BlockPos(4, 2, 4)); h.assertTrue(t.getMainHandItem().is(StickCraft.STAFF.get()) && t.getScale() > 2, "not dressed");
        t.setHealth(150); h.runAfterDelay(30, () -> { h.assertTrue(t.isAlive(), "gone"); t.discard(); h.succeed(); });
    }
    @GameTest(template = "empty") public static void realInventory(GameTestHelper h) {
        ServerPlayer p = player(h); String id = "minecraft:bricks"; BlockPos no = BlockPos.ZERO;
        p.getInventory().setItem(0, new ItemStack(Items.BRICKS, 3));
        DeskServer.handle(p, new Net.Desk(DeskServer.PLACE, 0, no, id)); h.assertTrue(p.getInventory().getItem(0).getCount() == 3, "worked without being on the desktop");
        Sticks.act(p, Net.DESKTOP, 0);
        DeskServer.handle(p, new Net.Desk(DeskServer.PLACE, 0, no, id)); DeskServer.handle(p, new Net.Desk(DeskServer.PLACE, 0, no, id)); DeskServer.handle(p, new Net.Desk(DeskServer.PLACE, 0, no, "minecraft:diamond_block"));
        h.assertTrue(p.getInventory().countItem(Items.BRICKS) == 1, "two should be out");
        DeskServer.handle(p, new Net.Desk(DeskServer.GIVE, 64, no, id)); DeskServer.handle(p, new Net.Desk(DeskServer.GIVE, 64, no, id)); DeskServer.handle(p, new Net.Desk(DeskServer.GIVE, 64, no, "minecraft:diamond_block"));
        h.assertTrue(p.getInventory().countItem(Items.BRICKS) == 3 && p.getInventory().countItem(Items.DIAMOND_BLOCK) == 0, "made something up: " + p.getInventory().countItem(Items.BRICKS));
        DeskServer.handle(p, new Net.Desk(DeskServer.PLACE, 0, no, id)); DeskServer.handle(p, new Net.Desk(DeskServer.LOST, 0, no, "")); h.assertTrue(p.getInventory().countItem(Items.BRICKS) == 3, "lost them");
        DeskServer.handle(p, new Net.Desk(DeskServer.SWAP, 0, new BlockPos(20, 0, 0), "")); h.assertTrue(p.getInventory().getItem(20).getCount() == 3, "no swap");
        DeskServer.handle(p, new Net.Desk(DeskServer.FILE, 0, no, "holiday.png")); h.assertTrue(p.getInventory().countItem(StickCraft.FILE_ITEM.get()) == 1, "no file");
        DeskServer.handle(p, new Net.Desk(DeskServer.FILE, 0, no, "holiday.png")); h.assertTrue(p.getInventory().countItem(StickCraft.FILE_ITEM.get()) == 1, "the same file twice");
        h.succeed();
    }
    @GameTest(template = "empty") public static void desktopWorld(GameTestHelper h) {
        ServerPlayer p = player(h); Sticks.act(p, Net.DESKTOP, 0); var zap = h.getLevel().damageSources().generic();
        h.assertTrue(!p.hurt(zap, 1), "not safe on the desktop"); p.invulnerableTime = 0;
        // a full box goes out and comes back as it was
        ItemStack box = new ItemStack(Items.SHULKER_BOX); box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(new ItemStack(Items.DIAMOND, 7)))); p.getInventory().setItem(2, box.copy());
        DeskServer.handle(p, new Net.Desk(DeskServer.PLACE, 2, BlockPos.ZERO, "minecraft:shulker_box")); h.assertTrue(p.getInventory().getItem(2).isEmpty(), "still there");
        DeskServer.handle(p, new Net.Desk(DeskServer.GIVE, 1, BlockPos.ZERO, "minecraft:shulker_box")); DeskServer.handle(p, new Net.Desk(DeskServer.GIVE, 1, BlockPos.ZERO, "minecraft:shulker_box"));
        h.assertTrue(p.getInventory().countItem(Items.SHULKER_BOX) == 1 && p.getInventory().contains(box), "the box isn't what it was");
        // a table that isn't yours doesn't open
        DeskServer.handle(p, new Net.Desk(DeskServer.OPEN, 0, BlockPos.ZERO, "minecraft:crafting_table")); h.assertTrue(p.containerMenu == p.inventoryMenu, "opened a table that isn't there");
        h.succeed();
    }
    @GameTest(template = "empty") public static void lanes(GameTestHelper h) {
        player(h); var z = h.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 6)); z.setNoAi(false); var w = h.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 6)); w.setNoAi(false);
        double at = h.absoluteVec(new Vec3(0, 0, 2.5)).z; var l = new dev.stickcraft.Lanes.Lane(true, at, UUID.randomUUID());
        for (int x = 5; x < 8; x++) for (int y = 2; y < 6; y++) h.setBlock(new BlockPos(x, y, 4), Blocks.STONE); // in the way of the second one
        h.onEachTick(() -> { dev.stickcraft.Lanes.pull(z, l); dev.stickcraft.Lanes.pull(w, l); });
        h.runAfterDelay(70, () -> {
            h.assertTrue(Math.abs(z.getZ() - at) < 0.05, "not in the lane: " + h.relativeVec(z.position())); h.assertTrue(h.relativeVec(w.position()).z > 5, "went through the wall: " + h.relativeVec(w.position()));
            h.setBlock(new BlockPos(5, 2, 2), Blocks.STONE); h.setBlock(new BlockPos(5, 3, 2), Blocks.STONE); dev.stickcraft.Lanes.put(z, l); var path = z.getNavigation().createPath(h.absolutePos(new BlockPos(7, 2, 2)), 0);
            if (path != null) for (int i = 0; i < path.getNodeCount(); i++) h.assertTrue(path.getNode(i).z == (int) Math.floor(at), "walks around through another lane");
            h.succeed();
        });
    }
    @GameTest(template = "empty") public static void grab(GameTestHelper h) {
        ServerPlayer p = player(h); p.moveTo(h.absoluteVec(new Vec3(3.5, 2, 1.5)), 0, 20); for (int x = 0; x < 8; x++) for (int y = 1; y < 8; y++) h.setBlock(new BlockPos(x, y, 7), net.minecraft.world.level.block.Blocks.STONE); // or it may fly to where nothing moves
        var z = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 3)); z.setNoAi(false); float was = z.getHealth();
        Sticks.act(p, Net.GRAB, 0); h.assertTrue(dev.stickcraft.Grab.held(p) == z && z.getVehicle() == p, "didn't lift it: " + dev.stickcraft.Grab.held(p));
        p.setXRot(-10); Sticks.act(p, Net.GRAB, 0); h.assertTrue(z.getVehicle() == null && z.getDeltaMovement().length() > 0.8, "didn't throw it");
        h.succeedWhen(() -> h.assertTrue(z.getHealth() < was, "it landed softly: at " + h.relativeVec(z.position()) + " going " + z.getDeltaMovement() + " after " + z.tickCount + " ticks, ground " + z.onGround() + " wall " + z.horizontalCollision + " health " + z.getHealth()));
    }
    @GameTest(template = "empty") public static void grabBlock(GameTestHelper h) {
        ServerPlayer p = player(h); p.moveTo(h.absoluteVec(new Vec3(3.5, 2, 1.5)), 0, 0); BlockPos at = new BlockPos(3, 3, 3); h.setBlock(at, Blocks.OAK_PLANKS);
        Sticks.act(p, Net.GRAB, 0); h.assertBlockPresent(Blocks.AIR, at); h.assertTrue(dev.stickcraft.Grab.held(p) instanceof net.minecraft.world.entity.item.FallingBlockEntity, "no block"); p.setShiftKeyDown(true); Sticks.act(p, Net.GRAB, 0);
        h.succeedWhen(() -> { boolean there = false; for (BlockPos q : BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(7, 4, 7))) there |= h.getBlockState(q).is(Blocks.OAK_PLANKS); h.assertTrue(there, "the block is gone"); });
    }
    @GameTest(template = "empty") public static void blinkAndQuake(GameTestHelper h) {
        ServerPlayer p = player(h); p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)), 0, 0); p.getAbilities().instabuild = true; Powers.choose(p, Powers.BLINK); h.assertTrue(Powers.active(p) == Powers.BLINK, "not learned");
        int bits = Powers.bits(p); for (int i = 0; i < 4; i++) h.assertTrue(!Powers.knows(bits, i) && !Powers.feat(bits, i), "learned more than that");
        var in = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 2, 3)); float whole = in.getHealth(); h.assertTrue(Powers.use(p) && in.getHealth() < whole, "didn't blink through it"); in.discard(); // test players can't be teleported
        p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)), 0, 0); Powers.choose(p, Powers.QUAKE); var pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 2, 4)); float was = pig.getHealth();
        h.runAfterDelay(50, () -> Powers.use(p)); h.succeedWhen(() -> h.assertTrue(pig.getHealth() < was, "no quake"));
    }
    @GameTest(template = "empty", timeoutTicks = 200) public static void hut(GameTestHelper h) {
        var l = h.getLevel(); BlockPos at = h.absolutePos(new BlockPos(4, 30, 4)); for (BlockPos q : BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, -1, 4))) l.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
        boolean built = StickCraft.HUT.get().place(net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.INSTANCE, l, l.getChunkSource().getGenerator(), l.random, at);
        h.assertTrue(built, "no hut"); var box = new net.minecraft.world.phys.AABB(at).inflate(5); h.assertTrue(l.getEntitiesOfClass(Rival.class, box).size() == 2, "nobody home");
        h.assertTrue(l.getBlockEntity(at.offset(2, 0, 2)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c && c.getLootTable() != null, "no chest");
        for (var e : l.getEntitiesOfClass(Rival.class, box)) e.discard(); for (BlockPos q : BlockPos.betweenClosed(at.offset(-4, -3, -4), at.offset(4, 10, 4))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2); h.succeed();
    }
    @GameTest(template = "empty") public static void reward(GameTestHelper h) {
        ServerPlayer p = player(h); Sticks.act(p, Net.REWARD, 64); h.assertTrue(p.getInventory().countItem(StickCraft.PIXEL.get()) == 0, "pixels for nothing");
        Sticks.act(p, Net.DESKTOP, 0); h.runAfterDelay(60, () -> { Sticks.act(p, Net.REWARD, 9999); int n = p.getInventory().countItem(StickCraft.PIXEL.get()); h.assertTrue(n <= 3, "got " + n); h.succeed(); });
    }
}
