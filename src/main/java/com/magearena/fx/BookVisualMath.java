package com.magearena.fx;

/**
 * Pure presentation math shared by the first-person and third-person 3D Spell Book renderers (spec 04).
 * Free of Minecraft types so every light, tint, openness, and page-flip curve is unit-tested with JUnit.
 */
public final class BookVisualMath {
	/** Vanilla BookModel openness ceiling used by the enchanting table book. */
	public static final double MAX_OPENNESS = 1.2;

	private BookVisualMath() {
	}

	/**
	 * Packed Minecraft lightmap coordinate (block light and sky light equal) reflecting cast glow burst,
	 * cooldown dimming, and burnt-edge fizzle darkening.
	 */
	public static int packedBookLight(CastSequence.Sample cast, double cooldownDim) {
		double level = 1.0 - BookMath.clamp(cooldownDim, 0.0, 1.0);
		if (cast.phase() == CastSequence.Phase.FIZZLE) {
			level = Math.max(0.25, level - 0.55 * cast.fizzleBurn());
		} else if (cast.glowIntensity() > 0.0) {
			level = Math.max(level, 0.7 + 0.3 * cast.glowIntensity());
		}
		int l = (int) Math.round(BookMath.clamp(level * 15.0, 4.0, 15.0));
		return (l << 20) | (l << 4);
	}

	/**
	 * ARGB tint multiplier applied to the 3D {@code spell_book_3d.png} model:
	 * <ul>
	 *   <li>Idle / ready: opaque white ({@code 0xFFFFFFFF}) so the purple/gold texture reads verbatim.</li>
	 *   <li>Cooldown: smoothly dims brightness down by up to {@code 45%} so cooled-down pages look spent.</li>
	 *   <li>Cast flash / charge / release: softly tints toward the active spell's palette colour.</li>
	 *   <li>Fizzle: applies a charred warm-dark burnt-edge tint peaking at the fizzle start.</li>
	 * </ul>
	 */
	public static int bookTintArgb(CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette) {
		return bookTintArgb(cast, cooldownDim, palette, 0.35);
	}

	public static int bookTintArgb(CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette,
			double glowBlend) {
		double dim = BookMath.clamp(cooldownDim, 0.0, 1.0);
		double r = 1.0 - dim * 0.45;
		double g = 1.0 - dim * 0.45;
		double b = 1.0 - dim * 0.40;

		if (cast.phase() == CastSequence.Phase.FIZZLE) {
			double burn = BookMath.clamp(cast.fizzleBurn(), 0.0, 1.0);
			r = lerp(r, 0.42, burn * 0.75);
			g = lerp(g, 0.20, burn * 0.85);
			b = lerp(b, 0.16, burn * 0.90);
		} else if (cast.glowIntensity() > 0.0 && palette != null) {
			double glow = BookMath.clamp(cast.glowIntensity(), 0.0, 1.0);
			// Blend lightly toward spell accent so the purple/gold binding stays recognisable.
			double blend = BookMath.clamp(glowBlend, 0.0, 1.0) * glow;
			double pr = 0.55 + 0.45 * palette.primaryR();
			double pg = 0.55 + 0.45 * palette.primaryG();
			double pb = 0.55 + 0.45 * palette.primaryB();
			r = lerp(1.0, pr, blend);
			g = lerp(1.0, pg, blend);
			b = lerp(1.0, pb, blend);
		}

		int ri = (int) Math.round(BookMath.clamp(r, 0.0, 1.0) * 255.0);
		int gi = (int) Math.round(BookMath.clamp(g, 0.0, 1.0) * 255.0);
		int bi = (int) Math.round(BookMath.clamp(b, 0.0, 1.0) * 255.0);
		return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
	}

	/**
	 * Maps {@link CastSequence.Sample#openAmount()} (0..1) into vanilla {@code BookModel} openness (0..{@value #MAX_OPENNESS}).
	 * Idle keeps a subtle 0.08 crack so the floating book reads as alive rather than a rigid brick.
	 */
	public static float modelOpenness(CastSequence.Sample cast) {
		return modelOpenness(cast, 0.08, 1.0, false);
	}

	/**
	 * Maps cast state and open settings into vanilla {@code BookModel} openness.
	 * When {@code keepOpenNow} is true (after finishing a cast with stay-open enabled), the book stays open
	 * at {@code castOpen} instead of closing back down to {@code idleOpen}.
	 */
	public static float modelOpenness(CastSequence.Sample cast, double idleOpen, double castOpen, boolean keepOpenNow) {
		double idle = BookMath.clamp(idleOpen, 0.0, 1.0);
		double openTarget = BookMath.clamp(castOpen, 0.0, 1.0);
		double raw;
		if (cast.phase() == CastSequence.Phase.IDLE) {
			raw = keepOpenNow ? openTarget : idle;
		} else if (cast.phase() == CastSequence.Phase.FIZZLE) {
			raw = Math.max(keepOpenNow ? openTarget : idle, BookMath.clamp(cast.openAmount(), 0.0, 1.0));
		} else {
			raw = Math.max(keepOpenNow ? openTarget : idle, BookMath.clamp(cast.openAmount(), 0.0, 1.0));
		}
		return (float) (raw * MAX_OPENNESS);
	}

	/**
	 * Returns the two vanilla {@code BookModel} page-flip angles ({@code [pageFlip1, pageFlip2]}, in [0..1]).
	 * Both stay neatly tucked while idle/closed and sweep rapidly across pages during {@link CastSequence.Phase#PAGE_FLIP}.
	 */
	public static float[] modelPageFlips(CastSequence.Sample cast) {
		if (cast.phase() == CastSequence.Phase.PAGE_FLIP) {
			double pos = cast.flipPosition();
			float f1 = (float) frac(pos);
			float f2 = (float) frac(pos + 0.5);
			return new float[]{f1, f2};
		}
		if (cast.openAmount() > 0.25) {
			// Settled open spread after flipping to the spell's page.
			return new float[]{0.05F, 0.95F};
		}
		return new float[]{0.0F, 0.0F};
	}

	private static double frac(double v) {
		double f = v - Math.floor(v);
		return f < 0.0 ? f + 1.0 : f;
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}
}
