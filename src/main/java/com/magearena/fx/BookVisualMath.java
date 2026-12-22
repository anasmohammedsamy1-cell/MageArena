package com.magearena.fx;

/**
 * Pure presentation math shared by the first-person and third-person 3D Spell Book renderers (spec 04).
 * Free of Minecraft types so every light, tint, openness, and page-flip curve is unit-tested with JUnit.
 */
public final class BookVisualMath {
	/** Vanilla BookModel openness ceiling used by the enchanting table book. */
	public static final double MAX_OPENNESS = 1.2;

	/** Duration of the smooth closed-to-open animation when equipping/holding the Spell Book, in seconds. */
	public static final double DEFAULT_HOLD_OPEN_SECONDS = 0.42;

	private BookVisualMath() {
	}

	/**
	 * Smoothstep progress (0..1) for the hold-to-open animation when the player equips the Spell Book.
	 * Returns 0.0 at {@code elapsedSeconds <= 0} and 1.0 once {@code elapsedSeconds >= durationSeconds}.
	 */
	public static double holdOpenProgress(double elapsedSeconds, double durationSeconds) {
		if (durationSeconds <= 0.0) {
			return elapsedSeconds >= 0.0 ? 1.0 : 0.0;
		}
		double u = BookMath.clamp(elapsedSeconds / durationSeconds, 0.0, 1.0);
		return u * u * (3.0 - 2.0 * u);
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
	 * ARGB tint multiplier applied to the 3D {@code spell_book_3d.png} / per-spell page model:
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
		} else {
			raw = Math.max(keepOpenNow ? openTarget : idle, BookMath.clamp(cast.openAmount(), 0.0, 1.0));
		}
		return (float) (raw * MAX_OPENNESS);
	}

	/**
	 * Maps cast state, stay-open setting, and hold-to-open progress (0 = just equipped/closed, 1 = fully opened)
	 * into vanilla {@code BookModel} openness.
	 *
	 * <p>When {@code openOnHold} is true, simply holding the Spell Book smoothly unfolds it from closed ({@code 0.0})
	 * up to {@code castOpen} so the spell artwork on the pages is visible immediately. Casting while opening takes
	 * whichever is wider so there is never a stutter.
	 */
	public static float modelOpenness(CastSequence.Sample cast, double idleOpen, double castOpen,
			boolean keepOpenNow, double holdOpenProgress, boolean openOnHold) {
		double hold = BookMath.clamp(holdOpenProgress, 0.0, 1.0);
		double idle = BookMath.clamp(idleOpen, 0.0, 1.0);
		double openTarget = BookMath.clamp(castOpen, 0.0, 1.0);
		double restingTarget = (keepOpenNow || openOnHold) ? openTarget : idle;
		double holdOpen = restingTarget * hold;
		double raw = cast.phase() == CastSequence.Phase.IDLE
				? holdOpen
				: Math.max(holdOpen, BookMath.clamp(cast.openAmount(), 0.0, 1.0));
		return (float) (raw * MAX_OPENNESS);
	}

	/**
	 * Selects which spell's page illustration should be shown on the open book spread right now.
	 * Keeps {@code previousSpellId} during {@link CastSequence.Phase#FLASH}, {@link CastSequence.Phase#FIZZLE},
	 * and the first half of {@link CastSequence.Phase#PAGE_FLIP}, then swaps to {@code targetSpellId} at the
	 * flip midpoint so the sliding sheet visibly turns onto and stops on the exact target spell's page.
	 */
	public static String displayedSpellId(String previousSpellId, String targetSpellId, CastSequence.Sample cast) {
		String prev = previousSpellId != null && !previousSpellId.isEmpty() ? previousSpellId : "magic_missile";
		String target = targetSpellId != null && !targetSpellId.isEmpty() ? targetSpellId : "magic_missile";
		return switch (cast.phase()) {
			case FLASH, FIZZLE -> prev;
			case PAGE_FLIP -> cast.flipProgress() >= 0.5 ? target : prev;
			default -> target;
		};
	}

	/**
	 * Returns the two vanilla {@code BookModel} page-flip angles ({@code [pageFlip1, pageFlip2]}, in [0..1]).
	 * Sweeps rapidly across pages during {@link CastSequence.Phase#PAGE_FLIP} and eases smoothly onto the
	 * flat settled spread ({@code [0.05F, 0.95F]}) over the final 28% of the flip so the sliding paper
	 * visibly stops on the exact right spell page with zero snap.
	 */
	public static float[] modelPageFlips(CastSequence.Sample cast) {
		if (cast.phase() == CastSequence.Phase.PAGE_FLIP) {
			double pos = cast.flipPosition();
			double u = BookMath.clamp(cast.flipProgress(), 0.0, 1.0);
			double settle = u <= 0.72 ? 0.0 : smoothstep((u - 0.72) / 0.28);
			float f1 = (float) BookMath.clamp(lerp(frac(pos), 0.05, settle), 0.0, 0.9999);
			float f2 = (float) BookMath.clamp(lerp(frac(pos + 0.5), 0.95, settle), 0.0, 0.9999);
			return new float[]{f1, f2};
		}
		if (cast.openAmount() > 0.25) {
			// Settled open spread after flipping to the spell's page.
			return new float[]{0.05F, 0.95F};
		}
		return new float[]{0.0F, 0.0F};
	}

	/** Resting page flips for an open book held without an active cast. */
	public static float[] modelPageFlips(CastSequence.Sample cast, boolean bookOpen) {
		if (cast.phase() == CastSequence.Phase.PAGE_FLIP) {
			return modelPageFlips(cast);
		}
		if (bookOpen || cast.openAmount() > 0.25) {
			return new float[]{0.05F, 0.95F};
		}
		return new float[]{0.0F, 0.0F};
	}

	private static double frac(double v) {
		double f = v - Math.floor(v);
		return f < 0.0 ? f + 1.0 : f;
	}

	private static double smoothstep(double x) {
		double c = BookMath.clamp(x, 0.0, 1.0);
		return c * c * (3.0 - 2.0 * c);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}
}
