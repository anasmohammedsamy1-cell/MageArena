package com.magearena.mobs;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies shipped S15 resources, entity loot tables, lang keys, and tag separation invariants. */
class S15MobResourcesTest {
	private static final Path RES = Path.of("src/main/resources");

	@Test
	void allTenMobAssetsAndLootTablesExist() throws IOException {
		String enUs = Files.readString(RES.resolve("assets/mage_arena/lang/en_us.json"));
		for (String mob : MobBehaviorMath.ROSTER_IDS) {
			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/textures/entity/mobs/" + mob + ".png")), mob + " entity texture");
			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/textures/item/" + mob + "_spawn_egg.png")), mob + " egg texture");
			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/items/" + mob + "_spawn_egg.json")), mob + " egg item def");
			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/models/item/" + mob + "_spawn_egg.json")), mob + " egg item model");
			String loot = Files.readString(RES.resolve("data/mage_arena/loot_table/entities/" + mob + ".json"));
			assertTrue(loot.contains("\"minecraft:entity\""), mob + " loot type");
			assertTrue(enUs.contains("\"entity.mage_arena." + mob + "\""), mob + " entity lang key");
			assertTrue(enUs.contains("\"item.mage_arena." + mob + "_spawn_egg\""), mob + " egg lang key");
		}
	}

	@Test
	void s15MobsAreNotAddedToNetherOrBossTags() throws IOException {
		String netherTag = Files.readString(RES.resolve("data/mage_arena/tags/entity_type/nether_mobs.json"));
		String bossTag = Files.readString(RES.resolve("data/mage_arena/tags/entity_type/bosses.json"));
		for (String mob : MobBehaviorMath.ROSTER_IDS) {
			assertFalse(netherTag.contains("mage_arena:" + mob), mob + " must not be in nether_mobs tag");
			assertFalse(bossTag.contains("mage_arena:" + mob), mob + " must not be in bosses tag");
		}
	}
}
