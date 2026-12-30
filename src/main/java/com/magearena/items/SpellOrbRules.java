package com.magearena.items;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure validation rules for {@code mage_arena:spell_orb} (S11, spec 02.5 / 08).
 *
 * <p>Spell Orbs teach exactly one Book spell (the 8 non-page spells). Page spells
 * are unlocked via Torn Pages at the Binding Service, never via Spell Orbs.
 */
public final class SpellOrbRules {
	public static final String NBT_SPELL_ID = "mage_arena_spell_id";

	public static final List<String> BOOK_SPELLS_ORDERED = List.of(
			"fire_ball",
			"magic_missile",
			"freeze",
			"sticky_tongue",
			"worm_hole",
			"dragons_breath",
			"pixie_dust",
			"polymorph");

	public static final Set<String> BOOK_SPELLS = Set.copyOf(BOOK_SPELLS_ORDERED);

	public static final Set<String> PAGE_SPELLS = Set.of(
			"thunderbolt",
			"dark_blast",
			"wisp",
			"rock",
			"divine_light",
			"blink",
			"doom",
			"bubble");

	public enum UseOutcome {
		TEACH,
		MISSING_OR_UNKNOWN,
		PAGE_SPELL_NOT_ALLOWED,
		ALREADY_KNOWN
	}

	private SpellOrbRules() {
	}

	public static boolean isEligibleBookSpell(String spellId) {
		return spellId != null && BOOK_SPELLS.contains(spellId);
	}

	public static boolean isPageSpell(String spellId) {
		return spellId != null && PAGE_SPELLS.contains(spellId);
	}

	public static UseOutcome evaluateUse(String spellId, Map<String, Integer> learnedSpells) {
		if (spellId == null || spellId.isBlank()) {
			return UseOutcome.MISSING_OR_UNKNOWN;
		}
		if (PAGE_SPELLS.contains(spellId)) {
			return UseOutcome.PAGE_SPELL_NOT_ALLOWED;
		}
		if (!BOOK_SPELLS.contains(spellId)) {
			return UseOutcome.MISSING_OR_UNKNOWN;
		}
		if (learnedSpells != null && learnedSpells.getOrDefault(spellId, 0) >= 1) {
			return UseOutcome.ALREADY_KNOWN;
		}
		return UseOutcome.TEACH;
	}
}
