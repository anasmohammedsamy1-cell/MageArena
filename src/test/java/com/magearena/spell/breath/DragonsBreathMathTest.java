package com.magearena.spell.breath;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DragonsBreathMathTest {
	@Test
	void durationsAndCloudPoolFollowSpecLevels() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		assertEquals(40, DragonsBreathMath.durationTicks(SpellLevel.I, cfg));
		assertEquals(60, DragonsBreathMath.durationTicks(SpellLevel.II, cfg));
		assertEquals(80, DragonsBreathMath.durationTicks(SpellLevel.III, cfg));
		assertEquals(80, DragonsBreathMath.cloudDurationTicks(cfg));

		assertFalse(DragonsBreathMath.cloudDealsDamage(SpellLevel.I));
		assertFalse(DragonsBreathMath.cloudDealsDamage(SpellLevel.II));
		assertTrue(DragonsBreathMath.cloudDealsDamage(SpellLevel.III));
	}

	@Test
	void coneWidensAndRangeIncreasesWithLevel() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		assertTrue(DragonsBreathMath.halfAngleDegrees(SpellLevel.II, cfg)
				> DragonsBreathMath.halfAngleDegrees(SpellLevel.I, cfg));
		assertTrue(DragonsBreathMath.halfAngleDegrees(SpellLevel.III, cfg)
				>= DragonsBreathMath.halfAngleDegrees(SpellLevel.II, cfg));
		assertTrue(DragonsBreathMath.range(SpellLevel.II, cfg)
				> DragonsBreathMath.range(SpellLevel.I, cfg));
		assertTrue(DragonsBreathMath.range(SpellLevel.III, cfg)
				>= DragonsBreathMath.range(SpellLevel.II, cfg));
	}

	@Test
	void damageIsDistributedAcrossPulsesAndRespectsMultiplierCap() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		MageArenaConfig.Levels levels = new MageArenaConfig.Levels();
		int duration = DragonsBreathMath.durationTicks(SpellLevel.I, cfg);
		int pulses = DragonsBreathMath.pulseCount(duration, cfg.tickInterval);
		float perPulse = DragonsBreathMath.damagePerPulse(cfg.totalDamage, SpellLevel.I, levels, 4.0, duration, cfg.tickInterval);
		assertTrue(perPulse < cfg.totalDamage, "Cone must never deal full total damage in a single pulse");
		assertEquals(cfg.totalDamage, perPulse * pulses, 0.01);

		// Cap enforced even if config level multiplier is higher than damageMultiplierCap.
		levels.damageLevel3 = 10.0;
		int dur3 = DragonsBreathMath.durationTicks(SpellLevel.III, cfg);
		int pulses3 = DragonsBreathMath.pulseCount(dur3, cfg.tickInterval);
		float perPulse3 = DragonsBreathMath.damagePerPulse(cfg.totalDamage, SpellLevel.III, levels, 4.0, dur3, cfg.tickInterval);
		assertEquals(cfg.totalDamage * 4.0, perPulse3 * pulses3, 0.05);
	}

	@Test
	void coneGeometryIncludesForwardTargetsAndRejectsBehindOrFar() {
		assertTrue(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 0, 0, 5, 8.0, 26.0));
		assertTrue(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 1.8, 0, 5, 8.0, 26.0));
		// Outside narrow Level I cone, inside wider Level II cone
		assertFalse(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 3.8, 0, 5, 10.0, 26.0));
		assertTrue(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 3.8, 0, 5, 10.0, 40.0));
		// Behind caster or out of range
		assertFalse(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 0, 0, -2, 8.0, 45.0));
		assertFalse(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 0, 0, 9.5, 8.0, 45.0));
	}

	@Test
	void poolDamagePerPulseScalesWithInterval() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		assertEquals(0.75F, DragonsBreathMath.poolDamagePerPulse(3.0, 5), 0.001F);
		assertEquals(1.5F, DragonsBreathMath.poolDamagePerPulse(3.0, 10), 0.001F);
		int cloudTicks = DragonsBreathMath.cloudDurationTicks(cfg);
		int pulses = DragonsBreathMath.pulseCount(cloudTicks, cfg.tickInterval);
		assertEquals(16, pulses);
		assertEquals(12.0F, DragonsBreathMath.poolDamagePerPulse(cfg.poolDamagePerSecond, cfg.tickInterval) * pulses, 0.01F);
	}

	@Test
	void coneFxOriginShiftsForwardAndBelowEyesForVisibility() {
		double[] origin = DragonsBreathMath.coneFxOrigin(
				0.0, 64.0, 0.0, 0.0, 0.0, 2.0,
				DragonsBreathMath.CONE_FX_FORWARD_OFFSET,
				DragonsBreathMath.CONE_FX_DOWN_OFFSET);
		assertEquals(0.0, origin[0], 1e-6);
		assertEquals(64.0 - DragonsBreathMath.CONE_FX_DOWN_OFFSET, origin[1], 1e-6);
		assertEquals(DragonsBreathMath.CONE_FX_FORWARD_OFFSET, origin[2], 1e-6);
	}

	@Test
	void coneFxSamplesWidenWithDistanceAndLevelAndRespectLimits() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		double rNear = DragonsBreathMath.coneRadiusAt(2.0, cfg.coneHalfAngleLevel1);
		double rFar = DragonsBreathMath.coneRadiusAt(8.0, cfg.coneHalfAngleLevel1);
		assertTrue(rFar > rNear * 3.5, "Cone radius must widen linearly with distance");

		double rL1 = DragonsBreathMath.coneRadiusAt(8.0, DragonsBreathMath.halfAngleDegrees(SpellLevel.I, cfg));
		double rL2 = DragonsBreathMath.coneRadiusAt(8.0, DragonsBreathMath.halfAngleDegrees(SpellLevel.II, cfg));
		double rL3 = DragonsBreathMath.coneRadiusAt(8.0, DragonsBreathMath.halfAngleDegrees(SpellLevel.III, cfg));
		assertTrue(rL2 > rL1, "Level II cone must visibly widen beyond Level I");
		assertTrue(rL3 >= rL2, "Level III cone must be at least as wide as Level II");

		var samplesL1 = DragonsBreathMath.sampleCone(0, 0, 8, 8.0, cfg.coneHalfAngleLevel1, 22, 0.0, false);
		var samplesL3 = DragonsBreathMath.sampleCone(0, 0, 11, 11.0, cfg.coneHalfAngleLevel3, 42, 0.0, false);
		var samplesReduced = DragonsBreathMath.sampleCone(0, 0, 8, 8.0, cfg.coneHalfAngleLevel1, 10, 0.0, true);
		assertFalse(samplesL1.isEmpty(), "Level I cone must emit particles");
		assertTrue(samplesL1.size() <= 22, "Sample count must obey requested cap");
		assertTrue(samplesL3.size() <= 42 && samplesL3.size() > samplesL1.size(),
				"Level III cone must emit denser samples within its cap");
		assertTrue(!samplesReduced.isEmpty() && samplesReduced.size() <= 10,
				"reduceMotion cone must stay visible while honoring reduced count");

		double maxSpreadNear = samplesL1.stream()
				.filter(p -> p.oz() < 3.0)
				.mapToDouble(p -> Math.hypot(p.ox(), p.oy()))
				.max().orElse(0.0);
		double maxSpreadFar = samplesL1.stream()
				.filter(p -> p.oz() > 6.0)
				.mapToDouble(p -> Math.hypot(p.ox(), p.oy()))
				.max().orElse(0.0);
		assertTrue(maxSpreadFar > maxSpreadNear, "Sampled cone particles must widen along forward distance");
		assertEquals(2, DragonsBreathMath.CONE_FX_INTERVAL_TICKS);
	}

	@Test
	void epicLevel3ConeIncludesAllLayersWidensAndHonorsCaps() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		var epic = DragonsBreathMath.sampleEpicLevel3Cone(
				0, 0, 11, 11.0, cfg.coneHalfAngleLevel3,
				DragonsBreathMath.EPIC_LEVEL3_MAX_PARTICLES, 1.2, false);
		assertFalse(epic.isEmpty(), "Epic Level III cone must emit particles");
		assertTrue(epic.size() <= DragonsBreathMath.EPIC_LEVEL3_MAX_PARTICLES,
				"Epic Level III cone must obey EPIC_LEVEL3_MAX_PARTICLES");

		var layers = java.util.EnumSet.noneOf(DragonsBreathMath.BreathLayer.class);
		for (var pt : epic) {
			layers.add(pt.layer());
		}
		assertEquals(DragonsBreathMath.BreathLayer.values().length, layers.size(),
				"Epic Level III cone must contain all 6 visual layers in normal mode");

		double maxSpreadNear = epic.stream()
				.filter(p -> p.oz() < 3.5)
				.mapToDouble(p -> Math.hypot(p.ox(), p.oy()))
				.max().orElse(0.0);
		double maxSpreadFar = epic.stream()
				.filter(p -> p.oz() > 7.5)
				.mapToDouble(p -> Math.hypot(p.ox(), p.oy()))
				.max().orElse(0.0);
		assertTrue(maxSpreadFar > maxSpreadNear, "Epic Level III cone must widen along forward distance");

		var reduced = DragonsBreathMath.sampleEpicLevel3Cone(
				0, 0, 11, 11.0, cfg.coneHalfAngleLevel3,
				DragonsBreathMath.EPIC_LEVEL3_REDUCED_PARTICLES, 1.2, true);
		assertTrue(!reduced.isEmpty() && reduced.size() <= DragonsBreathMath.EPIC_LEVEL3_REDUCED_PARTICLES,
				"reduceMotion Level III cone must stay visible while honoring reduced cap");
		assertEquals(2, DragonsBreathMath.LEVEL3_CLOUD_FX_INTERVAL_TICKS);
	}
}
