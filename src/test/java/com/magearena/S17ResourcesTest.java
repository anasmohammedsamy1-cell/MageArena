package com.magearena;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class S17ResourcesTest {
	private static final Path MAIN_RES = Path.of("src/main/resources");

	@Test
	void ancientTreantTextureIs128x128Png() throws IOException {
		Path tex = MAIN_RES.resolve("assets/mage_arena/textures/entity/bosses/ancient_treant.png");
		assertTrue(Files.isRegularFile(tex), "Missing ancient_treant.png");
		byte[] bytes = Files.readAllBytes(tex);
		assertTrue(bytes.length > 32);
		assertEquals((byte) 0x89, bytes[0]);
		assertEquals('P', bytes[1]);
		assertEquals('N', bytes[2]);
		assertEquals('G', bytes[3]);
		int w = ByteBuffer.wrap(bytes, 16, 4).getInt();
		int h = ByteBuffer.wrap(bytes, 20, 4).getInt();
		assertEquals(128, w);
		assertEquals(128, h);
	}

	@Test
	void bossesTagIncludesAncientTreant() throws IOException {
		String raw = Files.readString(MAIN_RES.resolve("data/mage_arena/tags/entity_type/bosses.json"), StandardCharsets.UTF_8);
		JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
		boolean found = false;
		for (JsonElement el : obj.getAsJsonArray("values")) {
			if ("mage_arena:ancient_treant".equals(el.getAsString())) {
				found = true;
			}
		}
		assertTrue(found, "bosses.json must include mage_arena:ancient_treant");
	}

	@Test
	void s17LootTablesUseSingularModifierAndConditionSchema() throws IOException {
		for (String rel : new String[]{
				"data/mage_arena/loot_table/entities/ancient_treant.json",
				"data/mage_arena/loot_table/chests/hollow_titan_oak_hidden.json"}) {
			String raw = Files.readString(MAIN_RES.resolve(rel), StandardCharsets.UTF_8);
			assertFalse(raw.contains("\"functions\""), rel + " must not use legacy functions array");
			assertFalse(raw.contains("\"conditions\""), rel + " must not use legacy conditions array");
			JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
			for (JsonElement pEl : root.getAsJsonArray("pools")) {
				JsonObject pool = pEl.getAsJsonObject();
				if (pool.has("condition")) {
					assertTrue(pool.get("condition").isJsonObject(), rel + " pool condition must be a singular object");
				}
				for (JsonElement eEl : pool.getAsJsonArray("entries")) {
					JsonObject entry = eEl.getAsJsonObject();
					if (entry.has("modifier")) {
						assertTrue(entry.get("modifier").isJsonObject(), rel + " entry modifier must be a singular object");
					}
					if (entry.has("condition")) {
						assertTrue(entry.get("condition").isJsonObject(), rel + " entry condition must be a singular object");
					}
				}
			}
		}
	}

	@Test
	void enUsContainsAllS17Keys() throws IOException {
		String raw = Files.readString(MAIN_RES.resolve("assets/mage_arena/lang/en_us.json"), StandardCharsets.UTF_8);
		JsonObject lang = JsonParser.parseString(raw).getAsJsonObject();
		for (String key : new String[]{
				"entity.mage_arena.ancient_treant",
				"mage_arena.boss.ancient_treant.phase2",
				"mage_arena.boss.ancient_treant.phase2_alert",
				"mage_arena.dungeon.oak.entrance",
				"mage_arena.dungeon.oak.ambient",
				"mage_arena.dungeon.oak.nest_warning",
				"mage_arena.dungeon.oak.boss_awakened",
				"mage_arena.dungeon.oak.flag_rising",
				"mage_arena.dungeon.oak.exit_open",
				"mage_arena.dungeon.oak.hidden_stash"}) {
			assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), "Missing en_us key: " + key);
		}
	}

	@Test
	void s17BossHasNoNaturalSpawnRegistration() throws IOException {
		String src = Files.readString(Path.of("src/main/java/com/magearena/mobs/S17Bosses.java"), StandardCharsets.UTF_8);
		assertFalse(src.contains("BiomeModifications"), "Ancient Treant must never spawn naturally");
		assertFalse(src.contains("addSpawn"), "Ancient Treant must never spawn naturally");
	}
}
