package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * Internal visual-only items rendered by {@code Display.ItemDisplay} entities for the 3D flying
 * Bubble shield shell (levels I-III) and Level III orbiting reflection halo ring. Registered without
 * recipes or creative-tab entries so players never see them as inventory items.
 */
public final class BubbleVisualItems {
	public static final Identifier SHIELD_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "bubble_shield");
	public static final ResourceKey<Item> SHIELD_KEY = ResourceKey.create(Registries.ITEM, SHIELD_ID);
	public static final Item SHIELD = new Item(new Item.Properties().setId(SHIELD_KEY).stacksTo(1));

	public static final Identifier RING_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "bubble_ring");
	public static final ResourceKey<Item> RING_KEY = ResourceKey.create(Registries.ITEM, RING_ID);
	public static final Item RING = new Item(new Item.Properties().setId(RING_KEY).stacksTo(1));

	private BubbleVisualItems() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, SHIELD_ID, SHIELD);
		Registry.register(BuiltInRegistries.ITEM, RING_ID, RING);
	}
}
