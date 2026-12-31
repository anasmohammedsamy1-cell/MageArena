package com.magearena.block;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import com.magearena.items.FruitSchool;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Registers dungeon blocks and S11 blocks/crops with mandatory MC 26.4.1 {@code .setId(...)}.
 */
public final class MageBlocks {
	public static final Identifier FLAG_ALTAR_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "flag_altar");
	public static final ResourceKey<Block> FLAG_ALTAR_KEY = ResourceKey.create(Registries.BLOCK, FLAG_ALTAR_ID);
	public static final ResourceKey<Item> FLAG_ALTAR_ITEM_KEY = ResourceKey.create(Registries.ITEM, FLAG_ALTAR_ID);
	public static final Block FLAG_ALTAR = new FlagAltarBlock(BlockBehaviour.Properties.of()
			.setId(FLAG_ALTAR_KEY)
			.strength(-1.0F, 3600000.0F)
			.sound(BlockSoundSets.DEEPSLATE)
			.lightLevel(state -> state.getValue(FlagAltarBlock.ACTIVE) ? 14 : 4));
	public static final Item FLAG_ALTAR_ITEM = new BlockItem(FLAG_ALTAR, new Item.Properties().setId(FLAG_ALTAR_ITEM_KEY));

	public static final Identifier DUNGEON_CHEST_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "dungeon_chest");
	public static final ResourceKey<Block> DUNGEON_CHEST_KEY = ResourceKey.create(Registries.BLOCK, DUNGEON_CHEST_ID);
	public static final ResourceKey<Item> DUNGEON_CHEST_ITEM_KEY = ResourceKey.create(Registries.ITEM, DUNGEON_CHEST_ID);
	public static final Block DUNGEON_CHEST = new DungeonChestBlock(BlockBehaviour.Properties.of()
			.setId(DUNGEON_CHEST_KEY)
			.strength(-1.0F, 3600000.0F)
			.sound(BlockSoundSets.WOOD)
			.lightLevel(state -> state.getValue(DungeonChestBlock.UNLOCKED) ? 10 : 2));
	public static final Item DUNGEON_CHEST_ITEM = new BlockItem(DUNGEON_CHEST, new Item.Properties().setId(DUNGEON_CHEST_ITEM_KEY));

	public static final Identifier TALKING_MIRROR_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "talking_mirror");
	public static final ResourceKey<Block> TALKING_MIRROR_KEY = ResourceKey.create(Registries.BLOCK, TALKING_MIRROR_ID);
	public static final ResourceKey<Item> TALKING_MIRROR_ITEM_KEY = ResourceKey.create(Registries.ITEM, TALKING_MIRROR_ID);
	public static final Block TALKING_MIRROR = new TalkingMirrorBlock(BlockBehaviour.Properties.of()
			.setId(TALKING_MIRROR_KEY)
			.strength(-1.0F, 3600000.0F)
			.sound(BlockSoundSets.AMETHYST_BLOCK)
			.lightLevel(state -> 7));
	public static final Item TALKING_MIRROR_ITEM = new BlockItem(TALKING_MIRROR, new Item.Properties().setId(TALKING_MIRROR_ITEM_KEY));

	// S11 Magic Ore (deepslate + biome-specific bonus veins; drops Mana Dust directly with Fortune).
	public static final Identifier MAGIC_ORE_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "magic_ore");
	public static final ResourceKey<Block> MAGIC_ORE_KEY = ResourceKey.create(Registries.BLOCK, MAGIC_ORE_ID);
	public static final ResourceKey<Item> MAGIC_ORE_ITEM_KEY = ResourceKey.create(Registries.ITEM, MAGIC_ORE_ID);
	public static final Block MAGIC_ORE = new Block(BlockBehaviour.Properties.of()
			.setId(MAGIC_ORE_KEY)
			.strength(4.5F, 4.5F)
			.requiresCorrectToolForDrops()
			.sound(BlockSoundSets.DEEPSLATE)
			.lightLevel(state -> 5));
	public static final Item MAGIC_ORE_ITEM = new BlockItem(MAGIC_ORE, new Item.Properties().setId(MAGIC_ORE_ITEM_KEY));

	// S12 Arcane Altar (upgrades armor Tiers I-V; crafts Arcane Core; future S14 Arcane Wizard job block).
	public static final Identifier ARCANE_ALTAR_ID = id("arcane_altar");
	public static final ResourceKey<Block> ARCANE_ALTAR_KEY = ResourceKey.create(Registries.BLOCK, ARCANE_ALTAR_ID);
	public static final ResourceKey<Item> ARCANE_ALTAR_ITEM_KEY = ResourceKey.create(Registries.ITEM, ARCANE_ALTAR_ID);
	public static final Block ARCANE_ALTAR = new ArcaneAltarBlock(BlockBehaviour.Properties.of()
			.setId(ARCANE_ALTAR_KEY)
			.strength(3.5F, 6.0F)
			.requiresCorrectToolForDrops()
			.sound(BlockSoundSets.DEEPSLATE)
			.lightLevel(state -> 9));
	public static final Item ARCANE_ALTAR_ITEM = new BlockItem(ARCANE_ALTAR, new Item.Properties().setId(ARCANE_ALTAR_ITEM_KEY));

	// S14 Soup Pot job block for the Soup Sweetie profession.
	public static final Identifier SOUP_POT_ID = id("soup_pot");
	public static final ResourceKey<Block> SOUP_POT_KEY = ResourceKey.create(Registries.BLOCK, SOUP_POT_ID);
	public static final ResourceKey<Item> SOUP_POT_ITEM_KEY = ResourceKey.create(Registries.ITEM, SOUP_POT_ID);
	public static final Block SOUP_POT = new SoupPotBlock(BlockBehaviour.Properties.of()
			.setId(SOUP_POT_KEY)
			.strength(2.5F, 4.0F)
			.sound(BlockSoundSets.WOOD)
			.noOcclusion()
			.lightLevel(state -> 5));
	public static final Item SOUP_POT_ITEM = new BlockItem(SOUP_POT, new Item.Properties().setId(SOUP_POT_ITEM_KEY));

	// S12 Binding Table (binds Torn Pages permanently & upgrades page spells via BindingService).
	public static final Identifier BINDING_TABLE_ID = id("binding_table");
	public static final ResourceKey<Block> BINDING_TABLE_KEY = ResourceKey.create(Registries.BLOCK, BINDING_TABLE_ID);
	public static final ResourceKey<Item> BINDING_TABLE_ITEM_KEY = ResourceKey.create(Registries.ITEM, BINDING_TABLE_ID);
	public static final Block BINDING_TABLE = new BindingTableBlock(BlockBehaviour.Properties.of()
			.setId(BINDING_TABLE_KEY)
			.strength(2.5F, 4.0F)
			.sound(BlockSoundSets.WOOD)
			.lightLevel(state -> 6));
	public static final Item BINDING_TABLE_ITEM = new BlockItem(BINDING_TABLE, new Item.Properties().setId(BINDING_TABLE_ITEM_KEY));

	// S11 Spell Essence Fruit crops (slow growth; Mana Dust fertilizes; Bone Meal rejected).
	public static final Identifier EMBER_BERRY_CROP_ID = id("ember_berry_crop");
	public static final Identifier FROSTBLOOM_CROP_ID = id("frostbloom_crop");
	public static final Identifier VOIDCAP_CROP_ID = id("voidcap_crop");
	public static final Identifier STORMLEAF_CROP_ID = id("stormleaf_crop");
	public static final Identifier DAWNPETAL_CROP_ID = id("dawnpetal_crop");
	public static final Identifier STONEBUD_CROP_ID = id("stonebud_crop");
	public static final Identifier WILDROOT_CROP_ID = id("wildroot_crop");

	public static final Block EMBER_BERRY_CROP = fruitCrop(EMBER_BERRY_CROP_ID, FruitSchool.EMBER_BERRY);
	public static final Block FROSTBLOOM_CROP = fruitCrop(FROSTBLOOM_CROP_ID, FruitSchool.FROSTBLOOM);
	public static final Block VOIDCAP_CROP = fruitCrop(VOIDCAP_CROP_ID, FruitSchool.VOIDCAP);
	public static final Block STORMLEAF_CROP = fruitCrop(STORMLEAF_CROP_ID, FruitSchool.STORMLEAF);
	public static final Block DAWNPETAL_CROP = fruitCrop(DAWNPETAL_CROP_ID, FruitSchool.DAWNPETAL);
	public static final Block STONEBUD_CROP = fruitCrop(STONEBUD_CROP_ID, FruitSchool.STONEBUD);
	public static final Block WILDROOT_CROP = fruitCrop(WILDROOT_CROP_ID, FruitSchool.WILDROOT);

	private static final Map<FruitSchool, Block> FRUIT_CROPS = new EnumMap<>(FruitSchool.class);

	static {
		FRUIT_CROPS.put(FruitSchool.EMBER_BERRY, EMBER_BERRY_CROP);
		FRUIT_CROPS.put(FruitSchool.FROSTBLOOM, FROSTBLOOM_CROP);
		FRUIT_CROPS.put(FruitSchool.VOIDCAP, VOIDCAP_CROP);
		FRUIT_CROPS.put(FruitSchool.STORMLEAF, STORMLEAF_CROP);
		FRUIT_CROPS.put(FruitSchool.DAWNPETAL, DAWNPETAL_CROP);
		FRUIT_CROPS.put(FruitSchool.STONEBUD, STONEBUD_CROP);
		FRUIT_CROPS.put(FruitSchool.WILDROOT, WILDROOT_CROP);
	}

	private MageBlocks() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static Block fruitCrop(Identifier blockId, FruitSchool school) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, blockId);
		return new FruitCropBlock(school, BlockBehaviour.Properties.of()
				.setId(key)
				.noCollision()
				.instabreak()
				.randomTicks()
				.sound(BlockSoundSets.GRASS));
	}

	public static Block fruitCropFor(FruitSchool school) {
		return FRUIT_CROPS.get(school);
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK, FLAG_ALTAR_ID, FLAG_ALTAR);
		Registry.register(BuiltInRegistries.ITEM, FLAG_ALTAR_ID, FLAG_ALTAR_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, DUNGEON_CHEST_ID, DUNGEON_CHEST);
		Registry.register(BuiltInRegistries.ITEM, DUNGEON_CHEST_ID, DUNGEON_CHEST_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, TALKING_MIRROR_ID, TALKING_MIRROR);
		Registry.register(BuiltInRegistries.ITEM, TALKING_MIRROR_ID, TALKING_MIRROR_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, MAGIC_ORE_ID, MAGIC_ORE);
		Registry.register(BuiltInRegistries.ITEM, MAGIC_ORE_ID, MAGIC_ORE_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, ARCANE_ALTAR_ID, ARCANE_ALTAR);
		Registry.register(BuiltInRegistries.ITEM, ARCANE_ALTAR_ID, ARCANE_ALTAR_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, SOUP_POT_ID, SOUP_POT);
		Registry.register(BuiltInRegistries.ITEM, SOUP_POT_ID, SOUP_POT_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, BINDING_TABLE_ID, BINDING_TABLE);
		Registry.register(BuiltInRegistries.ITEM, BINDING_TABLE_ID, BINDING_TABLE_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, EMBER_BERRY_CROP_ID, EMBER_BERRY_CROP);
		Registry.register(BuiltInRegistries.BLOCK, FROSTBLOOM_CROP_ID, FROSTBLOOM_CROP);
		Registry.register(BuiltInRegistries.BLOCK, VOIDCAP_CROP_ID, VOIDCAP_CROP);
		Registry.register(BuiltInRegistries.BLOCK, STORMLEAF_CROP_ID, STORMLEAF_CROP);
		Registry.register(BuiltInRegistries.BLOCK, DAWNPETAL_CROP_ID, DAWNPETAL_CROP);
		Registry.register(BuiltInRegistries.BLOCK, STONEBUD_CROP_ID, STONEBUD_CROP);
		Registry.register(BuiltInRegistries.BLOCK, WILDROOT_CROP_ID, WILDROOT_CROP);
	}
}
