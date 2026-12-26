package com.magearena.spell.divinelight;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Divine Light (S09, spec 05.2).
 * No {@code net.minecraft} imports so it can be unit-tested directly with JUnit.
 */
public final class DivineLightMath {
	private static final int TICKS_PER_SECOND = 20;

	private DivineLightMath() {
	}

	public static double radius(SpellLevel level, MageArenaConfig.DivineLight cfg) {
		return switch (level) {
			case I -> Math.max(1.0, cfg.radiusLevel1);
			case II -> Math.max(cfg.radiusLevel1, cfg.radiusLevel2);
			case III -> Math.max(cfg.radiusLevel2, cfg.radiusLevel3);
		};
	}

	public static double healAmount(MageArenaConfig.DivineLight cfg) {
		return Math.max(0.0, cfg.healAmount);
	}

	public static double undeadDamage(MageArenaConfig.DivineLight cfg, SpellLevel level,
			MageArenaConfig.Levels levels, double damageCap) {
		double rawMult = LevelMultipliers.forLevel(level, levels).damage();
		double mult = LevelMultipliers.cappedDamage(rawMult, damageCap);
		return Math.max(0.0, cfg.healAmount * Math.max(0.0, cfg.undeadDamageMultiplier) * mult);
	}

	public static int blindTicks(MageArenaConfig.DivineLight cfg) {
		return Math.max(0, (int) Math.round(cfg.casterBlindSeconds * TICKS_PER_SECOND));
	}

	public static boolean isInsideColumn(double dx, double dz, double dy, double radius, double skyHeight) {
		if (dy < -2.0 || dy > Math.max(4.0, skyHeight)) {
			return false;
		}
		return (dx * dx + dz * dz) <= (radius * radius);
	}
}
