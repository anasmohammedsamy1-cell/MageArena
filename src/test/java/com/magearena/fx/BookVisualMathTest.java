package com.magearena.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookVisualMathTest {
	@Test
	void idleIsFullBrightAndWhiteAndSlightlyCracked() {
		int light = BookVisualMath.packedBookLight(CastSequence.Sample.IDLE, 0.0);
		assertEquals(0x00F000F0, light);
		assertEquals(0xFFFFFFFF, BookVisualMath.bookTintArgb(CastSequence.Sample.IDLE, 0.0, SpellBookPalette.forSpell("magic_missile")));
		assertTrue(BookVisualMath.modelOpenness(CastSequence.Sample.IDLE) > 0.0F);
		assertTrue(BookVisualMath.modelOpenness(CastSequence.Sample.IDLE) < 0.2F);
	}

	@Test
	void cooldownDimsBothLightAndTint() {
		int readyLight = BookVisualMath.packedBookLight(CastSequence.Sample.IDLE, 0.0);
		int dimLight = BookVisualMath.packedBookLight(CastSequence.Sample.IDLE, CastSequence.MAX_COOLDOWN_DIM);
		assertTrue((dimLight & 0xFF) < (readyLight & 0xFF));

		int dimTint = BookVisualMath.bookTintArgb(CastSequence.Sample.IDLE, CastSequence.MAX_COOLDOWN_DIM, SpellBookPalette.forSpell("magic_missile"));
		int dimR = (dimTint >> 16) & 0xFF;
		assertTrue(dimR < 220 && dimR > 100);
	}

	@Test
	void fizzleDarkensWithBurntWarmTint() {
		CastSequence.Sample fizzle = CastSequence.sampleFizzle(0.05);
		int light = BookVisualMath.packedBookLight(fizzle, 0.0);
		int tint = BookVisualMath.bookTintArgb(fizzle, 0.0, SpellBookPalette.forSpell("magic_missile"));
		int r = (tint >> 16) & 0xFF;
		int b = tint & 0xFF;
		assertTrue((light & 0xFF) < 0xF0);
		assertTrue(r > b, "burnt-edge fizzle tint should be warmer than blue channel");
	}

	@Test
	void pageFlipProducesAnimatedNormalizedFlips() {
		CastSequence.Sample flipA = CastSequence.sampleCast(0.22, 1, 3, false);
		CastSequence.Sample flipB = CastSequence.sampleCast(0.32, 1, 3, false);
		float[] a = BookVisualMath.modelPageFlips(flipA);
		float[] b = BookVisualMath.modelPageFlips(flipB);
		assertTrue(a[0] >= 0.0F && a[0] < 1.0F);
		assertTrue(a[1] >= 0.0F && a[1] < 1.0F);
		assertTrue(Math.abs(a[0] - b[0]) > 0.01F || Math.abs(a[1] - b[1]) > 0.01F);
		assertTrue(BookVisualMath.modelOpenness(flipB) > BookVisualMath.modelOpenness(CastSequence.Sample.IDLE));
	}

	@Test
	void chargeOpensFullyAndReachesFullBright() {
		CastSequence.Sample midCharge = CastSequence.sampleCast(0.62, 2, 3, false);
		assertEquals((float) BookVisualMath.MAX_OPENNESS, BookVisualMath.modelOpenness(midCharge), 1e-4F);
		int dimmedIdle = BookVisualMath.packedBookLight(CastSequence.Sample.IDLE, 0.5);
		int midChargeLight = BookVisualMath.packedBookLight(midCharge, 0.5);
		assertTrue((midChargeLight & 0xFF) > (dimmedIdle & 0xFF));

		CastSequence.Sample peakCharge = CastSequence.sampleCast(0.69, 2, 3, false);
		assertEquals(0x00F000F0, BookVisualMath.packedBookLight(peakCharge, 0.5));
	}

	@Test
	void keepOpenAfterCastKeepsIdleOpennessAtTarget() {
		float closedIdle = BookVisualMath.modelOpenness(CastSequence.Sample.IDLE, 0.08, 1.0, false);
		float stayOpenIdle = BookVisualMath.modelOpenness(CastSequence.Sample.IDLE, 0.08, 1.0, true);
		assertEquals((float) (0.08 * BookVisualMath.MAX_OPENNESS), closedIdle, 1e-4F);
		assertEquals((float) BookVisualMath.MAX_OPENNESS, stayOpenIdle, 1e-4F);
	}

	@Test
	void holdOpenAnimationUnfoldsSmoothlyFromClosedToOpen() {
		assertEquals(0.0, BookVisualMath.holdOpenProgress(0.0, 0.42), 1e-6);
		double mid = BookVisualMath.holdOpenProgress(0.21, 0.42);
		assertTrue(mid > 0.4 && mid < 0.6);
		assertEquals(1.0, BookVisualMath.holdOpenProgress(0.42, 0.42), 1e-6);
		assertEquals(1.0, BookVisualMath.holdOpenProgress(1.5, 0.42), 1e-6);

		float justEquipped = BookVisualMath.modelOpenness(CastSequence.Sample.IDLE, 0.08, 1.0, false, 0.0, true);
		float halfOpen = BookVisualMath.modelOpenness(CastSequence.Sample.IDLE, 0.08, 1.0, false, 0.5, true);
		float fullyHeld = BookVisualMath.modelOpenness(CastSequence.Sample.IDLE, 0.08, 1.0, false, 1.0, true);
		assertEquals(0.0F, justEquipped, 1e-4F);
		assertTrue(halfOpen > 0.4F && halfOpen < 0.8F);
		assertEquals((float) BookVisualMath.MAX_OPENNESS, fullyHeld, 1e-4F);
	}

	@Test
	void pageTextureSwapsAtFlipMidpointAndStopsOnTargetPage() {
		CastSequence.Sample flash = CastSequence.sampleCast(0.05, 1, 0, false);
		CastSequence.Sample flipEarly = CastSequence.sampleCast(0.20, 1, 0, false);
		CastSequence.Sample flipLate = CastSequence.sampleCast(0.45, 1, 0, false);
		CastSequence.Sample charge = CastSequence.sampleCast(0.60, 1, 0, false);
		CastSequence.Sample fizzle = CastSequence.sampleFizzle(0.10);

		assertEquals("magic_missile", BookVisualMath.displayedSpellId("magic_missile", "fire_ball", flash));
		assertEquals("magic_missile", BookVisualMath.displayedSpellId("magic_missile", "fire_ball", flipEarly));
		assertEquals("fire_ball", BookVisualMath.displayedSpellId("magic_missile", "fire_ball", flipLate));
		assertEquals("fire_ball", BookVisualMath.displayedSpellId("magic_missile", "fire_ball", charge));
		assertEquals("fire_ball", BookVisualMath.displayedSpellId("magic_missile", "fire_ball", CastSequence.Sample.IDLE));
		assertEquals("magic_missile", BookVisualMath.displayedSpellId("magic_missile", "fire_ball", fizzle));
	}

	@Test
	void pageFlipSettlesSmoothlyOntoRestingSpread() {
		CastSequence.Sample endOfFlip = CastSequence.sampleCast(0.499, 1, 3, false);
		float[] settled = BookVisualMath.modelPageFlips(endOfFlip);
		assertEquals(0.05F, settled[0], 0.02F);
		assertEquals(0.95F, settled[1], 0.02F);
	}

	@Test
	void entrySlideAndZTiltEaseFromLoweredFortyFiveDegreesToRest() {
		assertEquals(BookVisualMath.ENTRY_START_Y_OFFSET, BookVisualMath.entrySlideY(0.0, false), 1e-6);
		assertEquals(45.0, BookVisualMath.entryTiltZDegrees(0.0, false), 1e-6);
		assertEquals(0.0, BookVisualMath.entrySlideY(1.0, false), 1e-6);
		assertEquals(0.0, BookVisualMath.entryTiltZDegrees(1.0, false), 1e-6);
		assertEquals(0.0, BookVisualMath.entrySlideY(0.0, true), 1e-6);
		assertEquals(0.0, BookVisualMath.entryTiltZDegrees(0.0, true), 1e-6);
	}

	@Test
	void handFlourishSettlesAndOrganicDriftStaysSubtle() {
		double[] start = BookVisualMath.handOpenFlourish(0.0, false);
		double[] end = BookVisualMath.handOpenFlourish(1.0, false);
		assertTrue(start[0] < -0.1 && start[3] > 20.0);
		for (double v : end) {
			assertEquals(0.0, v, 1e-5);
		}
		double[] o1 = BookVisualMath.organicHandAngles(1.3, false);
		double[] o2 = BookVisualMath.organicHandAngles(2.7, false);
		assertTrue(Math.abs(o1[0] - o2[0]) > 0.01 || Math.abs(o1[1] - o2[1]) > 0.01);
		double[] reduced = BookVisualMath.organicHandAngles(1.3, true);
		assertEquals(0.0, reduced[0], 1e-6);
		assertEquals(0.0, reduced[1], 1e-6);
		assertEquals(0.0, reduced[2], 1e-6);
	}

	@Test
	void sprintPageFlutterRipplesOpenPagesWithoutOverridingCastFlip() {
		float[] idle = BookVisualMath.modelPageFlips(CastSequence.Sample.IDLE, true, 1.0, 0.0, false);
		float[] sprint = BookVisualMath.modelPageFlips(CastSequence.Sample.IDLE, true, 1.25, 1.0, false);
		assertEquals(0.05F, idle[0], 1e-4F);
		assertEquals(0.95F, idle[1], 1e-4F);
		assertTrue(sprint[0] >= 0.05F && sprint[0] < 0.99F);
		assertTrue(sprint[1] <= 0.95F && sprint[1] > 0.01F);
		assertTrue(sprint[0] > idle[0] || sprint[1] < idle[1]);

		float[] reduced = BookVisualMath.sprintPageFlutter(1.25, 1.0, true);
		assertEquals(0.0F, reduced[0], 1e-6F);
		assertEquals(0.0F, reduced[1], 1e-6F);
		assertEquals(0.0F, reduced[2], 1e-6F);
	}

	@Test
	void handAndWorldBookGlowLightBrightenDarkAreasWithoutDimmingDaylight() {
		int darkCave = (0 << 20) | (0 << 4);
		int boosted = BookVisualMath.boostHandLight(darkCave, CastSequence.Sample.IDLE, 0.0, true);
		assertTrue(((boosted >>> 4) & 0xF) >= 11);

		int brightDay = (15 << 20) | (14 << 4);
		int keptDay = BookVisualMath.boostHandLight(brightDay, CastSequence.Sample.IDLE, 0.5, true);
		assertEquals(15, (keptDay >>> 20) & 0xF);
		assertEquals(14, (keptDay >>> 4) & 0xF);

		CastSequence.Sample peak = CastSequence.sampleCast(0.69, 3, 3, false);
		assertEquals(15, BookVisualMath.bookBlockLightLevel(peak, 0.0));
	}

	@Test
	void bookAndHandGlowFadeInSmoothlyWithHoldOpenProgress() {
		int darkCave = (0 << 20) | (0 << 4);
		assertEquals(0, (BookVisualMath.packedBookLight(darkCave, CastSequence.Sample.IDLE, 0.0, 0.0) >>> 4) & 0xF);
		int midBook = (BookVisualMath.packedBookLight(darkCave, CastSequence.Sample.IDLE, 0.0, 0.5) >>> 4) & 0xF;
		assertTrue(midBook > 0 && midBook < 15);
		assertEquals(0x00F000F0, BookVisualMath.packedBookLight(darkCave, CastSequence.Sample.IDLE, 0.0, 1.0));

		assertEquals(0, (BookVisualMath.boostHandLight(darkCave, CastSequence.Sample.IDLE, 0.0, true, 0.0) >>> 4) & 0xF);
		int midHand = (BookVisualMath.boostHandLight(darkCave, CastSequence.Sample.IDLE, 0.0, true, 0.5) >>> 4) & 0xF;
		assertTrue(midHand > 0 && midHand < 11);
		assertTrue(((BookVisualMath.boostHandLight(darkCave, CastSequence.Sample.IDLE, 0.0, true, 1.0) >>> 4) & 0xF) >= 11);

		SpellBookPalette.Entry palette = SpellBookPalette.forSpell("magic_missile");
		int closedTint = BookVisualMath.bookTintArgb(CastSequence.Sample.IDLE, 0.0, palette, 0.35, 0.0);
		int openTint = BookVisualMath.bookTintArgb(CastSequence.Sample.IDLE, 0.0, palette, 0.35, 1.0);
		assertTrue(((closedTint >>> 16) & 0xFF) < ((openTint >>> 16) & 0xFF));
		assertEquals(0xFFFFFFFF, openTint);
	}

	@Test
	void dynamicWorldLightRampsUpOnEquipPulsesOnCastAndFadesOutOnUnequip() {
		int equipStart = BookVisualMath.dynamicWorldLightLevel(0, 12, -1, 4, 16, 11, 15);
		int equipMid = BookVisualMath.dynamicWorldLightLevel(6, 12, -1, 4, 16, 11, 15);
		int equipDone = BookVisualMath.dynamicWorldLightLevel(12, 12, -1, 4, 16, 11, 15);
		assertEquals(0, equipStart);
		assertTrue(equipMid > 0 && equipMid < 11);
		assertEquals(11, equipDone);

		int castStart = BookVisualMath.dynamicWorldLightLevel(20, 12, 0, 4, 16, 11, 15);
		int castRise = BookVisualMath.dynamicWorldLightLevel(20, 12, 2, 4, 16, 11, 15);
		int castPeak = BookVisualMath.dynamicWorldLightLevel(20, 12, 4, 4, 16, 11, 15);
		int castFall = BookVisualMath.dynamicWorldLightLevel(20, 12, 12, 4, 16, 11, 15);
		int castEnd = BookVisualMath.dynamicWorldLightLevel(20, 12, 20, 4, 16, 11, 15);
		assertEquals(11, castStart);
		assertTrue(castRise > 11 && castRise < 15);
		assertEquals(15, castPeak);
		assertTrue(castFall > 11 && castFall < 15);
		assertEquals(11, castEnd);

		assertEquals(11, BookVisualMath.dynamicWorldFadeOutLevel(11, 0, 8));
		int fadeMid = BookVisualMath.dynamicWorldFadeOutLevel(11, 4, 8);
		assertTrue(fadeMid > 0 && fadeMid < 11);
		assertEquals(0, BookVisualMath.dynamicWorldFadeOutLevel(11, 8, 8));
	}
}
