package com.magearena.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Clamps config values to their allowed range. Hard caps from spec 13 are never exceeded.
 * Returns human-readable warnings for the log; nothing here is player-facing.
 */
public final class ConfigValidator {
	/** Version of the book defaults, stored in the file as {@code fx.book.bookDefaultsVersion}. */
	static final int BOOK_DEFAULTS_VERSION = 8;
	/** Version of the voice defaults, stored in the file as {@code voice.voiceDefaultsVersion}. */
	static final int VOICE_DEFAULTS_VERSION = 10;
	/** Version of Pixie Dust Level III defaults, stored as {@code spells.pixieDust.pixieDefaultsVersion}. */
	static final int PIXIE_DEFAULTS_VERSION = 1;
	/** Version of spell balance defaults, stored at root as {@code balanceDefaultsVersion}. */
	static final int BALANCE_DEFAULTS_VERSION = 1;

	private ConfigValidator() {
	}

	/**
	 * Book values written before v7 are replaced by the current defaults (with pitchFollow = 1.0).
	 * Files written at v7 only have the old default pitchFollow (0.3) updated to 1.0 so other tuned
	 * values are preserved. Only for a config read from a file, never for a fresh default object.
	 */
	public static List<String> migrateBook(MageArenaConfig c) {
		List<String> warnings = new ArrayList<>();
		if (c.fx == null || c.fx.book == null) {
			return warnings;
		}
		if (c.fx.book.bookDefaultsVersion < 7) {
			warnings.add("fx.book values from an earlier build were reset to the current defaults (v8: "
					+ "tp_x=0.200, tp_z=-0.500, tp_scale=1.000, pitch_follow=1.000); other sections are unchanged");
			c.fx.book = new MageArenaConfig.Book();
			c.fx.book.bookDefaultsVersion = BOOK_DEFAULTS_VERSION;
		} else if (c.fx.book.bookDefaultsVersion < BOOK_DEFAULTS_VERSION) {
			if (Math.abs(c.fx.book.pitchFollow - 0.3) < 1e-6) {
				warnings.add("fx.book.pitchFollow updated from 0.3 to 1.0 so the first-person book follows the camera up/down");
				c.fx.book.pitchFollow = 1.0;
			}
			c.fx.book.bookDefaultsVersion = BOOK_DEFAULTS_VERSION;
		}
		return warnings;
	}

	/**
	 * The file stores every value, so an existing install would keep the old Fire Ball keyword settings. They are
	 * replaced only if they are still an earlier build's defaults; values the player changed are kept. Only for a config
	 * read from a file.
	 */
	public static List<String> migrateVoice(MageArenaConfig c) {
		List<String> warnings = new ArrayList<>();
		if (c.voice == null || c.voice.voiceDefaultsVersion >= VOICE_DEFAULTS_VERSION) {
			return warnings;
		}
		int fromVersion = c.voice.voiceDefaultsVersion;
		c.voice.voiceDefaultsVersion = VOICE_DEFAULTS_VERSION;
		java.util.Map<String, MageArenaConfig.SpellKeyword> defaults = MageArenaConfig.defaultSpells();
		if (fromVersion < 1) {
			MageArenaConfig.SpellKeyword k = c.voice.spells == null ? null : c.voice.spells.get("fire_ball");
			boolean s02Default = k != null && k.threshold == 0.25 && k.boost == 2.0;
			boolean s04Default = k != null && k.threshold == 0.18 && k.boost == 3.0;
			if (s02Default || s04Default) {
				MageArenaConfig.SpellKeyword tuned = defaults.get("fire_ball");
				warnings.add("voice.spells.fire_ball from an earlier build (boost " + k.boost + ", threshold " + k.threshold
						+ ") now uses the tuned defaults (boost " + tuned.boost + ", threshold " + tuned.threshold + ")");
				k.boost = tuned.boost;
				k.threshold = tuned.threshold;
			}
		}
		if (fromVersion < 2 && c.voice.spells != null) {
			migrateKeywordIfDefault(c.voice.spells, defaults, "worm_hole", 0.25, 2.0, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "worm_hole_exit", 0.35, 2.0, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "pixie_dust", 0.25, 2.0, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "polymorph", 0.25, 2.0, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "doom", 0.35, 2.0, warnings);
		}
		if (fromVersion < 3 && c.voice.spells != null) {
			migrateKeywordIfDefault(c.voice.spells, defaults, "worm_hole", 0.18, 1.2, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "worm_hole_exit", 0.24, 1.3, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "polymorph", 0.17, 1.2, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "rock", 0.35, 2.0, warnings);
			migrateKeywordIfDefault(c.voice.spells, defaults, "doom", 0.24, 1.3, warnings);
		}
		if (fromVersion < 4) {
			if (Math.abs(c.voice.normalizeTargetRms - 0.14) < 1e-6) {
				warnings.add("voice.normalizeTargetRms updated from 0.14 to 0.08 to preserve normal-volume consonants while boosting quiet mics");
				c.voice.normalizeTargetRms = 0.08;
			}
			if (c.voice.spells != null) {
				migrateKeywordIfDefault(c.voice.spells, defaults, "worm_hole", 0.12, 1.0, warnings);
				migrateKeywordIfDefault(c.voice.spells, defaults, "worm_hole_exit", 0.15, 1.0, warnings);
				migrateKeywordIfDefault(c.voice.spells, defaults, "doom", 0.15, 1.0, warnings);
			}
		}
		if (fromVersion < 5 && c.voice.spells != null) {
			migrateKeywordIfDefault(c.voice.spells, defaults, "rock", 0.16, 1.0, warnings);
		}
		if (fromVersion < 6 && c.voice.spells != null) {
			migrateKeywordIfDefault(c.voice.spells, defaults, "rock", 0.10, 0.5, warnings);
		}
		if (fromVersion < 8 && c.voice.vadHangoverMillis == 200) {
			warnings.add("voice.vadHangoverMillis restored from 200 to 600 so trailing blanks flush for multi-syllable spells");
			c.voice.vadHangoverMillis = 600;
		}
		if (fromVersion < 9 && c.voice.spells != null) {
			migrateKeywordIfDefault(c.voice.spells, defaults, "doom", 0.20, 0.5, warnings);
		}
		if (fromVersion < 10 && c.voice.spells != null && !c.voice.spells.containsKey("mirror_mirror")) {
			c.voice.spells.put("mirror_mirror", defaults.get("mirror_mirror"));
			warnings.add("voice.spells.mirror_mirror added for the S14 Talking Mirror phrase");
		}
		return warnings;
	}

	private static void migrateKeywordIfDefault(java.util.Map<String, MageArenaConfig.SpellKeyword> map,
			java.util.Map<String, MageArenaConfig.SpellKeyword> defaults, String id,
			double oldThreshold, double oldBoost, List<String> warnings) {
		MageArenaConfig.SpellKeyword k = map.get(id);
		MageArenaConfig.SpellKeyword tuned = defaults.get(id);
		if (k == null || tuned == null) {
			return;
		}
		if (Math.abs(k.threshold - oldThreshold) < 1e-6 && Math.abs(k.boost - oldBoost) < 1e-6) {
			warnings.add("voice.spells." + id + " from an earlier build (boost " + k.boost + ", threshold " + k.threshold
					+ ") now uses the weak-mic defaults (boost " + tuned.boost + ", threshold " + tuned.threshold + ")");
			k.boost = tuned.boost;
			k.threshold = tuned.threshold;
		}
	}

	/**
	 * Marks older configs that predate Pixie Dust Level III dual-mode mobility so the file is re-saved with the new
	 * tunable keys (10 s duration, 0.5x flight, 3.0x ground) without altering unrelated custom settings.
	 */
	public static List<String> migratePixieDust(MageArenaConfig c) {
		List<String> warnings = new ArrayList<>();
		if (c.spells == null || c.spells.pixieDust == null
				|| c.spells.pixieDust.pixieDefaultsVersion >= PIXIE_DEFAULTS_VERSION) {
			return warnings;
		}
		c.spells.pixieDust.pixieDefaultsVersion = PIXIE_DEFAULTS_VERSION;
		warnings.add("spells.pixieDust updated to v1 dual-mode Level III mobility (mobilityDurationSeconds="
				+ c.spells.pixieDust.mobilityDurationSeconds
				+ ", flightSpeedMultiplier=" + c.spells.pixieDust.flightSpeedMultiplier
				+ ", groundSpeedMultiplier=" + c.spells.pixieDust.groundSpeedMultiplier + ")");
		return warnings;
	}

	/**
	 * Migrates untouched pre-overhaul spell balance defaults to v1 without altering player-customized values
	 * or voice calibration defaults. Only for configs read from disk.
	 */
	public static List<String> migrateBalance(MageArenaConfig c) {
		List<String> warnings = new ArrayList<>();
		if (c.balanceDefaultsVersion >= BALANCE_DEFAULTS_VERSION) {
			return warnings;
		}
		if (c.spells != null) {
			if (c.spells.doom != null) {
				if (Math.abs(c.spells.doom.cooldownSeconds - 60.0) < 1e-6) {
					warnings.add("spells.doom.cooldownSeconds updated from 60.0 to 50.0 (balance overhaul v1)");
					c.spells.doom.cooldownSeconds = 50.0;
				}
				if (Math.abs(c.spells.doom.damagePerSecond - 6.0) < 1e-6) {
					warnings.add("spells.doom.damagePerSecond updated from 6.0 to 7.0 (balance overhaul v1)");
					c.spells.doom.damagePerSecond = 7.0;
				}
			}
			if (c.spells.freeze != null && Math.abs(c.spells.freeze.baseDamage - 4.0) < 1e-6) {
				warnings.add("spells.freeze.baseDamage updated from 4.0 to 5.0 (balance overhaul v1)");
				c.spells.freeze.baseDamage = 5.0;
			}
		}
		c.balanceDefaultsVersion = BALANCE_DEFAULTS_VERSION;
		return warnings;
	}

	public static List<String> sanitize(MageArenaConfig c) {
		List<String> warnings = new ArrayList<>();
		if (c.schemaVersion != 1) {
			warnings.add("schemaVersion " + c.schemaVersion + " is not supported; using version 1 rules");
			c.schemaVersion = 1;
		}
		if (c.accessibility == null) {
			c.accessibility = new MageArenaConfig.Accessibility();
		}
		if (c.mana == null) {
			c.mana = new MageArenaConfig.Mana();
		}
		if (c.spells == null) {
			c.spells = new MageArenaConfig.Spells();
		}
		if (c.spells.magicMissile == null) {
			c.spells.magicMissile = new MageArenaConfig.MagicMissile();
		}
		if (c.spells.fireBall == null) {
			c.spells.fireBall = new MageArenaConfig.FireBall();
		}
		if (c.spells.freeze == null) {
			c.spells.freeze = new MageArenaConfig.Freeze();
		}
		if (c.spells.wormHole == null) {
			c.spells.wormHole = new MageArenaConfig.WormHole();
		}
		if (c.spells.stickyTongue == null) {
			c.spells.stickyTongue = new MageArenaConfig.StickyTongue();
		}
		if (c.spells.dragonsBreath == null) {
			c.spells.dragonsBreath = new MageArenaConfig.DragonsBreath();
		}
		if (c.spells.pixieDust == null) {
			c.spells.pixieDust = new MageArenaConfig.PixieDust();
		}
		if (c.spells.polymorph == null) {
			c.spells.polymorph = new MageArenaConfig.Polymorph();
		}
		if (c.spells.divineLight == null) {
			c.spells.divineLight = new MageArenaConfig.DivineLight();
		}
		if (c.spells.blink == null) {
			c.spells.blink = new MageArenaConfig.Blink();
		}
		if (c.spells.doom == null) {
			c.spells.doom = new MageArenaConfig.Doom();
		}
		if (c.spells.bubble == null) {
			c.spells.bubble = new MageArenaConfig.Bubble();
		}
		if (c.spells.levels == null) {
			c.spells.levels = new MageArenaConfig.Levels();
		}
		if (c.combat == null) {
			c.combat = new MageArenaConfig.Combat();
		}
		if (c.fx == null) {
			c.fx = new MageArenaConfig.Fx();
		}
		if (c.chat == null) {
			c.chat = new MageArenaConfig.Chat();
		}
		if (c.voice == null) {
			c.voice = new MageArenaConfig.Voice();
		}
		if (c.voice.spells == null) {
			c.voice.spells = MageArenaConfig.defaultSpells();
		} else {
			// S14 adds a non-spell prop phrase without disturbing existing player keyword choices.
			c.voice.spells.putIfAbsent("mirror_mirror", MageArenaConfig.defaultSpells().get("mirror_mirror"));
		}
		if (c.world == null) {
			c.world = new MageArenaConfig.World();
		}
		if (c.binding == null) {
			c.binding = new MageArenaConfig.Binding();
		}
		if (c.spells.thunderbolt == null) {
			c.spells.thunderbolt = new MageArenaConfig.Thunderbolt();
		}
		if (c.spells.darkBlast == null) {
			c.spells.darkBlast = new MageArenaConfig.DarkBlast();
		}
		if (c.spells.wisp == null) {
			c.spells.wisp = new MageArenaConfig.Wisp();
		}
		if (c.spells.rock == null) {
			c.spells.rock = new MageArenaConfig.Rock();
		}
		if (c.items == null) {
			c.items = new MageArenaConfig.Items();
		}
		if (c.items.materials == null) {
			c.items.materials = new MageArenaConfig.Materials();
		}
		if (c.items.fruits == null) {
			c.items.fruits = new MageArenaConfig.Fruits();
		}
		if (c.items.soups == null) {
			c.items.soups = new MageArenaConfig.Soups();
		}
		if (c.items.tools == null) {
			c.items.tools = new MageArenaConfig.Tools();
		}
		if (c.items.compasses == null) {
			c.items.compasses = new MageArenaConfig.Compasses();
		}
		if (c.items.npcs == null) {
			c.items.npcs = new MageArenaConfig.Npcs();
		}
		if (c.armor == null) {
			c.armor = new MageArenaConfig.Armor();
		}
		if (c.relics == null) {
			c.relics = new MageArenaConfig.Relics();
		}
		if (c.mobs == null) {
			c.mobs = new MageArenaConfig.Mobs();
		}
		if (c.companions == null) {
			c.companions = new MageArenaConfig.Companions();
		}

		c.mana.cap = clampInt("mana.cap", c.mana.cap, 1, 200, warnings);
		c.mana.baseMax = clampInt("mana.baseMax", c.mana.baseMax, 1, c.mana.cap, warnings);
		c.mana.regenPerSecond = clampInt("mana.regenPerSecond", c.mana.regenPerSecond, 0, 100, warnings);

		MageArenaConfig.MagicMissile mm = c.spells.magicMissile;
		mm.manaCost = clampInt("spells.magicMissile.manaCost", mm.manaCost, 0, 200, warnings);
		mm.cooldownSeconds = clampDouble("spells.magicMissile.cooldownSeconds", mm.cooldownSeconds, 0.0, 600.0, warnings);
		mm.missilesLevel1 = clampInt("spells.magicMissile.missilesLevel1", mm.missilesLevel1, 1, 32, warnings);
		mm.missilesLevel2 = clampInt("spells.magicMissile.missilesLevel2", mm.missilesLevel2, 1, 32, warnings);
		mm.missilesLevel3 = clampInt("spells.magicMissile.missilesLevel3", mm.missilesLevel3, 1, 32, warnings);
		mm.missileDamage = clampDouble("spells.magicMissile.missileDamage", mm.missileDamage, 0.0, 40.0, warnings);
		mm.damageMultLevel2 = clampOverrideDouble("spells.magicMissile.damageMultLevel2", mm.damageMultLevel2, 0.0, 4.0, warnings);
		mm.damageMultLevel3 = clampOverrideDouble("spells.magicMissile.damageMultLevel3", mm.damageMultLevel3, 0.0, 4.0, warnings);
		mm.targetRange = clampDouble("spells.magicMissile.targetRange", mm.targetRange, 1.0, 64.0, warnings);
		mm.turnRate = clampDouble("spells.magicMissile.turnRate", mm.turnRate, 1.0, 180.0, warnings);
		mm.retargetInterval = clampInt("spells.magicMissile.retargetInterval", mm.retargetInterval, 1, 200, warnings);
		mm.speedBlocksPerTick = clampDouble("spells.magicMissile.speedBlocksPerTick", mm.speedBlocksPerTick, 0.05, 4.0, warnings);
		mm.lifetimeTicks = clampInt("spells.magicMissile.lifetimeTicks", mm.lifetimeTicks, 1, 1200, warnings);
		mm.maxActive = clampInt("spells.magicMissile.maxActive", mm.maxActive, 1, 1024, warnings);
		mm.spreadDegrees = clampDouble("spells.magicMissile.spreadDegrees", mm.spreadDegrees, 0.0, 90.0, warnings);
		mm.hitMargin = clampDouble("spells.magicMissile.hitMargin", mm.hitMargin, 0.0, 4.0, warnings);
		mm.splitDistance = clampDouble("spells.magicMissile.splitDistance", mm.splitDistance, 0.0, 64.0, warnings);
		mm.helixRadius = clampDouble("spells.magicMissile.helixRadius", mm.helixRadius, 0.0, 2.0, warnings);
		mm.helixSpinDegreesPerTick = clampDouble("spells.magicMissile.helixSpinDegreesPerTick", mm.helixSpinDegreesPerTick, 0.0, 360.0, warnings);

		MageArenaConfig.FireBall fb = c.spells.fireBall;
		fb.manaCost = clampInt("spells.fireBall.manaCost", fb.manaCost, 0, 200, warnings);
		fb.manaCostLevel3 = clampOverrideInt("spells.fireBall.manaCostLevel3", fb.manaCostLevel3, 0, 200, warnings);
		fb.cooldownSeconds = clampDouble("spells.fireBall.cooldownSeconds", fb.cooldownSeconds, 0.0, 600.0, warnings);
		fb.directDamage = clampDouble("spells.fireBall.directDamage", fb.directDamage, 0.0, 200.0, warnings);
		fb.burnSeconds = clampInt("spells.fireBall.burnSeconds", fb.burnSeconds, 0, 60, warnings);
		fb.speedBlocksPerTick = clampDouble("spells.fireBall.speedBlocksPerTick", fb.speedBlocksPerTick, 0.05, 4.0, warnings);
		fb.upwardBoost = clampDouble("spells.fireBall.upwardBoost", fb.upwardBoost, 0.0, 1.0, warnings);
		fb.gravityPerTick = clampDouble("spells.fireBall.gravityPerTick", fb.gravityPerTick, 0.0, 0.5, warnings);
		fb.lifetimeTicks = clampInt("spells.fireBall.lifetimeTicks", fb.lifetimeTicks, 1, 1200, warnings);
		fb.maxActive = clampInt("spells.fireBall.maxActive", fb.maxActive, 1, 512, warnings);
		fb.hitMargin = clampDouble("spells.fireBall.hitMargin", fb.hitMargin, 0.0, 4.0, warnings);
		fb.glassRadiusLevel1 = clampDouble("spells.fireBall.glassRadiusLevel1", fb.glassRadiusLevel1, 0.5, 12.0, warnings);
		fb.glassRadiusLevel2 = clampDouble("spells.fireBall.glassRadiusLevel2", fb.glassRadiusLevel2, fb.glassRadiusLevel1, 16.0, warnings);
		fb.glassRadiusLevel3 = clampDouble("spells.fireBall.glassRadiusLevel3", fb.glassRadiusLevel3, fb.glassRadiusLevel2, 20.0, warnings);
		fb.creeperPowerLevel1 = clampDouble("spells.fireBall.creeperPowerLevel1", fb.creeperPowerLevel1, 0.0, 16.0, warnings);
		fb.creeperPowerLevel2 = clampDouble("spells.fireBall.creeperPowerLevel2", fb.creeperPowerLevel2, 0.0, 16.0, warnings);
		fb.creeperPowerLevel3 = clampDouble("spells.fireBall.creeperPowerLevel3", fb.creeperPowerLevel3, 0.0, 16.0, warnings);
		fb.creeperPowerPerArcaneRank = clampDouble("spells.fireBall.creeperPowerPerArcaneRank", fb.creeperPowerPerArcaneRank, 0.0, 2.0, warnings);
		fb.creeperMaxArcaneRankBonus = clampDouble("spells.fireBall.creeperMaxArcaneRankBonus", fb.creeperMaxArcaneRankBonus, 0.0, 8.0, warnings);
		fb.chargedCreeperBonus = clampDouble("spells.fireBall.chargedCreeperBonus", fb.chargedCreeperBonus, 0.0, 8.0, warnings);
		fb.selfDamageReduction = clampDouble("spells.fireBall.selfDamageReduction", fb.selfDamageReduction, 0.0, 1.0, warnings);
		fb.bossDamageMultiplier = clampDouble("spells.fireBall.bossDamageMultiplier", fb.bossDamageMultiplier, 0.0, 1.0, warnings);
		fb.splashDamageMultiplier = clampDouble("spells.fireBall.splashDamageMultiplier", fb.splashDamageMultiplier, 0.0, 1.0, warnings);
		fb.level3SpeedBlocksPerTick = clampDouble("spells.fireBall.level3SpeedBlocksPerTick", fb.level3SpeedBlocksPerTick, 0.05, 2.0, warnings);
		fb.level3LockRange = clampDouble("spells.fireBall.level3LockRange", fb.level3LockRange, 1.0, 64.0, warnings);
		fb.level3TurnRateDegrees = clampDouble("spells.fireBall.level3TurnRateDegrees", fb.level3TurnRateDegrees, 0.0, 90.0, warnings);
		fb.level3CraterRadius = clampDouble("spells.fireBall.level3CraterRadius", fb.level3CraterRadius, 0.0, 8.0, warnings);

		MageArenaConfig.Freeze fr = c.spells.freeze;
		fr.manaCost = clampInt("spells.freeze.manaCost", fr.manaCost, 0, 200, warnings);
		fr.cooldownSeconds = clampDouble("spells.freeze.cooldownSeconds", fr.cooldownSeconds, 0.0, 600.0, warnings);
		fr.baseDamage = clampDouble("spells.freeze.baseDamage", fr.baseDamage, 0.0, 40.0, warnings);
		fr.rayRange = clampDouble("spells.freeze.rayRange", fr.rayRange, 2.0, 96.0, warnings);
		fr.durationLevel1 = clampDouble("spells.freeze.durationLevel1", fr.durationLevel1, 0.5, 30.0, warnings);
		fr.durationLevel2 = clampDouble("spells.freeze.durationLevel2", fr.durationLevel2, fr.durationLevel1, 30.0, warnings);
		fr.durationLevel3 = clampDouble("spells.freeze.durationLevel3", fr.durationLevel3, fr.durationLevel2, 45.0, warnings);
		fr.radiusLevel2 = clampDouble("spells.freeze.radiusLevel2", fr.radiusLevel2, 0.5, 16.0, warnings);
		fr.radiusLevel3 = clampDouble("spells.freeze.radiusLevel3", fr.radiusLevel3, fr.radiusLevel2, 24.0, warnings);
		fr.groundFrostExtraSeconds = clampDouble("spells.freeze.groundFrostExtraSeconds", fr.groundFrostExtraSeconds, 0.0, 30.0, warnings);
		fr.portalCloseRadius = clampDouble("spells.freeze.portalCloseRadius", fr.portalCloseRadius, 0.5, 12.0, warnings);

		MageArenaConfig.WormHole wh = c.spells.wormHole;
		wh.manaCost = clampInt("spells.wormHole.manaCost", wh.manaCost, 0, 200, warnings);
		wh.cooldownSeconds = clampDouble("spells.wormHole.cooldownSeconds", wh.cooldownSeconds, 0.0, 600.0, warnings);
		wh.durationLevel1 = clampDouble("spells.wormHole.durationLevel1", wh.durationLevel1, 5.0, 300.0, warnings);
		wh.durationLevel2 = clampDouble("spells.wormHole.durationLevel2", wh.durationLevel2, wh.durationLevel1, 300.0, warnings);
		wh.durationLevel3 = clampDouble("spells.wormHole.durationLevel3", wh.durationLevel3, wh.durationLevel2, 300.0, warnings);
		wh.rangeLevel1 = clampDouble("spells.wormHole.rangeLevel1", wh.rangeLevel1, 8.0, 512.0, warnings);
		wh.rangeLevel2 = clampDouble("spells.wormHole.rangeLevel2", wh.rangeLevel2, wh.rangeLevel1, 512.0, warnings);
		wh.rangeLevel3 = clampDouble("spells.wormHole.rangeLevel3", wh.rangeLevel3, wh.rangeLevel2, 512.0, warnings);
		wh.portalRadius = clampDouble("spells.wormHole.portalRadius", wh.portalRadius, 0.5, 4.0, warnings);
		wh.entityCooldownTicks = clampInt("spells.wormHole.entityCooldownTicks", wh.entityCooldownTicks, 5, 200, warnings);
		wh.allySpeedSeconds = clampDouble("spells.wormHole.allySpeedSeconds", wh.allySpeedSeconds, 0.0, 60.0, warnings);
		wh.allySpeedAmplifier = clampInt("spells.wormHole.allySpeedAmplifier", wh.allySpeedAmplifier, 0, 4, warnings);

		MageArenaConfig.StickyTongue st = c.spells.stickyTongue;
		st.manaCost = clampInt("spells.stickyTongue.manaCost", st.manaCost, 0, 200, warnings);
		st.cooldownSeconds = clampDouble("spells.stickyTongue.cooldownSeconds", st.cooldownSeconds, 0.0, 600.0, warnings);
		st.rangeLevel1 = clampDouble("spells.stickyTongue.rangeLevel1", st.rangeLevel1, 3.0, 64.0, warnings);
		st.rangeLevel2 = clampDouble("spells.stickyTongue.rangeLevel2", st.rangeLevel2, st.rangeLevel1, 64.0, warnings);
		st.rangeLevel3 = clampDouble("spells.stickyTongue.rangeLevel3", st.rangeLevel3, st.rangeLevel2, 64.0, warnings);
		st.hitMargin = clampDouble("spells.stickyTongue.hitMargin", st.hitMargin, 0.1, 3.0, warnings);
		st.pullSpeed = clampDouble("spells.stickyTongue.pullSpeed", st.pullSpeed, 0.2, 4.0, warnings);
		st.pullLift = clampDouble("spells.stickyTongue.pullLift", st.pullLift, 0.0, 1.5, warnings);
		st.grappleSpeed = clampDouble("spells.stickyTongue.grappleSpeed", st.grappleSpeed, 0.2, 4.0, warnings);
		st.grappleLift = clampDouble("spells.stickyTongue.grappleLift", st.grappleLift, 0.0, 1.5, warnings);
		st.itemPullRadius = clampDouble("spells.stickyTongue.itemPullRadius", st.itemPullRadius, 0.5, 8.0, warnings);
		st.level3HoldSeconds = clampDouble("spells.stickyTongue.level3HoldSeconds", st.level3HoldSeconds, 0.2, 4.0, warnings);
		st.level3ReelSpeed = clampDouble("spells.stickyTongue.level3ReelSpeed", st.level3ReelSpeed, 0.15, 3.0, warnings);
		st.level3PulseIntervalTicks = clampInt("spells.stickyTongue.level3PulseIntervalTicks", st.level3PulseIntervalTicks, 1, 10, warnings);

		MageArenaConfig.DragonsBreath db = c.spells.dragonsBreath;
		db.manaCost = clampInt("spells.dragonsBreath.manaCost", db.manaCost, 0, 200, warnings);
		db.cooldownSeconds = clampDouble("spells.dragonsBreath.cooldownSeconds", db.cooldownSeconds, 0.0, 600.0, warnings);
		db.totalDamage = clampDouble("spells.dragonsBreath.totalDamage", db.totalDamage, 0.0, 80.0, warnings);
		db.durationLevel1 = clampDouble("spells.dragonsBreath.durationLevel1", db.durationLevel1, 0.5, 15.0, warnings);
		db.durationLevel2 = clampDouble("spells.dragonsBreath.durationLevel2", db.durationLevel2, db.durationLevel1, 20.0, warnings);
		db.durationLevel3 = clampDouble("spells.dragonsBreath.durationLevel3", db.durationLevel3, db.durationLevel2, 25.0, warnings);
		db.rangeLevel1 = clampDouble("spells.dragonsBreath.rangeLevel1", db.rangeLevel1, 2.0, 24.0, warnings);
		db.rangeLevel2 = clampDouble("spells.dragonsBreath.rangeLevel2", db.rangeLevel2, db.rangeLevel1, 28.0, warnings);
		db.rangeLevel3 = clampDouble("spells.dragonsBreath.rangeLevel3", db.rangeLevel3, db.rangeLevel2, 32.0, warnings);
		db.coneHalfAngleLevel1 = clampDouble("spells.dragonsBreath.coneHalfAngleLevel1", db.coneHalfAngleLevel1, 5.0, 80.0, warnings);
		db.coneHalfAngleLevel2 = clampDouble("spells.dragonsBreath.coneHalfAngleLevel2", db.coneHalfAngleLevel2, db.coneHalfAngleLevel1, 85.0, warnings);
		db.coneHalfAngleLevel3 = clampDouble("spells.dragonsBreath.coneHalfAngleLevel3", db.coneHalfAngleLevel3, db.coneHalfAngleLevel2, 85.0, warnings);
		db.tickInterval = clampInt("spells.dragonsBreath.tickInterval", db.tickInterval, 1, 20, warnings);
		db.cloudDurationSeconds = clampDouble("spells.dragonsBreath.cloudDurationSeconds", db.cloudDurationSeconds, 0.5, 30.0, warnings);
		db.cloudRadiusLevel1 = clampDouble("spells.dragonsBreath.cloudRadiusLevel1", db.cloudRadiusLevel1, 0.5, 12.0, warnings);
		db.cloudRadiusLevel2 = clampDouble("spells.dragonsBreath.cloudRadiusLevel2", db.cloudRadiusLevel2, db.cloudRadiusLevel1, 14.0, warnings);
		db.cloudRadiusLevel3 = clampDouble("spells.dragonsBreath.cloudRadiusLevel3", db.cloudRadiusLevel3, db.cloudRadiusLevel2, 16.0, warnings);
		db.poolDamagePerSecond = clampDouble("spells.dragonsBreath.poolDamagePerSecond", db.poolDamagePerSecond, 0.0, 20.0, warnings);

		MageArenaConfig.PixieDust pd = c.spells.pixieDust;
		pd.manaCost = clampInt("spells.pixieDust.manaCost", pd.manaCost, 0, 200, warnings);
		pd.cooldownSeconds = clampDouble("spells.pixieDust.cooldownSeconds", pd.cooldownSeconds, 0.0, 600.0, warnings);
		pd.buffSecondsLevel1 = clampDouble("spells.pixieDust.buffSecondsLevel1", pd.buffSecondsLevel1, 1.0, 60.0, warnings);
		pd.buffSecondsLevel2 = clampDouble("spells.pixieDust.buffSecondsLevel2", pd.buffSecondsLevel2, pd.buffSecondsLevel1, 60.0, warnings);
		pd.buffSecondsLevel3 = clampDouble("spells.pixieDust.buffSecondsLevel3", pd.buffSecondsLevel3, pd.buffSecondsLevel2, 60.0, warnings);
		pd.blindRadius = clampDouble("spells.pixieDust.blindRadius", pd.blindRadius, 1.0, 24.0, warnings);
		pd.blindSeconds = clampDouble("spells.pixieDust.blindSeconds", pd.blindSeconds, 0.0, 15.0, warnings);
		pd.trailHealRadius = clampDouble("spells.pixieDust.trailHealRadius", pd.trailHealRadius, 0.5, 8.0, warnings);
		pd.trailHealAmount = clampDouble("spells.pixieDust.trailHealAmount", pd.trailHealAmount, 0.0, 10.0, warnings);
		pd.trailIntervalTicks = clampInt("spells.pixieDust.trailIntervalTicks", pd.trailIntervalTicks, 5, 100, warnings);
		pd.trailDurationSeconds = clampDouble("spells.pixieDust.trailDurationSeconds", pd.trailDurationSeconds, 1.0, 30.0, warnings);
		pd.mobilityDurationSeconds = clampDouble("spells.pixieDust.mobilityDurationSeconds", pd.mobilityDurationSeconds, 1.0, 30.0, warnings);
		pd.flightSpeedMultiplier = clampDouble("spells.pixieDust.flightSpeedMultiplier", pd.flightSpeedMultiplier, 0.1, 3.0, warnings);
		pd.groundSpeedMultiplier = clampDouble("spells.pixieDust.groundSpeedMultiplier", pd.groundSpeedMultiplier, 1.0, 6.0, warnings);
		pd.maxHoverSeconds = clampDouble("spells.pixieDust.maxHoverSeconds", pd.maxHoverSeconds, 0.5, 6.0, warnings);
		pd.hoverSeconds = clampDouble("spells.pixieDust.hoverSeconds", pd.hoverSeconds, 0.5, pd.maxHoverSeconds, warnings);
		pd.hoverUpwardSpeed = clampDouble("spells.pixieDust.hoverUpwardSpeed", pd.hoverUpwardSpeed, 0.0, 0.25, warnings);
		pd.hoverMaxHorizontalSpeed = clampDouble("spells.pixieDust.hoverMaxHorizontalSpeed", pd.hoverMaxHorizontalSpeed, 0.1, 0.9, warnings);
		pd.safeFallSeconds = clampDouble("spells.pixieDust.safeFallSeconds", pd.safeFallSeconds, 0.5, 20.0, warnings);

		MageArenaConfig.Polymorph pm = c.spells.polymorph;
		pm.manaCost = clampInt("spells.polymorph.manaCost", pm.manaCost, 0, 200, warnings);
		pm.cooldownSeconds = clampDouble("spells.polymorph.cooldownSeconds", pm.cooldownSeconds, 0.0, 600.0, warnings);
		pm.radiusLevel1 = clampDouble("spells.polymorph.radiusLevel1", pm.radiusLevel1, 1.0, 24.0, warnings);
		pm.radiusLevel2 = clampDouble("spells.polymorph.radiusLevel2", pm.radiusLevel2, pm.radiusLevel1, 32.0, warnings);
		pm.radiusLevel3 = clampDouble("spells.polymorph.radiusLevel3", pm.radiusLevel3, pm.radiusLevel2, 40.0, warnings);
		pm.durationLevel1 = clampDouble("spells.polymorph.durationLevel1", pm.durationLevel1, 1.0, 60.0, warnings);
		pm.durationLevel2 = clampDouble("spells.polymorph.durationLevel2", pm.durationLevel2, pm.durationLevel1, 60.0, warnings);
		pm.durationLevel3 = clampDouble("spells.polymorph.durationLevel3", pm.durationLevel3, pm.durationLevel2, 60.0, warnings);
		pm.level3BreakDelaySeconds = clampDouble("spells.polymorph.level3BreakDelaySeconds", pm.level3BreakDelaySeconds, 0.0, 10.0, warnings);

		MageArenaConfig.Thunderbolt tb = c.spells.thunderbolt;
		tb.manaCost = clampInt("spells.thunderbolt.manaCost", tb.manaCost, 0, 200, warnings);
		tb.cooldownSeconds = clampDouble("spells.thunderbolt.cooldownSeconds", tb.cooldownSeconds, 0.0, 600.0, warnings);
		tb.baseDamage = clampDouble("spells.thunderbolt.baseDamage", tb.baseDamage, 0.0, 100.0, warnings);
		tb.damageMultLevel2 = clampOverrideDouble("spells.thunderbolt.damageMultLevel2", tb.damageMultLevel2, 0.0, 4.0, warnings);
		tb.damageMultLevel3 = clampOverrideDouble("spells.thunderbolt.damageMultLevel3", tb.damageMultLevel3, 0.0, 4.0, warnings);
		tb.targetRange = clampDouble("spells.thunderbolt.targetRange", tb.targetRange, 4.0, 96.0, warnings);
		tb.strikeRadius = clampDouble("spells.thunderbolt.strikeRadius", tb.strikeRadius, 1.0, 10.0, warnings);
		tb.thawRadius = clampDouble("spells.thunderbolt.thawRadius", tb.thawRadius, 0.5, 16.0, warnings);
		tb.roofCheckHeight = clampInt("spells.thunderbolt.roofCheckHeight", tb.roofCheckHeight, 4, 256, warnings);
		tb.strikesLevel1 = clampInt("spells.thunderbolt.strikesLevel1", tb.strikesLevel1, 1, 8, warnings);
		tb.strikesLevel2 = clampInt("spells.thunderbolt.strikesLevel2", tb.strikesLevel2, tb.strikesLevel1, 10, warnings);
		tb.strikesLevel3 = clampInt("spells.thunderbolt.strikesLevel3", tb.strikesLevel3, tb.strikesLevel2, 12, warnings);
		tb.strikeSpreadRadius = clampDouble("spells.thunderbolt.strikeSpreadRadius", tb.strikeSpreadRadius, 0.0, 12.0, warnings);
		tb.strikeIntervalTicks = clampInt("spells.thunderbolt.strikeIntervalTicks", tb.strikeIntervalTicks, 1, 40, warnings);
		tb.fxDensity = clampDouble("spells.thunderbolt.fxDensity", tb.fxDensity, 0.2, 3.0, warnings);
		tb.level3FireRadius = clampDouble("spells.thunderbolt.level3FireRadius", tb.level3FireRadius, 0.0, 6.0, warnings);
		tb.level3MaxFires = clampInt("spells.thunderbolt.level3MaxFires", tb.level3MaxFires, 0, 32, warnings);

		MageArenaConfig.DarkBlast dbl = c.spells.darkBlast;
		dbl.manaCost = clampInt("spells.darkBlast.manaCost", dbl.manaCost, 0, 200, warnings);
		dbl.manaCostLevel2 = clampOverrideInt("spells.darkBlast.manaCostLevel2", dbl.manaCostLevel2, 0, 200, warnings);
		dbl.manaCostLevel3 = clampOverrideInt("spells.darkBlast.manaCostLevel3", dbl.manaCostLevel3, 0, 200, warnings);
		dbl.cooldownSeconds = clampDouble("spells.darkBlast.cooldownSeconds", dbl.cooldownSeconds, 0.0, 600.0, warnings);
		dbl.baseDamage = clampDouble("spells.darkBlast.baseDamage", dbl.baseDamage, 0.0, 120.0, warnings);
		dbl.range = clampDouble("spells.darkBlast.range", dbl.range, 4.0, 64.0, warnings);
		dbl.widthLevel1 = clampDouble("spells.darkBlast.widthLevel1", dbl.widthLevel1, 0.2, 4.0, warnings);
		dbl.widthLevel2 = clampDouble("spells.darkBlast.widthLevel2", dbl.widthLevel2, dbl.widthLevel1, 5.0, warnings);
		dbl.widthLevel3 = clampDouble("spells.darkBlast.widthLevel3", dbl.widthLevel3, dbl.widthLevel2, 6.0, warnings);
		dbl.knockbackHorizontal = clampDouble("spells.darkBlast.knockbackHorizontal", dbl.knockbackHorizontal, 0.0, 3.0, warnings);
		dbl.knockbackVertical = clampDouble("spells.darkBlast.knockbackVertical", dbl.knockbackVertical, 0.0, 1.5, warnings);
		dbl.maxBlocksModified = clampInt("spells.darkBlast.maxBlocksModified", dbl.maxBlocksModified, 0, 2000, warnings);
		dbl.maxBreakableHardness = clampDouble("spells.darkBlast.maxBreakableHardness", dbl.maxBreakableHardness, 0.0, 49.0, warnings);
		dbl.fxDensity = clampDouble("spells.darkBlast.fxDensity", dbl.fxDensity, 0.2, 3.0, warnings);

		MageArenaConfig.Wisp ws = c.spells.wisp;
		ws.manaCost = clampInt("spells.wisp.manaCost", ws.manaCost, 0, 200, warnings);
		ws.cooldownSeconds = clampDouble("spells.wisp.cooldownSeconds", ws.cooldownSeconds, 0.0, 600.0, warnings);
		ws.searchRadius = clampDouble("spells.wisp.searchRadius", ws.searchRadius, 4.0, 96.0, warnings);
		ws.speedBlocksPerTick = clampDouble("spells.wisp.speedBlocksPerTick", ws.speedBlocksPerTick, 0.05, 1.5, warnings);
		ws.lifetimeTicks = clampInt("spells.wisp.lifetimeTicks", ws.lifetimeTicks, 20, 1200, warnings);
		ws.retargetIntervalTicks = clampInt("spells.wisp.retargetIntervalTicks", ws.retargetIntervalTicks, 2, 100, warnings);
		ws.glowingSeconds = clampDouble("spells.wisp.glowingSeconds", ws.glowingSeconds, 1.0, 120.0, warnings);
		ws.wispsLevel1 = clampInt("spells.wisp.wispsLevel1", ws.wispsLevel1, 1, 6, warnings);
		ws.wispsLevel2 = clampInt("spells.wisp.wispsLevel2", ws.wispsLevel2, ws.wispsLevel1, 8, warnings);
		ws.wispsLevel3 = clampInt("spells.wisp.wispsLevel3", ws.wispsLevel3, ws.wispsLevel2, 12, warnings);
		ws.hitMargin = clampDouble("spells.wisp.hitMargin", ws.hitMargin, 0.2, 3.0, warnings);
		ws.maxActive = clampInt("spells.wisp.maxActive", ws.maxActive, 1, 256, warnings);
		ws.level3Radius = clampDouble("spells.wisp.level3Radius", ws.level3Radius, 4.0, 64.0, warnings);
		ws.level3MaxTargets = clampInt("spells.wisp.level3MaxTargets", ws.level3MaxTargets, 1, 128, warnings);

		MageArenaConfig.Rock rk = c.spells.rock;
		rk.manaCost = clampInt("spells.rock.manaCost", rk.manaCost, 0, 200, warnings);
		rk.cooldownSeconds = clampDouble("spells.rock.cooldownSeconds", rk.cooldownSeconds, 0.0, 600.0, warnings);
		rk.targetRange = clampDouble("spells.rock.targetRange", rk.targetRange, 3.0, 48.0, warnings);
		rk.width = clampInt("spells.rock.width", rk.width, 1, 7, warnings);
		rk.height = clampInt("spells.rock.height", rk.height, 2, 16, warnings);
		rk.durationSeconds = clampDouble("spells.rock.durationSeconds", rk.durationSeconds, 2.0, 120.0, warnings);
		rk.shatterSecondsPerHit = clampDouble("spells.rock.shatterSecondsPerHit", rk.shatterSecondsPerHit, 0.5, 60.0, warnings);
		rk.pillarsLevel1 = clampInt("spells.rock.pillarsLevel1", rk.pillarsLevel1, 1, 5, warnings);
		rk.pillarsLevel2 = clampInt("spells.rock.pillarsLevel2", rk.pillarsLevel2, rk.pillarsLevel1, 6, warnings);
		rk.pillarsLevel3 = clampInt("spells.rock.pillarsLevel3", rk.pillarsLevel3, rk.pillarsLevel2, 8, warnings);
		rk.pillarSpacing = clampDouble("spells.rock.pillarSpacing", rk.pillarSpacing, 2.0, 12.0, warnings);

		MageArenaConfig.DivineLight dl = c.spells.divineLight;
		dl.manaCost = clampInt("spells.divineLight.manaCost", dl.manaCost, 0, 200, warnings);
		dl.manaCostLevel2 = clampOverrideInt("spells.divineLight.manaCostLevel2", dl.manaCostLevel2, 0, 200, warnings);
		dl.manaCostLevel3 = clampOverrideInt("spells.divineLight.manaCostLevel3", dl.manaCostLevel3, 0, 200, warnings);
		dl.cooldownSeconds = clampDouble("spells.divineLight.cooldownSeconds", dl.cooldownSeconds, 0.0, 600.0, warnings);
		dl.healAmount = clampDouble("spells.divineLight.healAmount", dl.healAmount, 0.0, 100.0, warnings);
		dl.radiusLevel1 = clampDouble("spells.divineLight.radiusLevel1", dl.radiusLevel1, 1.0, 24.0, warnings);
		dl.radiusLevel2 = clampDouble("spells.divineLight.radiusLevel2", dl.radiusLevel2, dl.radiusLevel1, 28.0, warnings);
		dl.radiusLevel3 = clampDouble("spells.divineLight.radiusLevel3", dl.radiusLevel3, dl.radiusLevel2, 32.0, warnings);
		dl.casterBlindSeconds = clampDouble("spells.divineLight.casterBlindSeconds", dl.casterBlindSeconds, 0.0, 30.0, warnings);
		dl.undeadDamageMultiplier = clampDouble("spells.divineLight.undeadDamageMultiplier", dl.undeadDamageMultiplier, 0.0, 4.0, warnings);
		dl.targetRange = clampDouble("spells.divineLight.targetRange", dl.targetRange, 1.0, 64.0, warnings);
		dl.skyBeamHeight = clampDouble("spells.divineLight.skyBeamHeight", dl.skyBeamHeight, 4.0, 64.0, warnings);

		MageArenaConfig.Blink bl = c.spells.blink;
		bl.manaCost = clampInt("spells.blink.manaCost", bl.manaCost, 0, 200, warnings);
		bl.cooldownSeconds = clampDouble("spells.blink.cooldownSeconds", bl.cooldownSeconds, 0.0, 600.0, warnings);
		bl.distanceLevel1 = clampDouble("spells.blink.distanceLevel1", bl.distanceLevel1, 2.0, 48.0, warnings);
		bl.distanceLevel2 = clampDouble("spells.blink.distanceLevel2", bl.distanceLevel2, bl.distanceLevel1, 64.0, warnings);
		bl.distanceLevel3 = clampDouble("spells.blink.distanceLevel3", bl.distanceLevel3, 2.0, 64.0, warnings);
		bl.hopsLevel3 = clampInt("spells.blink.hopsLevel3", bl.hopsLevel3, 1, 4, warnings);
		bl.hopDelayTicks = clampInt("spells.blink.hopDelayTicks", bl.hopDelayTicks, 1, 40, warnings);
		bl.safeSearchVertical = clampInt("spells.blink.safeSearchVertical", bl.safeSearchVertical, 1, 12, warnings);
		bl.safeSearchHorizontal = clampInt("spells.blink.safeSearchHorizontal", bl.safeSearchHorizontal, 0, 3, warnings);
		bl.minTicksBetweenBlinks = clampInt("spells.blink.minTicksBetweenBlinks", bl.minTicksBetweenBlinks, 0, 40, warnings);

		MageArenaConfig.Doom dm = c.spells.doom;
		dm.manaCost = clampInt("spells.doom.manaCost", dm.manaCost, 0, 200, warnings);
		dm.manaCostLevel2 = clampOverrideInt("spells.doom.manaCostLevel2", dm.manaCostLevel2, 0, 200, warnings);
		dm.manaCostLevel3 = clampOverrideInt("spells.doom.manaCostLevel3", dm.manaCostLevel3, 0, 200, warnings);
		dm.cooldownSeconds = clampDouble("spells.doom.cooldownSeconds", dm.cooldownSeconds, 0.0, 600.0, warnings);
		dm.durationSeconds = clampDouble("spells.doom.durationSeconds", dm.durationSeconds, 1.0, 30.0, warnings);
		dm.radiusLevel1 = clampDouble("spells.doom.radiusLevel1", dm.radiusLevel1, 2.0, 24.0, warnings);
		dm.radiusLevel2 = clampDouble("spells.doom.radiusLevel2", dm.radiusLevel2, dm.radiusLevel1, 28.0, warnings);
		dm.radiusLevel3 = clampDouble("spells.doom.radiusLevel3", dm.radiusLevel3, dm.radiusLevel2, 32.0, warnings);
		dm.damagePerSecond = clampDouble("spells.doom.damagePerSecond", dm.damagePerSecond, 0.0, 40.0, warnings);
		dm.pullStrengthLevel1 = clampDouble("spells.doom.pullStrengthLevel1", dm.pullStrengthLevel1, 0.0, 1.5, warnings);
		dm.pullStrengthLevel2 = clampDouble("spells.doom.pullStrengthLevel2", dm.pullStrengthLevel2, dm.pullStrengthLevel1, 1.5, warnings);
		dm.pullStrengthLevel3 = clampDouble("spells.doom.pullStrengthLevel3", dm.pullStrengthLevel3, dm.pullStrengthLevel2, 1.5, warnings);
		dm.pulseIntervalTicks = clampInt("spells.doom.pulseIntervalTicks", dm.pulseIntervalTicks, 1, 20, warnings);
		dm.maxEntitiesPerPulse = clampInt("spells.doom.maxEntitiesPerPulse", dm.maxEntitiesPerPulse, 1, 128, warnings);
		dm.rockResistance = clampDouble("spells.doom.rockResistance", dm.rockResistance, 0.0, 1.0, warnings);
		dm.targetRange = clampDouble("spells.doom.targetRange", dm.targetRange, 2.0, 64.0, warnings);
		dm.minCooldownMultiplier = clampDouble("spells.doom.minCooldownMultiplier", dm.minCooldownMultiplier, 0.5, 1.0, warnings);
		dm.maxPullSpeedPerPulse = clampDouble("spells.doom.maxPullSpeedPerPulse", dm.maxPullSpeedPerPulse, 0.05, 1.5, warnings);
		dm.vfxIntensity = clampDouble("spells.doom.vfxIntensity", dm.vfxIntensity, 0.25, 2.0, warnings);
		dm.vfxPulseParticles = clampInt("spells.doom.vfxPulseParticles", dm.vfxPulseParticles, 24, 200, warnings);
		dm.maxPullTrailsPerPulse = clampInt("spells.doom.maxPullTrailsPerPulse", dm.maxPullTrailsPerPulse, 0, 24, warnings);

		MageArenaConfig.Bubble bb = c.spells.bubble;
		bb.manaCost = clampInt("spells.bubble.manaCost", bb.manaCost, 0, 200, warnings);
		bb.cooldownSeconds = clampDouble("spells.bubble.cooldownSeconds", bb.cooldownSeconds, 0.0, 600.0, warnings);
		bb.durationLevel1 = clampDouble("spells.bubble.durationLevel1", bb.durationLevel1, 1.0, 60.0, warnings);
		bb.durationLevel2 = clampDouble("spells.bubble.durationLevel2", bb.durationLevel2, bb.durationLevel1, 60.0, warnings);
		bb.durationLevel3 = clampDouble("spells.bubble.durationLevel3", bb.durationLevel3, bb.durationLevel2, 90.0, warnings);
		bb.absorbPoolLevel1 = clampDouble("spells.bubble.absorbPoolLevel1", bb.absorbPoolLevel1, 1.0, 200.0, warnings);
		bb.absorbPoolLevel2 = clampDouble("spells.bubble.absorbPoolLevel2", bb.absorbPoolLevel2, bb.absorbPoolLevel1, 250.0, warnings);
		bb.absorbPoolLevel3 = clampDouble("spells.bubble.absorbPoolLevel3", bb.absorbPoolLevel3, bb.absorbPoolLevel2, 300.0, warnings);
		bb.reflectRadius = clampDouble("spells.bubble.reflectRadius", bb.reflectRadius, 1.0, 6.0, warnings);
		bb.reflectCooldownTicks = clampInt("spells.bubble.reflectCooldownTicks", bb.reflectCooldownTicks, 2, 100, warnings);
		bb.maxReflectionsPerProjectile = clampInt("spells.bubble.maxReflectionsPerProjectile", bb.maxReflectionsPerProjectile, 1, 8, warnings);
		bb.reflectSpeedMultiplier = clampDouble("spells.bubble.reflectSpeedMultiplier", bb.reflectSpeedMultiplier, 0.5, 2.5, warnings);
		bb.visualScale = clampDouble("spells.bubble.visualScale", bb.visualScale, 0.4, 2.0, warnings);

		MageArenaConfig.Binding bn = c.binding;
		bn.initialPages = clampInt("binding.initialPages", bn.initialPages, 1, 64, warnings);
		bn.level2Pages = clampInt("binding.level2Pages", bn.level2Pages, 1, 64, warnings);
		bn.level2ManaDust = clampInt("binding.level2ManaDust", bn.level2ManaDust, 0, 256, warnings);
		bn.level3Pages = clampInt("binding.level3Pages", bn.level3Pages, 1, 64, warnings);
		bn.level3ManaDust = clampInt("binding.level3ManaDust", bn.level3ManaDust, 0, 256, warnings);
		bn.level3ArcaneCores = clampInt("binding.level3ArcaneCores", bn.level3ArcaneCores, 0, 16, warnings);

		c.combat.damageMultiplierCap = clampDouble("combat.damageMultiplierCap", c.combat.damageMultiplierCap, 1.0, 4.0, warnings);
		c.combat.explosionPowerCap = clampInt("combat.explosionPowerCap", c.combat.explosionPowerCap, 0, 16, warnings);
		c.combat.cooldownMultiplierFloor = clampDouble("combat.cooldownMultiplierFloor", c.combat.cooldownMultiplierFloor, 0.5, 1.0, warnings);

		MageArenaConfig.Fusion fu = c.fusion;
		if (fu == null) {
			fu = new MageArenaConfig.Fusion();
			c.fusion = fu;
		}
		fu.windowTicks = clampInt("fusion.windowTicks", fu.windowTicks, 1, 100, warnings);
		fu.distanceBlocks = clampDouble("fusion.distanceBlocks", fu.distanceBlocks, 0.5, 8.0, warnings);
		fu.maxEffectiveLevel = clampInt("fusion.maxEffectiveLevel", fu.maxEffectiveLevel, 4, 6, warnings);
		fu.damageLevel4 = clampDouble("fusion.damageLevel4", fu.damageLevel4, 1.0, 4.0, warnings);
		fu.damageLevel5 = clampDouble("fusion.damageLevel5", fu.damageLevel5, fu.damageLevel4, 4.0, warnings);
		fu.damageLevel6 = clampDouble("fusion.damageLevel6", fu.damageLevel6, fu.damageLevel5, 4.0, warnings);
		fu.areaLevel4 = clampDouble("fusion.areaLevel4", fu.areaLevel4, 1.0, 5.0, warnings);
		fu.areaLevel5 = clampDouble("fusion.areaLevel5", fu.areaLevel5, fu.areaLevel4, 5.0, warnings);
		fu.areaLevel6 = clampDouble("fusion.areaLevel6", fu.areaLevel6, fu.areaLevel5, 5.0, warnings);
		fu.explosionPowerLevel4 = clampInt("fusion.explosionPowerLevel4", fu.explosionPowerLevel4, 1, 16, warnings);
		fu.explosionPowerLevel5 = clampInt("fusion.explosionPowerLevel5", fu.explosionPowerLevel5, fu.explosionPowerLevel4, 16, warnings);
		fu.explosionPowerLevel6 = clampInt("fusion.explosionPowerLevel6", fu.explosionPowerLevel6, fu.explosionPowerLevel5, 16, warnings);
		fu.orbitAreaMultiplier = clampDouble("fusion.orbitAreaMultiplier", fu.orbitAreaMultiplier, 1.0, 3.0, warnings);
		fu.orbitHelixRadius = clampDouble("fusion.orbitHelixRadius", fu.orbitHelixRadius, 0.1, 2.5, warnings);
		fu.orbitSpinDegreesPerTick = clampDouble("fusion.orbitSpinDegreesPerTick", fu.orbitSpinDegreesPerTick, 0.0, 90.0, warnings);
		fu.orbitFxDurationTicks = clampInt("fusion.orbitFxDurationTicks", fu.orbitFxDurationTicks, 0, 200, warnings);
		fu.maxPendingCasts = clampInt("fusion.maxPendingCasts", fu.maxPendingCasts, 4, 256, warnings);
		fu.maxActiveOrbits = clampInt("fusion.maxActiveOrbits", fu.maxActiveOrbits, 4, 256, warnings);

		c.fx.particleBudgetLevel1 = clampInt("fx.particleBudgetLevel1", c.fx.particleBudgetLevel1, 0, 5000, warnings);
		c.fx.particleSize = clampDouble("fx.particleSize", c.fx.particleSize, 0.05, 4.0, warnings);
		c.fx.fireballScale = clampDouble("fx.fireballScale", c.fx.fireballScale, 0.2, 4.0, warnings);
		c.fx.fireballLevel3CoreScale = clampDouble("fx.fireballLevel3CoreScale", c.fx.fireballLevel3CoreScale, 0.4, 1.5, warnings);
		c.fx.projectileLightLevel = clampInt("fx.projectileLightLevel", c.fx.projectileLightLevel, 0, 15, warnings);
		c.fx.projectileLightCap = clampInt("fx.projectileLightCap", c.fx.projectileLightCap, 0, 512, warnings);
		c.fx.explosionShakeMaxDistance = clampDouble("fx.explosionShakeMaxDistance", c.fx.explosionShakeMaxDistance, 1.0, 128.0, warnings);
		c.fx.book.forward = clampDouble("fx.book.forward", c.fx.book.forward, 0.1, 2.5, warnings);
		c.fx.book.right = clampDouble("fx.book.right", c.fx.book.right, -1.5, 1.5, warnings);
		c.fx.book.down = clampDouble("fx.book.down", c.fx.book.down, -1.5, 1.5, warnings);
		c.fx.book.hoverHeight = clampDouble("fx.book.hoverHeight", c.fx.book.hoverHeight, -1.5, 1.5, warnings);
		c.fx.book.tiltDegrees = clampDouble("fx.book.tiltDegrees", c.fx.book.tiltDegrees, -180.0, 180.0, warnings);
		c.fx.book.bookRotY = clampDouble("fx.book.bookRotY", c.fx.book.bookRotY, -180.0, 180.0, warnings);
		c.fx.book.bookRotZ = clampDouble("fx.book.bookRotZ", c.fx.book.bookRotZ, -180.0, 180.0, warnings);
		c.fx.book.bobAmplitude = clampDouble("fx.book.bobAmplitude", c.fx.book.bobAmplitude, 0.0, 0.2, warnings);
		c.fx.book.bobPeriodSeconds = clampDouble("fx.book.bobPeriodSeconds", c.fx.book.bobPeriodSeconds, 0.1, 20.0, warnings);
		c.fx.book.scale = clampDouble("fx.book.scale", c.fx.book.scale, 0.05, 3.0, warnings);
		c.fx.book.swayFactor = clampDouble("fx.book.swayFactor", c.fx.book.swayFactor, 0.0, 5.0, warnings);
		c.fx.book.handScale = clampDouble("fx.book.handScale", c.fx.book.handScale, 0.05, 2.0, warnings);
		c.fx.book.handX = clampDouble("fx.book.handX", c.fx.book.handX, -1.5, 1.5, warnings);
		c.fx.book.handY = clampDouble("fx.book.handY", c.fx.book.handY, -1.5, 1.5, warnings);
		c.fx.book.handZ = clampDouble("fx.book.handZ", c.fx.book.handZ, -1.5, 1.5, warnings);
		c.fx.book.handHoldX = clampDouble("fx.book.handHoldX", c.fx.book.handHoldX, -1.5, 1.5, warnings);
		c.fx.book.handHoldY = clampDouble("fx.book.handHoldY", c.fx.book.handHoldY, -1.5, 1.5, warnings);
		c.fx.book.handHoldZ = clampDouble("fx.book.handHoldZ", c.fx.book.handHoldZ, -1.5, 1.5, warnings);
		c.fx.book.yawFollow = clampDouble("fx.book.yawFollow", c.fx.book.yawFollow, 0.0, 1.0, warnings);
		c.fx.book.pitchFollow = clampDouble("fx.book.pitchFollow", c.fx.book.pitchFollow, 0.0, 1.0, warnings);
		c.fx.book.handRotX = clampDouble("fx.book.handRotX", c.fx.book.handRotX, -180.0, 180.0, warnings);
		c.fx.book.handRotY = clampDouble("fx.book.handRotY", c.fx.book.handRotY, -180.0, 180.0, warnings);
		c.fx.book.handRotZ = clampDouble("fx.book.handRotZ", c.fx.book.handRotZ, -180.0, 180.0, warnings);
		c.fx.book.swaySmoothSeconds = clampDouble("fx.book.swaySmoothSeconds", c.fx.book.swaySmoothSeconds, 0.02, 0.6, warnings);
		c.fx.book.handSpinOn = clampDouble("fx.book.handSpinOn", c.fx.book.handSpinOn, 0.0, 1.0, warnings);
		c.fx.book.handSpinMode = clampDouble("fx.book.handSpinMode", c.fx.book.handSpinMode, 0.0, 1.0, warnings);
		c.fx.book.handSpinDegrees = clampDouble("fx.book.handSpinDegrees", c.fx.book.handSpinDegrees, 0.0, 180.0, warnings);
		c.fx.book.handSpinPeriodSeconds = clampDouble("fx.book.handSpinPeriodSeconds", c.fx.book.handSpinPeriodSeconds, 0.2, 30.0, warnings);
		c.fx.book.handSpinAxis = clampDouble("fx.book.handSpinAxis", c.fx.book.handSpinAxis, 0.0, 2.0, warnings);
		c.fx.book.handSpinEase = clampDouble("fx.book.handSpinEase", c.fx.book.handSpinEase, 0.0, 1.0, warnings);
		c.fx.book.swayMaxDegrees = clampDouble("fx.book.swayMaxDegrees", c.fx.book.swayMaxDegrees, 0.0, 45.0, warnings);
		c.fx.book.bookStayOpen = clampDouble("fx.book.bookStayOpen", c.fx.book.bookStayOpen, 0.0, 1.0, warnings);
		c.fx.book.bookIdleOpen = clampDouble("fx.book.bookIdleOpen", c.fx.book.bookIdleOpen, 0.0, 1.0, warnings);
		c.fx.book.bookCastOpen = clampDouble("fx.book.bookCastOpen", c.fx.book.bookCastOpen, 0.0, 1.0, warnings);
		c.fx.book.castSpeed = clampDouble("fx.book.castSpeed", c.fx.book.castSpeed, 0.2, 4.0, warnings);
		c.fx.book.castFlashSeconds = clampDouble("fx.book.castFlashSeconds", c.fx.book.castFlashSeconds, 0.02, 1.0, warnings);
		c.fx.book.castFlipSeconds = clampDouble("fx.book.castFlipSeconds", c.fx.book.castFlipSeconds, 0.05, 2.0, warnings);
		c.fx.book.castChargeSeconds = clampDouble("fx.book.castChargeSeconds", c.fx.book.castChargeSeconds, 0.02, 2.0, warnings);
		c.fx.book.castReleaseSeconds = clampDouble("fx.book.castReleaseSeconds", c.fx.book.castReleaseSeconds, 0.02, 1.0, warnings);
		c.fx.book.castRecoilSeconds = clampDouble("fx.book.castRecoilSeconds", c.fx.book.castRecoilSeconds, 0.02, 2.0, warnings);
		c.fx.book.castFizzleSeconds = clampDouble("fx.book.castFizzleSeconds", c.fx.book.castFizzleSeconds, 0.05, 2.0, warnings);
		c.fx.book.castFlipPages = clampDouble("fx.book.castFlipPages", c.fx.book.castFlipPages, 0.5, 20.0, warnings);
		c.fx.book.castSpinMultiplier = clampDouble("fx.book.castSpinMultiplier", c.fx.book.castSpinMultiplier, 1.0, 12.0, warnings);
		c.fx.book.castKickDegrees = clampDouble("fx.book.castKickDegrees", c.fx.book.castKickDegrees, 0.0, 15.0, warnings);
		c.fx.book.castRecoilDegrees = clampDouble("fx.book.castRecoilDegrees", c.fx.book.castRecoilDegrees, 0.0, 60.0, warnings);
		c.fx.book.castCooldownDim = clampDouble("fx.book.castCooldownDim", c.fx.book.castCooldownDim, 0.0, 1.0, warnings);
		c.fx.book.castGlowBlend = clampDouble("fx.book.castGlowBlend", c.fx.book.castGlowBlend, 0.0, 1.0, warnings);
		c.fx.book.tpX = clampDouble("fx.book.tpX", c.fx.book.tpX, -2.0, 2.0, warnings);
		c.fx.book.tpY = clampDouble("fx.book.tpY", c.fx.book.tpY, -2.0, 2.0, warnings);
		c.fx.book.tpZ = clampDouble("fx.book.tpZ", c.fx.book.tpZ, -2.0, 2.0, warnings);
		c.fx.book.tpRotX = clampDouble("fx.book.tpRotX", c.fx.book.tpRotX, -180.0, 180.0, warnings);
		c.fx.book.tpRotY = clampDouble("fx.book.tpRotY", c.fx.book.tpRotY, -180.0, 180.0, warnings);
		c.fx.book.tpRotZ = clampDouble("fx.book.tpRotZ", c.fx.book.tpRotZ, -180.0, 180.0, warnings);
		c.fx.book.tpScale = clampDouble("fx.book.tpScale", c.fx.book.tpScale, 0.05, 3.0, warnings);
		c.fx.book.tpBobMultiplier = clampDouble("fx.book.tpBobMultiplier", c.fx.book.tpBobMultiplier, 0.0, 5.0, warnings);
		c.fx.particleBudgetLevel3 = clampInt("fx.particleBudgetLevel3", c.fx.particleBudgetLevel3, c.fx.particleBudgetLevel1, 5000, warnings);
		c.fx.tempBlockCapPerCast = clampInt("fx.tempBlockCapPerCast", c.fx.tempBlockCapPerCast, 0, 4096, warnings);

		c.chat.throttleMillis = clampInt("chat.throttleMillis", c.chat.throttleMillis, 0, 10_000, warnings);
		c.voice.holeWindowSeconds = clampInt("voice.holeWindowSeconds", c.voice.holeWindowSeconds, 1, 30, warnings);
		c.voice.debounceMillis = clampInt("voice.debounceMillis", c.voice.debounceMillis, 0, 10_000, warnings);
		c.voice.vadThreshold = clampDouble("voice.vadThreshold", c.voice.vadThreshold, 0.01, 0.99, warnings);
		c.voice.vadHangoverMillis = clampInt("voice.vadHangoverMillis", c.voice.vadHangoverMillis, 0, 5_000, warnings);
		c.voice.vadPreRollMillis = clampInt("voice.vadPreRollMillis", c.voice.vadPreRollMillis, 0, 2_000, warnings);
		c.voice.serverMinIntervalMillis = clampInt("voice.serverMinIntervalMillis", c.voice.serverMinIntervalMillis, 0, 5_000, warnings);
		c.voice.inputGain = clampDouble("voice.inputGain", c.voice.inputGain, 0.25, 4.0, warnings);
		c.voice.maxAutoGain = clampDouble("voice.maxAutoGain", c.voice.maxAutoGain, 1.0, 8.0, warnings);
		c.voice.noiseFloorRms = clampDouble("voice.noiseFloorRms", c.voice.noiseFloorRms, 0.001, 0.15, warnings);
		c.voice.normalizeTargetPeak = clampDouble("voice.normalizeTargetPeak", c.voice.normalizeTargetPeak, 0.2, 0.95, warnings);
		c.voice.normalizeTargetRms = clampDouble("voice.normalizeTargetRms", c.voice.normalizeTargetRms, 0.04, 0.40, warnings);

		for (String spellId : List.copyOf(c.voice.spells.keySet())) {
			MageArenaConfig.SpellKeyword k = c.voice.spells.get(spellId);
			if (k == null) {
				warnings.add("voice.spells." + spellId + " is empty; entry removed");
				c.voice.spells.remove(spellId);
				continue;
			}
			if (k.phrase == null || k.phrase.isBlank()) {
				warnings.add("voice.spells." + spellId + " has no phrase; keyword disabled");
				k.enabled = false;
				continue;
			}
			k.boost = clampDouble("voice.spells." + spellId + ".boost", k.boost, 0.0, 10.0, warnings);
			k.threshold = clampDouble("voice.spells." + spellId + ".threshold", k.threshold, 0.0, 1.0, warnings);
		}

		MageArenaConfig.World w = c.world;
		w.flagFirstMinDistance = clampDouble("world.flagFirstMinDistance", w.flagFirstMinDistance, 100.0, 20_000.0, warnings);
		w.flagFirstMaxDistance = clampDouble("world.flagFirstMaxDistance", w.flagFirstMaxDistance, w.flagFirstMinDistance, 25_000.0, warnings);
		w.flagSpacing = clampDouble("world.flagSpacing", w.flagSpacing, 200.0, 20_000.0, warnings);
		w.flagSpacingVariance = clampDouble("world.flagSpacingVariance", w.flagSpacingVariance, 0.0, 2_000.0, warnings);
		w.netherFlagCount = clampInt("world.netherFlagCount", w.netherFlagCount, 1, 2, warnings);
		w.netherFlagMinDistance = clampDouble("world.netherFlagMinDistance", w.netherFlagMinDistance, 100.0, 10_000.0, warnings);
		w.netherFlagMaxDistance = clampDouble("world.netherFlagMaxDistance", w.netherFlagMaxDistance, w.netherFlagMinDistance, 12_000.0, warnings);
		w.biomeSearchRadius = clampInt("world.biomeSearchRadius", w.biomeSearchRadius, 64, 8_192, warnings);
		w.biomeSearchStep = clampInt("world.biomeSearchStep", w.biomeSearchStep, 8, 256, warnings);
		w.dungeonResetMinutes = clampInt("world.dungeonResetMinutes", w.dungeonResetMinutes, 1, 240, warnings);
		w.maxBlocksPerPlacementTick = clampInt("world.maxBlocksPerPlacementTick", w.maxBlocksPerPlacementTick, 16, 4_096, warnings);
		w.placementTimeBudgetMillis = clampInt("world.placementTimeBudgetMillis", w.placementTimeBudgetMillis, 1, 50, warnings);
		w.naturalPlanMaxOperationsPerTick = clampInt("world.naturalPlanMaxOperationsPerTick", w.naturalPlanMaxOperationsPerTick, 16, 4_096, warnings);
		w.naturalPlanTimeBudgetMillis = clampInt("world.naturalPlanTimeBudgetMillis", w.naturalPlanTimeBudgetMillis, 1, 50, warnings);
		w.flagRiseTicks = clampInt("world.flagRiseTicks", w.flagRiseTicks, 10, 400, warnings);
		w.dungeonDetectRadius = clampDouble("world.dungeonDetectRadius", w.dungeonDetectRadius, 8.0, 128.0, warnings);
		w.bossDefaultHpMultiplier = clampDouble("world.bossDefaultHpMultiplier", w.bossDefaultHpMultiplier, 0.25, 4.0, warnings);

		MageArenaConfig.HollowTitanOak oak = w.hollowTitanOak;
		oak.detectRadius = clampInt("world.hollowTitanOak.detectRadius", oak.detectRadius, 48, 160, warnings);
		oak.nestMaxActiveMobs = clampInt("world.hollowTitanOak.nestMaxActiveMobs", oak.nestMaxActiveMobs, 0, 24, warnings);
		oak.nestSpawnCooldownTicks = clampInt("world.hollowTitanOak.nestSpawnCooldownTicks", oak.nestSpawnCooldownTicks, 40, 1200, warnings);
		oak.nestTriggerRange = clampDouble("world.hollowTitanOak.nestTriggerRange", oak.nestTriggerRange, 4.0, 32.0, warnings);
		oak.ambientSoundIntervalTicks = clampInt("world.hollowTitanOak.ambientSoundIntervalTicks", oak.ambientSoundIntervalTicks, 40, 1200, warnings);
		oak.ambientParticleCap = clampInt("world.hollowTitanOak.ambientParticleCap", oak.ambientParticleCap, 0, 40, warnings);
		oak.hiddenChestLogs = clampInt("world.hollowTitanOak.hiddenChestLogs", oak.hiddenChestLogs, 0, 32, warnings);
		oak.chestBonusLogs = clampInt("world.hollowTitanOak.chestBonusLogs", oak.chestBonusLogs, 0, 32, warnings);

		MageArenaConfig.Materials mat = c.items.materials;
		mat.magicOreMinDust = clampInt("items.materials.magicOreMinDust", mat.magicOreMinDust, 1, 8, warnings);
		mat.magicOreMaxDust = clampInt("items.materials.magicOreMaxDust", mat.magicOreMaxDust, mat.magicOreMinDust, 16, warnings);
		mat.dungeonChestManaDust = clampInt("items.materials.dungeonChestManaDust", mat.dungeonChestManaDust, 0, 64, warnings);
		mat.frogToadDropChance = clampDouble("items.materials.frogToadDropChance", mat.frogToadDropChance, 0.0, 1.0, warnings);
		mat.magicOreVeinSize = clampInt("items.materials.magicOreVeinSize", mat.magicOreVeinSize, 1, 16, warnings);
		mat.magicOreVeinsPerChunk = clampInt("items.materials.magicOreVeinsPerChunk", mat.magicOreVeinsPerChunk, 0, 16, warnings);
		mat.magicOreBiomeBonusVeins = clampInt("items.materials.magicOreBiomeBonusVeins", mat.magicOreBiomeBonusVeins, 0, 16, warnings);
		mat.magicOreMinY = clampInt("items.materials.magicOreMinY", mat.magicOreMinY, -64, 64, warnings);
		mat.magicOreMaxY = clampInt("items.materials.magicOreMaxY", mat.magicOreMaxY, mat.magicOreMinY + 1, 128, warnings);

		MageArenaConfig.Compasses compasses = c.items.compasses;
		compasses.flagCompassChestChance = clampDouble("items.compasses.flagCompassChestChance",
				compasses.flagCompassChestChance, 0.0, 1.0, warnings);
		compasses.netherFlagCompassChestChance = clampDouble("items.compasses.netherFlagCompassChestChance",
				compasses.netherFlagCompassChestChance, 0.0, 1.0, warnings);

		MageArenaConfig.Npcs npc = c.items.npcs;
		npc.manaDustEmeralds = clampInt("items.npcs.manaDustEmeralds", npc.manaDustEmeralds, 1, 64, warnings);
		npc.manaDustDailyStock = clampInt("items.npcs.manaDustDailyStock", npc.manaDustDailyStock, 1, 64, warnings);
		npc.bookEmeralds = clampInt("items.npcs.bookEmeralds", npc.bookEmeralds, 1, 64, warnings);
		npc.paperEmeralds = clampInt("items.npcs.paperEmeralds", npc.paperEmeralds, 1, 64, warnings);
		npc.emptySoupBowlEmeralds = clampInt("items.npcs.emptySoupBowlEmeralds", npc.emptySoupBowlEmeralds, 1, 64, warnings);
		npc.logSoupEmeralds = clampInt("items.npcs.logSoupEmeralds", npc.logSoupEmeralds, 1, 64, warnings);
		npc.rockSoupEmeralds = clampInt("items.npcs.rockSoupEmeralds", npc.rockSoupEmeralds, 1, 64, warnings);
		npc.crystalSoupEmeralds = clampInt("items.npcs.crystalSoupEmeralds", npc.crystalSoupEmeralds, 1, 64, warnings);
		npc.mushroomSoupEmeralds = clampInt("items.npcs.mushroomSoupEmeralds", npc.mushroomSoupEmeralds, 1, 64, warnings);
		npc.frogSoupEmeralds = clampInt("items.npcs.frogSoupEmeralds", npc.frogSoupEmeralds, 1, 64, warnings);
		npc.flagCompassEmeralds = clampInt("items.npcs.flagCompassEmeralds", npc.flagCompassEmeralds, 1, 256, warnings);
		npc.gnomeCooldownSeconds = clampInt("items.npcs.gnomeCooldownSeconds", npc.gnomeCooldownSeconds, 1, 600, warnings);
		npc.gnomePityTrades = clampInt("items.npcs.gnomePityTrades", npc.gnomePityTrades, 2, 64, warnings);
		npc.gnomePageChance = clampDouble("items.npcs.gnomePageChance", npc.gnomePageChance, 0.0, 1.0, warnings);
		npc.gnomeNaturalSpawnWeight = clampInt("items.npcs.gnomeNaturalSpawnWeight", npc.gnomeNaturalSpawnWeight, 0, 1_000, warnings);
		npc.gnomeNaturalSpawnMinGroup = clampInt("items.npcs.gnomeNaturalSpawnMinGroup", npc.gnomeNaturalSpawnMinGroup, 1, 8, warnings);
		npc.gnomeNaturalSpawnMaxGroup = clampInt("items.npcs.gnomeNaturalSpawnMaxGroup", npc.gnomeNaturalSpawnMaxGroup, npc.gnomeNaturalSpawnMinGroup, 8, warnings);
		npc.gnomeNaturalSpawnAttemptsPerChunk = clampInt("items.npcs.gnomeNaturalSpawnAttemptsPerChunk", npc.gnomeNaturalSpawnAttemptsPerChunk, 0, 8, warnings);

		MageArenaConfig.Fruits frt = c.items.fruits;
		frt.costLevel2 = clampInt("items.fruits.costLevel2", frt.costLevel2, 1, 32, warnings);
		frt.costLevel3 = clampInt("items.fruits.costLevel3", frt.costLevel3, frt.costLevel2, 64, warnings);
		frt.cropGrowthChance = clampDouble("items.fruits.cropGrowthChance", frt.cropGrowthChance, 0.005, 0.5, warnings);
		frt.manaDustGrowthSteps = clampInt("items.fruits.manaDustGrowthSteps", frt.manaDustGrowthSteps, 1, 3, warnings);
		frt.manaDustPerFertilize = clampInt("items.fruits.manaDustPerFertilize", frt.manaDustPerFertilize, 1, 8, warnings);
		frt.eatCooldownTicks = clampInt("items.fruits.eatCooldownTicks", frt.eatCooldownTicks, 0, 60, warnings);
		frt.eatConsumeSeconds = (float) clampDouble("items.fruits.eatConsumeSeconds", frt.eatConsumeSeconds, 0.2, 5.0, warnings);

		MageArenaConfig.Soups sp = c.items.soups;
		sp.durationSeconds = clampInt("items.soups.durationSeconds", sp.durationSeconds, 600, 900, warnings);
		sp.maxStacks = clampInt("items.soups.maxStacks", sp.maxStacks, 1, 3, warnings);
		sp.logSoupHealthPerStack = clampDouble("items.soups.logSoupHealthPerStack", sp.logSoupHealthPerStack, 1.0, 10.0, warnings);
		sp.rockSoupDamageBonusPerStack = clampDouble("items.soups.rockSoupDamageBonusPerStack", sp.rockSoupDamageBonusPerStack, 0.0, 0.5, warnings);
		sp.crystalSoupRegenBonusPerStack = clampDouble("items.soups.crystalSoupRegenBonusPerStack", sp.crystalSoupRegenBonusPerStack, 0.0, 1.0, warnings);
		sp.crystalSoupSpeedAmplifier = clampInt("items.soups.crystalSoupSpeedAmplifier", sp.crystalSoupSpeedAmplifier, 0, 2, warnings);
		sp.mushroomSoupJumpAmplifier = clampInt("items.soups.mushroomSoupJumpAmplifier", sp.mushroomSoupJumpAmplifier, 0, 3, warnings);
		sp.frogSoupRange = clampDouble("items.soups.frogSoupRange", sp.frogSoupRange, 2.0, 16.0, warnings);
		sp.frogSoupCooldownSeconds = clampDouble("items.soups.frogSoupCooldownSeconds", sp.frogSoupCooldownSeconds, 1.0, 120.0, warnings);

		MageArenaConfig.Tools tl = c.items.tools;
		tl.excaliburAttackDamage = clampDouble("items.tools.excaliburAttackDamage", tl.excaliburAttackDamage, 1.0, 6.5, warnings);
		tl.excaliburDurability = clampInt("items.tools.excaliburDurability", tl.excaliburDurability, 100, 1500, warnings);
		tl.excaliburUndeadBonus = clampDouble("items.tools.excaliburUndeadBonus", tl.excaliburUndeadBonus, 0.0, 5.0, warnings);
		tl.walkingStickDurability = clampInt("items.tools.walkingStickDurability", tl.walkingStickDurability, 32, 1000, warnings);
		tl.walkingStickSpeedBonus = clampDouble("items.tools.walkingStickSpeedBonus", tl.walkingStickSpeedBonus, 0.0, 0.3, warnings);
		tl.walkingStickAttackDamage = clampDouble("items.tools.walkingStickAttackDamage", tl.walkingStickAttackDamage, 1.0, 6.0, warnings);
		tl.fungalStickDurability = clampInt("items.tools.fungalStickDurability", tl.fungalStickDurability, 32, 1000, warnings);
		tl.fungalStickSpeedBonus = clampDouble("items.tools.fungalStickSpeedBonus", tl.fungalStickSpeedBonus, 0.0, 0.35, warnings);
		tl.fungalStickAttackDamage = clampDouble("items.tools.fungalStickAttackDamage", tl.fungalStickAttackDamage, 1.0, 6.0, warnings);
		tl.fungalStickSlowTicks = clampInt("items.tools.fungalStickSlowTicks", tl.fungalStickSlowTicks, 0, 200, warnings);
		tl.boingerDurability = clampInt("items.tools.boingerDurability", tl.boingerDurability, 32, 800, warnings);
		tl.boingerKnockback = clampDouble("items.tools.boingerKnockback", tl.boingerKnockback, 0.2, 3.0, warnings);
		tl.boingerUpwardBoost = clampDouble("items.tools.boingerUpwardBoost", tl.boingerUpwardBoost, 0.0, 1.2, warnings);
		tl.boingerCooldownSeconds = clampDouble("items.tools.boingerCooldownSeconds", tl.boingerCooldownSeconds, 0.2, 30.0, warnings);
		tl.rayOfShrinkDurability = clampInt("items.tools.rayOfShrinkDurability", tl.rayOfShrinkDurability, 16, 600, warnings);
		tl.rayOfShrinkRange = clampDouble("items.tools.rayOfShrinkRange", tl.rayOfShrinkRange, 3.0, 24.0, warnings);
		tl.rayOfShrinkScale = clampDouble("items.tools.rayOfShrinkScale", tl.rayOfShrinkScale, 0.25, 0.9, warnings);
		tl.rayOfShrinkDurationSeconds = clampInt("items.tools.rayOfShrinkDurationSeconds", tl.rayOfShrinkDurationSeconds, 1, 60, warnings);
		tl.rayOfShrinkCooldownSeconds = clampDouble("items.tools.rayOfShrinkCooldownSeconds", tl.rayOfShrinkCooldownSeconds, 0.5, 60.0, warnings);
		tl.levitatorDurability = clampInt("items.tools.levitatorDurability", tl.levitatorDurability, 16, 600, warnings);
		tl.levitatorRange = clampDouble("items.tools.levitatorRange", tl.levitatorRange, 3.0, 24.0, warnings);
		tl.levitatorDurationSeconds = clampInt("items.tools.levitatorDurationSeconds", tl.levitatorDurationSeconds, 1, 15, warnings);
		tl.levitatorAmplifier = clampInt("items.tools.levitatorAmplifier", tl.levitatorAmplifier, 0, 2, warnings);
		tl.levitatorCooldownSeconds = clampDouble("items.tools.levitatorCooldownSeconds", tl.levitatorCooldownSeconds, 0.5, 60.0, warnings);
		tl.throwingStoneRange = clampDouble("items.tools.throwingStoneRange", tl.throwingStoneRange, 4.0, 32.0, warnings);
		tl.throwingStoneSpeed = clampDouble("items.tools.throwingStoneSpeed", tl.throwingStoneSpeed, 0.4, 3.0, warnings);
		tl.throwingStoneInterceptRadius = clampDouble("items.tools.throwingStoneInterceptRadius", tl.throwingStoneInterceptRadius, 0.5, 4.0, warnings);
		tl.throwingStoneDamage = clampDouble("items.tools.throwingStoneDamage", tl.throwingStoneDamage, 0.0, 6.0, warnings);
		tl.throwingStoneLifetimeTicks = clampInt("items.tools.throwingStoneLifetimeTicks", tl.throwingStoneLifetimeTicks, 10, 120, warnings);
		tl.throwingStoneCooldownSeconds = clampDouble("items.tools.throwingStoneCooldownSeconds", tl.throwingStoneCooldownSeconds, 0.2, 15.0, warnings);
		tl.brambleSpikesDurationSeconds = clampInt("items.tools.brambleSpikesDurationSeconds", tl.brambleSpikesDurationSeconds, 10, 300, warnings);
		tl.brambleSpikesRadius = clampDouble("items.tools.brambleSpikesRadius", tl.brambleSpikesRadius, 0.75, 5.0, warnings);
		tl.brambleSpikesDamage = clampDouble("items.tools.brambleSpikesDamage", tl.brambleSpikesDamage, 0.5, 6.0, warnings);
		tl.brambleSpikesDamageIntervalTicks = clampInt("items.tools.brambleSpikesDamageIntervalTicks", tl.brambleSpikesDamageIntervalTicks, 5, 100, warnings);
		tl.brambleSpikesSlowTicks = clampInt("items.tools.brambleSpikesSlowTicks", tl.brambleSpikesSlowTicks, 0, 120, warnings);
		tl.maxActiveBrambles = clampInt("items.tools.maxActiveBrambles", tl.maxActiveBrambles, 1, 128, warnings);
		tl.sporeFrogRadius = clampDouble("items.tools.sporeFrogRadius", tl.sporeFrogRadius, 1.5, 10.0, warnings);
		tl.sporeFrogDurationSeconds = clampInt("items.tools.sporeFrogDurationSeconds", tl.sporeFrogDurationSeconds, 1, 20, warnings);
		tl.sporeFrogBlindSeconds = clampInt("items.tools.sporeFrogBlindSeconds", tl.sporeFrogBlindSeconds, 0, 15, warnings);
		tl.sporeFrogNauseaSeconds = clampInt("items.tools.sporeFrogNauseaSeconds", tl.sporeFrogNauseaSeconds, 0, 15, warnings);
		tl.sporeFrogParticleBudget = clampInt("items.tools.sporeFrogParticleBudget", tl.sporeFrogParticleBudget, 8, 120, warnings);
		tl.frogBalloonDurability = clampInt("items.tools.frogBalloonDurability", tl.frogBalloonDurability, 16, 500, warnings);
		tl.frogBalloonUpwardVelocity = clampDouble("items.tools.frogBalloonUpwardVelocity", tl.frogBalloonUpwardVelocity, 0.2, 1.1, warnings);
		tl.frogBalloonSlowFallSeconds = clampInt("items.tools.frogBalloonSlowFallSeconds", tl.frogBalloonSlowFallSeconds, 1, 30, warnings);
		tl.frogBalloonCooldownSeconds = clampDouble("items.tools.frogBalloonCooldownSeconds", tl.frogBalloonCooldownSeconds, 1.0, 60.0, warnings);

		MageArenaConfig.Armor ar = c.armor;
		ar.manaPerRank = clampInt("armor.manaPerRank", ar.manaPerRank, 0, 20, warnings);
		ar.maxManaBonus = clampInt("armor.maxManaBonus", ar.maxManaBonus, 0, c.mana.cap, warnings);
		ar.damageBonusPerRank = clampDouble("armor.damageBonusPerRank", ar.damageBonusPerRank, 0.0, 0.25, warnings);
		ar.maxDamageBonus = clampDouble("armor.maxDamageBonus", ar.maxDamageBonus, 0.0, 2.0, warnings);
		ar.areaBonusPerRank = clampDouble("armor.areaBonusPerRank", ar.areaBonusPerRank, 0.0, 0.20, warnings);
		ar.maxAreaBonus = clampDouble("armor.maxAreaBonus", ar.maxAreaBonus, 0.0, 1.5, warnings);
		ar.auraIntervalTicks = clampInt("armor.auraIntervalTicks", ar.auraIntervalTicks, 4, 100, warnings);
		ar.arcaneCoreMagicOre = clampInt("armor.arcaneCoreMagicOre", ar.arcaneCoreMagicOre, 1, 64, warnings);
		ar.arcaneCoreManaDust = clampInt("armor.arcaneCoreManaDust", ar.arcaneCoreManaDust, 1, 64, warnings);
		ar.arcaneCoreDiamonds = clampInt("armor.arcaneCoreDiamonds", ar.arcaneCoreDiamonds, 0, 16, warnings);

		MageArenaConfig.Relics rl = c.relics;
		rl.heartwoodRegenBonus = clampDouble("relics.heartwoodRegenBonus", rl.heartwoodRegenBonus, 0.0, 1.0, warnings);
		rl.tongueStoneCooldownReduction = clampDouble("relics.tongueStoneCooldownReduction", rl.tongueStoneCooldownReduction, 0.0, 0.5, warnings);
		rl.tongueStoneSwimSpeedBonus = clampDouble("relics.tongueStoneSwimSpeedBonus", rl.tongueStoneSwimSpeedBonus, 0.0, 1.0, warnings);
		rl.prismCoreRicochetCount = clampInt("relics.prismCoreRicochetCount", rl.prismCoreRicochetCount, 0, 1, warnings);
		rl.prismCoreRicochetRange = clampDouble("relics.prismCoreRicochetRange", rl.prismCoreRicochetRange, 2.0, 32.0, warnings);
		rl.emberHeartFireBallBonus = clampDouble("relics.emberHeartFireBallBonus", rl.emberHeartFireBallBonus, 0.0, 1.0, warnings);
		rl.emberHeartImmunitySeconds = clampDouble("relics.emberHeartImmunitySeconds", rl.emberHeartImmunitySeconds, 1.0, 30.0, warnings);
		rl.emberHeartCooldownSeconds = clampDouble("relics.emberHeartCooldownSeconds", rl.emberHeartCooldownSeconds, 5.0, 600.0, warnings);
		rl.phylacteryCooldownSeconds = clampDouble("relics.phylacteryCooldownSeconds", rl.phylacteryCooldownSeconds, 60.0, 7200.0, warnings);
		rl.sporecapCooldownSeconds = clampDouble("relics.sporecapCooldownSeconds", rl.sporecapCooldownSeconds, 5.0, 600.0, warnings);
		rl.sporecapBlindSeconds = clampDouble("relics.sporecapBlindSeconds", rl.sporecapBlindSeconds, 0.5, 15.0, warnings);
		rl.sporecapRadius = clampDouble("relics.sporecapRadius", rl.sporecapRadius, 1.5, 12.0, warnings);
		rl.stormFeatherBlinkCooldownReduction = clampDouble("relics.stormFeatherBlinkCooldownReduction", rl.stormFeatherBlinkCooldownReduction, 0.0, 0.5, warnings);
		rl.ghastHeartSecondPower = clampDouble("relics.ghastHeartSecondPower", rl.ghastHeartSecondPower, 0.1, 1.0, warnings);
		rl.ghastHeartSpreadDegrees = clampDouble("relics.ghastHeartSpreadDegrees", rl.ghastHeartSpreadDegrees, 0.0, 30.0, warnings);

		MageArenaConfig.Mobs mb = c.mobs;
		mb.shadowWizardHp = clampDouble("mobs.shadowWizardHp", mb.shadowWizardHp, 4.0, 200.0, warnings);
		mb.emberWizardHp = clampDouble("mobs.emberWizardHp", mb.emberWizardHp, 4.0, 250.0, warnings);
		mb.skeletonArmyHp = clampDouble("mobs.skeletonArmyHp", mb.skeletonArmyHp, 4.0, 200.0, warnings);
		mb.boneDogHp = clampDouble("mobs.boneDogHp", mb.boneDogHp, 4.0, 200.0, warnings);
		mb.boggartHp = clampDouble("mobs.boggartHp", mb.boggartHp, 4.0, 200.0, warnings);
		mb.frogWarriorHp = clampDouble("mobs.frogWarriorHp", mb.frogWarriorHp, 4.0, 200.0, warnings);
		mb.thornTreantHp = clampDouble("mobs.thornTreantHp", mb.thornTreantHp, 4.0, 350.0, warnings);
		mb.sporelingHp = clampDouble("mobs.sporelingHp", mb.sporelingHp, 2.0, 100.0, warnings);
		mb.crystalGolemHp = clampDouble("mobs.crystalGolemHp", mb.crystalGolemHp, 10.0, 400.0, warnings);
		mb.stormHawkHp = clampDouble("mobs.stormHawkHp", mb.stormHawkHp, 4.0, 200.0, warnings);

		mb.shadowWizardArmor = clampDouble("mobs.shadowWizardArmor", mb.shadowWizardArmor, 0.0, 20.0, warnings);
		mb.emberWizardArmor = clampDouble("mobs.emberWizardArmor", mb.emberWizardArmor, 0.0, 20.0, warnings);
		mb.skeletonArmyArmor = clampDouble("mobs.skeletonArmyArmor", mb.skeletonArmyArmor, 0.0, 20.0, warnings);
		mb.boneDogArmor = clampDouble("mobs.boneDogArmor", mb.boneDogArmor, 0.0, 20.0, warnings);
		mb.boggartArmor = clampDouble("mobs.boggartArmor", mb.boggartArmor, 0.0, 20.0, warnings);
		mb.frogWarriorArmor = clampDouble("mobs.frogWarriorArmor", mb.frogWarriorArmor, 0.0, 20.0, warnings);
		mb.thornTreantArmor = clampDouble("mobs.thornTreantArmor", mb.thornTreantArmor, 0.0, 20.0, warnings);
		mb.crystalGolemToughness = clampDouble("mobs.crystalGolemToughness", mb.crystalGolemToughness, 0.0, 12.0, warnings);
		mb.stormHawkArmor = clampDouble("mobs.stormHawkArmor", mb.stormHawkArmor, 0.0, 20.0, warnings);

		mb.shadowWizardSpawnWeight = clampInt("mobs.shadowWizardSpawnWeight", mb.shadowWizardSpawnWeight, 0, 150, warnings);
		mb.shadowWizardMinGroup = clampInt("mobs.shadowWizardMinGroup", mb.shadowWizardMinGroup, 1, 6, warnings);
		mb.shadowWizardMaxGroup = clampInt("mobs.shadowWizardMaxGroup", mb.shadowWizardMaxGroup, mb.shadowWizardMinGroup, 6, warnings);
		mb.emberWizardSpawnWeight = clampInt("mobs.emberWizardSpawnWeight", mb.emberWizardSpawnWeight, 0, 150, warnings);
		mb.emberWizardMinGroup = clampInt("mobs.emberWizardMinGroup", mb.emberWizardMinGroup, 1, 6, warnings);
		mb.emberWizardMaxGroup = clampInt("mobs.emberWizardMaxGroup", mb.emberWizardMaxGroup, mb.emberWizardMinGroup, 6, warnings);
		mb.skeletonArmySpawnWeight = clampInt("mobs.skeletonArmySpawnWeight", mb.skeletonArmySpawnWeight, 0, 150, warnings);
		mb.skeletonArmyMinGroup = clampInt("mobs.skeletonArmyMinGroup", mb.skeletonArmyMinGroup, 1, 6, warnings);
		mb.skeletonArmyMaxGroup = clampInt("mobs.skeletonArmyMaxGroup", mb.skeletonArmyMaxGroup, mb.skeletonArmyMinGroup, 6, warnings);
		mb.boneDogSpawnWeight = clampInt("mobs.boneDogSpawnWeight", mb.boneDogSpawnWeight, 0, 150, warnings);
		mb.boneDogMinGroup = clampInt("mobs.boneDogMinGroup", mb.boneDogMinGroup, 1, 6, warnings);
		mb.boneDogMaxGroup = clampInt("mobs.boneDogMaxGroup", mb.boneDogMaxGroup, mb.boneDogMinGroup, 6, warnings);
		mb.boggartSpawnWeight = clampInt("mobs.boggartSpawnWeight", mb.boggartSpawnWeight, 0, 150, warnings);
		mb.boggartMinGroup = clampInt("mobs.boggartMinGroup", mb.boggartMinGroup, 1, 6, warnings);
		mb.boggartMaxGroup = clampInt("mobs.boggartMaxGroup", mb.boggartMaxGroup, mb.boggartMinGroup, 6, warnings);
		mb.frogWarriorSpawnWeight = clampInt("mobs.frogWarriorSpawnWeight", mb.frogWarriorSpawnWeight, 0, 150, warnings);
		mb.frogWarriorMinGroup = clampInt("mobs.frogWarriorMinGroup", mb.frogWarriorMinGroup, 1, 6, warnings);
		mb.frogWarriorMaxGroup = clampInt("mobs.frogWarriorMaxGroup", mb.frogWarriorMaxGroup, mb.frogWarriorMinGroup, 6, warnings);
		mb.thornTreantSpawnWeight = clampInt("mobs.thornTreantSpawnWeight", mb.thornTreantSpawnWeight, 0, 150, warnings);
		mb.thornTreantMinGroup = clampInt("mobs.thornTreantMinGroup", mb.thornTreantMinGroup, 1, 4, warnings);
		mb.thornTreantMaxGroup = clampInt("mobs.thornTreantMaxGroup", mb.thornTreantMaxGroup, mb.thornTreantMinGroup, 4, warnings);
		mb.sporelingSpawnWeight = clampInt("mobs.sporelingSpawnWeight", mb.sporelingSpawnWeight, 0, 150, warnings);
		mb.sporelingMinGroup = clampInt("mobs.sporelingMinGroup", mb.sporelingMinGroup, 1, 6, warnings);
		mb.sporelingMaxGroup = clampInt("mobs.sporelingMaxGroup", mb.sporelingMaxGroup, mb.sporelingMinGroup, 6, warnings);
		mb.crystalGolemSpawnWeight = clampInt("mobs.crystalGolemSpawnWeight", mb.crystalGolemSpawnWeight, 0, 150, warnings);
		mb.crystalGolemMinGroup = clampInt("mobs.crystalGolemMinGroup", mb.crystalGolemMinGroup, 1, 4, warnings);
		mb.crystalGolemMaxGroup = clampInt("mobs.crystalGolemMaxGroup", mb.crystalGolemMaxGroup, mb.crystalGolemMinGroup, 4, warnings);
		mb.stormHawkSpawnWeight = clampInt("mobs.stormHawkSpawnWeight", mb.stormHawkSpawnWeight, 0, 150, warnings);
		mb.stormHawkMinGroup = clampInt("mobs.stormHawkMinGroup", mb.stormHawkMinGroup, 1, 6, warnings);
		mb.stormHawkMaxGroup = clampInt("mobs.stormHawkMaxGroup", mb.stormHawkMaxGroup, mb.stormHawkMinGroup, 6, warnings);

		mb.wizardCastRange = clampDouble("mobs.wizardCastRange", mb.wizardCastRange, 4.0, 32.0, warnings);
		mb.wizardSpellCooldownTicks = clampInt("mobs.wizardSpellCooldownTicks", mb.wizardSpellCooldownTicks, 20, 400, warnings);
		mb.wizardBlinkTriggerRange = clampDouble("mobs.wizardBlinkTriggerRange", mb.wizardBlinkTriggerRange, 1.5, 10.0, warnings);
		mb.wizardBlinkDistance = clampDouble("mobs.wizardBlinkDistance", mb.wizardBlinkDistance, 2.0, 16.0, warnings);
		mb.wizardBlinkCooldownTicks = clampInt("mobs.wizardBlinkCooldownTicks", mb.wizardBlinkCooldownTicks, 20, 600, warnings);
		mb.skeletonPackRallyRange = clampDouble("mobs.skeletonPackRallyRange", mb.skeletonPackRallyRange, 4.0, 24.0, warnings);
		mb.skeletonPackMaxAllies = clampInt("mobs.skeletonPackMaxAllies", mb.skeletonPackMaxAllies, 1, 8, warnings);
		mb.skeletonPackAttackDamage = clampDouble("mobs.skeletonPackAttackDamage", mb.skeletonPackAttackDamage, 1.0, 20.0, warnings);
		mb.boneDogSpeed = clampDouble("mobs.boneDogSpeed", mb.boneDogSpeed, 0.15, 0.6, warnings);
		mb.boneDogAttackDamage = clampDouble("mobs.boneDogAttackDamage", mb.boneDogAttackDamage, 1.0, 20.0, warnings);
		mb.boneDogAttackCooldownTicks = clampInt("mobs.boneDogAttackCooldownTicks", mb.boneDogAttackCooldownTicks, 10, 100, warnings);
		mb.boneDogCircleRange = clampDouble("mobs.boneDogCircleRange", mb.boneDogCircleRange, 2.0, 12.0, warnings);
		mb.boneDogLeapRange = clampDouble("mobs.boneDogLeapRange", mb.boneDogLeapRange, 2.0, 14.0, warnings);
		mb.boneDogLeapVelocity = clampDouble("mobs.boneDogLeapVelocity", mb.boneDogLeapVelocity, 0.35, 1.65, warnings);
		mb.boneDogLeapMinLift = clampDouble("mobs.boneDogLeapMinLift", mb.boneDogLeapMinLift, 0.20, 0.75, warnings);
		mb.boneDogLeapMaxLift = clampDouble("mobs.boneDogLeapMaxLift", mb.boneDogLeapMaxLift, mb.boneDogLeapMinLift, 0.95, warnings);
		mb.boneDogLeapCooldownTicks = clampInt("mobs.boneDogLeapCooldownTicks", mb.boneDogLeapCooldownTicks, 15, 200, warnings);
		mb.boggartAttackDamage = clampDouble("mobs.boggartAttackDamage", mb.boggartAttackDamage, 1.0, 20.0, warnings);
		mb.boggartAttackCooldownTicks = clampInt("mobs.boggartAttackCooldownTicks", mb.boggartAttackCooldownTicks, 10, 100, warnings);
		mb.boggartAmbushRange = clampDouble("mobs.boggartAmbushRange", mb.boggartAmbushRange, 2.0, 16.0, warnings);
		mb.boggartTelegraphTicks = clampInt("mobs.boggartTelegraphTicks", mb.boggartTelegraphTicks, 4, 60, warnings);
		mb.boggartSinkTicks = clampInt("mobs.boggartSinkTicks", mb.boggartSinkTicks, 4, 60, warnings);
		mb.boggartBurrowTicks = clampInt("mobs.boggartBurrowTicks", mb.boggartBurrowTicks, 10, 200, warnings);
		mb.boggartEmergeTicks = clampInt("mobs.boggartEmergeTicks", mb.boggartEmergeTicks, 4, 60, warnings);
		mb.boggartSurfaceTicks = clampInt("mobs.boggartSurfaceTicks", mb.boggartSurfaceTicks, 20, 400, warnings);
		mb.boggartBurrowCooldownTicks = clampInt("mobs.boggartBurrowCooldownTicks", mb.boggartBurrowCooldownTicks, 20, 400, warnings);
		mb.frogWarriorAttackDamage = clampDouble("mobs.frogWarriorAttackDamage", mb.frogWarriorAttackDamage, 1.0, 20.0, warnings);
		mb.frogWarriorAttackCooldownTicks = clampInt("mobs.frogWarriorAttackCooldownTicks", mb.frogWarriorAttackCooldownTicks, 10, 100, warnings);
		mb.frogWarriorTongueRange = clampDouble("mobs.frogWarriorTongueRange", mb.frogWarriorTongueRange, 2.0, 18.0, warnings);
		mb.frogWarriorTongueDamage = clampDouble("mobs.frogWarriorTongueDamage", mb.frogWarriorTongueDamage, 0.0, 14.0, warnings);
		mb.frogWarriorPullStrength = clampDouble("mobs.frogWarriorPullStrength", mb.frogWarriorPullStrength, 0.1, 1.35, warnings);
		mb.frogWarriorTongueDurationTicks = clampInt("mobs.frogWarriorTongueDurationTicks", mb.frogWarriorTongueDurationTicks, 6, 40, warnings);
		mb.frogWarriorTongueCooldownTicks = clampInt("mobs.frogWarriorTongueCooldownTicks", mb.frogWarriorTongueCooldownTicks, 20, 300, warnings);
		mb.thornTreantAttackDamage = clampDouble("mobs.thornTreantAttackDamage", mb.thornTreantAttackDamage, 1.0, 30.0, warnings);
		mb.thornTreantAttackCooldownTicks = clampInt("mobs.thornTreantAttackCooldownTicks", mb.thornTreantAttackCooldownTicks, 12, 120, warnings);
		mb.thornTreantSpeed = clampDouble("mobs.thornTreantSpeed", mb.thornTreantSpeed, 0.1, 0.4, warnings);
		mb.thornTreantRootRange = clampDouble("mobs.thornTreantRootRange", mb.thornTreantRootRange, 2.0, 16.0, warnings);
		mb.thornTreantRootSlowTicks = clampInt("mobs.thornTreantRootSlowTicks", mb.thornTreantRootSlowTicks, 10, 300, warnings);
		mb.thornTreantRootCooldownTicks = clampInt("mobs.thornTreantRootCooldownTicks", mb.thornTreantRootCooldownTicks, 20, 400, warnings);
		mb.thornTreantFireWeaknessMultiplier = clampDouble("mobs.thornTreantFireWeaknessMultiplier", mb.thornTreantFireWeaknessMultiplier, 1.0, 4.0, warnings);
		mb.sporelingSpeed = clampDouble("mobs.sporelingSpeed", mb.sporelingSpeed, 0.15, 0.6, warnings);
		mb.sporelingBurstRange = clampDouble("mobs.sporelingBurstRange", mb.sporelingBurstRange, 1.0, 6.0, warnings);
		mb.sporelingBurstRadius = clampDouble("mobs.sporelingBurstRadius", mb.sporelingBurstRadius, 1.5, 8.0, warnings);
		mb.sporelingBurstDamage = clampDouble("mobs.sporelingBurstDamage", mb.sporelingBurstDamage, 0.0, 16.0, warnings);
		mb.sporelingNauseaTicks = clampInt("mobs.sporelingNauseaTicks", mb.sporelingNauseaTicks, 0, 400, warnings);
		mb.sporelingBlindTicks = clampInt("mobs.sporelingBlindTicks", mb.sporelingBlindTicks, 0, 400, warnings);
		mb.crystalGolemAttackDamage = clampDouble("mobs.crystalGolemAttackDamage", mb.crystalGolemAttackDamage, 2.0, 35.0, warnings);
		mb.crystalGolemAttackCooldownTicks = clampInt("mobs.crystalGolemAttackCooldownTicks", mb.crystalGolemAttackCooldownTicks, 12, 120, warnings);
		mb.crystalGolemAttackReach = clampDouble("mobs.crystalGolemAttackReach", mb.crystalGolemAttackReach, 2.0, 6.0, warnings);
		mb.crystalGolemArmor = clampDouble("mobs.crystalGolemArmor", mb.crystalGolemArmor, 0.0, 20.0, warnings);
		mb.crystalGolemShatterHpFraction = clampDouble("mobs.crystalGolemShatterHpFraction", mb.crystalGolemShatterHpFraction, 0.05, 0.75, warnings);
		mb.crystalGolemShatterRadius = clampDouble("mobs.crystalGolemShatterRadius", mb.crystalGolemShatterRadius, 1.5, 9.0, warnings);
		mb.crystalGolemShatterDamage = clampDouble("mobs.crystalGolemShatterDamage", mb.crystalGolemShatterDamage, 0.0, 25.0, warnings);
		mb.crystalGolemShatterShards = clampInt("mobs.crystalGolemShatterShards", mb.crystalGolemShatterShards, 0, 12, warnings);
		mb.stormHawkAttackDamage = clampDouble("mobs.stormHawkAttackDamage", mb.stormHawkAttackDamage, 1.0, 24.0, warnings);
		mb.stormHawkAttackCooldownTicks = clampInt("mobs.stormHawkAttackCooldownTicks", mb.stormHawkAttackCooldownTicks, 10, 100, warnings);
		mb.stormHawkFlyingSpeed = clampDouble("mobs.stormHawkFlyingSpeed", mb.stormHawkFlyingSpeed, 0.15, 0.85, warnings);
		mb.stormHawkCruiseAltitude = clampDouble("mobs.stormHawkCruiseAltitude", mb.stormHawkCruiseAltitude, 2.5, 14.0, warnings);
		mb.stormHawkOrbitRadius = clampDouble("mobs.stormHawkOrbitRadius", mb.stormHawkOrbitRadius, 3.0, 16.0, warnings);
		mb.stormHawkDiveSpeed = clampDouble("mobs.stormHawkDiveSpeed", mb.stormHawkDiveSpeed, 0.3, 1.4, warnings);
		mb.stormHawkDiveTriggerRange = clampDouble("mobs.stormHawkDiveTriggerRange", mb.stormHawkDiveTriggerRange, 4.0, 28.0, warnings);
		mb.stormHawkDiveCooldownTicks = clampInt("mobs.stormHawkDiveCooldownTicks", mb.stormHawkDiveCooldownTicks, 20, 300, warnings);
		mb.stormHawkWindPushStrength = clampDouble("mobs.stormHawkWindPushStrength", mb.stormHawkWindPushStrength, 0.1, 1.8, warnings);
		mb.stormHawkWindVerticalLift = clampDouble("mobs.stormHawkWindVerticalLift", mb.stormHawkWindVerticalLift, 0.05, 0.9, warnings);
		mb.stormHawkMaxLaunchVelocity = clampDouble("mobs.stormHawkMaxLaunchVelocity", mb.stormHawkMaxLaunchVelocity, 0.2, 2.0, warnings);
		mb.swampFrogDamage = clampDouble("mobs.swampFrogDamage", mb.swampFrogDamage, 0.0, 8.0, warnings);
		mb.swampFrogAggroRange = clampDouble("mobs.swampFrogAggroRange", mb.swampFrogAggroRange, 1.0, 8.0, warnings);
		mb.swampFrogCooldownTicks = clampInt("mobs.swampFrogCooldownTicks", mb.swampFrogCooldownTicks, 10, 200, warnings);
		mb.swampFrogMaxTracked = clampInt("mobs.swampFrogMaxTracked", mb.swampFrogMaxTracked, 1, 256, warnings);

		MageArenaConfig.Companions cp = c.companions;
		cp.adeptXpThreshold = clampInt("companions.adeptXpThreshold", cp.adeptXpThreshold, 1, 5000, warnings);
		cp.masterXpThreshold = clampInt("companions.masterXpThreshold", cp.masterXpThreshold, cp.adeptXpThreshold + 1, 10000, warnings);
		cp.maxXp = clampInt("companions.maxXp", cp.maxXp, cp.masterXpThreshold, 50000, warnings);
		cp.xpPerHostileKill = clampInt("companions.xpPerHostileKill", cp.xpPerHostileKill, 1, 500, warnings);
		cp.followStartDistance = clampDouble("companions.followStartDistance", cp.followStartDistance, 1.5, 16.0, warnings);
		cp.followStopDistance = clampDouble("companions.followStopDistance", cp.followStopDistance, 1.0, cp.followStartDistance, warnings);
		cp.teleportDistance = clampDouble("companions.teleportDistance", cp.teleportDistance, Math.max(6.0, cp.followStartDistance + 2.0), 64.0, warnings);
		cp.levelUpParticleCount = clampInt("companions.levelUpParticleCount", cp.levelUpParticleCount, 0, 64, warnings);
		cp.golemHpLevel1 = clampDouble("companions.golemHpLevel1", cp.golemHpLevel1, 10.0, 200.0, warnings);
		cp.golemHpLevel2 = clampDouble("companions.golemHpLevel2", cp.golemHpLevel2, cp.golemHpLevel1, 250.0, warnings);
		cp.golemHpLevel3 = clampDouble("companions.golemHpLevel3", cp.golemHpLevel3, cp.golemHpLevel2, 300.0, warnings);
		cp.golemDamageLevel1 = clampDouble("companions.golemDamageLevel1", cp.golemDamageLevel1, 1.0, 30.0, warnings);
		cp.golemDamageLevel2 = clampDouble("companions.golemDamageLevel2", cp.golemDamageLevel2, cp.golemDamageLevel1, 40.0, warnings);
		cp.golemDamageLevel3 = clampDouble("companions.golemDamageLevel3", cp.golemDamageLevel3, cp.golemDamageLevel2, 50.0, warnings);
		cp.golemArmorLevel1 = clampDouble("companions.golemArmorLevel1", cp.golemArmorLevel1, 0.0, 20.0, warnings);
		cp.golemArmorLevel2 = clampDouble("companions.golemArmorLevel2", cp.golemArmorLevel2, cp.golemArmorLevel1, 20.0, warnings);
		cp.golemArmorLevel3 = clampDouble("companions.golemArmorLevel3", cp.golemArmorLevel3, cp.golemArmorLevel2, 20.0, warnings);
		cp.golemMoveSpeed = clampDouble("companions.golemMoveSpeed", cp.golemMoveSpeed, 0.15, 0.5, warnings);
		cp.golemAttackReach = clampDouble("companions.golemAttackReach", cp.golemAttackReach, 1.5, 4.5, warnings);
		cp.golemAttackCooldownTicks = clampInt("companions.golemAttackCooldownTicks", cp.golemAttackCooldownTicks, 8, 80, warnings);
		cp.golemAggroRange = clampDouble("companions.golemAggroRange", cp.golemAggroRange, 4.0, 32.0, warnings);
		cp.golemScanIntervalTicks = clampInt("companions.golemScanIntervalTicks", cp.golemScanIntervalTicks, 4, 40, warnings);
		cp.mushroomHpLevel1 = clampDouble("companions.mushroomHpLevel1", cp.mushroomHpLevel1, 8.0, 150.0, warnings);
		cp.mushroomHpLevel2 = clampDouble("companions.mushroomHpLevel2", cp.mushroomHpLevel2, cp.mushroomHpLevel1, 200.0, warnings);
		cp.mushroomHpLevel3 = clampDouble("companions.mushroomHpLevel3", cp.mushroomHpLevel3, cp.mushroomHpLevel2, 250.0, warnings);
		cp.mushroomMoveSpeed = clampDouble("companions.mushroomMoveSpeed", cp.mushroomMoveSpeed, 0.15, 0.55, warnings);
		cp.mushroomBounceVelocity = clampDouble("companions.mushroomBounceVelocity", cp.mushroomBounceVelocity, 0.15, 0.65, warnings);
		cp.mushroomBounceIntervalTicks = clampInt("companions.mushroomBounceIntervalTicks", cp.mushroomBounceIntervalTicks, 12, 120, warnings);
		cp.mushroomDistractionRadiusLevel1 = clampDouble("companions.mushroomDistractionRadiusLevel1", cp.mushroomDistractionRadiusLevel1, 2.0, 16.0, warnings);
		cp.mushroomDistractionRadiusLevel2 = clampDouble("companions.mushroomDistractionRadiusLevel2", cp.mushroomDistractionRadiusLevel2, cp.mushroomDistractionRadiusLevel1, 20.0, warnings);
		cp.mushroomDistractionRadiusLevel3 = clampDouble("companions.mushroomDistractionRadiusLevel3", cp.mushroomDistractionRadiusLevel3, cp.mushroomDistractionRadiusLevel2, 24.0, warnings);
		cp.mushroomDistractionIntervalLevel1 = clampInt("companions.mushroomDistractionIntervalLevel1", cp.mushroomDistractionIntervalLevel1, 20, 200, warnings);
		cp.mushroomDistractionIntervalLevel2 = clampInt("companions.mushroomDistractionIntervalLevel2", cp.mushroomDistractionIntervalLevel2, 15, cp.mushroomDistractionIntervalLevel1, warnings);
		cp.mushroomDistractionIntervalLevel3 = clampInt("companions.mushroomDistractionIntervalLevel3", cp.mushroomDistractionIntervalLevel3, 10, cp.mushroomDistractionIntervalLevel2, warnings);
		cp.mushroomDistractionParticleCount = clampInt("companions.mushroomDistractionParticleCount", cp.mushroomDistractionParticleCount, 0, 32, warnings);

		MageArenaConfig.AncientTreant at = c.bosses.ancientTreant;
		at.hp = clampDouble("bosses.ancientTreant.hp", at.hp, 40.0, 1000.0, warnings);
		at.armor = clampDouble("bosses.ancientTreant.armor", at.armor, 0.0, 24.0, warnings);
		at.attackDamage = clampDouble("bosses.ancientTreant.attackDamage", at.attackDamage, 2.0, 40.0, warnings);
		at.meleeReach = clampDouble("bosses.ancientTreant.meleeReach", at.meleeReach, 2.0, 8.0, warnings);
		at.meleeCooldownTicks = clampInt("bosses.ancientTreant.meleeCooldownTicks", at.meleeCooldownTicks, 12, 120, warnings);
		at.moveSpeed = clampDouble("bosses.ancientTreant.moveSpeed", at.moveSpeed, 0.1, 0.45, warnings);
		at.knockbackResistance = clampDouble("bosses.ancientTreant.knockbackResistance", at.knockbackResistance, 0.0, 1.0, warnings);
		at.rootSlamRadius = clampDouble("bosses.ancientTreant.rootSlamRadius", at.rootSlamRadius, 2.5, 14.0, warnings);
		at.rootSlamDamage = clampDouble("bosses.ancientTreant.rootSlamDamage", at.rootSlamDamage, 1.0, 35.0, warnings);
		at.rootSlamTelegraphTicks = clampInt("bosses.ancientTreant.rootSlamTelegraphTicks", at.rootSlamTelegraphTicks, 8, 60, warnings);
		at.rootSlamCooldownTicks = clampInt("bosses.ancientTreant.rootSlamCooldownTicks", at.rootSlamCooldownTicks, 30, 400, warnings);
		at.rootSlowTicks = clampInt("bosses.ancientTreant.rootSlowTicks", at.rootSlowTicks, 10, 300, warnings);
		at.rootSlowAmplifier = clampInt("bosses.ancientTreant.rootSlowAmplifier", at.rootSlowAmplifier, 0, 4, warnings);
		at.summonCooldownTicks = clampInt("bosses.ancientTreant.summonCooldownTicks", at.summonCooldownTicks, 60, 800, warnings);
		at.summonMaxActive = clampInt("bosses.ancientTreant.summonMaxActive", at.summonMaxActive, 0, 10, warnings);
		at.summonCount = clampInt("bosses.ancientTreant.summonCount", at.summonCount, 1, 4, warnings);
		at.phase2HpFraction = clampDouble("bosses.ancientTreant.phase2HpFraction", at.phase2HpFraction, 0.1, 0.85, warnings);
		at.phase2SpeedMultiplier = clampDouble("bosses.ancientTreant.phase2SpeedMultiplier", at.phase2SpeedMultiplier, 1.0, 2.0, warnings);
		at.phase2CooldownMultiplier = clampDouble("bosses.ancientTreant.phase2CooldownMultiplier", at.phase2CooldownMultiplier, 0.4, 1.0, warnings);
		at.bossBarRange = clampDouble("bosses.ancientTreant.bossBarRange", at.bossBarRange, 16.0, 128.0, warnings);
		return warnings;
	}

	static int clampInt(String key, int value, int min, int max, List<String> warnings) {
		if (value < min || value > max) {
			int clamped = Math.max(min, Math.min(max, value));
			warnings.add(key + "=" + value + " outside [" + min + ", " + max + "]; using " + clamped);
			return clamped;
		}
		return value;
	}

	static double clampDouble(String key, double value, double min, double max, List<String> warnings) {
		if (Double.isNaN(value) || value < min || value > max) {
			double clamped = Double.isNaN(value) ? min : Math.max(min, Math.min(max, value));
			warnings.add(key + "=" + value + " outside [" + min + ", " + max + "]; using " + clamped);
			return clamped;
		}
		return value;
	}

	/** Clamps an optional integer override where {@code -1} means "use global multiplier". */
	static int clampOverrideInt(String key, int value, int min, int max, List<String> warnings) {
		if (value == -1) {
			return -1;
		}
		if (value < 0) {
			warnings.add(key + "=" + value + " invalid negative override; using -1 (global multiplier)");
			return -1;
		}
		return clampInt(key, value, min, max, warnings);
	}

	/** Clamps an optional double override where {@code -1.0} means "use global multiplier". */
	static double clampOverrideDouble(String key, double value, double min, double max, List<String> warnings) {
		if (value == -1.0) {
			return -1.0;
		}
		if (Double.isNaN(value) || value < 0.0) {
			warnings.add(key + "=" + value + " invalid override; using -1.0 (global multiplier)");
			return -1.0;
		}
		return clampDouble(key, value, min, max, warnings);
	}
}
