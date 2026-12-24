package com.magearena.world.flag;

import java.util.List;

/**
 * Authoritative definitions for the 5 Flag Dungeons (spec 11.1 & spec 10).
 * Pure data with zero Minecraft class dependencies so unit tests can run standalone.
 */
public record FlagDefinition(
		int index,
		String id,
		String nameKey,
		String dimensionId,
		String preferredBiomeHint,
		int footprintX,
		int footprintZ,
		int totalSeals,
		int bossMaxHp,
		String bossId,
		String trophyId,
		boolean defaultNether) {

	public static final String OVERWORLD_ID = "minecraft:overworld";
	public static final String NETHER_ID = "minecraft:the_nether";

	public static final List<FlagDefinition> ALL = List.of(
			new FlagDefinition(1, "hollow_titan_oak", "mage_arena.flag.1.name", OVERWORLD_ID, "forest",
					130, 130, 3, 200, "ancient_treant", "heartwood_acorn", false),
			new FlagDefinition(2, "sunken_toad_temple", "mage_arena.flag.2.name", OVERWORLD_ID, "swamp",
					140, 140, 3, 280, "toad_king", "toad_kings_tongue_stone", false),
			new FlagDefinition(3, "crystal_cathedral", "mage_arena.flag.3.name", OVERWORLD_ID, "underground_cave",
					170, 170, 4, 400, "prism_guardian", "prism_core", false),
			new FlagDefinition(4, "lava_castle", "mage_arena.flag.4.name", NETHER_ID, "nether_wastes",
					180, 180, 4, 350, "ember_warlock", "ember_heart", true),
			new FlagDefinition(5, "mausoleum_catacombs", "mage_arena.flag.5.name", OVERWORLD_ID, "dead_forest",
					200, 200, 5, 600, "lich", "lichs_phylactery", false)
	);

	public static FlagDefinition byIndex(int index) {
		for (FlagDefinition def : ALL) {
			if (def.index() == index) {
				return def;
			}
		}
		throw new IllegalArgumentException("Flag index must be 1..5, got " + index);
	}

	/** Flag key used in {@code PlayerMageData.flagProgress}. */
	public static String progressKey(int index) {
		return "flag_" + index;
	}

	/** Default S05 placeholder structure identifier per flag (swapped for real dungeons in S16–S21). */
	public String placeholderStructureId() {
		return "mage_arena:test_dungeon_" + id;
	}

	/** True if this flag is placed in the Nether under {@code netherFlagCount} (1 = Flag 4; 2 = Flags 4 and 3). */
	public static boolean isNetherForConfig(int index, int netherFlagCount) {
		if (netherFlagCount >= 2) {
			return index == 4 || index == 3;
		}
		return index == 4;
	}
}
