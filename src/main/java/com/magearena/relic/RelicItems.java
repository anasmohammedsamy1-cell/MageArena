package com.magearena.relic;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registers all 8 Relic items from spec 08 (S12). Each relic stacks to 1 and can be socketed
 * into the Spell Book Relic Sockets UI (server-authoritative).
 */
public final class RelicItems {
	public static final Identifier HEARTWOOD_ACORN_ID = id(RelicType.HEARTWOOD_ACORN.id());
	public static final Identifier TOAD_KINGS_TONGUE_STONE_ID = id(RelicType.TOAD_KINGS_TONGUE_STONE.id());
	public static final Identifier PRISM_CORE_ID = id(RelicType.PRISM_CORE.id());
	public static final Identifier EMBER_HEART_ID = id(RelicType.EMBER_HEART.id());
	public static final Identifier LICHS_PHYLACTERY_ID = id(RelicType.LICHS_PHYLACTERY.id());
	public static final Identifier SPORECAP_PENDANT_ID = id(RelicType.SPORECAP_PENDANT.id());
	public static final Identifier STORM_FEATHER_ID = id(RelicType.STORM_FEATHER.id());
	public static final Identifier GHAST_HEART_ID = id(RelicType.GHAST_HEART.id());

	public static final Item HEARTWOOD_ACORN = relic(HEARTWOOD_ACORN_ID);
	public static final Item TOAD_KINGS_TONGUE_STONE = relic(TOAD_KINGS_TONGUE_STONE_ID);
	public static final Item PRISM_CORE = relic(PRISM_CORE_ID);
	public static final Item EMBER_HEART = relic(EMBER_HEART_ID);
	public static final Item LICHS_PHYLACTERY = relic(LICHS_PHYLACTERY_ID);
	public static final Item SPORECAP_PENDANT = relic(SPORECAP_PENDANT_ID);
	public static final Item STORM_FEATHER = relic(STORM_FEATHER_ID);
	public static final Item GHAST_HEART = relic(GHAST_HEART_ID);

	private static final Map<RelicType, Item> BY_TYPE = new EnumMap<>(RelicType.class);

	static {
		BY_TYPE.put(RelicType.HEARTWOOD_ACORN, HEARTWOOD_ACORN);
		BY_TYPE.put(RelicType.TOAD_KINGS_TONGUE_STONE, TOAD_KINGS_TONGUE_STONE);
		BY_TYPE.put(RelicType.PRISM_CORE, PRISM_CORE);
		BY_TYPE.put(RelicType.EMBER_HEART, EMBER_HEART);
		BY_TYPE.put(RelicType.LICHS_PHYLACTERY, LICHS_PHYLACTERY);
		BY_TYPE.put(RelicType.SPORECAP_PENDANT, SPORECAP_PENDANT);
		BY_TYPE.put(RelicType.STORM_FEATHER, STORM_FEATHER);
		BY_TYPE.put(RelicType.GHAST_HEART, GHAST_HEART);
	}

	private RelicItems() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static Item relic(Identifier itemId) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
		return new Item(new Item.Properties().setId(key).stacksTo(1));
	}

	public static Item itemFor(RelicType type) {
		return type == null ? null : BY_TYPE.get(type);
	}

	public static Optional<RelicType> typeOf(Item item) {
		if (item == null) {
			return Optional.empty();
		}
		for (var entry : BY_TYPE.entrySet()) {
			if (entry.getValue() == item) {
				return Optional.of(entry.getKey());
			}
		}
		return Optional.empty();
	}

	public static Map<RelicType, Item> all() {
		return Map.copyOf(BY_TYPE);
	}

	public static void register() {
		reg(HEARTWOOD_ACORN_ID, HEARTWOOD_ACORN);
		reg(TOAD_KINGS_TONGUE_STONE_ID, TOAD_KINGS_TONGUE_STONE);
		reg(PRISM_CORE_ID, PRISM_CORE);
		reg(EMBER_HEART_ID, EMBER_HEART);
		reg(LICHS_PHYLACTERY_ID, LICHS_PHYLACTERY);
		reg(SPORECAP_PENDANT_ID, SPORECAP_PENDANT);
		reg(STORM_FEATHER_ID, STORM_FEATHER);
		reg(GHAST_HEART_ID, GHAST_HEART);
	}

	private static void reg(Identifier id, Item item) {
		Registry.register(BuiltInRegistries.ITEM, id, item);
	}
}
