package com.magearena.world.flag;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagChainMathTest {
	@Test
	void chainIsDeterministicForSameSeedAndSpawn() {
		FlagChainMath.ChainParams params = FlagChainMath.ChainParams.defaults();
		FlagChainMath.BiomeFinder fake = (idx, dim, tx, tz, r, step) ->
				new FlagChainMath.BiomeMatch(tx + idx * 5, 70, tz - idx * 3, "fake:" + idx);

		List<FlagSite> a = FlagChainMath.generateChain(123456789L, 0, 64, 0, params, fake);
		List<FlagSite> b = FlagChainMath.generateChain(123456789L, 0, 64, 0, params, fake);
		assertEquals(a, b);
		assertEquals(5, a.size());
	}

	@Test
	void firstFlagAndSpacingRespectSpecRanges() {
		FlagChainMath.ChainParams params = FlagChainMath.ChainParams.defaults();
		FlagChainMath.BiomeFinder exact = (idx, dim, tx, tz, r, step) ->
				new FlagChainMath.BiomeMatch(tx, 68, tz, "fake:" + idx);

		List<FlagSite> sites = FlagChainMath.generateChain(42L, 0, 64, 0, params, exact);
		FlagSite f1 = sites.get(0);
		double d1 = FlagChainMath.distance2d(0, 0, f1.x(), f1.z());
		assertTrue(d1 >= 1500.0 && d1 <= 2500.0, "Flag 1 distance out of range: " + d1);

		FlagSite f2 = sites.get(1);
		double d12 = FlagChainMath.distance2d(f1.x(), f1.z(), f2.x(), f2.z());
		assertTrue(d12 >= 1750.0 && d12 <= 2250.0, "Flag 1->2 spacing out of range: " + d12);

		FlagSite f4 = sites.get(3);
		assertEquals(FlagDefinition.NETHER_ID, f4.dimensionId());
		double d4 = FlagChainMath.distance2d(0, 0, f4.x(), f4.z());
		assertTrue(d4 >= 700.0 && d4 <= 900.0, "Nether Flag 4 distance out of range: " + d4);
	}

	@Test
	void configAllowsTwoNetherFlags() {
		FlagChainMath.ChainParams params = new FlagChainMath.ChainParams(
				1500, 2500, 2000, 250, 2, 700, 900, 2048, 32);
		List<FlagSite> sites = FlagChainMath.generateChain(99L, 0, 64, 0, params, null);
		long netherCount = sites.stream().filter(s -> FlagDefinition.NETHER_ID.equals(s.dimensionId())).count();
		assertEquals(2L, netherCount);
		assertTrue(sites.stream().allMatch(FlagSite::biomeFallback));
	}

	@Test
	void netherCompassAlwaysSelectsFlagFourInTwoNetherLayout() {
		FlagChainMath.ChainParams params = new FlagChainMath.ChainParams(
				1500, 2500, 2000, 250, 2, 700, 900, 2048, 32);
		List<FlagSite> sites = FlagChainMath.generateChain(99L, 0, 64, 0, params, null);
		Map<String, Integer> beforeFour = Map.of("flag_1", 1, "flag_2", 1);
		var resolution = FlagChainMath.resolveCompassTarget(
				sites, beforeFour, FlagDefinition.NETHER_ID, true);
		assertEquals(FlagChainMath.CompassResolution.Status.TRACKING, resolution.status());
		assertEquals(4, resolution.flagIndex(), "Flag 3 must not replace the dedicated Flag 4 target");
	}

	@Test
	void gateRequiresPreviousFlagProgress() {
		assertTrue(FlagChainMath.canEnterDungeon(1, Map.of()));
		assertFalse(FlagChainMath.canEnterDungeon(2, Map.of()));
		assertTrue(FlagChainMath.canEnterDungeon(2, Map.of("flag_1", 1)));
		assertFalse(FlagChainMath.canEnterDungeon(5, Map.of("flag_1", 1, "flag_2", 1, "flag_3", 1)));
		assertTrue(FlagChainMath.canEnterDungeon(5, Map.of("flag_4", 1)));
	}

	@Test
	void compassHandlesCrossDimensionAndNetherOnlyRules() {
		List<FlagSite> sites = FlagChainMath.generateChain(77L, 0, 64, 0, FlagChainMath.ChainParams.defaults(), null);

		var r1 = FlagChainMath.resolveCompassTarget(sites, Map.of(), FlagDefinition.OVERWORLD_ID, false);
		assertEquals(FlagChainMath.CompassResolution.Status.TRACKING, r1.status());
		assertEquals(1, r1.flagIndex());

		Map<String, Integer> after3 = Map.of("flag_1", 1, "flag_2", 1, "flag_3", 1);
		var r4Ow = FlagChainMath.resolveCompassTarget(sites, after3, FlagDefinition.OVERWORLD_ID, false);
		assertEquals(FlagChainMath.CompassResolution.Status.BEYOND_PORTAL, r4Ow.status());
		assertEquals(4, r4Ow.flagIndex());

		var rNetherInOw = FlagChainMath.resolveCompassTarget(sites, after3, FlagDefinition.OVERWORLD_ID, true);
		assertEquals(FlagChainMath.CompassResolution.Status.REQUIRES_NETHER, rNetherInOw.status());

		var rNether = FlagChainMath.resolveCompassTarget(sites, after3, FlagDefinition.NETHER_ID, true);
		assertEquals(FlagChainMath.CompassResolution.Status.TRACKING, rNether.status());
		assertEquals(4, rNether.flagIndex());

		Map<String, Integer> all = Map.of("flag_1", 1, "flag_2", 1, "flag_3", 1, "flag_4", 1, "flag_5", 1);
		var rDone = FlagChainMath.resolveCompassTarget(sites, all, FlagDefinition.OVERWORLD_ID, false);
		assertEquals(FlagChainMath.CompassResolution.Status.ALL_CAPTURED, rDone.status());
	}
}
