package com.magearena.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ConfigValidatorTest {
	@Test
	void defaultsMatchSpec() {
		MageArenaConfig c = new MageArenaConfig();
		assertTrue(!c.accessibility.reduceMotion, "reduceMotion must default to false");
		assertTrue(c.spells.magicMissile.targetRange == 24.0, "magic missile auto-target range must default to 24 blocks");
		assertEquals(200, c.mana.cap, "mana cap must be 200 (spec 13)");
		assertEquals(300, c.fx.particleBudgetLevel1, "particle budget level I must be 300 (spec 01)");
		assertEquals(600, c.fx.particleBudgetLevel3, "particle budget level III must be 600 (spec 01)");
		assertEquals(1000, c.chat.throttleMillis, "chat throttle must be 1 message/second (spec 03)");
		assertEquals(5, c.voice.holeWindowSeconds, "hole window must be 5 s (spec 03)");
		assertEquals(18, c.voice.spells.size(), "16 spells, the hole phrase, and the S14 mirror phrase expected");
		assertTrue(c.voice.spells.get("wisp").threshold > c.voice.spells.get("fire_ball").threshold,
				"short words must have stricter thresholds (spec 03)");
		assertTrue(ConfigValidator.sanitize(new MageArenaConfig()).isEmpty(), "defaults must pass validation");
	}

	@Test
	void hardCapsAreEnforced() {
		MageArenaConfig c = new MageArenaConfig();
		c.mana.cap = 9999;
		c.combat.damageMultiplierCap = 9.0;
		c.combat.explosionPowerCap = 99;
		c.combat.cooldownMultiplierFloor = 0.01;
		c.fx.particleBudgetLevel1 = 900;
		c.fx.particleBudgetLevel3 = 100;
		List<String> warnings = ConfigValidator.sanitize(c);
		assertEquals(200, c.mana.cap, "mana cap not clamped to 200");
		assertEquals(4.0, c.combat.damageMultiplierCap, "damage cap not clamped to x4");
		assertEquals(16, c.combat.explosionPowerCap, "explosion cap not clamped to 16");
		assertEquals(0.5, c.combat.cooldownMultiplierFloor, "cooldown floor not clamped to x0.5");
		assertTrue(c.fx.particleBudgetLevel3 >= c.fx.particleBudgetLevel1, "level III budget below level I");
		assertTrue(warnings.size() >= 5, "expected warnings for every clamped value, got " + warnings.size());
	}

	@Test
	void placementBudgetsAreValidated() {
		MageArenaConfig c = new MageArenaConfig();
		c.world.maxBlocksPerPlacementTick = 0;
		c.world.placementTimeBudgetMillis = 0;
		c.world.naturalPlanMaxOperationsPerTick = 0;
		c.world.naturalPlanTimeBudgetMillis = 999;
		List<String> warnings = ConfigValidator.sanitize(c);
		assertEquals(16, c.world.maxBlocksPerPlacementTick);
		assertEquals(1, c.world.placementTimeBudgetMillis);
		assertEquals(16, c.world.naturalPlanMaxOperationsPerTick);
		assertEquals(50, c.world.naturalPlanTimeBudgetMillis);
		assertEquals(4, warnings.size(), "Each invalid placement budget should produce one warning");
	}

	@Test
	void fireBallAndThirdPersonBookDefaultsMatchS04FixPassV7() {
		MageArenaConfig c = new MageArenaConfig();
		assertEquals(0, c.fx.book.bookDefaultsVersion, "fresh config stays 0 so missing file keys trigger migration");
		assertEquals(0.2, c.fx.book.tpX, 1e-6, "v7 3P book tpX must be 0.200");
		assertEquals(0.33, c.fx.book.tpY, 1e-6, "v7 3P book tpY must be 0.330");
		assertEquals(-0.5, c.fx.book.tpZ, 1e-6, "v7 3P book tpZ must be -0.500");
		assertEquals(-80.0, c.fx.book.tpRotX, 1e-6, "v7 3P book tpRotX must be -80.000");
		assertEquals(-90.0, c.fx.book.tpRotY, 1e-6, "v7 3P book tpRotY must be -90.000");
		assertEquals(1.0, c.fx.book.tpScale, 1e-6, "v7 3P book tpScale must be 1.000");

		assertEquals(0.5, c.fx.particleSize, 1e-6);
		assertEquals(1.0, c.fx.fireballScale, 1e-6);
		assertEquals(12, c.fx.projectileLightLevel);
		assertEquals(64, c.fx.projectileLightCap);
		assertEquals(48.0, c.fx.explosionShakeMaxDistance, 1e-6);

		assertEquals(20, c.spells.fireBall.manaCost);
		assertEquals(5.0, c.spells.fireBall.cooldownSeconds, 1e-6);
		assertEquals(16.0, c.spells.fireBall.directDamage, 1e-6);
		assertEquals(5, c.spells.fireBall.burnSeconds);
		assertEquals(2.5, c.spells.fireBall.glassRadiusLevel1, 1e-6);
		assertEquals(3.4, c.spells.fireBall.glassRadiusLevel2, 1e-6);
		assertEquals(4.4, c.spells.fireBall.glassRadiusLevel3, 1e-6);
		assertEquals(8.0, c.spells.fireBall.creeperPowerLevel1, 1e-6);
		assertEquals(10.0, c.spells.fireBall.creeperPowerLevel2, 1e-6);
		assertEquals(12.0, c.spells.fireBall.creeperPowerLevel3, 1e-6);
		assertEquals(0.28, c.spells.fireBall.level3SpeedBlocksPerTick, 1e-6);
		assertEquals(32.0, c.spells.fireBall.level3LockRange, 1e-6);
		assertEquals(18.0, c.spells.fireBall.level3TurnRateDegrees, 1e-6);

		assertEquals(0.15, c.voice.spells.get("fire_ball").threshold, 1e-6);
		assertEquals(1.0, c.voice.spells.get("fire_ball").boost, 1e-6);
		assertEquals(500, c.voice.vadPreRollMillis);
		assertEquals(0.25, c.voice.spells.get("magic_missile").threshold, 1e-6);
		assertEquals(2.0, c.voice.spells.get("magic_missile").boost, 1e-6);

		assertEquals(1.0, c.fx.book.yawFollow, 1e-6, "yawFollow must default to 1.0");
		assertEquals(1.0, c.fx.book.pitchFollow, 1e-6, "pitchFollow must default to 1.0 so the book follows up/down");
		c.fx.book.bookDefaultsVersion = 6;
		c.fx.book.tpX = 0.0;
		c.fx.book.tpZ = -0.41;
		c.fx.book.tpScale = 2.5;
		c.fx.book.pitchFollow = 0.3;
		ConfigValidator.migrateBook(c);
		assertEquals(ConfigValidator.BOOK_DEFAULTS_VERSION, c.fx.book.bookDefaultsVersion);
		assertEquals(0.2, c.fx.book.tpX, 1e-6);
		assertEquals(-0.5, c.fx.book.tpZ, 1e-6);
		assertEquals(1.0, c.fx.book.tpScale, 1e-6);
		assertEquals(1.0, c.fx.book.pitchFollow, 1e-6);

		// A v7 config with old default pitchFollow=0.3 updates pitchFollow to 1.0 while preserving custom tpX.
		MageArenaConfig v7 = new MageArenaConfig();
		v7.fx.book.bookDefaultsVersion = 7;
		v7.fx.book.pitchFollow = 0.3;
		v7.fx.book.tpX = 0.42;
		ConfigValidator.migrateBook(v7);
		assertEquals(ConfigValidator.BOOK_DEFAULTS_VERSION, v7.fx.book.bookDefaultsVersion);
		assertEquals(1.0, v7.fx.book.pitchFollow, 1e-6);
		assertEquals(0.42, v7.fx.book.tpX, 1e-6);
	}

	@Test
	void oldFireBallVoiceDefaultsMoveToTheTunedValues() {
		for (double[] old : new double[][] {{0.25, 2.0}, {0.18, 3.0}}) {
			MageArenaConfig c = withFireBallVoice(old[0], old[1]);
			// Put the 5 v2-tuned entries back at their pre-v2 defaults to simulate a true v0 config.
			c.voice.spells.get("worm_hole").threshold = 0.25;
			c.voice.spells.get("worm_hole").boost = 2.0;
			c.voice.spells.get("worm_hole_exit").threshold = 0.35;
			c.voice.spells.get("worm_hole_exit").boost = 2.0;
			c.voice.spells.get("pixie_dust").threshold = 0.25;
			c.voice.spells.get("pixie_dust").boost = 2.0;
			c.voice.spells.get("polymorph").threshold = 0.25;
			c.voice.spells.get("polymorph").boost = 2.0;
			c.voice.spells.get("rock").threshold = 0.35;
			c.voice.spells.get("rock").boost = 2.0;
			c.voice.spells.get("doom").threshold = 0.35;
			c.voice.spells.get("doom").boost = 2.0;
			assertEquals(7, ConfigValidator.migrateVoice(c).size(), "fire_ball plus 6 weak-mic entries must be logged");
			assertEquals(0.15, c.voice.spells.get("fire_ball").threshold, 1e-6);
			assertEquals(1.0, c.voice.spells.get("fire_ball").boost, 1e-6);
			assertEquals(0.25, c.voice.spells.get("magic_missile").threshold, 1e-6, "other spells stay as they are");
			assertEquals(2.0, c.voice.spells.get("magic_missile").boost, 1e-6, "other spells stay as they are");
		}
	}

	@Test
	void v1ConfigMigratesOnlyTargetSpellsAndPreservesCustomAndFireBallValues() {
		MageArenaConfig c = new MageArenaConfig();
		c.voice.voiceDefaultsVersion = 1;
		c.voice.spells.get("fire_ball").threshold = 0.15;
		c.voice.spells.get("fire_ball").boost = 1.0;
		c.voice.spells.get("worm_hole").threshold = 0.25;
		c.voice.spells.get("worm_hole").boost = 2.0;
		c.voice.spells.get("worm_hole_exit").threshold = 0.35;
		c.voice.spells.get("worm_hole_exit").boost = 2.0;
		c.voice.spells.get("pixie_dust").threshold = 0.25;
		c.voice.spells.get("pixie_dust").boost = 2.0;
		c.voice.spells.get("polymorph").threshold = 0.22; // custom user value must stay untouched
		c.voice.spells.get("polymorph").boost = 1.8;
		c.voice.spells.get("rock").threshold = 0.35;
		c.voice.spells.get("rock").boost = 2.0;
		c.voice.spells.get("doom").threshold = 0.35;
		c.voice.spells.get("doom").boost = 2.0;

		List<String> warnings = ConfigValidator.migrateVoice(c);
		assertEquals(5, warnings.size(), "only the 5 entries still at old defaults should migrate");
		assertEquals(ConfigValidator.VOICE_DEFAULTS_VERSION, c.voice.voiceDefaultsVersion);
		assertEquals(0.15, c.voice.spells.get("fire_ball").threshold, 1e-6);
		assertEquals(1.0, c.voice.spells.get("fire_ball").boost, 1e-6);
		assertEquals(0.09, c.voice.spells.get("worm_hole").threshold, 1e-6);
		assertEquals(1.0, c.voice.spells.get("worm_hole").boost, 1e-6);
		assertEquals(0.09, c.voice.spells.get("worm_hole_exit").threshold, 1e-6);
		assertEquals(1.0, c.voice.spells.get("worm_hole_exit").boost, 1e-6);
		assertEquals(0.17, c.voice.spells.get("pixie_dust").threshold, 1e-6);
		assertEquals(1.2, c.voice.spells.get("pixie_dust").boost, 1e-6);
		assertEquals(0.08, c.voice.spells.get("rock").threshold, 1e-6);
		assertEquals(1.0, c.voice.spells.get("rock").boost, 1e-6);
		assertEquals(0.16, c.voice.spells.get("doom").threshold, 1e-6);
		assertEquals(0.6, c.voice.spells.get("doom").boost, 1e-6);
		assertEquals(0.22, c.voice.spells.get("polymorph").threshold, 1e-6, "custom user threshold must be kept");
		assertEquals(1.8, c.voice.spells.get("polymorph").boost, 1e-6, "custom user boost must be kept");
		assertEquals(0.25, c.voice.spells.get("magic_missile").threshold, 1e-6, "unrelated spells stay untouched");
		assertEquals(2.0, c.voice.spells.get("magic_missile").boost, 1e-6, "unrelated spells stay untouched");

		// A v2 config migrates untouched v2/old defaults directly to v5.
		MageArenaConfig v2 = new MageArenaConfig();
		v2.voice.voiceDefaultsVersion = 2;
		v2.voice.normalizeTargetRms = 0.14;
		v2.voice.spells.get("worm_hole").threshold = 0.18;
		v2.voice.spells.get("worm_hole").boost = 1.2;
		v2.voice.spells.get("worm_hole_exit").threshold = 0.24;
		v2.voice.spells.get("worm_hole_exit").boost = 1.3;
		v2.voice.spells.get("polymorph").threshold = 0.17;
		v2.voice.spells.get("polymorph").boost = 1.2;
		v2.voice.spells.get("rock").threshold = 0.35;
		v2.voice.spells.get("rock").boost = 2.0;
		v2.voice.spells.get("doom").threshold = 0.24;
		v2.voice.spells.get("doom").boost = 1.3;
		assertEquals(6, ConfigValidator.migrateVoice(v2).size());
		assertEquals(0.08, v2.voice.normalizeTargetRms, 1e-6);
		assertEquals(0.09, v2.voice.spells.get("worm_hole").threshold, 1e-6);
		assertEquals(0.09, v2.voice.spells.get("worm_hole_exit").threshold, 1e-6);
		assertEquals(0.10, v2.voice.spells.get("polymorph").threshold, 1e-6);
		assertEquals(0.08, v2.voice.spells.get("rock").threshold, 1e-6);
		assertEquals(1.0, v2.voice.spells.get("rock").boost, 1e-6);
		assertEquals(0.16, v2.voice.spells.get("doom").threshold, 1e-6);
		assertEquals(0.6, v2.voice.spells.get("doom").boost, 1e-6);

		// A v3 config migrates untouched v3 defaults to v5 while keeping custom entries.
		MageArenaConfig v3 = new MageArenaConfig();
		v3.voice.voiceDefaultsVersion = 3;
		v3.voice.normalizeTargetRms = 0.14;
		v3.voice.spells.get("worm_hole").threshold = 0.12;
		v3.voice.spells.get("worm_hole").boost = 1.0;
		v3.voice.spells.get("worm_hole_exit").threshold = 0.15;
		v3.voice.spells.get("worm_hole_exit").boost = 1.0;
		v3.voice.spells.get("doom").threshold = 0.15;
		v3.voice.spells.get("doom").boost = 1.0;
		v3.voice.spells.get("rock").threshold = 0.21; // custom
		v3.voice.spells.get("rock").boost = 1.4;
		assertEquals(4, ConfigValidator.migrateVoice(v3).size());
		assertEquals(0.08, v3.voice.normalizeTargetRms, 1e-6);
		assertEquals(0.09, v3.voice.spells.get("worm_hole").threshold, 1e-6);
		assertEquals(0.09, v3.voice.spells.get("worm_hole_exit").threshold, 1e-6);
		assertEquals(0.16, v3.voice.spells.get("doom").threshold, 1e-6);
		assertEquals(0.6, v3.voice.spells.get("doom").boost, 1e-6);
		assertEquals(0.21, v3.voice.spells.get("rock").threshold, 1e-6);
		assertEquals(1.4, v3.voice.spells.get("rock").boost, 1e-6);

		// A v4 config migrates untouched rock (0.16/1.0) to v6 (0.08/1.0).
		MageArenaConfig v4 = new MageArenaConfig();
		v4.voice.voiceDefaultsVersion = 4;
		v4.voice.spells.get("rock").threshold = 0.16;
		v4.voice.spells.get("rock").boost = 1.0;
		assertEquals(1, ConfigValidator.migrateVoice(v4).size());
		assertEquals(0.08, v4.voice.spells.get("rock").threshold, 1e-6);
		assertEquals(1.0, v4.voice.spells.get("rock").boost, 1e-6);

		// A v5 config migrates untouched rock (0.10/0.5) to v8 (0.08/1.0).
		MageArenaConfig v5 = new MageArenaConfig();
		v5.voice.voiceDefaultsVersion = 5;
		v5.voice.spells.get("rock").threshold = 0.10;
		v5.voice.spells.get("rock").boost = 0.5;
		assertEquals(1, ConfigValidator.migrateVoice(v5).size());
		assertEquals(0.08, v5.voice.spells.get("rock").threshold, 1e-6);
		assertEquals(1.0, v5.voice.spells.get("rock").boost, 1e-6);

		// A v6 config already at vadHangoverMillis=600 stays at 600; a v7 config at 200 restores to 600.
		MageArenaConfig v6 = new MageArenaConfig();
		v6.voice.voiceDefaultsVersion = 6;
		v6.voice.vadHangoverMillis = 600;
		assertEquals(0, ConfigValidator.migrateVoice(v6).size());
		assertEquals(600, v6.voice.vadHangoverMillis);

		MageArenaConfig v7 = new MageArenaConfig();
		v7.voice.voiceDefaultsVersion = 7;
		v7.voice.vadHangoverMillis = 200;
		assertEquals(1, ConfigValidator.migrateVoice(v7).size());
		assertEquals(600, v7.voice.vadHangoverMillis);

		MageArenaConfig v7Custom = new MageArenaConfig();
		v7Custom.voice.voiceDefaultsVersion = 7;
		v7Custom.voice.vadHangoverMillis = 450;
		assertEquals(0, ConfigValidator.migrateVoice(v7Custom).size());
		assertEquals(450, v7Custom.voice.vadHangoverMillis);

		// A v8 config migrates untouched doom (0.20/0.5) to v9 (0.16/0.6); custom doom is preserved.
		MageArenaConfig v8 = new MageArenaConfig();
		v8.voice.voiceDefaultsVersion = 8;
		v8.voice.spells.get("doom").threshold = 0.20;
		v8.voice.spells.get("doom").boost = 0.5;
		assertEquals(1, ConfigValidator.migrateVoice(v8).size());
		assertEquals(0.16, v8.voice.spells.get("doom").threshold, 1e-6);
		assertEquals(0.6, v8.voice.spells.get("doom").boost, 1e-6);

		MageArenaConfig v8Custom = new MageArenaConfig();
		v8Custom.voice.voiceDefaultsVersion = 8;
		v8Custom.voice.spells.get("doom").threshold = 0.22;
		v8Custom.voice.spells.get("doom").boost = 0.9;
		assertEquals(0, ConfigValidator.migrateVoice(v8Custom).size());
		assertEquals(0.22, v8Custom.voice.spells.get("doom").threshold, 1e-6);
		assertEquals(0.9, v8Custom.voice.spells.get("doom").boost, 1e-6);
	}

	@Test
	void weakMicAndDoomVfxTunablesAreClamped() {
		MageArenaConfig c = new MageArenaConfig();
		c.voice.inputGain = 99.0;
		c.voice.maxAutoGain = 99.0;
		c.voice.noiseFloorRms = 0.0;
		c.voice.normalizeTargetPeak = 1.5;
		c.voice.normalizeTargetRms = 0.9;
		c.spells.doom.vfxIntensity = 5.0;
		c.spells.doom.vfxPulseParticles = 999;
		c.spells.doom.maxPullTrailsPerPulse = 100;

		List<String> warnings = ConfigValidator.sanitize(c);
		assertEquals(4.0, c.voice.inputGain, 1e-6);
		assertEquals(8.0, c.voice.maxAutoGain, 1e-6);
		assertEquals(0.001, c.voice.noiseFloorRms, 1e-6);
		assertEquals(0.95, c.voice.normalizeTargetPeak, 1e-6);
		assertEquals(0.40, c.voice.normalizeTargetRms, 1e-6);
		assertEquals(2.0, c.spells.doom.vfxIntensity, 1e-6);
		assertEquals(200, c.spells.doom.vfxPulseParticles);
		assertEquals(24, c.spells.doom.maxPullTrailsPerPulse);
		assertTrue(warnings.size() >= 8);
	}

	@Test
	void fireBallVoiceValuesSetByThePlayerAreKept() {
		MageArenaConfig changed = withFireBallVoice(0.30, 2.0);
		changed.voice.voiceDefaultsVersion = 0;
		List<String> w = ConfigValidator.migrateVoice(changed);
		assertTrue(w.isEmpty(), "fresh defaultSpells already use v2 values and custom fire_ball must stay untouched");
		assertEquals(0.30, changed.voice.spells.get("fire_ball").threshold, 1e-6);
		assertEquals(2.0, changed.voice.spells.get("fire_ball").boost, 1e-6);

		// A file written by this build is never migrated, even if the player goes back to the old numbers.
		MageArenaConfig current = withFireBallVoice(0.18, 3.0);
		current.voice.voiceDefaultsVersion = ConfigValidator.VOICE_DEFAULTS_VERSION;
		assertTrue(ConfigValidator.migrateVoice(current).isEmpty());
		assertEquals(3.0, current.voice.spells.get("fire_ball").boost, 1e-6);
	}

	@Test
	void balanceDefaultsMigrationAndClamping() {
		MageArenaConfig old = new MageArenaConfig();
		old.balanceDefaultsVersion = 0;
		old.spells.doom.cooldownSeconds = 60.0;
		old.spells.doom.damagePerSecond = 6.0;
		old.spells.freeze.baseDamage = 4.0;
		List<String> migrated = ConfigValidator.migrateBalance(old);
		assertEquals(3, migrated.size());
		assertEquals(ConfigValidator.BALANCE_DEFAULTS_VERSION, old.balanceDefaultsVersion);
		assertEquals(50.0, old.spells.doom.cooldownSeconds, 1e-6);
		assertEquals(7.0, old.spells.doom.damagePerSecond, 1e-6);
		assertEquals(5.0, old.spells.freeze.baseDamage, 1e-6);
		// v9 voice defaults remain untouched by balance migration.
		assertEquals(0.16, old.voice.spells.get("doom").threshold, 1e-6);
		assertEquals(0.6, old.voice.spells.get("doom").boost, 1e-6);
		assertEquals(0.08, old.voice.spells.get("rock").threshold, 1e-6);

		// Player-customized values are never overwritten by balance migration.
		MageArenaConfig custom = new MageArenaConfig();
		custom.balanceDefaultsVersion = 0;
		custom.spells.doom.cooldownSeconds = 42.0;
		custom.spells.doom.damagePerSecond = 9.0;
		custom.spells.freeze.baseDamage = 6.5;
		assertTrue(ConfigValidator.migrateBalance(custom).isEmpty());
		assertEquals(42.0, custom.spells.doom.cooldownSeconds, 1e-6);
		assertEquals(9.0, custom.spells.doom.damagePerSecond, 1e-6);
		assertEquals(6.5, custom.spells.freeze.baseDamage, 1e-6);

		// Clamping of new override and visual scale fields.
		MageArenaConfig bad = new MageArenaConfig();
		bad.fx.fireballLevel3CoreScale = 9.0;
		bad.spells.fireBall.manaCostLevel3 = 999;
		bad.spells.darkBlast.manaCostLevel3 = -5;
		bad.spells.magicMissile.damageMultLevel2 = 9.0;
		bad.spells.thunderbolt.damageMultLevel3 = Double.NaN;
		ConfigValidator.sanitize(bad);
		assertEquals(1.5, bad.fx.fireballLevel3CoreScale, 1e-6);
		assertEquals(200, bad.spells.fireBall.manaCostLevel3);
		assertEquals(-1, bad.spells.darkBlast.manaCostLevel3);
		assertEquals(4.0, bad.spells.magicMissile.damageMultLevel2, 1e-6);
		assertEquals(-1.0, bad.spells.thunderbolt.damageMultLevel3, 1e-6);
	}

	@Test
	void mirrorPhraseMigrationAddsOnlyAMissingEntry() {
		MageArenaConfig old = new MageArenaConfig();
		old.voice.voiceDefaultsVersion = 9;
		old.voice.spells.remove("mirror_mirror");
		old.voice.spells.get("fire_ball").threshold = 0.33;

		List<String> warnings = ConfigValidator.migrateVoice(old);
		assertEquals(1, warnings.size(), "only the missing S14 phrase should be reported");
		assertTrue(old.voice.spells.containsKey("mirror_mirror"));
		assertEquals(0.33, old.voice.spells.get("fire_ball").threshold, 1e-6,
				"existing keyword calibration must be preserved");
		assertEquals(ConfigValidator.VOICE_DEFAULTS_VERSION, old.voice.voiceDefaultsVersion);
	}

	private static MageArenaConfig withFireBallVoice(double threshold, double boost) {
		MageArenaConfig c = new MageArenaConfig();
		c.voice.spells.get("fire_ball").threshold = threshold;
		c.voice.spells.get("fire_ball").boost = boost;
		return c;
	}
}
