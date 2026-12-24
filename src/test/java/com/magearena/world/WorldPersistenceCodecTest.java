package com.magearena.world;

import com.google.gson.JsonParser;
import com.magearena.core.PlayerMageData;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagSite;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure JUnit persistence round-trip tests for S05 world data components.
 * Full {@code MageArenaWorldData} + {@code server.saveEverything(...)} round-trip and non-null
 * {@code SavedDataType}/{@code AttachmentType} codec checks live in {@code S05WorldGameTests}.
 */
class WorldPersistenceCodecTest {
	@Test
	void flagSiteRoundTripsFullPlacementState() {
		FlagSite orig = new FlagSite(
				4, "lava_castle", FlagDefinition.NETHER_ID,
				742, 64, -518, "minecraft:nether_wastes", false,
				false, false, FlagSite.STATE_PLACING, "mage_arena:test_dungeon_lava_castle");

		var json = FlagSite.CODEC.encodeStart(JsonOps.INSTANCE, orig).getOrThrow();
		FlagSite back = FlagSite.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(orig, back);
		assertTrue(back.isPlacing());
		assertFalse(back.isPlaced());

		FlagSite placed = back.withPlacement(FlagSite.STATE_PLACED, orig.structureId(), 62);
		var json2 = FlagSite.CODEC.encodeStart(JsonOps.INSTANCE, placed).getOrThrow();
		FlagSite back2 = FlagSite.CODEC.parse(JsonOps.INSTANCE, json2).getOrThrow();
		assertTrue(back2.isPlaced());
		assertTrue(back2.structurePlaced());
		assertEquals(62, back2.y());
	}

	@Test
	void legacyFlagSiteJsonWithoutPlacementStateLoadsCleanly() {
		var legacyUnplaced = JsonParser.parseString(
				"{\"index\":1,\"id\":\"hollow_titan_oak\",\"dimension_id\":\"minecraft:overworld\","
						+ "\"x\":1600,\"y\":70,\"z\":-400,\"biome_id\":\"minecraft:forest\","
						+ "\"biome_fallback\":false,\"structure_placed\":false,\"cleared_once\":false}");
		FlagSite s1 = FlagSite.CODEC.parse(JsonOps.INSTANCE, legacyUnplaced).getOrThrow();
		assertEquals(FlagSite.STATE_UNPLACED, s1.placementState());
		assertFalse(s1.isPlaced());

		var legacyPlaced = JsonParser.parseString(
				"{\"index\":2,\"id\":\"sunken_toad_temple\",\"dimension_id\":\"minecraft:overworld\","
						+ "\"x\":3200,\"y\":64,\"z\":100,\"biome_id\":\"minecraft:swamp\","
						+ "\"biome_fallback\":false,\"structure_placed\":true,\"cleared_once\":true}");
		FlagSite s2 = FlagSite.CODEC.parse(JsonOps.INSTANCE, legacyPlaced).getOrThrow();
		assertEquals(FlagSite.STATE_PLACED, s2.placementState());
		assertTrue(s2.isPlaced());
		assertTrue(s2.clearedOnce());
	}

	@Test
	void playerMageDataRoundTripsRealisticFlagProgressKeys() {
		Map<String, Integer> flags = Map.of(
				FlagDefinition.progressKey(1), 1,
				FlagDefinition.progressKey(2), 1,
				FlagDefinition.progressKey(3), 1,
				FlagDefinition.progressKey(4), 1);
		PlayerMageData data = new PlayerMageData(
				85,
				Map.of("fire_ball", 3, "magic_missile", 2),
				2,
				flags,
				4,
				List.of("heartwood_acorn", "ember_heart"),
				Map.of(PlayerMageData.COUNTER_APPRENTICE, 10, PlayerMageData.COUNTER_FIRST_BOOM, 1));

		var json = PlayerMageData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
		PlayerMageData back = PlayerMageData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(data, back);
		assertEquals(1, back.flagProgress().get("flag_4"));
		assertFalse(back.flagProgress().containsKey("flag_5"));
	}

	@Test
	void allFiveFlagsHaveUniqueDeterministicPlaceholderStructureIds() {
		Set<String> seen = new HashSet<>();
		for (FlagDefinition def : FlagDefinition.ALL) {
			String id = def.placeholderStructureId();
			assertTrue(id.startsWith("mage_arena:test_dungeon_"), "Unexpected id format: " + id);
			assertTrue(seen.add(id), "Duplicate placeholder structure id: " + id);
			assertEquals(id, def.placeholderStructureId());
		}
		assertEquals(5, seen.size());
	}
}
