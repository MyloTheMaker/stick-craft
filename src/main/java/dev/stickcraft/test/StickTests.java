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
    @GameTest(template = "empty") public static void realWorld(GameTestHelper h) {
        ServerPlayer p = player(h); Sticks.act(p, Net.DESKTOP, 0); p.getInventory().setItem(3, new ItemStack(Items.DIAMOND_PICKAXE)); p.getInventory().setItem(4, new ItemStack(Items.BRICKS, 2));
        DeskServer.handle(p, new Net.Desk(DeskServer.FILE, 0, BlockPos.ZERO, "holiday.png")); int at = p.getInventory().findSlotMatchingItem(dev.stickcraft.item.FileItem.of(new dev.stickcraft.item.FileRef("holiday.png", p.getUUID()))); BlockPos here = new BlockPos(5, 2, 1);
        DeskServer.handle(p, new Net.Desk(DeskServer.PUT, at, h.absolutePos(here), "")); h.assertTrue(h.getBlockEntity(here) instanceof dev.stickcraft.item.FileEntity f && f.file != null && f.file.name().equals("holiday.png") && p.getInventory().countItem(StickCraft.FILE_ITEM.get()) == 0, "the file isn't there");
        BlockPos stone = new BlockPos(6, 1, 1), up = new BlockPos(6, 2, 1), off = new BlockPos(6, 1, 6);
        DeskServer.handle(p, new Net.Desk(DeskServer.PUT, 4, h.absolutePos(up), "")); h.assertBlockPresent(Blocks.BRICKS, up); h.assertTrue(p.getInventory().countItem(Items.BRICKS) == 1, "placed for free");
        DeskServer.handle(p, new Net.Desk(DeskServer.DIG, 3, h.absolutePos(off), "")); h.assertBlockPresent(Blocks.STONE, off); // not on your line
        DeskServer.handle(p, new Net.Desk(DeskServer.DIG, 3, h.absolutePos(stone), "")); h.assertBlockPresent(Blocks.AIR, stone);
        h.runAfterDelay(5, () -> { h.assertTrue(p.getInventory().countItem(Items.COBBLESTONE) == 1, "no cobblestone"); h.assertTrue(!p.hurt(h.getLevel().damageSources().generic(), 3) || p.getHealth() == p.getMaxHealth(), "not safe"); h.succeed(); });
    }
    @GameTest(template = "empty") public static void grab(GameTestHelper h) {
        ServerPlayer p = player(h); p.moveTo(h.absoluteVec(new Vec3(3.5, 2, 1.5)), 0, 20); var z = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 3)); z.setNoAi(false); float was = z.getHealth();
        Sticks.act(p, Net.GRAB, 0); h.assertTrue(dev.stickcraft.Grab.held(p) == z && z.getVehicle() == p, "didn't lift it: " + dev.stickcraft.Grab.held(p));
        p.setXRot(-10); Sticks.act(p, Net.GRAB, 0); h.assertTrue(z.getVehicle() == null && z.getDeltaMovement().length() > 0.8, "didn't throw it");
        h.succeedWhen(() -> h.assertTrue(z.getHealth() < was, "it landed softly"));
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
        h.runAfterDelay(30, () -> Powers.use(p)); h.succeedWhen(() -> h.assertTrue(pig.getHealth() < was, "no quake"));
    }
    @GameTest(template = "empty") public static void desktopHit(GameTestHelper h) {
        ServerPlayer p = player(h); Sticks.act(p, Net.DESKTOP, 0); p.getInventory().setItem(2, new ItemStack(Items.IRON_SWORD)); var pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 1)); pig.moveTo(p.getX() + 4, p.getY(), p.getZ()); float was = pig.getHealth();
        DeskServer.handle(p, new Net.Desk(DeskServer.HIT, 2, new BlockPos(pig.getId(), 0, 0), "")); h.assertTrue(was - pig.getHealth() > 5, "hit for " + (was - pig.getHealth()));
        DeskServer.handle(p, new Net.Desk(DeskServer.DID, 0, BlockPos.ZERO, "caves")); DeskServer.handle(p, new Net.Desk(DeskServer.DID, 0, BlockPos.ZERO, "nonsense"));
        h.succeed();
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
