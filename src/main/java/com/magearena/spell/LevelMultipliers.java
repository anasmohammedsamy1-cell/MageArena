package com.magearena.spell;

import com.magearena.config.MageArenaConfig;

/**
 * Multipliers for one spell level (spec 02 2.3). Values come from config tunables; level I is always x1.0.
 *
 * @param damage   damage multiplier before the global cap
 * @param area     area or range multiplier
 * @param mana     mana cost multiplier
 * @param cooldown cooldown multiplier before the global floor
 */
public record LevelMultipliers(double damage, double area, double mana, double cooldown) {

	public static final LevelMultipliers LEVEL_I = new LevelMultipliers(1.0, 1.0, 1.0, 1.0);

	public static LevelMultipliers forLevel(SpellLevel level, MageArenaConfig.Levels cfg) {
		return switch (level) {
			case I -> LEVEL_I;
			case II -> new LevelMultipliers(cfg.damageLevel2, cfg.areaLevel2, cfg.manaLevel2, cfg.cooldownLevel2);
			case III -> new LevelMultipliers(cfg.damageLevel3, cfg.areaLevel3, cfg.manaLevel3, cfg.cooldownLevel3);
		};
	}

	/** Damage multiplier after the global cap (spec 02: total damage multiplier capped at x4). */
	public static double cappedDamage(double multiplier, double cap) {
		return Math.min(multiplier, cap);
	}

	/** Cooldown multiplier after the floor (spec 02: cooldown multiplier floor x0.5). */
	public static double flooredCooldown(double multiplier, double floor) {
		return Math.max(multiplier, floor);
	}
}
