package com.magearena.spell.fusion;

import java.util.Set;

/**
 * Central eligibility table for S10 Co-op Fusion & Different-Spell Orbiting (spec 07).
 *
 * <p>Pure Java (no {@code net.minecraft} imports) so every rule is unit-tested directly.
 */
public final class FusionEligibility {
	/**
	 * The exact nine damage/area spells eligible for same-spell fusion and different-spell orbiting.
	 */
	public static final Set<String> ELIGIBLE_SPELLS = Set.of(
			"fire_ball",
			"freeze",
			"magic_missile",
			"dragons_breath",
			"thunderbolt",
			"dark_blast",
			"rock",
			"divine_light",
			"doom"
	);

	/**
	 * Utility spells explicitly excluded from fusion and orbiting per spec 07.
	 * (Other non-listed spells such as {@code polymorph} and {@code sticky_tongue} are also rejected
	 * because eligibility is strictly allowlist-based.)
	 */
	public static final Set<String> EXCLUDED_UTILITY_SPELLS = Set.of(
			"blink",
			"worm_hole",
			"pixie_dust",
			"bubble",
			"wisp"
	);

	private FusionEligibility() {
	}

	/** Returns {@code true} only for the nine spec-approved damage/area spells. */
	public static boolean isEligible(String spellId) {
		return spellId != null && ELIGIBLE_SPELLS.contains(spellId);
	}
}
