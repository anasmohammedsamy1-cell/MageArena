package com.magearena.fx;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal per-spell visual palette and page-index table from spec 04.
 * Serves as the S03b hook for page colour/glow and cast particles; the full FX framework
 * and /mage fx preview command arrive in S03c.
 */
public final class SpellBookPalette {
	public record Entry(String spellId, int pageIndex, int primaryRgb, int secondaryRgb) {
		public float primaryR() {
			return ((primaryRgb >> 16) & 0xFF) / 255.0F;
		}

		public float primaryG() {
			return ((primaryRgb >> 8) & 0xFF) / 255.0F;
		}

		public float primaryB() {
			return (primaryRgb & 0xFF) / 255.0F;
		}
	}

	private static final Entry DEFAULT_ENTRY = new Entry("default", 0, 0x7B2CBF, 0xC77DFF);
	private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();

	static {
		// Colours directly follow spec 04 ("Per-spell identity").
		register("fire_ball", 0, 0xFF5A1F, 0xFFB703);
		register("freeze", 1, 0x62D0FF, 0xE0F7FF);
		register("worm_hole", 2, 0x7B2CBF, 0x2EC4B6);
		register("magic_missile", 3, 0x5A189A, 0xC77DFF);
		register("pixie_dust", 4, 0xFF99C8, 0xFCF6BD);
		register("polymorph", 5, 0xA8DADC, 0xF1FAEE);
		register("sticky_tongue", 6, 0x80ED99, 0xC7F9CC);
		register("dragons_breath", 7, 0x9D4EDD, 0xFF006E);
		register("thunderbolt", 8, 0x8ECAE6, 0xFFFFFF);
		register("dark_blast", 9, 0x240046, 0x7B2CBF);
		register("wisp", 10, 0xFFE66D, 0xFFFFFF);
		register("rock", 11, 0x8D99AE, 0x6C584C);
		register("divine_light", 12, 0xFFD166, 0xFFF8D6);
		register("blink", 13, 0x72EFDD, 0x4EA8DE);
		register("doom", 14, 0x1A000A, 0xD90429);
		register("bubble", 15, 0x48CAE4, 0xCAF0F8);
	}

	private SpellBookPalette() {
	}

	private static void register(String id, int pageIndex, int primaryRgb, int secondaryRgb) {
		BY_ID.put(id, new Entry(id, pageIndex, primaryRgb, secondaryRgb));
	}

	public static Entry forSpell(String spellId) {
		if (spellId == null) {
			return DEFAULT_ENTRY;
		}
		return BY_ID.getOrDefault(spellId, DEFAULT_ENTRY);
	}

	public static int count() {
		return BY_ID.size();
	}

	/** All spell IDs in spec 04 palette order (used by dev-only /mage fx preview command). */
	public static java.util.List<String> allIds() {
		return java.util.List.copyOf(BY_ID.keySet());
	}
}
