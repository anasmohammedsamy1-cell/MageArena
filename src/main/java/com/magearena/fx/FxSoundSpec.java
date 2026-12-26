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
				case CAST -> level >= 3
						? List.of(
								// Level III meteor launch: booming punch + roaring blaze + low thunder crack.
								new Layer("generic_explode", 0.72F, 0.62F),
								new Layer("blaze_shoot", 0.92F, 0.68F),
								new Layer("wind_charge_burst", 0.55F, 0.50F),
								new Layer("lightning_thunder", 0.28F, 0.92F),
								new Layer("page_turn", 0.65F, 0.95F))
						: List.of(
								// Deep whoosh + page turn + faint ember crackle.
								new Layer("blaze_shoot", 0.55F + volLift, 0.78F + pitchLift * 0.5F),
								new Layer("wind_charge_burst", 0.28F + volLift * 0.6F, 0.62F),
								new Layer("page_turn", 0.62F, 1.05F + pitchLift * 0.4F));
				case TRAVEL -> level >= 3
						? List.of(
								new Layer("fire_ambient", 0.42F, 0.85F),
								new Layer("blaze_shoot", 0.18F, 0.52F))
						: List.of(
								new Layer("fire_ambient", 0.22F + volLift * 0.4F, 1.15F + pitchLift * 0.3F));
				case IMPACT -> level >= 3
						? List.of(
								// TNT-style meteor strike: double deep boom + thunder rumble + roaring fire + hiss.
								new Layer("generic_explode", 1.15F, 0.60F),
								new Layer("generic_explode", 0.85F, 0.95F),
								new Layer("lightning_thunder", 0.65F, 0.72F),
								new Layer("blaze_shoot", 0.78F, 0.52F),
								new Layer("fire_extinguish", 0.48F, 0.68F))
						: List.of(
								// Deep boom + fire crackle + hiss composed from vanilla sounds.
								new Layer("generic_explode", 0.65F + volLift, 0.85F - (level - 1) * 0.07F),
								new Layer("blaze_shoot", 0.45F + volLift * 0.6F, 0.58F),
								new Layer("fire_extinguish", 0.35F, 0.78F));
				default -> List.of(new Layer("blaze_shoot", 0.25F, 1.0F));
			};
			case "freeze" -> switch (phase) {
				case CAST -> List.of(
						new Layer("amethyst_chime", 0.55F + volLift, 1.85F + pitchLift * 0.4F),
						new Layer("wind_charge_burst", 0.25F + volLift * 0.5F, 1.65F),
						new Layer("page_turn", 0.60F, 1.30F));
				case IMPACT -> List.of(
						new Layer("glass_break", 0.50F + volLift * 0.4F, 1.35F),
						new Layer("amethyst_chime", 0.45F, 1.90F));
				default -> List.of(
						new Layer("fire_extinguish", 0.38F, 1.25F),
						new Layer("amethyst_resonate", 0.18F, 1.90F));
			};
			case "worm_hole" -> switch (phase) {
				case CAST -> List.of(
						new Layer("portal_ambient", 0.50F + volLift * 0.5F, 1.05F + pitchLift),
						new Layer("amethyst_resonate", 0.35F, 0.85F),
						new Layer("page_turn", 0.60F, 0.95F));
				case TRAVEL -> List.of(
						new Layer("enderman_teleport", 0.60F + volLift * 0.4F, 1.05F + pitchLift),
						new Layer("portal_ambient", 0.25F, 1.40F));
				case IMPACT -> List.of(
						new Layer("glass_break", 0.42F, 0.85F),
						new Layer("fire_extinguish", 0.35F, 0.95F));
				default -> List.of(new Layer("portal_ambient", 0.28F, 1.20F));
			};
			case "sticky_tongue" -> switch (phase) {
				case CAST -> List.of(
						new Layer("bobber_throw", 0.65F + volLift * 0.4F, 0.95F + pitchLift),
						new Layer("slime_attack", 0.45F, 1.25F + pitchLift * 0.5F),
						new Layer("page_turn", 0.55F, 1.15F));
				case IMPACT -> List.of(
						new Layer("slime_attack", 0.55F + volLift * 0.5F, 0.90F + pitchLift),
						new Layer("xp_pickup", 0.22F, 1.35F));
				default -> List.of(new Layer("slime_attack", 0.30F, 1.15F));
			};
			case "dragons_breath" -> switch (phase) {
				case CAST -> level >= 3
						? List.of(
								new Layer("dragon_breath", 0.95F, 0.78F),
								new Layer("blaze_shoot", 0.78F, 0.55F),
								new Layer("lightning_thunder", 0.42F, 0.70F),
								new Layer("warden_heartbeat", 0.62F, 0.68F),
								new Layer("page_turn", 0.58F, 0.85F))
						: List.of(
								new Layer("dragon_breath", 0.62F + volLift * 0.5F, 0.88F + pitchLift * 0.3F),
								new Layer("blaze_shoot", 0.42F + volLift * 0.4F, 0.62F),
								new Layer("page_turn", 0.58F, 0.92F));
				case TRAVEL -> List.of(
						new Layer("dragon_breath", 0.35F + volLift * 0.3F, 0.98F));
				default -> List.of(
						new Layer("fire_extinguish", 0.40F, 0.72F),
						new Layer("dragon_breath", 0.25F, 0.82F));
			};
			case "pixie_dust" -> switch (phase) {
				case CAST -> List.of(
						new Layer("amethyst_chime", 0.52F + volLift * 0.4F, 1.75F + pitchLift * 0.5F),
						new Layer("xp_pickup", 0.30F, 1.85F),
						new Layer("page_turn", 0.55F, 1.35F));
				default -> List.of(
						new Layer("amethyst_resonate", 0.24F, 1.85F + pitchLift * 0.3F));
			};
			case "polymorph" -> switch (phase) {
				case CAST -> List.of(
						new Layer("sheep_ambient", 0.72F + volLift * 0.3F, 1.05F + pitchLift * 0.3F),
						new Layer("amethyst_chime", 0.45F, 1.45F),
						new Layer("page_turn", 0.60F, 1.10F));
				case IMPACT -> List.of(
						new Layer("amethyst_chime", 0.42F, 0.92F),
						new Layer("fire_extinguish", 0.28F, 1.35F));
				default -> List.of(
						new Layer("sheep_ambient", 0.55F, 0.95F));
			};
			case "thunderbolt" -> switch (phase) {
				case CAST -> List.of(
						new Layer("wind_charge_burst", 0.40F + volLift * 0.4F, 1.85F),
						new Layer("amethyst_chime", 0.35F, 1.95F),
						new Layer("page_turn", 0.62F, 1.35F));
				case IMPACT -> level >= 3
						? List.of(
								new Layer("lightning_thunder", 1.0F, 0.70F),
								new Layer("lightning_thunder", 0.85F, 0.50F),
								new Layer("generic_explode", 0.85F, 0.85F),
								new Layer("blaze_shoot", 0.60F, 0.75F),
								new Layer("amethyst_chime", 0.45F, 1.85F))
						: List.of(
								new Layer("lightning_thunder", 0.82F + volLift * 0.5F, 0.85F - (level - 1) * 0.06F),
								new Layer("generic_explode", 0.52F + volLift * 0.4F, 1.25F),
								new Layer("amethyst_chime", 0.34F, 1.95F));
				default -> List.of(
						new Layer("lightning_thunder", 0.35F + volLift, 1.2F));
			};
			case "dark_blast" -> switch (phase) {
				case CAST -> List.of(
						new Layer("warden_heartbeat", 0.78F + volLift * 0.4F, 0.68F),
						new Layer("generic_explode", 0.55F + volLift * 0.4F, 0.55F),
						new Layer("page_turn", 0.58F, 0.78F));
				case IMPACT -> List.of(
						new Layer("warden_heartbeat", 0.65F + volLift * 0.4F, 0.60F),
						new Layer("fire_extinguish", 0.52F, 0.52F));
				default -> List.of(
						new Layer("warden_heartbeat", 0.55F + volLift, 0.75F),
						new Layer("fire_extinguish", 0.4F, 0.55F));
			};
			case "wisp" -> switch (phase) {
				case CAST -> List.of(
						new Layer("amethyst_chime", 0.48F + volLift * 0.3F, 1.55F + pitchLift * 0.5F),
						new Layer("xp_pickup", 0.25F, 1.75F),
						new Layer("page_turn", 0.55F, 1.30F));
				case IMPACT -> List.of(
						new Layer("beacon_activate", 0.45F + volLift * 0.3F, 1.65F),
						new Layer("amethyst_chime", 0.48F, 1.85F));
				default -> List.of(
						new Layer("amethyst_resonate", 0.20F, 1.75F));
			};
			case "rock" -> switch (phase) {
				case CAST -> List.of(
						new Layer("generic_explode", 0.48F + volLift * 0.4F, 0.62F),
						new Layer("stone_break", 0.72F + volLift * 0.3F, 0.78F),
						new Layer("page_turn", 0.58F, 0.88F));
				case IMPACT -> List.of(
						new Layer("stone_break", 0.85F + volLift * 0.4F, 0.68F),
						new Layer("generic_explode", 0.35F, 0.80F));
				default -> List.of(
						new Layer("stone_break", 0.55F, 0.85F));
			};
			case "divine_light" -> switch (phase) {
				case CAST -> List.of(
						new Layer("beacon_activate", 0.45F + volLift * 0.25F, 1.32F),
						new Layer("amethyst_chime", 0.50F + volLift * 0.2F, 1.18F),
						new Layer("amethyst_resonate", 0.35F, 0.92F));
				case IMPACT -> List.of(
						new Layer("amethyst_chime", 0.42F, 1.55F),
						new Layer("xp_pickup", 0.22F, 1.25F));
				default -> List.of(
						new Layer("amethyst_resonate", 0.25F, 1.15F));
			};
			case "blink" -> switch (phase) {
				case CAST -> List.of(
						new Layer("candle_extinguish", 0.16F, 1.45F),
						new Layer("enderman_teleport", 0.12F, 1.65F));
				default -> List.of(
						new Layer("candle_extinguish", 0.10F, 1.55F));
			};
			case "doom" -> switch (phase) {
				case CAST -> List.of(
						new Layer("warden_heartbeat", 0.78F + volLift * 0.35F, 0.65F),
						new Layer("warden_heartbeat", 0.52F, 0.52F),
						new Layer("fire_extinguish", 0.45F, 0.48F));
				case IMPACT -> List.of(
						new Layer("warden_heartbeat", 0.60F + volLift * 0.25F, 0.72F),
						new Layer("fire_extinguish", 0.35F, 0.58F));
				default -> List.of(
						new Layer("warden_heartbeat", 0.45F, 0.68F));
			};
			case "bubble" -> switch (phase) {
				case CAST -> List.of(
						new Layer("amethyst_chime", 0.48F + volLift * 0.25F, 1.55F),
						new Layer("xp_pickup", 0.22F, 1.65F));
				case TRAVEL -> List.of(
						new Layer("amethyst_resonate", 0.35F, 1.85F));
				case IMPACT -> List.of(
						new Layer("glass_break", 0.42F, 1.45F),
						new Layer("amethyst_chime", 0.30F, 1.75F));
				default -> List.of(
						new Layer("amethyst_chime", 0.32F, 1.60F));
			};
			default -> switch (phase) {
				case CAST -> List.of(new Layer("amethyst_chime", 0.4F + volLift, 1.2F + pitchLift), new Layer("page_turn", 0.6F, 1.15F));
				default -> List.of(new Layer("amethyst_chime", 0.3F, 1.5F + pitchLift));
			};
		};
	}
}
