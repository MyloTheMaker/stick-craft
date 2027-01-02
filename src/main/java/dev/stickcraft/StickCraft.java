package dev.stickcraft;

import com.mojang.serialization.Codec;
import dev.stickcraft.entity.Crew;
import dev.stickcraft.entity.NoteShot;
import dev.stickcraft.entity.Rival;
import dev.stickcraft.entity.Tyrant;
import dev.stickcraft.item.ChanceBlock;
import dev.stickcraft.item.ChanceStaff;
import dev.stickcraft.item.BlockStaff;
import dev.stickcraft.item.CommandStaff;
import dev.stickcraft.item.Gear;
import dev.stickcraft.item.Staffs;
import dev.stickcraft.item.ComputerBlock;
import dev.stickcraft.item.FileBlock;
import dev.stickcraft.item.FileEntity;
import dev.stickcraft.item.FileItem;
import dev.stickcraft.item.FileRef;
import dev.stickcraft.item.InkBlock;
import dev.stickcraft.item.NoteBlaster;
import dev.stickcraft.item.ParkourToken;
import dev.stickcraft.item.Stylus;
import dev.stickcraft.item.Trowel;
import dev.stickcraft.item.TyrantSketch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(StickCraft.ID)
public final class StickCraft {
    public static final String ID = "stickcraft";
    public static final Logger LOG = LoggerFactory.getLogger(ID);
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);

    /** Which of its modes a tool is in. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MODE = COMPONENTS.register("mode",
        () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private static DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.level.block.Block>> block(String n) { return COMPONENTS.register(n, () -> DataComponentType.<net.minecraft.world.level.block.Block>builder().persistent(net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.BLOCK)).build()); }
    /** The block in a staff's holder, and the one the golden staff builds with. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.level.block.Block>> INSIDE = block("inside"), BUILDS = block("builds");

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.stickcraft.item.StaffLook>> LOOK = COMPONENTS.register("staff_look", () -> DataComponentType.<dev.stickcraft.item.StaffLook>builder().persistent(dev.stickcraft.item.StaffLook.CODEC).networkSynchronized(dev.stickcraft.item.StaffLook.STREAM).build());

    /** Which file of whose desktop. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FileRef>> FILE = COMPONENTS.register("file", () -> DataComponentType.<FileRef>builder().persistent(FileRef.CODEC).networkSynchronized(FileRef.STREAM).build());
    public static final DeferredBlock<FileBlock> FILE_BLOCK = BLOCKS.register("file", () -> new FileBlock(BlockBehaviour.Properties.of().strength(0.4f).sound(SoundType.WOOL).noOcclusion()));
    private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<FileEntity>> FILE_ENTITY = BLOCK_ENTITIES.register("file", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(FileEntity::new, FILE_BLOCK.get()).build(null));

    public static final DeferredBlock<InkBlock> INK = BLOCKS.register("ink", () -> new InkBlock(BlockBehaviour.Properties.of().instabreak().sound(SoundType.WOOL).lightLevel(s -> 5).noLootTable()));
    public static final DeferredBlock<ChanceBlock> CHANCE = BLOCKS.register("chance_block", () -> new ChanceBlock(BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.METAL).lightLevel(s -> 7).noLootTable()));
    public static final DeferredBlock<ComputerBlock> COMPUTER = BLOCKS.register("computer", () -> new ComputerBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.METAL).lightLevel(s -> 9).noOcclusion()));

    private static DeferredBlock<dev.stickcraft.item.CoreBlock> core(String n, int world) { return BLOCKS.register(n, () -> new dev.stickcraft.item.CoreBlock(BlockBehaviour.Properties.of().strength(3, 1200).sound(SoundType.GLASS).lightLevel(s -> 15).noOcclusion(), world)); }
    public static final DeferredBlock<dev.stickcraft.item.CoreBlock> CORE = core("ultimate_core", 0), NETHER_CORE = core("nether_core", 1), END_CORE = core("end_core", 2), SEA_CORE = core("sea_core", 3);
    @SuppressWarnings("unchecked") public static final DeferredBlock<dev.stickcraft.item.CoreBlock>[] CORES = new DeferredBlock[]{CORE, NETHER_CORE, END_CORE, SEA_CORE};
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<dev.stickcraft.item.CoreBlock.Entity>> CORE_ENTITY = BLOCK_ENTITIES.register("ultimate_core", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(dev.stickcraft.item.CoreBlock.Entity::new, CORE.get(), NETHER_CORE.get(), END_CORE.get(), SEA_CORE.get()).build(null));
    public static final DeferredBlock<Gear.Tomatoes> TOMATOES = BLOCKS.register("tomatoes", () -> new Gear.Tomatoes(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));

    public static final DeferredBlock<dev.stickcraft.item.Props.Wart> WART = BLOCKS.register("wand_wart", () -> new dev.stickcraft.item.Props.Wart(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK).noLootTable()));

    public static final DeferredItem<?> INK_ITEM = ITEMS.registerSimpleBlockItem(INK), CHANCE_ITEM = ITEMS.registerSimpleBlockItem(CHANCE), COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(COMPUTER);
    public static final DeferredItem<FileItem> FILE_ITEM = ITEMS.register("file", () -> new FileItem(FILE_BLOCK.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> PIXEL = ITEMS.registerSimpleItem("pixel");
    public static final DeferredItem<Stylus> STYLUS = ITEMS.register("stylus", () -> new Stylus(new Item.Properties().durability(1200).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BlockStaff> BLOCK_STAFF = ITEMS.register("staff", () -> new BlockStaff(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).attributes(Staffs.hits(7, 1.4).build())));
    public static final DeferredItem<CommandStaff> STAFF = ITEMS.register("command_staff", () -> new CommandStaff(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().attributes(Staffs.hits(9, 1.5).build())));
    public static final DeferredItem<dev.stickcraft.item.UltimateWeapon> ULTIMATE = ITEMS.register("ultimate_weapon", () -> new dev.stickcraft.item.UltimateWeapon(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().attributes(Staffs.hits(14, 1.6)
        .add(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT, new net.minecraft.world.entity.ai.attributes.AttributeModifier(id("ultimate_flight"), 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND).build())));
    private static DeferredItem<dev.stickcraft.item.WorldStaff> world(String n, int w) { return ITEMS.register(n, () -> new dev.stickcraft.item.WorldStaff(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant().attributes(Staffs.hits(10, 1.5).build()), w)); }
    public static final DeferredItem<dev.stickcraft.item.WorldStaff> NETHER_STAFF = world("nether_staff", 1), END_STAFF = world("end_staff", 2), SEA_STAFF = world("sea_staff", 3);
    @SuppressWarnings("unchecked") public static final DeferredItem<? extends Item>[] STAFFS = new DeferredItem[]{ULTIMATE, NETHER_STAFF, END_STAFF, SEA_STAFF};
    public static final DeferredItem<dev.stickcraft.item.GoldStaff> GOLD_STAFF = ITEMS.register("golden_command_staff", () -> new dev.stickcraft.item.GoldStaff(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<?> CORE_ITEM = ITEMS.registerSimpleBlockItem(CORE, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<?> NETHER_CORE_ITEM = ITEMS.registerSimpleBlockItem(NETHER_CORE, new Item.Properties().rarity(Rarity.RARE).fireResistant()), END_CORE_ITEM = ITEMS.registerSimpleBlockItem(END_CORE, new Item.Properties().rarity(Rarity.RARE)), SEA_CORE_ITEM = ITEMS.registerSimpleBlockItem(SEA_CORE, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Gear.GrappleHook> GRAPPLE = ITEMS.register("grapple_hook", () -> new Gear.GrappleHook(new Item.Properties().durability(400)));
    public static final DeferredItem<Gear.MelonSword> MELON_SWORD = ITEMS.register("melon_sword", () -> new Gear.MelonSword(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties().rarity(Rarity.RARE).attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 3, -2.4f))));
    public static final DeferredItem<Gear.PowderRod> POWDER_ROD = ITEMS.register("powder_rod", () -> new Gear.PowderRod(new Item.Properties().durability(200).attributes(Staffs.hits(5, 1.6).build())));
    public static final DeferredItem<Gear.Screwdriver> SCREWDRIVER = ITEMS.register("screwdriver", () -> new Gear.Screwdriver(new Item.Properties().durability(500).attributes(Staffs.hits(4, 2.2).build())));
    public static final DeferredItem<Gear.Crown> CROWN = ITEMS.register("crown", () -> new Gear.Crown(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    private static <T extends Item> DeferredItem<T> prop(String n, int lasts, java.util.function.Function<Item.Properties, T> f) { return ITEMS.register(n, () -> f.apply(lasts > 0 ? new Item.Properties().durability(lasts) : new Item.Properties().stacksTo(1))); }
    public static final DeferredItem<dev.stickcraft.item.Props.Flute> FLUTE = prop("stick_flute", 300, dev.stickcraft.item.Props.Flute::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Bell> BELL = prop("school_bell", 64, dev.stickcraft.item.Props.Bell::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Reins> REINS = prop("mob_reins", 128, dev.stickcraft.item.Props.Reins::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Cannon> CANNON = prop("crop_cannon", 600, dev.stickcraft.item.Props.Cannon::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Guitar> GUITAR = ITEMS.register("note_guitar", () -> new dev.stickcraft.item.Props.Guitar(new Item.Properties().durability(700).rarity(Rarity.UNCOMMON).attributes(Staffs.hits(7, 1.2).build())));
    public static final DeferredItem<dev.stickcraft.item.Props.WartWand> WART_WAND = prop("nether_wart_wand", 250, dev.stickcraft.item.Props.WartWand::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Orb> ORB = prop("wonder_orb", 48, dev.stickcraft.item.Props.Orb::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Hat> HAT = prop("magic_hat", 100, dev.stickcraft.item.Props.Hat::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Cap> CAP = prop("thinking_cap", 0, dev.stickcraft.item.Props.Cap::new);
    public static final DeferredItem<dev.stickcraft.item.Props.Feather> FEATHER = prop("tickle_feather", 80, dev.stickcraft.item.Props.Feather::new);
    private static DeferredItem<Item> food(String n, int fills, float keeps, Item.Properties p) { return ITEMS.registerSimpleItem(n, p.food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(fills).saturationModifier(keeps).build())); }
    public static final DeferredItem<Item> TOMATO = food("tomato", 3, 0.3f, new Item.Properties()), CHEESE = food("cheese", 4, 0.6f, new Item.Properties()), DONUT = food("donut", 5, 0.4f, new Item.Properties()), SUSHI = food("sushi", 7, 0.7f, new Item.Properties()), TACO = food("taco", 10, 0.8f, new Item.Properties()), BURGER = food("burger", 12, 0.9f, new Item.Properties()), PIZZA = food("pizza", 11, 0.8f, new Item.Properties());
    public static final DeferredItem<Item> RAMEN = ITEMS.registerSimpleItem("ramen", new Item.Properties().stacksTo(16).food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(12).saturationModifier(0.9f).usingConvertsTo(net.minecraft.world.item.Items.BOWL).build()));
    public static final DeferredItem<net.minecraft.world.item.ItemNameBlockItem> TOMATO_SEEDS = ITEMS.register("tomato_seeds", () -> new net.minecraft.world.item.ItemNameBlockItem(TOMATOES.get(), new Item.Properties()));
    public static final DeferredItem<ChanceStaff> CHANCE_STAFF = ITEMS.register("chance_staff", () -> new ChanceStaff(new Item.Properties().durability(64).rarity(Rarity.RARE)));
    public static final DeferredItem<NoteBlaster> BLASTER = ITEMS.register("note_blaster", () -> new NoteBlaster(new Item.Properties().durability(800).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<dev.stickcraft.item.InkLine> INK_LINE = ITEMS.register("ink_line", () -> new dev.stickcraft.item.InkLine(new Item.Properties().durability(400).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Trowel> TROWEL = ITEMS.register("speed_trowel", () -> new Trowel(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<ParkourToken> PARKOUR = ITEMS.register("parkour_token", () -> new ParkourToken(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<TyrantSketch> SKETCH = ITEMS.register("tyrant_sketch", () -> new TyrantSketch(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final DeferredHolder<EntityType<?>, EntityType<Crew>> CREW = ENTITIES.register("crew", () -> EntityType.Builder.of(Crew::new, MobCategory.CREATURE).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("crew"));
    public static final DeferredHolder<EntityType<?>, EntityType<Rival>> RIVAL = ENTITIES.register("rival", () -> EntityType.Builder.of(Rival::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("rival"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.stickcraft.entity.Duelist>> DUELIST = ENTITIES.register("duelist", () -> EntityType.Builder.of(dev.stickcraft.entity.Duelist::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("duelist"));
    public static final DeferredHolder<EntityType<?>, EntityType<Tyrant>> TYRANT = ENTITIES.register("tyrant", () -> EntityType.Builder.of(Tyrant::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(12).build("tyrant"));
    public static final DeferredHolder<EntityType<?>, EntityType<NoteShot>> NOTE = ENTITIES.register("note", () -> EntityType.Builder.<NoteShot>of(NoteShot::new, MobCategory.MISC).sized(0.35f, 0.35f).clientTrackingRange(4).updateInterval(2).build("note"));

    public static final DeferredItem<DeferredSpawnEggItem> CREW_EGG = ITEMS.register("crew_spawn_egg", () -> new DeferredSpawnEggItem(CREW, 0x19B5A5, 0xFFC83D, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> RIVAL_EGG = ITEMS.register("rival_spawn_egg", () -> new DeferredSpawnEggItem(RIVAL, 0x4A1F2A, 0xFF4D4D, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> DUELIST_EGG = ITEMS.register("duelist_spawn_egg", () -> new DeferredSpawnEggItem(DUELIST, 0x24203A, 0xE2A455, new Item.Properties()));

    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ID);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, SketchHut> HUT = FEATURES.register("sketch_hut", SketchHut::new);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, StaffShrine> SHRINE = FEATURES.register("staff_shrine", StaffShrine::new);

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.stickcraft")).icon(() -> new ItemStack(STYLUS.get()))
            .displayItems((p, out) -> ITEMS.getEntries().stream().filter(e -> e != FILE_ITEM).forEach(e -> {
                out.accept(e.get()); if (e == FEATHER) for (var q : java.util.List.of(Moods.P_MUSIC, Moods.P_MIXUP, Moods.P_BERSERK, Moods.P_AWAKE)) for (Item i : java.util.List.of(net.minecraft.world.item.Items.POTION, net.minecraft.world.item.Items.SPLASH_POTION)) out.accept(net.minecraft.world.item.alchemy.PotionContents.createItemStack(i, q));
                if (e != BLOCK_STAFF) return;
                for (var b : java.util.List.of(net.minecraft.world.level.block.Blocks.TNT, net.minecraft.world.level.block.Blocks.ANVIL, net.minecraft.world.level.block.Blocks.MAGMA_BLOCK, net.minecraft.world.level.block.Blocks.BONE_BLOCK, net.minecraft.world.level.block.Blocks.LAPIS_BLOCK, net.minecraft.world.level.block.Blocks.GOLD_BLOCK, net.minecraft.world.level.block.Blocks.NETHERITE_BLOCK, net.minecraft.world.level.block.Blocks.BEACON)) { ItemStack s = new ItemStack(BLOCK_STAFF.get()); s.set(INSIDE.get(), b); out.accept(s); }
            })).build());
    }

    public StickCraft(IEventBus bus, net.neoforged.fml.ModContainer mod) {
        FEATURES.register(bus); mod.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, Config.CLIENT); mod.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, Config.SERVER);
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus); COMPONENTS.register(bus); Moods.EFFECTS.register(bus); Moods.POTIONS.register(bus); BLOCK_ENTITIES.register(bus);
        bus.addListener(Net::register);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(CREW.get(), Crew.attributes().build()); e.put(RIVAL.get(), Rival.attributes().build()); e.put(DUELIST.get(), dev.stickcraft.entity.Duelist.attributes().build()); e.put(TYRANT.get(), Tyrant.attributes().build());
        });
        bus.addListener((RegisterSpawnPlacementsEvent e) -> {
            e.register(RIVAL.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(DUELIST.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(CREW.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (t, l, why, at, r) -> l.getRawBrightness(at, 0) > 8, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }
}
