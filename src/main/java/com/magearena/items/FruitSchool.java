package com.magearena.items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Spell Essence Fruit school mapping and upgrade rules (S11, spec 02.3).
 *
 * <p>All 16 spells map cleanly to exactly one of the 7 fruit schools.
 * Spec 02.3 does not name an arcane/force fruit, so {@code magic_missile} is conservatively
 * assigned to {@link #STONEBUD} (documented in {@code CONTEXT.md}).
 */
public enum FruitSchool {
	EMBER_BERRY("ember_berry", List.of("fire_ball", "dragons_breath")),
	FROSTBLOOM("frostbloom", List.of("freeze")),
	VOIDCAP("voidcap", List.of("worm_hole", "blink")),
	STORMLEAF("stormleaf", List.of("thunderbolt", "dark_blast", "wisp", "doom")),
	DAWNPETAL("dawnpetal", List.of("divine_light", "bubble")),
	STONEBUD("stonebud", List.of("rock", "magic_missile")),
	WILDROOT("wildroot", List.of("polymorph", "sticky_tongue", "pixie_dust"));

	public static final int MAX_SPELL_LEVEL = 3;

	private static final Map<String, FruitSchool> BY_ID;
	private static final Map<String, FruitSchool> BY_SPELL;

	static {
		Map<String, FruitSchool> byId = new LinkedHashMap<>();
		Map<String, FruitSchool> bySpell = new LinkedHashMap<>();
		for (FruitSchool school : values()) {
			byId.put(school.id, school);
			for (String spell : school.spellIds) {
				FruitSchool prev = bySpell.put(spell, school);
				if (prev != null) {
					throw new IllegalStateException("Spell " + spell + " mapped to multiple fruit schools: " + prev + " and " + school);
				}
			}
		}
		BY_ID = Collections.unmodifiableMap(byId);
		BY_SPELL = Collections.unmodifiableMap(bySpell);
	}

	private final String id;
	private final List<String> spellIds;

	FruitSchool(String id, List<String> spellIds) {
		this.id = id;
		this.spellIds = List.copyOf(spellIds);
	}

	public String id() {
		return id;
	}

	public List<String> spellIds() {
		return spellIds;
	}

	public static Optional<FruitSchool> byId(String id) {
		return id == null ? Optional.empty() : Optional.ofNullable(BY_ID.get(id));
	}

	public static Optional<FruitSchool> forSpell(String spellId) {
		return spellId == null ? Optional.empty() : Optional.ofNullable(BY_SPELL.get(spellId));
	}

	public static Map<String, FruitSchool> spellMappings() {
		return BY_SPELL;
	}

	/** Result of evaluating whether eating matching fruit upgrades a learned spell. */
	public record UpgradeDecision(Status status, String spellId, int fromLevel, int toLevel, int cost) {
		public enum Status {
			UPGRADE,
			NO_LEARNED_SPELL,
			ALL_MAX_LEVEL,
			INSUFFICIENT_FRUIT
		}

		public boolean canUpgrade() {
			return status == Status.UPGRADE;
		}
	}

	/**
	 * Evaluates one fruit upgrade for this school without modifying any state.
	 * Prefers Level I -> II upgrades first (cheaper cost), then Level II -> III.
	 * Excess fruit above the exact cost is left untouched.
	 */
	public UpgradeDecision evaluateUpgrade(Map<String, Integer> learnedSpells, int availableFruit,
			int costLevel2, int costLevel3) {
		int safeCost2 = Math.max(1, costLevel2);
		int safeCost3 = Math.max(safeCost2, costLevel3);
		int safeFruit = Math.max(0, availableFruit);
		if (learnedSpells == null || learnedSpells.isEmpty()) {
			return new UpgradeDecision(UpgradeDecision.Status.NO_LEARNED_SPELL, "", 0, 0, 0);
		}
		List<String> level1 = new ArrayList<>();
		List<String> level2 = new ArrayList<>();
		int maxLevelCount = 0;
		for (String spellId : spellIds) {
			int lv = learnedSpells.getOrDefault(spellId, 0);
			if (lv == 1) {
				level1.add(spellId);
			} else if (lv == 2) {
				level2.add(spellId);
			} else if (lv >= MAX_SPELL_LEVEL) {
				maxLevelCount++;
			}
		}
		if (level1.isEmpty() && level2.isEmpty()) {
			return maxLevelCount > 0
					? new UpgradeDecision(UpgradeDecision.Status.ALL_MAX_LEVEL, "", 0, 0, 0)
					: new UpgradeDecision(UpgradeDecision.Status.NO_LEARNED_SPELL, "", 0, 0, 0);
		}
		if (!level1.isEmpty() && safeFruit >= safeCost2) {
			return new UpgradeDecision(UpgradeDecision.Status.UPGRADE, level1.get(0), 1, 2, safeCost2);
		}
		if (!level2.isEmpty() && safeFruit >= safeCost3) {
			return new UpgradeDecision(UpgradeDecision.Status.UPGRADE, level2.get(0), 2, 3, safeCost3);
		}
		int needed = !level1.isEmpty() ? safeCost2 : safeCost3;
		return new UpgradeDecision(UpgradeDecision.Status.INSUFFICIENT_FRUIT, "", 0, 0, needed);
	}
}
