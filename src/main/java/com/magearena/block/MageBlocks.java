package com.magearena.block;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Registers S05 dungeon blocks and their matching BlockItems using mandatory MC 26.4.1 {@code .setId(...)}.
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

	private MageBlocks() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK, FLAG_ALTAR_ID, FLAG_ALTAR);
		Registry.register(BuiltInRegistries.ITEM, FLAG_ALTAR_ID, FLAG_ALTAR_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, DUNGEON_CHEST_ID, DUNGEON_CHEST);
		Registry.register(BuiltInRegistries.ITEM, DUNGEON_CHEST_ID, DUNGEON_CHEST_ITEM);
		Registry.register(BuiltInRegistries.BLOCK, TALKING_MIRROR_ID, TALKING_MIRROR);
		Registry.register(BuiltInRegistries.ITEM, TALKING_MIRROR_ID, TALKING_MIRROR_ITEM);
	}
}
