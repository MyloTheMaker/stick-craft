package dev.stickcraft;

import com.mojang.serialization.Codec;
import dev.stickcraft.entity.Crew;
import dev.stickcraft.entity.NoteShot;
import dev.stickcraft.entity.Rival;
import dev.stickcraft.entity.Tyrant;
import dev.stickcraft.item.ChanceBlock;
import dev.stickcraft.item.ChanceStaff;
import dev.stickcraft.item.CommandStaff;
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

    /** Which file of whose desktop. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FileRef>> FILE = COMPONENTS.register("file", () -> DataComponentType.<FileRef>builder().persistent(FileRef.CODEC).networkSynchronized(FileRef.STREAM).build());
    public static final DeferredBlock<FileBlock> FILE_BLOCK = BLOCKS.register("file", () -> new FileBlock(BlockBehaviour.Properties.of().strength(0.4f).sound(SoundType.WOOL).noOcclusion()));
    private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<FileEntity>> FILE_ENTITY = BLOCK_ENTITIES.register("file", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(FileEntity::new, FILE_BLOCK.get()).build(null));

    public static final DeferredBlock<InkBlock> INK = BLOCKS.register("ink", () -> new InkBlock(BlockBehaviour.Properties.of().instabreak().sound(SoundType.WOOL).lightLevel(s -> 5).noLootTable()));
    public static final DeferredBlock<ChanceBlock> CHANCE = BLOCKS.register("chance_block", () -> new ChanceBlock(BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.METAL).lightLevel(s -> 7).noLootTable()));
    public static final DeferredBlock<ComputerBlock> COMPUTER = BLOCKS.register("computer", () -> new ComputerBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.METAL).lightLevel(s -> 9).noOcclusion()));

    public static final DeferredItem<?> INK_ITEM = ITEMS.registerSimpleBlockItem(INK), CHANCE_ITEM = ITEMS.registerSimpleBlockItem(CHANCE), COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(COMPUTER);
    public static final DeferredItem<FileItem> FILE_ITEM = ITEMS.register("file", () -> new FileItem(FILE_BLOCK.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> PIXEL = ITEMS.registerSimpleItem("pixel");
    public static final DeferredItem<Stylus> STYLUS = ITEMS.register("stylus", () -> new Stylus(new Item.Properties().durability(1200).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<CommandStaff> STAFF = ITEMS.register("command_staff", () -> new CommandStaff(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<ChanceStaff> CHANCE_STAFF = ITEMS.register("chance_staff", () -> new ChanceStaff(new Item.Properties().durability(64).rarity(Rarity.RARE)));
    public static final DeferredItem<NoteBlaster> BLASTER = ITEMS.register("note_blaster", () -> new NoteBlaster(new Item.Properties().durability(800).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<dev.stickcraft.item.InkLine> INK_LINE = ITEMS.register("ink_line", () -> new dev.stickcraft.item.InkLine(new Item.Properties().durability(400).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Trowel> TROWEL = ITEMS.register("speed_trowel", () -> new Trowel(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<ParkourToken> PARKOUR = ITEMS.register("parkour_token", () -> new ParkourToken(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<TyrantSketch> SKETCH = ITEMS.register("tyrant_sketch", () -> new TyrantSketch(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final DeferredHolder<EntityType<?>, EntityType<Crew>> CREW = ENTITIES.register("crew", () -> EntityType.Builder.of(Crew::new, MobCategory.CREATURE).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("crew"));
    public static final DeferredHolder<EntityType<?>, EntityType<Rival>> RIVAL = ENTITIES.register("rival", () -> EntityType.Builder.of(Rival::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("rival"));
    public static final DeferredHolder<EntityType<?>, EntityType<Tyrant>> TYRANT = ENTITIES.register("tyrant", () -> EntityType.Builder.of(Tyrant::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(12).build("tyrant"));
    public static final DeferredHolder<EntityType<?>, EntityType<NoteShot>> NOTE = ENTITIES.register("note", () -> EntityType.Builder.<NoteShot>of(NoteShot::new, MobCategory.MISC).sized(0.35f, 0.35f).clientTrackingRange(4).updateInterval(2).build("note"));

    public static final DeferredItem<DeferredSpawnEggItem> CREW_EGG = ITEMS.register("crew_spawn_egg", () -> new DeferredSpawnEggItem(CREW, 0x19B5A5, 0xFFC83D, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> RIVAL_EGG = ITEMS.register("rival_spawn_egg", () -> new DeferredSpawnEggItem(RIVAL, 0x4A1F2A, 0xFF4D4D, new Item.Properties()));

    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ID);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, SketchHut> HUT = FEATURES.register("sketch_hut", SketchHut::new);

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.stickcraft")).icon(() -> new ItemStack(STYLUS.get()))
            .displayItems((p, out) -> ITEMS.getEntries().stream().filter(e -> e != FILE_ITEM).forEach(e -> out.accept(e.get()))).build());
    }

    public StickCraft(IEventBus bus, net.neoforged.fml.ModContainer mod) {
        FEATURES.register(bus); mod.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, Config.CLIENT); mod.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, Config.SERVER);
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus); COMPONENTS.register(bus); BLOCK_ENTITIES.register(bus);
        bus.addListener(Net::register);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(CREW.get(), Crew.attributes().build()); e.put(RIVAL.get(), Rival.attributes().build()); e.put(TYRANT.get(), Tyrant.attributes().build());
        });
        bus.addListener((RegisterSpawnPlacementsEvent e) -> {
            e.register(RIVAL.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(CREW.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (t, l, why, at, r) -> l.getRawBrightness(at, 0) > 8, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }
}
