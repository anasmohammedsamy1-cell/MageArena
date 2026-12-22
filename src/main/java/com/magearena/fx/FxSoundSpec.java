package com.magearena.fx;

import java.util.List;

/**
 * Pure layered sound recipes composed from vanilla SoundEvents (S03c: zero custom audio files yet).
 * Future custom sound IDs are catalogued in {@code docs/ART_SPEC.md}.
 */
public final class FxSoundSpec {
	public enum Phase {
		CAST,
		TRAVEL,
		IMPACT,
		SPLIT,
		FIZZLE
	}

	/** Logical sound key mapped to vanilla SoundEvents on the client. */
	public record Layer(String key, float volume, float pitch) {
	}

	private FxSoundSpec() {
	}

	public static List<Layer> layersFor(String spellId, Phase phase, int rawLevel) {
		int level = Math.max(1, Math.min(3, rawLevel));
		float pitchLift = (level - 1) * 0.08F;
		float volLift = (level - 1) * 0.12F;

		if (phase == Phase.FIZZLE) {
			return List.of(
					new Layer("fire_extinguish", 0.45F, 0.65F),
					new Layer("candle_extinguish", 0.55F, 0.80F)
			);
		}

		if ("magic_missile".equals(spellId)) {
			return switch (phase) {
				case CAST -> List.of(
						// Spec 04: light whistle-like arcane release (scales richer at II / III).
						new Layer("wind_charge_burst", 0.30F + volLift * 0.8F, 1.55F + pitchLift),
						new Layer("amethyst_chime", 0.42F + volLift, 1.35F + pitchLift),
						new Layer("page_turn", 0.65F, 1.25F + pitchLift * 0.5F)
				);
				case TRAVEL -> List.of(
						new Layer("amethyst_resonate", 0.14F + volLift * 0.4F, 1.75F + pitchLift)
				);
				case SPLIT -> List.of(
						new Layer("amethyst_chime", 0.50F, 1.80F),
						new Layer("xp_pickup", 0.25F, 1.65F)
				);
				case IMPACT -> List.of(
						// Small glassy non-explosive pop / chime (no boom).
						new Layer("amethyst_chime", 0.36F + volLift * 0.5F, 1.60F + pitchLift * 0.6F),
						new Layer("xp_pickup", 0.16F, 1.90F)
				);
				case FIZZLE -> List.of();
			};
		}

		// Preview/fallback layered vanilla recipes for other spells listed in spec 04.
		return switch (spellId == null ? "" : spellId) {
			case "fire_ball" -> switch (phase) {
				case CAST -> List.of(
						// Deep whoosh + page turn + faint ember crackle.
						new Layer("blaze_shoot", 0.55F + volLift, 0.78F + pitchLift * 0.5F),
						new Layer("wind_charge_burst", 0.28F + volLift * 0.6F, 0.62F),
						new Layer("page_turn", 0.62F, 1.05F + pitchLift * 0.4F)
				);
				case TRAVEL -> List.of(
						new Layer("fire_ambient", 0.22F + volLift * 0.4F, 1.15F + pitchLift * 0.3F)
				);
				case IMPACT -> List.of(
						// Deep boom + fire crackle + hiss composed from vanilla sounds.
						new Layer("generic_explode", 0.65F + volLift, 0.85F - (level - 1) * 0.07F),
						new Layer("blaze_shoot", 0.45F + volLift * 0.6F, 0.58F),
						new Layer("fire_extinguish", 0.35F, 0.78F)
				);
				default -> List.of(new Layer("blaze_shoot", 0.25F, 1.0F));
			};
			case "freeze" -> switch (phase) {
				case CAST -> List.of(new Layer("amethyst_chime", 0.55F + volLift, 1.8F), new Layer("page_turn", 0.6F, 1.3F));
				case IMPACT -> List.of(new Layer("glass_break", 0.45F, 1.4F), new Layer("amethyst_chime", 0.4F, 1.9F));
				default -> List.of(new Layer("amethyst_resonate", 0.18F, 1.9F));
			};
			case "thunderbolt" -> List.of(new Layer("lightning_thunder", 0.35F + volLift, 1.2F), new Layer("amethyst_chime", 0.3F, 1.95F));
			case "dark_blast", "doom" -> List.of(new Layer("warden_heartbeat", 0.55F + volLift, 0.75F), new Layer("fire_extinguish", 0.4F, 0.55F));
			case "divine_light" -> List.of(new Layer("beacon_activate", 0.4F + volLift, 1.35F), new Layer("amethyst_chime", 0.45F, 1.2F));
			default -> switch (phase) {
				case CAST -> List.of(new Layer("amethyst_chime", 0.4F + volLift, 1.2F + pitchLift), new Layer("page_turn", 0.6F, 1.15F));
				default -> List.of(new Layer("amethyst_chime", 0.3F, 1.5F + pitchLift));
			};
		};
	}
}
