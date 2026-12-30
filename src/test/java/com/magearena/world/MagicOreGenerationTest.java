package com.magearena.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.magearena.config.MageArenaConfig;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * S11 feedback pass (Phase 7): Magic Ore generation must sit at ~50% of vanilla coal's
 * peak density, strictly between iron (in-band) and coal, inside Y -64..0.
 *
 * <p>Vanilla 26.4.1 reference numbers (mcasset):
 * coal lower = count 20, size 17, discard 0.5, trapezoid Y 0..192 (plateau 0):
 * peak density = 2 * (20*17*0.5) / 193 = 1.76 blocks/Y-level/chunk.
 * iron middle in band -64..0: trapezoid -24..56 tail averages ~0.67 blocks/Y-level.
 * Magic Ore: count 14, size 5, discard 0.2, uniform Y -64..0 (64 levels):
 * 14*5*0.8/64 = 0.875 blocks/Y-level = 49.7% of coal peak, above iron, below coal.
 */
class MagicOreGenerationTest {
	private static JsonObject resourceJson(String path) throws Exception {
		try (InputStream in = MagicOreGenerationTest.class.getClassLoader().getResourceAsStream(path)) {
			assertNotNull(in, "missing resource: " + path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	@Test
	void placedFeatureCountAndRange() throws Exception {
		JsonObject placed = resourceJson("data/mage_arena/worldgen/placed_feature/magic_ore.json");
		assertEquals("mage_arena:magic_ore", placed.get("feature").getAsString());
		int count = -1;
		String minAbs = null;
		String maxAbs = null;
		for (var el : placed.getAsJsonArray("placement")) {
			JsonObject p = el.getAsJsonObject();
			String type = p.get("type").getAsString();
			if (type.endsWith("count")) {
				count = p.get("count").getAsInt();
			}
			if (type.endsWith("height_range")) {
				JsonObject height = p.getAsJsonObject("height");
				minAbs = height.getAsJsonObject("min_inclusive").get("absolute").getAsString();
				maxAbs = height.getAsJsonObject("max_inclusive").get("absolute").getAsString();
			}
		}
		assertEquals(14, count, "Magic Ore attempts per chunk (~50% of coal peak density)");
		assertEquals("-64", minAbs);
		assertEquals("0", maxAbs);
	}

	@Test
	void featureSizeAndDiscardMatchDensityMath() throws Exception {
		JsonObject feature = resourceJson("data/mage_arena/worldgen/feature/magic_ore.json");
		assertEquals(5, feature.get("size").getAsInt());
		assertEquals(0.2, feature.get("discard_chance_on_air_exposure").getAsDouble(), 1e-9);

		double magicPerLevel = 14 * 5 * (1.0 - 0.2) / 64.0;          // 0.875
		double coalPeakPerLevel = 2.0 * (20 * 17 * 0.5) / 193.0;      // ~1.762
		double ironInBandPerLevel = 0.67;                              // trapezoid tail average, -64..0
		assertTrue(magicPerLevel > ironInBandPerLevel, "Magic Ore must exceed iron in-band density");
		assertTrue(magicPerLevel < coalPeakPerLevel, "Magic Ore must stay below coal peak density");
		double ratio = magicPerLevel / coalPeakPerLevel;
		assertTrue(ratio > 0.45 && ratio < 0.55, "~50% of coal expected, got " + ratio);
	}

	@Test
	void configDefaultsMirrorPlacedFeature() {
		MageArenaConfig.Materials materials = new MageArenaConfig().items.materials;
		assertEquals(14, materials.magicOreVeinsPerChunk);
		assertEquals(5, materials.magicOreVeinSize);
		assertEquals(2, materials.magicOreBiomeBonusVeins);
		assertEquals(-64, materials.magicOreMinY);
		assertEquals(0, materials.magicOreMaxY);
	}

	@Test
	void biomeBonusTagAndFeatureExist() throws Exception {
		JsonObject bonus = resourceJson("data/mage_arena/worldgen/placed_feature/magic_ore_biome_bonus.json");
		assertEquals("mage_arena:magic_ore", bonus.get("feature").getAsString());
		JsonObject tag = resourceJson("data/mage_arena/tags/worldgen/biome/has_magic_ore_bonus.json");
		assertTrue(tag.getAsJsonArray("values").size() >= 6, "bonus biomes must stay tagged");
	}
}
