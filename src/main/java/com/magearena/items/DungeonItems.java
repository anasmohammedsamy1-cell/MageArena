package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Registers S05 dungeon items. */
public final class DungeonItems {
	public static final Identifier DUNGEON_NOTE_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "dungeon_note");
	public static final ResourceKey<Item> DUNGEON_NOTE_KEY = ResourceKey.create(Registries.ITEM, DUNGEON_NOTE_ID);
	public static final Item DUNGEON_NOTE = new DungeonNoteItem(new Item.Properties().setId(DUNGEON_NOTE_KEY).stacksTo(1));

	private DungeonItems() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, DUNGEON_NOTE_ID, DUNGEON_NOTE);
	}
}
