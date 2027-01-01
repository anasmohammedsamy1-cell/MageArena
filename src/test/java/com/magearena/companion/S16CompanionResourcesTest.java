package com.magearena.companion;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies shipped S16 companion textures, icons, preview sheet, recipes, advancements, lang keys, and no natural spawns. */
class S16CompanionResourcesTest {
	private static final Path RES = Path.of("src/main/resources");
	private static final Path PREVIEW_SHEET = Path.of("docs/previews/s16-companion-comparison.png");
	private static final Path COMPANION_SRC = Path.of("src/main/java/com/magearena/companion");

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
	void companionTexturesIconsAndPreviewSheetExistWithExpectedDimensions() throws IOException {
		for (CompanionType type : CompanionType.values()) {
			Path entityTex = RES.resolve("assets/mage_arena/textures/entity/companions/" + type.entityPath() + ".png");
			Path charmTex = RES.resolve("assets/mage_arena/textures/item/" + type.charmPath() + ".png");
			assertTrue(Files.isRegularFile(entityTex), type.entityPath() + " entity texture");
			assertTrue(Files.isRegularFile(charmTex), type.charmPath() + " charm icon");

			int[] entityDim = readPngDimensions(entityTex);
			assertEquals(128, entityDim[0], type.entityPath() + " entity texture width");
			assertEquals(128, entityDim[1], type.entityPath() + " entity texture height");

			int[] charmDim = readPngDimensions(charmTex);
			assertEquals(16, charmDim[0], type.charmPath() + " icon width");
			assertEquals(16, charmDim[1], type.charmPath() + " icon height");

			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/items/" + type.charmPath() + ".json")),
					type.charmPath() + " item definition");
			assertTrue(Files.isRegularFile(RES.resolve("assets/mage_arena/models/item/" + type.charmPath() + ".json")),
					type.charmPath() + " item model");
		}
		assertTrue(Files.isRegularFile(PREVIEW_SHEET), "s16-companion-comparison.png must exist");
		int[] sheetDim = readPngDimensions(PREVIEW_SHEET);
		assertTrue(sheetDim[0] >= 500 && sheetDim[1] >= 200, "comparison sheet must be readable resolution");
	}

	@Test
	void recipesAdvancementsAndTranslationsExist() throws IOException {
		String golemRecipe = Files.readString(RES.resolve("data/mage_arena/recipe/golem_charm.json"));
		assertTrue(golemRecipe.contains("\"minecraft:cobblestone\""));
		assertTrue(golemRecipe.contains("\"minecraft:amethyst_shard\""));
		assertTrue(golemRecipe.contains("\"mage_arena:golem_charm\""));

		String mushRed = Files.readString(RES.resolve("data/mage_arena/recipe/mushroom_man_charm.json"));
		String mushBrown = Files.readString(RES.resolve("data/mage_arena/recipe/mushroom_man_charm_brown.json"));
		String mushMixed = Files.readString(RES.resolve("data/mage_arena/recipe/mushroom_man_charm_mixed.json"));
		assertTrue(mushRed.contains("\"minecraft:red_mushroom\"") && mushRed.contains("\"mage_arena:mushroom_man_charm\""));
		assertTrue(mushBrown.contains("\"minecraft:brown_mushroom\"") && mushBrown.contains("\"mage_arena:mushroom_man_charm\""));
		assertTrue(mushMixed.contains("\"minecraft:red_mushroom\"") && mushMixed.contains("\"minecraft:brown_mushroom\"")
				&& mushMixed.contains("\"mage_arena:mushroom_man_charm\""));

		for (String id : List.of("golem_charm", "mushroom_man_charm",
				"mushroom_man_charm_brown", "mushroom_man_charm_mixed")) {
			String adv = Files.readString(RES.resolve("data/mage_arena/advancement/recipes/misc/" + id + ".json"));
			assertTrue(adv.contains("\"mage_arena:" + id + "\""), id + " advancement must unlock its recipe");
		}

		String enUs = Files.readString(RES.resolve("assets/mage_arena/lang/en_us.json"));
		for (String key : List.of(
				"entity.mage_arena.golem_companion",
				"entity.mage_arena.mushroom_man_companion",
				"item.mage_arena.golem_charm",
				"item.mage_arena.mushroom_man_charm",
				"mage_arena.companion.rank.novice",
				"mage_arena.companion.rank.adept",
				"mage_arena.companion.rank.master",
				"mage_arena.companion.summoned",
				"mage_arena.companion.teleported",
				"mage_arena.companion.recalled",
				"mage_arena.companion.not_deployed",
				"mage_arena.companion.died",
				"mage_arena.companion.not_owner",
				"mage_arena.companion.level_up",
				"mage_arena.command.companion.status",
				"mage_arena.command.companion.xp")) {
			assertTrue(enUs.contains("\"" + key + "\""), "missing en_us key: " + key);
		}
	}

	@Test
	void companionsHaveNoNaturalSpawnsAndNoHostileTags() throws IOException {
		String netherTag = Files.readString(RES.resolve("data/mage_arena/tags/entity_type/nether_mobs.json"));
		String bossTag = Files.readString(RES.resolve("data/mage_arena/tags/entity_type/bosses.json"));
		for (CompanionType type : CompanionType.values()) {
			assertFalse(netherTag.contains("mage_arena:" + type.entityPath()),
					type.entityPath() + " must not be in nether_mobs tag");
			assertFalse(bossTag.contains("mage_arena:" + type.entityPath()),
					type.entityPath() + " must not be in bosses tag");
		}
		try (Stream<Path> files = Files.walk(COMPANION_SRC)) {
			for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				String src = Files.readString(file);
				assertFalse(src.contains("BiomeModifications.addSpawn"),
						file + " must not register natural biome spawns for companions");
			}
		}
	}
}
