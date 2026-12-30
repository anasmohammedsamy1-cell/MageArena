package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * Internal visual-only items rendered by {@code Display.ItemDisplay} entities for flying Fire Ball
 * projectiles (levels I-III). Registered without recipes or creative-tab entries so players never
 * see them as normal inventory items.
 */
public final class FireBallVisualItems {
	public static final Identifier ORB_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fire_ball_orb");
	public static final ResourceKey<Item> ORB_KEY = ResourceKey.create(Registries.ITEM, ORB_ID);
	public static final Item ORB = new Item(new Item.Properties().setId(ORB_KEY).stacksTo(1));

	public static final Identifier RING_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fire_ball_ring");
	public static final ResourceKey<Item> RING_KEY = ResourceKey.create(Registries.ITEM, RING_ID);
	public static final Item RING = new Item(new Item.Properties().setId(RING_KEY).stacksTo(1));

	/** Violet variants used when the caster has 3 Rock Soup stacks (S11 feedback pass). */
	public static final Identifier ORB_VIOLET_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fire_ball_orb_violet");
	public static final ResourceKey<Item> ORB_VIOLET_KEY = ResourceKey.create(Registries.ITEM, ORB_VIOLET_ID);
	public static final Item ORB_VIOLET = new Item(new Item.Properties().setId(ORB_VIOLET_KEY).stacksTo(1));

	public static final Identifier RING_VIOLET_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fire_ball_ring_violet");
	public static final ResourceKey<Item> RING_VIOLET_KEY = ResourceKey.create(Registries.ITEM, RING_VIOLET_ID);
	public static final Item RING_VIOLET = new Item(new Item.Properties().setId(RING_VIOLET_KEY).stacksTo(1));

	private FireBallVisualItems() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, ORB_ID, ORB);
		Registry.register(BuiltInRegistries.ITEM, RING_ID, RING);
		Registry.register(BuiltInRegistries.ITEM, ORB_VIOLET_ID, ORB_VIOLET);
		Registry.register(BuiltInRegistries.ITEM, RING_VIOLET_ID, RING_VIOLET);
	}
}
