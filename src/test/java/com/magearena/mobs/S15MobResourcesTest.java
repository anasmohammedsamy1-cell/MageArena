package com.magearena.mobs;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies shipped S15 resources, texture dimensions, preview contact sheet, loot tables, lang keys, and tag separation. */
class S15MobResourcesTest {
	private static final Path RES = Path.of("src/main/resources");
	private static final Path PREVIEW_SHEET = Path.of("docs/previews/s15-mob-comparison.png");

	private static int[] readPngDimensions(Path file) throws IOException {
		byte[] bytes = Files.readAllBytes(file);
		assertTrue(bytes.length >= 24, file + " too small to be a valid PNG");
		assertEquals((byte) 0x89, bytes[0], file + " PNG signature byte 0");
		assertEquals('P', (char) bytes[1], file + " PNG signature byte 1");
		assertEquals('N', (char) bytes[2], file + " PNG signature byte 2");
		assertEquals('G', (char) bytes[3], file + " PNG signature byte 3");
		int width = ByteBuffer.wrap(bytes, 16, 4).getInt();
		int height = ByteBuffer.wrap(bytes, 20, 4).getInt();
		return new int[] { width, height };
	}

	@Test
	void allTenMobAssetsAndLootTablesExistWithExpectedDimensions() throws IOException {
		String enUs = Files.readString(RES.resolve("assets/mage_arena/lang/en_us.json"));
		for (String mob : MobBehaviorMath.ROSTER_IDS) {
			Path entityTex = RES.resolve("assets/mage_arena/textures/entity/mobs/" + mob + ".png");
			Path eggTex = RES.resolve("assets/mage_arena/textures/item/" + mob + "_spawn_egg.png");
			assertTrue(Files.isRegularFile(entityTex), mob + " entity texture");
			assertTrue(Files.isRegularFile(eggTex), mob + " egg texture");

			int[] entityDim = readPngDimensions(entityTex);
			assertEquals(128, entityDim[0], mob + " entity texture width");
			assertEquals(128, entityDim[1], mob + " entity texture height");

			int[] eggDim = readPngDimensions(eggTex);
			assertEquals(16, eggDim[0], mob + " egg texture width");
			assertEquals(16, eggDim[1], mob + " egg texture height");

			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/items/" + mob + "_spawn_egg.json")), mob + " egg item def");
			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/models/item/" + mob + "_spawn_egg.json")), mob + " egg item model");
			String loot = Files.readString(RES.resolve("data/mage_arena/loot_table/entities/" + mob + ".json"));
			assertTrue(loot.contains("\"minecraft:entity\""), mob + " loot type");
			assertTrue(enUs.contains("\"entity.mage_arena." + mob + "\""), mob + " entity lang key");
			assertTrue(enUs.contains("\"item.mage_arena." + mob + "_spawn_egg\""), mob + " egg lang key");
		}
		assertTrue(Files.isRegularFile(PREVIEW_SHEET), "s15-mob-comparison.png preview sheet must exist");
		int[] sheetDim = readPngDimensions(PREVIEW_SHEET);
		assertTrue(sheetDim[0] >= 1000 && sheetDim[1] >= 200, "comparison sheet must be readable resolution");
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
