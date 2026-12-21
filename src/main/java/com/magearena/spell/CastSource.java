package com.magearena.spell;

/**
 * Where a cast came from. Every source goes through {@link CastService#tryCast} and the same validation (spec 03).
 * Voice is the only casting method in release builds. A microphone is mandatory (spec 03).
 */
public enum CastSource {
	/** Spoken cast (S02). The only source in release builds. */
	VOICE,
	/**
	 * Dev-only {@code /mage cast}, usable by any player. Refused by {@link CastService} unless the build has
	 * {@code DevBuildFlags.CHAT_CAST} (dev builds). The command is not registered in release builds.
	 */
	DEV_CHAT
}
