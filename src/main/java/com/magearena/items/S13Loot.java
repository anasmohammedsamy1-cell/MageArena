package com.magearena.items;

import com.magearena.config.ConfigManager;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.Set;

/** S13 vanilla chest injection. Rates come from the registered config tunables. */
public final class S13Loot {
	private static final Set<Identifier> FLAG_COMPASS_TABLES = ids(
			"chests/abandoned_mineshaft",
			"chests/desert_pyramid",
			"chests/jungle_temple",
			"chests/ruined_portal",
			"chests/buried_treasure",
			"chests/village/village_cartographer",
			// 26.4.1 stores cleric/temple and generic house loot under these
			// biome-specific table ids; there is no village_cleric table.
			"chests/village/village_temple",
			"chests/village/village_plains_house",
			"chests/village/village_desert_house",
			"chests/village/village_savanna_house",
			"chests/village/village_snowy_house",
			"chests/village/village_taiga_house");

	private static final Set<Identifier> NETHER_COMPASS_TABLES = ids(
			"chests/nether_bridge",
			"chests/bastion_bridge",
			"chests/bastion_hoglin_stable",
			"chests/bastion_other",
			"chests/bastion_treasure");

	private S13Loot() {
	}

	private static Set<Identifier> ids(String... paths) {
		Set<Identifier> result = new java.util.LinkedHashSet<>();
		for (String path : paths) {
			result.add(Identifier.fromNamespaceAndPath("minecraft", path));
		}
		return Set.copyOf(result);
	}

	public static void register() {
		LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			Identifier table = key.identifier();
			// Do not gate these explicit targets on source.isBuiltin(): 26.4.1 can expose
			// vanilla chest tables through non-builtin/virtual resources (notably GameTest),
			// which otherwise silently skips the injection.
			if (FLAG_COMPASS_TABLES.contains(table)) {
				double chance = ConfigManager.get().items.compasses.flagCompassChestChance;
				if (chance > 0.0) {
					tableBuilder.withPool(compassPool(CompassItems.FLAG_COMPASS, chance));
				}
			}
			if (NETHER_COMPASS_TABLES.contains(table)) {
				double chance = ConfigManager.get().items.compasses.netherFlagCompassChestChance;
				if (chance > 0.0) {
					tableBuilder.withPool(compassPool(CompassItems.NETHER_FLAG_COMPASS, chance));
				}
			}
		});
	}

	private static LootPool.Builder compassPool(Item item, double chance) {
		return LootPool.lootPool()
				.setRolls(ContextIntProviders.exactly(1))
				.when(LootItemRandomChanceCondition.randomChance((float) Math.min(1.0, chance)))
				.add(LootItem.lootTableItem(item));
	}
}
