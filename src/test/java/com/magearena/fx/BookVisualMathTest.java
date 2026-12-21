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
}
