package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.doom.DoomMath;

/**
 * Single source of truth for effective per-spell balance calculations across runtime casting,
 * {@code /mage balance_report}, and pure JUnit tests.
 *
 * <p>No {@code net.minecraft} imports so every scaling rule and hard cap can be verified directly
 * without Minecraft bootstrap.
 */
public final class SpellBalance {
	public static final int HARD_MANA_CAP = 200;
	public static final double HARD_DAMAGE_MULT_CAP = 4.0;
	public static final double HARD_COOLDOWN_FLOOR = 0.5;
	public static final int HARD_EXPLOSION_POWER_CAP = 16;

	/** Base visible Fire Ball core orb scales before {@code fx.fireballScale} and L3 core override. */
	public static final float FIREBALL_CORE_SCALE_L1 = 0.80F;
	public static final float FIREBALL_CORE_SCALE_L2 = 1.20F;
	public static final float FIREBALL_CORE_SCALE_L3_BASE = 2.15F;
	public static final float FIREBALL_RING_SCALE_BASE = 2.75F;

	private SpellBalance() {
	}

	/** Effective mana cost for a spell at the given level, honoring spell-specific overrides and hard cap 200. */
	public static int manaCost(String spellId, int baseMana, SpellLevel level, MageArenaConfig cfg) {
		int override = manaOverride(spellId, level, cfg);
		int raw;
		if (override >= 0) {
			raw = override;
		} else {
			double mult = LevelMultipliers.forLevel(level, cfg.spells.levels).mana();
			raw = ManaMath.manaCost(baseMana, mult);
		}
		return Math.max(0, Math.min(HARD_MANA_CAP, raw));
	}

	/** Effective cooldown in ticks for a spell at the given level, honoring the global and DOOM 50% hard floors. */
	public static long cooldownTicks(String spellId, double baseSeconds, SpellLevel level, MageArenaConfig cfg) {
		double mult = LevelMultipliers.forLevel(level, cfg.spells.levels).cooldown();
		double floor = Math.max(HARD_COOLDOWN_FLOOR, cfg.combat.cooldownMultiplierFloor);
		if ("doom".equals(spellId)) {
			return DoomMath.effectiveCooldownTicks(baseSeconds, mult, floor);
		}
		return CooldownMath.cooldownTicks(baseSeconds, mult, floor);
	}

	/** Effective cooldown in seconds (rounded to exact server tick duration). */
	public static double cooldownSeconds(String spellId, double baseSeconds, SpellLevel level, MageArenaConfig cfg) {
		return cooldownTicks(spellId, baseSeconds, level, cfg) / 20.0;
	}

	/** Effective damage multiplier for a spell at the given level, honoring overrides and the x4 hard cap. */
	public static double damageMultiplier(String spellId, SpellLevel level, MageArenaConfig cfg) {
		double override = damageMultOverride(spellId, level, cfg);
		double raw = override >= 0.0
				? override
				: LevelMultipliers.forLevel(level, cfg.spells.levels).damage();
		double cap = Math.min(HARD_DAMAGE_MULT_CAP, Math.max(1.0, cfg.combat.damageMultiplierCap));
		return LevelMultipliers.cappedDamage(raw, cap);
	}

	/**
	 * Centralized damage multiplier for effective levels I–VI (S10 Co-op Fusion).
	 * Levels I–III delegate identically to {@link #damageMultiplier(String, SpellLevel, MageArenaConfig)}.
	 * Levels IV–VI use {@link com.magearena.spell.fusion.FusionMath#damageMultiplier} strictly capped at x4.
	 */
	public static double effectiveDamageMultiplier(String spellId, int effectiveLevel, MageArenaConfig cfg) {
		if (effectiveLevel <= 3) {
			return damageMultiplier(spellId, com.magearena.spell.fusion.FusionMath.clampedBaseLevel(effectiveLevel), cfg);
		}
		return com.magearena.spell.fusion.FusionMath.damageMultiplier(
				effectiveLevel, cfg.fusion, cfg.spells.levels, cfg.combat.damageMultiplierCap);
	}

	/**
	 * Centralized area multiplier for effective levels I–VI (S10 Co-op Fusion).
	 * Levels I–III delegate identically to {@link LevelMultipliers#forLevel}.
	 * Levels IV–VI use {@link com.magearena.spell.fusion.FusionMath#areaMultiplier}.
	 */
	public static double effectiveAreaMultiplier(int effectiveLevel, MageArenaConfig cfg) {
		return com.magearena.spell.fusion.FusionMath.areaMultiplier(effectiveLevel, cfg.fusion, cfg.spells.levels);
	}

	/** Returns the optional per-spell mana cost override, or {@code -1} when global scaling applies. */
	public static int manaOverride(String spellId, SpellLevel level, MageArenaConfig cfg) {
		if (level == SpellLevel.I || spellId == null || cfg == null || cfg.spells == null) {
			return -1;
		}
		return switch (spellId) {
			case "fire_ball" -> level == SpellLevel.III ? cfg.spells.fireBall.manaCostLevel3 : -1;
			case "dark_blast" -> level == SpellLevel.II ? cfg.spells.darkBlast.manaCostLevel2
					: cfg.spells.darkBlast.manaCostLevel3;
			case "divine_light" -> level == SpellLevel.II ? cfg.spells.divineLight.manaCostLevel2
					: cfg.spells.divineLight.manaCostLevel3;
			case "doom" -> level == SpellLevel.II ? cfg.spells.doom.manaCostLevel2
					: cfg.spells.doom.manaCostLevel3;
			default -> -1;
		};
	}

	/** Returns the optional per-spell damage multiplier override, or {@code -1.0} when global scaling applies. */
	public static double damageMultOverride(String spellId, SpellLevel level, MageArenaConfig cfg) {
		if (level == SpellLevel.I || spellId == null || cfg == null || cfg.spells == null) {
			return -1.0;
		}
		return switch (spellId) {
			case "magic_missile" -> level == SpellLevel.II ? cfg.spells.magicMissile.damageMultLevel2
					: cfg.spells.magicMissile.damageMultLevel3;
			case "thunderbolt" -> level == SpellLevel.II ? cfg.spells.thunderbolt.damageMultLevel2
					: cfg.spells.thunderbolt.damageMultLevel3;
			default -> -1.0;
		};
	}

	/**
	 * Visible core orb scale for a Fire Ball before {@code fx.fireballScale}.
	 * Only Level III applies {@code level3CoreScale}; Levels I and II stay untouched.
	 */
	public static float fireBallCoreScale(int spellLevel, double level3CoreScale) {
		return switch (Math.max(1, Math.min(3, spellLevel))) {
			case 1 -> FIREBALL_CORE_SCALE_L1;
			case 2 -> FIREBALL_CORE_SCALE_L2;
			default -> {
				double clamped = Double.isNaN(level3CoreScale) ? 0.82
						: Math.max(0.4, Math.min(1.5, level3CoreScale));
				yield (float) (FIREBALL_CORE_SCALE_L3_BASE * clamped);
			}
		};
	}

	/** Unchanged ring display scale helper so visual isolation stays verifiable in unit tests. */
	public static float fireBallRingScale(float globalScaleMul) {
		return FIREBALL_RING_SCALE_BASE * globalScaleMul;
	}

	/** Base mana cost from config for any of the 16 registered spell ids. */
	public static int baseManaCost(String spellId, MageArenaConfig cfg) {
		return switch (spellId) {
			case "magic_missile" -> cfg.spells.magicMissile.manaCost;
			case "fire_ball" -> cfg.spells.fireBall.manaCost;
			case "freeze" -> cfg.spells.freeze.manaCost;
			case "worm_hole" -> cfg.spells.wormHole.manaCost;
			case "sticky_tongue" -> cfg.spells.stickyTongue.manaCost;
			case "dragons_breath" -> cfg.spells.dragonsBreath.manaCost;
			case "pixie_dust" -> cfg.spells.pixieDust.manaCost;
			case "polymorph" -> cfg.spells.polymorph.manaCost;
			case "thunderbolt" -> cfg.spells.thunderbolt.manaCost;
			case "dark_blast" -> cfg.spells.darkBlast.manaCost;
			case "wisp" -> cfg.spells.wisp.manaCost;
			case "rock" -> cfg.spells.rock.manaCost;
			case "divine_light" -> cfg.spells.divineLight.manaCost;
			case "blink" -> cfg.spells.blink.manaCost;
			case "doom" -> cfg.spells.doom.manaCost;
			case "bubble" -> cfg.spells.bubble.manaCost;
			default -> 0;
		};
	}

	/** Base cooldown (seconds) from config for any of the 16 registered spell ids. */
	public static double baseCooldownSeconds(String spellId, MageArenaConfig cfg) {
		return switch (spellId) {
			case "magic_missile" -> cfg.spells.magicMissile.cooldownSeconds;
			case "fire_ball" -> cfg.spells.fireBall.cooldownSeconds;
			case "freeze" -> cfg.spells.freeze.cooldownSeconds;
			case "worm_hole" -> cfg.spells.wormHole.cooldownSeconds;
			case "sticky_tongue" -> cfg.spells.stickyTongue.cooldownSeconds;
			case "dragons_breath" -> cfg.spells.dragonsBreath.cooldownSeconds;
			case "pixie_dust" -> cfg.spells.pixieDust.cooldownSeconds;
			case "polymorph" -> cfg.spells.polymorph.cooldownSeconds;
			case "thunderbolt" -> cfg.spells.thunderbolt.cooldownSeconds;
			case "dark_blast" -> cfg.spells.darkBlast.cooldownSeconds;
			case "wisp" -> cfg.spells.wisp.cooldownSeconds;
			case "rock" -> cfg.spells.rock.cooldownSeconds;
			case "divine_light" -> cfg.spells.divineLight.cooldownSeconds;
			case "blink" -> cfg.spells.blink.cooldownSeconds;
			case "doom" -> cfg.spells.doom.cooldownSeconds;
			case "bubble" -> cfg.spells.bubble.cooldownSeconds;
			default -> 0.0;
		};
	}

	/** Primary numeric effect summary for {@code /mage balance_report}. */
	public static String effectSummary(String spellId, SpellLevel level, MageArenaConfig cfg) {
		double dmgMult = damageMultiplier(spellId, level, cfg);
		return switch (spellId) {
			case "magic_missile" -> {
				MageArenaConfig.MagicMissile mm = cfg.spells.magicMissile;
				int count = switch (level) {
					case I -> mm.missilesLevel1;
					case II -> mm.missilesLevel2;
					case III -> mm.missilesLevel3;
				};
				double per = mm.missileDamage * dmgMult;
				yield String.format(java.util.Locale.ROOT, "%dx%.1f=%.1f HP (24m auto)", count, per, count * per);
			}
			case "fire_ball" -> {
				MageArenaConfig.FireBall fb = cfg.spells.fireBall;
				double r = switch (level) {
					case I -> fb.glassRadiusLevel1;
					case II -> fb.glassRadiusLevel2;
					case III -> fb.glassRadiusLevel3;
				};
				double dmg = fb.directDamage * dmgMult;
				yield String.format(java.util.Locale.ROOT, "%.1f HP, r=%.1fm, %ds burn%s",
						dmg, r, fb.burnSeconds, level == SpellLevel.III ? ", crater+homing" : "");
			}
			case "freeze" -> {
				MageArenaConfig.Freeze fr = cfg.spells.freeze;
				double dur = switch (level) {
					case I -> fr.durationLevel1;
					case II -> fr.durationLevel2;
					case III -> fr.durationLevel3;
				};
				String area = switch (level) {
					case I -> "single";
					case II -> String.format(java.util.Locale.ROOT, "r=%.1fm", fr.radiusLevel2);
					case III -> String.format(java.util.Locale.ROOT, "r=%.1fm", fr.radiusLevel3);
				};
				yield String.format(java.util.Locale.ROOT, "%.1f HP, %.1fs, %s", fr.baseDamage * dmgMult, dur, area);
			}
			case "worm_hole" -> {
				MageArenaConfig.WormHole wh = cfg.spells.wormHole;
				double r = switch (level) {
					case I -> wh.rangeLevel1;
					case II -> wh.rangeLevel2;
					case III -> wh.rangeLevel3;
				};
				double dur = switch (level) {
					case I -> wh.durationLevel1;
					case II -> wh.durationLevel2;
					case III -> wh.durationLevel3;
				};
				yield String.format(java.util.Locale.ROOT, "%.0fm range, %.0fs open (CD post-expiry)", r, dur);
			}
			case "sticky_tongue" -> {
				MageArenaConfig.StickyTongue st = cfg.spells.stickyTongue;
				double r = switch (level) {
					case I -> st.rangeLevel1;
					case II -> st.rangeLevel2;
					case III -> st.rangeLevel3;
				};
				yield String.format(java.util.Locale.ROOT, "%.0fm reach%s", r,
						level == SpellLevel.I ? "" : (level == SpellLevel.II ? ", disarm" : ", tether"));
			}
			case "dragons_breath" -> {
				MageArenaConfig.DragonsBreath db = cfg.spells.dragonsBreath;
				double dur = switch (level) {
					case I -> db.durationLevel1;
					case II -> db.durationLevel2;
					case III -> db.durationLevel3;
				};
				double total = db.totalDamage * dmgMult;
				double pool = level == SpellLevel.III ? db.poolDamagePerSecond * db.cloudDurationSeconds : 0.0;
				yield pool > 0.0
						? String.format(java.util.Locale.ROOT, "%.1f cone + %.1f pool, %.0fs+%.0fs",
								total, pool, dur, db.cloudDurationSeconds)
						: String.format(java.util.Locale.ROOT, "%.1f cone, %.0fs", total, dur);
			}
			case "pixie_dust" -> {
				MageArenaConfig.PixieDust pd = cfg.spells.pixieDust;
				double dur = switch (level) {
					case I -> pd.buffSecondsLevel1;
					case II -> pd.buffSecondsLevel2;
					case III -> pd.mobilityDurationSeconds;
				};
				yield String.format(java.util.Locale.ROOT, "%.0fs buff%s", dur,
						level == SpellLevel.I ? "" : (level == SpellLevel.II ? " + heal trail" : " + flight"));
			}
			case "polymorph" -> {
				MageArenaConfig.Polymorph pm = cfg.spells.polymorph;
				double r = switch (level) {
					case I -> pm.radiusLevel1;
					case II -> pm.radiusLevel2;
					case III -> pm.radiusLevel3;
				};
				double dur = switch (level) {
					case I -> pm.durationLevel1;
					case II -> pm.durationLevel2;
					case III -> pm.durationLevel3;
				};
				yield String.format(java.util.Locale.ROOT, "r=%.0fm, %.0fs sheep", r, dur);
			}
			case "thunderbolt" -> {
				MageArenaConfig.Thunderbolt tb = cfg.spells.thunderbolt;
				int strikes = switch (level) {
					case I -> tb.strikesLevel1;
					case II -> tb.strikesLevel2;
					case III -> tb.strikesLevel3;
				};
				double per = tb.baseDamage * dmgMult;
				yield String.format(java.util.Locale.ROOT, "%dx%.1f (max %.1f HP overlap)", strikes, per, strikes * per);
			}
			case "dark_blast" -> {
				MageArenaConfig.DarkBlast db = cfg.spells.darkBlast;
				double w = switch (level) {
					case I -> db.widthLevel1;
					case II -> db.widthLevel2;
					case III -> db.widthLevel3;
				};
				double range = db.range * LevelMultipliers.forLevel(level, cfg.spells.levels).area();
				yield String.format(java.util.Locale.ROOT, "%.1f HP, %.1fm beam, w=%.2fm", db.baseDamage * dmgMult, range, w);
			}
			case "wisp" -> {
				MageArenaConfig.Wisp ws = cfg.spells.wisp;
				int count = switch (level) {
					case I -> ws.wispsLevel1;
					case II -> ws.wispsLevel2;
					case III -> ws.wispsLevel3;
				};
				yield String.format(java.util.Locale.ROOT, "%d wisps, %.0fs Glowing%s", count, ws.glowingSeconds,
						level == SpellLevel.III ? String.format(java.util.Locale.ROOT, " (%.0fm sweep)", ws.level3Radius) : "");
			}
			case "rock" -> {
				MageArenaConfig.Rock rk = cfg.spells.rock;
				int pillars = switch (level) {
					case I -> rk.pillarsLevel1;
					case II -> rk.pillarsLevel2;
					case III -> rk.pillarsLevel3;
				};
				yield String.format(java.util.Locale.ROOT, "%d pillars (%dx%dx%d), %.0fs", pillars, rk.width, rk.height, rk.width, rk.durationSeconds);
			}
			case "divine_light" -> {
				MageArenaConfig.DivineLight dl = cfg.spells.divineLight;
				double r = switch (level) {
					case I -> dl.radiusLevel1;
					case II -> dl.radiusLevel2;
					case III -> dl.radiusLevel3;
				};
				double undead = dl.healAmount * dl.undeadDamageMultiplier * dmgMult;
				yield String.format(java.util.Locale.ROOT, "heal %.0f / undead %.1f HP, r=%.1fm", dl.healAmount, undead, r);
			}
			case "blink" -> {
				MageArenaConfig.Blink bl = cfg.spells.blink;
				yield level == SpellLevel.III
						? String.format(java.util.Locale.ROOT, "%dx%.0fm hops", bl.hopsLevel3, bl.distanceLevel3)
						: String.format(java.util.Locale.ROOT, "%.0fm blink",
								level == SpellLevel.I ? bl.distanceLevel1 : bl.distanceLevel2);
			}
			case "doom" -> {
				MageArenaConfig.Doom dm = cfg.spells.doom;
				double r = DoomMath.radius(level, dm);
				double total = dm.damagePerSecond * dmgMult * dm.durationSeconds;
				yield String.format(java.util.Locale.ROOT, "%.1f HP / %.0fs (%.1f DPS), r=%.1fm, pull %.2f",
						total, dm.durationSeconds, dm.damagePerSecond * dmgMult, r, DoomMath.pullStrength(level, dm));
			}
			case "bubble" -> {
				MageArenaConfig.Bubble bb = cfg.spells.bubble;
				double absorb = switch (level) {
					case I -> bb.absorbPoolLevel1;
					case II -> bb.absorbPoolLevel2;
					case III -> bb.absorbPoolLevel3;
				};
				double dur = switch (level) {
					case I -> bb.durationLevel1;
					case II -> bb.durationLevel2;
					case III -> bb.durationLevel3;
				};
				yield String.format(java.util.Locale.ROOT, "%.0f HP absorb, %.0fs%s", absorb, dur,
						level == SpellLevel.III ? ", reflect" : "");
			}
			default -> "n/a";
		};
	}

	/** Full effective stats snapshot for one spell at one level. */
	public record EffectiveStats(String spellId, SpellLevel level, int manaCost, long cooldownTicks,
			double damageMultiplier, String effectSummary) {
		public double cooldownSeconds() {
			return cooldownTicks / 20.0;
		}
	}

	public static EffectiveStats effectiveStats(String spellId, SpellLevel level, MageArenaConfig cfg) {
		int baseMana = baseManaCost(spellId, cfg);
		double baseCd = baseCooldownSeconds(spellId, cfg);
		return new EffectiveStats(
				spellId,
				level,
				manaCost(spellId, baseMana, level, cfg),
				cooldownTicks(spellId, baseCd, level, cfg),
				damageMultiplier(spellId, level, cfg),
				effectSummary(spellId, level, cfg));
	}
}
