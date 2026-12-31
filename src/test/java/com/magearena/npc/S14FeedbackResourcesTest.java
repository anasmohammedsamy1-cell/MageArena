package com.magearena.npc;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * S14 feedback-fix resource regressions: the Soup Pot must use its own custom
 * model/textures (never the Crafting Table), and both station recipes must ship
 * recipe-unlock advancements with the exact inventory criteria and rewards.
 * Pure file checks — they run without a Minecraft bootstrap.
 */
class S14FeedbackResourcesTest {
	private static final Path RESOURCES = Path.of("src/main/resources");
	private static final String[] SOUP_POT_MODEL_FILES = {
			"assets/mage_arena/blockstates/soup_pot.json",
			"assets/mage_arena/models/block/soup_pot.json",
			"assets/mage_arena/models/item/soup_pot.json",
			"assets/mage_arena/items/soup_pot.json"
	};

	private static String read(String relative) throws IOException {
		return Files.readString(RESOURCES.resolve(relative), StandardCharsets.UTF_8);
	}

	private static int[] pngSize(String relative) throws IOException {
		byte[] bytes = Files.readAllBytes(RESOURCES.resolve(relative));
		assertTrue(bytes.length > 24, relative + " must be a PNG file");
		int width = ((bytes[16] & 0xFF) << 24) | ((bytes[17] & 0xFF) << 16)
				| ((bytes[18] & 0xFF) << 8) | (bytes[19] & 0xFF);
		int height = ((bytes[20] & 0xFF) << 24) | ((bytes[21] & 0xFF) << 16)
				| ((bytes[22] & 0xFF) << 8) | (bytes[23] & 0xFF);
		return new int[] {width, height};
	}

	private static int countOccurrences(String text, String needle) {
		int count = 0;
		for (int at = text.indexOf(needle); at >= 0; at = text.indexOf(needle, at + needle.length())) {
			count++;
		}
		return count;
	}

	@Test
	void soupPotModelChainHasNoCraftingTableReference() throws IOException {
		for (String file : SOUP_POT_MODEL_FILES) {
			assertFalse(read(file).contains("crafting_table"),
					file + " must not reference the Crafting Table model or textures");
		}
	}

	@Test
	void soupPotBlockstateAndItemResolveToTheCustomModel() throws IOException {
		assertTrue(read("assets/mage_arena/blockstates/soup_pot.json")
				.contains("\"model\": \"mage_arena:block/soup_pot\""),
				"The Soup Pot blockstate must resolve to the custom block model");
		assertTrue(read("assets/mage_arena/models/item/soup_pot.json")
				.contains("\"parent\": \"mage_arena:block/soup_pot\""),
				"The Soup Pot item model must use the custom block model as its icon");
		assertTrue(read("assets/mage_arena/models/block/soup_pot.json").contains("\"elements\""),
				"The Soup Pot block model must be built from its own elements");
	}

	@Test
	void soupPotModelTexturesExistAndEveryElementCoversAllSixFaces() throws IOException {
		String model = read("assets/mage_arena/models/block/soup_pot.json");
		Set<String> definedVars = new HashSet<>();
		Matcher defs = Pattern.compile("\"(\\w+)\":\\s*\"mage_arena:block/([^\"]+)\"").matcher(model);
		while (defs.find()) {
			definedVars.add(defs.group(1));
			String texture = "assets/mage_arena/textures/block/" + defs.group(2) + ".png";
			assertTrue(Files.isRegularFile(RESOURCES.resolve(texture)),
					"Soup Pot texture var #" + defs.group(1) + " must ship file " + texture);
		}
		assertFalse(definedVars.isEmpty(), "The Soup Pot model must define textures");
		Matcher faces = Pattern.compile("\"texture\":\\s*\"#(\\w+)\"").matcher(model);
		int faceCount = 0;
		while (faces.find()) {
			faceCount++;
			assertTrue(definedVars.contains(faces.group(1)),
					"Soup Pot face texture #" + faces.group(1) + " must be defined in the model");
		}
		assertTrue(faceCount >= 6, "The Soup Pot model must texture all six directions");
		for (String direction : new String[] {"north", "south", "west", "east", "up", "down"}) {
			assertTrue(model.contains("\"" + direction + "\""),
					"The Soup Pot model must define the " + direction + " face");
		}
	}

	@Test
	void soupPotTexturesUseProjectPixelArtSizes() throws IOException {
		assertEquals(16, pngSize("assets/mage_arena/textures/block/soup_pot_pot.png")[0]);
		assertEquals(16, pngSize("assets/mage_arena/textures/block/soup_pot_pot.png")[1]);
		assertEquals(16, pngSize("assets/mage_arena/textures/block/soup_pot_wood.png")[0]);
		assertEquals(16, pngSize("assets/mage_arena/textures/block/soup_pot_wood.png")[1]);
		// Two-frame simmering strip: 16 wide, 32 tall (one 16x16 frame per row band).
		assertEquals(16, pngSize("assets/mage_arena/textures/block/soup_pot_soup.png")[0]);
		assertEquals(32, pngSize("assets/mage_arena/textures/block/soup_pot_soup.png")[1]);
		assertTrue(Files.isRegularFile(RESOURCES.resolve(
				"assets/mage_arena/textures/block/soup_pot_soup.png.mcmeta")),
				"The animated soup surface must ship its animation metadata");
	}

	@Test
	void stationRecipesKeepTheirExactPatternsAndOutputs() throws IOException {
		String altar = read("data/mage_arena/recipe/arcane_altar.json");
		assertTrue(altar.contains("\" D \""), "Arcane Altar top row must be Empty/Dust/Empty");
		assertTrue(altar.contains("\"OSO\""), "Arcane Altar middle row must be Ore/Deepslate/Ore");
		assertTrue(altar.contains("\"SSS\""), "Arcane Altar bottom row must be all Deepslate");
		assertTrue(altar.contains("\"D\": \"mage_arena:mana_dust\""), "Arcane Altar must use Mana Dust");
		assertTrue(altar.contains("\"O\": \"mage_arena:magic_ore\""), "Arcane Altar must use Magic Ore");
		assertTrue(altar.contains("\"S\": \"minecraft:deepslate\""), "Arcane Altar must use Deepslate");
		assertTrue(altar.contains("\"id\": \"mage_arena:arcane_altar\""),
				"Arcane Altar recipe must output one Arcane Altar");

		String pot = read("data/mage_arena/recipe/soup_pot.json");
		assertTrue(pot.contains("\" A \""), "Soup Pot top row must be Empty/Amethyst/Empty");
		assertTrue(pot.contains("\"PCP\""), "Soup Pot middle row must be Planks/Cauldron/Planks");
		assertTrue(pot.contains("\"PPP\""), "Soup Pot bottom row must be all Planks");
		assertTrue(pot.contains("\"A\": \"minecraft:amethyst_shard\""), "Soup Pot must use an Amethyst Shard");
		assertTrue(pot.contains("\"C\": \"minecraft:cauldron\""), "Soup Pot must use a Cauldron");
		assertTrue(pot.contains("\"P\": \"#minecraft:planks\""), "Soup Pot must use Planks");
		assertTrue(pot.contains("\"id\": \"mage_arena:soup_pot\""),
				"Soup Pot recipe must output one Soup Pot");
	}

	@Test
	void villagerProfessionTexturesShipAtTheLayerPaths() throws IOException {
		// VillagerProfessionLayer resolves profession textures as
		// textures/entity/<path>/profession/<id>.png in the profession's namespace.
		for (String path : new String[] {
				"villager/profession/arcane_wizard.png",
				"villager/profession/soup_sweetie.png",
				"zombie_villager/profession/arcane_wizard.png",
				"zombie_villager/profession/soup_sweetie.png"}) {
			String relative = "assets/mage_arena/textures/entity/" + path;
			assertEquals(64, pngSize(relative)[0], relative + " must use the 64x64 villager skin size");
			assertEquals(64, pngSize(relative)[1], relative + " must use the 64x64 villager skin size");
		}
		for (String meta : new String[] {
				"assets/mage_arena/textures/entity/villager/profession/arcane_wizard.png.mcmeta",
				"assets/mage_arena/textures/entity/zombie_villager/profession/arcane_wizard.png.mcmeta"}) {
			assertTrue(read(meta).contains("\"hat\": \"full\""),
					meta + " must give the Arcane Wizard its full hat");
		}
	}

	@Test
	void stationAdvancementsUnlockBothRecipesFromInventoryCriteria() throws IOException {
		assertAdvancementUnlocks("arcane_altar", "mage_arena:magic_ore", "mage_arena:mana_dust",
				"minecraft:deepslate");
		assertAdvancementUnlocks("soup_pot", "minecraft:cauldron", "minecraft:amethyst_shard",
				"#minecraft:planks");
	}

	private static void assertAdvancementUnlocks(String stationId, String... ingredientItems)
			throws IOException {
		String path = "data/mage_arena/advancement/recipes/misc/" + stationId + ".json";
		String json = read(path);
		assertTrue(json.contains("\"parent\": \"minecraft:recipes/root\""),
				path + " must parent to the vanilla recipes root");
		assertTrue(json.contains("\"trigger\": \"minecraft:recipe_unlocked\""),
				path + " must include the recipe_unlocked criterion");
		assertEquals(2, countOccurrences(json, "\"mage_arena:" + stationId + "\""),
				path + " must reference the recipe in its criterion and its reward");
		assertEquals(ingredientItems.length, countOccurrences(json, "\"trigger\": \"minecraft:inventory_changed\""),
				path + " must have one inventory criterion per ingredient");
		for (String ingredient : ingredientItems) {
			assertTrue(json.contains("\"items\": \"" + ingredient + "\""),
					path + " must check for " + ingredient);
		}
		assertTrue(json.contains("\"rewards\""), path + " must grant the recipe as a reward");
	}
}
