package com.magearena.fx;

/**
 * Pure presentation math shared by the first-person and third-person 3D Spell Book renderers (spec 04).
 * Free of Minecraft types so every light, tint, openness, and page-flip curve is unit-tested with JUnit.
 */
public final class BookVisualMath {
	/** Vanilla BookModel openness ceiling used by the enchanting table book. */
	public static final double MAX_OPENNESS = 1.2;

	/** Duration of the smooth closed-to-open & slide-up animation when equipping the Spell Book, in seconds. */
	public static final double DEFAULT_HOLD_OPEN_SECONDS = 0.52;

	/** Vertical starting offset (blocks) below resting view when equipping the Spell Book. */
	public static final double ENTRY_START_Y_OFFSET = -0.58;

	/** Starting Z-axis roll (degrees) when equipping the Spell Book (turns back to 0 as it opens). */
	public static final double ENTRY_START_Z_DEGREES = 45.0;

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
	 * cooldown dimming, and burnt-edge fizzle darkening at full hold-open progress.
	 */
	public static int packedBookLight(CastSequence.Sample cast, double cooldownDim) {
		return packedBookLight(cast, cooldownDim, 1.0);
	}

	/**
	 * Packed Minecraft lightmap coordinate that smoothly fades in from dim ambient cover light (4)
	 * up to the glowing spell book level as {@code holdOpenProgress} animates from {@code 0 -> 1}.
	 */
	public static int packedBookLight(CastSequence.Sample cast, double cooldownDim, double holdOpenProgress) {
		return packedBookLight((4 << 20) | (4 << 4), cast, cooldownDim, holdOpenProgress);
	}

	/**
	 * Ambient-aware packed Minecraft lightmap coordinate that smoothly blends from {@code ambientLight}
	 * (the cave/sky light where the book sits) up to the book's emissive glow level as it opens.
	 */
	public static int packedBookLight(int ambientLight, CastSequence.Sample cast, double cooldownDim,
			double holdOpenProgress) {
		double target = 1.0 - BookMath.clamp(cooldownDim, 0.0, 1.0);
		if (cast != null && cast.phase() == CastSequence.Phase.FIZZLE) {
			target = Math.max(0.25, target - 0.55 * cast.fizzleBurn());
		} else if (cast != null && cast.glowIntensity() > 0.0) {
			target = Math.max(target, 0.7 + 0.3 * cast.glowIntensity());
		}
		double targetLevel = BookMath.clamp(target * 15.0, 4.0, 15.0);
		double open = smoothstep(holdOpenProgress);
		int ambSky = (ambientLight >>> 20) & 0xF;
		int ambBlock = (ambientLight >>> 4) & 0xF;
		int sky = (int) Math.round(BookMath.clamp(lerp(ambSky, Math.max(ambSky, targetLevel), open), 0.0, 15.0));
		int block = (int) Math.round(BookMath.clamp(lerp(ambBlock, Math.max(ambBlock, targetLevel), open), 0.0, 15.0));
		return (sky << 20) | (block << 4);
	}

	/**
	 * Boosts a player hand's packed Minecraft lightmap coordinate with the floating Spell Book's glow
	 * at full hold-open progress.
	 */
	public static int boostHandLight(int vanillaLight, CastSequence.Sample cast, double cooldownDim, boolean held) {
		return boostHandLight(vanillaLight, cast, cooldownDim, held, 1.0);
	}

	/**
	 * Boosts a player hand's packed Minecraft lightmap coordinate smoothly as {@code holdOpenProgress}
	 * animates from {@code 0 -> 1}, keeping exact cave light on frame 0 and brightening gently as the book opens.
	 */
	public static int boostHandLight(int vanillaLight, CastSequence.Sample cast, double cooldownDim, boolean held,
			double holdOpenProgress) {
		if (!held) {
			return vanillaLight;
		}
		int sky = (vanillaLight >>> 20) & 0xF;
		int block = (vanillaLight >>> 4) & 0xF;
		double open = smoothstep(holdOpenProgress);
		int targetBlock = bookBlockLightLevel(cast, cooldownDim);
		int bookBlock = (int) Math.round(BookMath.clamp(targetBlock * open, 0.0, 15.0));
		int boostedBlock = Math.max(block, bookBlock);
		return (sky << 20) | (boostedBlock << 4);
	}

	/**
	 * Desired real-world Minecraft block light level (0..15) emitted by the floating Spell Book onto
	 * surrounding cave walls, floors, entities, and hands.
	 */
	public static int bookBlockLightLevel(CastSequence.Sample cast, double cooldownDim) {
		if (cast != null && cast.phase() == CastSequence.Phase.FIZZLE) {
			return (int) Math.round(Math.max(4.0, 9.0 - 5.0 * BookMath.clamp(cast.fizzleBurn(), 0.0, 1.0)));
		}
		double dim = BookMath.clamp(cooldownDim, 0.0, 1.0);
		double base = lerp(11.0, 7.0, dim);
		double burst = (cast != null) ? 4.0 * BookMath.clamp(cast.glowIntensity(), 0.0, 1.0) : 0.0;
		return (int) Math.round(BookMath.clamp(base + burst, 4.0, 15.0));
	}

	/**
	 * Smoothly animated world {@code Blocks.LIGHT} level (0..15) for the held Spell Book:
	 * ramps smoothly {@code 0 -> idleLevel} on equip, eases {@code idleLevel -> castPeakLevel -> idleLevel}
	 * on cast (smooth rise and smooth fall), and never exceeds {@code [0, 15]}.
	 */
	public static int dynamicWorldLightLevel(long openElapsedTicks, int openRampTicks,
			long castElapsedTicks, int castRiseTicks, int castFallTicks,
			int idleLevel, int castPeakLevel) {
		double openFactor = openRampTicks <= 0
				? 1.0
				: smoothstep((double) openElapsedTicks / openRampTicks);
		double level = idleLevel * openFactor;
		if (castElapsedTicks >= 0L) {
			int totalCast = Math.max(0, castRiseTicks) + Math.max(0, castFallTicks);
			if (castElapsedTicks < totalCast) {
				double pulse;
				if (castRiseTicks > 0 && castElapsedTicks < castRiseTicks) {
					pulse = smoothstep((double) castElapsedTicks / castRiseTicks);
				} else if (castFallTicks > 0) {
					double fallU = (double) (castElapsedTicks - Math.max(0, castRiseTicks)) / castFallTicks;
					pulse = 1.0 - smoothstep(fallU);
				} else {
					pulse = 0.0;
				}
				double castLevel = lerp(idleLevel, castPeakLevel, pulse);
				level = Math.max(level, castLevel);
			}
		}
		return (int) Math.round(BookMath.clamp(level, 0.0, 15.0));
	}

	/** Smoothly fades out an active dynamic world light block from {@code startLevel -> 0} on unequip. */
	public static int dynamicWorldFadeOutLevel(int startLevel, long fadeElapsedTicks, int fadeDurationTicks) {
		if (startLevel <= 0 || fadeDurationTicks <= 0 || fadeElapsedTicks >= fadeDurationTicks) {
			return 0;
		}
		if (fadeElapsedTicks <= 0L) {
			return Math.min(15, startLevel);
		}
		double remaining = 1.0 - smoothstep((double) fadeElapsedTicks / fadeDurationTicks);
		return (int) Math.round(BookMath.clamp(startLevel * remaining, 0.0, 15.0));
	}

	/** Ease-out cubic curve (fast start, smooth gentle arrival) for equip/entry motion. */
	private static double easeOutCubic(double progress) {
		double p = BookMath.clamp(progress, 0.0, 1.0);
		double inv = 1.0 - p;
		return 1.0 - inv * inv * inv;
	}

	/**
	 * Vertical slide offset (blocks) for the book's equip/opening animation.
	 * Starts at {@value #ENTRY_START_Y_OFFSET} below view and settles cleanly at {@code 0.0}.
	 */
	public static double entrySlideY(double holdOpenProgress, boolean reduceMotion) {
		if (reduceMotion) {
			return 0.0;
		}
		double e = easeOutCubic(holdOpenProgress);
		return ENTRY_START_Y_OFFSET * (1.0 - e);
	}

	/**
	 * Z-axis rotation (degrees) for the book's equip/opening animation.
	 * Starts turned {@value #ENTRY_START_Z_DEGREES} degrees in Z and turns back to {@code 0.0}.
	 */
	public static double entryTiltZDegrees(double holdOpenProgress, boolean reduceMotion) {
		if (reduceMotion) {
			return 0.0;
		}
		double e = easeOutCubic(holdOpenProgress);
		return ENTRY_START_Z_DEGREES * (1.0 - e);
	}

	/**
	 * Hand opening flourish offsets {@code [dy, rotXDeg, rotYDeg, rotZDeg]} synced with {@code holdOpenProgress}.
	 * Gives the hand a crisp upward arcane flourish and subtle wrist settle as the book unfolds.
	 */
	public static double[] handOpenFlourish(double holdOpenProgress, boolean reduceMotion) {
		if (reduceMotion) {
			return new double[]{0.0, 0.0, 0.0, 0.0};
		}
		double p = BookMath.clamp(holdOpenProgress, 0.0, 1.0);
		double rem = 1.0 - easeOutCubic(p);
		// Gentle mid-flight arc peak right around p = 0.45 so the wrist feels alive, settling cleanly to 0.
		double arc = Math.sin(p * Math.PI) * (1.0 - p * 0.45);
		double dy = -0.22 * rem + 0.045 * arc;
		double rotX = -26.0 * rem + 8.0 * arc;
		double rotY = -14.0 * rem - 6.0 * arc;
		double rotZ = 38.0 * rem + 5.0 * arc;
		return new double[]{dy, rotX, rotY, rotZ};
	}

	/**
	 * Organic, non-repeating random-feeling hand sway {@code [rotXDeg, rotYDeg, rotZDeg]} using layered
	 * incommensurate harmonic waves so the hand feels naturally alive beneath the levitating book.
	 */
	public static double[] organicHandAngles(double seconds, boolean reduceMotion) {
		if (reduceMotion) {
			return new double[]{0.0, 0.0, 0.0};
		}
		double rx = 1.35 * Math.sin(seconds * 0.73 + 0.4)
				+ 0.75 * Math.sin(seconds * 1.91 + 1.7)
				+ 0.35 * Math.sin(seconds * 3.37 + 0.9);
		double ry = 1.70 * Math.sin(seconds * 0.61 + 2.1)
				+ 0.95 * Math.sin(seconds * 1.63 + 0.5)
				+ 0.45 * Math.sin(seconds * 2.93 + 3.2);
		double rz = 1.05 * Math.sin(seconds * 0.89 + 1.2)
				+ 0.60 * Math.sin(seconds * 2.17 + 2.6)
				+ 0.28 * Math.sin(seconds * 3.83 + 0.3);
		return new double[]{rx, ry, rz};
	}

	/**
	 * Wind-tickle page flutter offsets {@code [flipDelta1, flipDelta2, opennessJitter]} while sprinting.
	 * Uses brisk layered waves so pages ruffle naturally like rushing air without snapping.
	 */
	public static float[] sprintPageFlutter(double seconds, double sprintBlend, boolean reduceMotion) {
		if (reduceMotion || sprintBlend <= 0.001) {
			return new float[]{0.0F, 0.0F, 0.0F};
		}
		double b = BookMath.clamp(sprintBlend, 0.0, 1.0);
		double gust = 0.55 + 0.45 * Math.sin(seconds * 2.7 + 0.8);
		double wave1 = Math.abs(Math.sin(seconds * 11.4 + 0.3 * Math.sin(seconds * 4.3)));
		double wave2 = Math.abs(Math.sin(seconds * 9.8 + 1.4 + 0.4 * Math.sin(seconds * 3.7)));
		double openWave = Math.sin(seconds * 7.6 + 0.5) * 0.045;
		float d1 = (float) (b * gust * 0.16 * wave1);
		float d2 = (float) (b * gust * 0.14 * wave2);
		float dOpen = (float) (b * gust * openWave);
		return new float[]{d1, d2, dOpen};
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
		return bookTintArgb(cast, cooldownDim, palette, glowBlend, 1.0);
	}

	/**
	 * ARGB tint multiplier with hold-open brightness fade-in so equipping the book smoothly illuminates
	 * the leather binding and pages from {@code 0.58} up to full brightness as {@code holdOpenProgress -> 1}.
	 */
	public static int bookTintArgb(CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette,
			double glowBlend, double holdOpenProgress) {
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

		double openShade = lerp(0.58, 1.0, smoothstep(holdOpenProgress));
		r *= openShade;
		g *= openShade;
		b *= openShade;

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
		return modelPageFlips(cast, bookOpen, 0.0, 0.0, false);
	}

	/** Resting page flips with optional sprint wind-tickle flutter blended smoothly in. */
	public static float[] modelPageFlips(CastSequence.Sample cast, boolean bookOpen,
			double seconds, double sprintBlend, boolean reduceMotion) {
		if (cast.phase() == CastSequence.Phase.PAGE_FLIP) {
			return modelPageFlips(cast);
		}
		if (bookOpen || cast.openAmount() > 0.25) {
			float[] flutter = sprintPageFlutter(seconds, sprintBlend, reduceMotion);
			float f1 = (float) BookMath.clamp(0.05 + flutter[0], 0.01, 0.98);
			float f2 = (float) BookMath.clamp(0.95 - flutter[1], 0.02, 0.99);
			return new float[]{f1, f2};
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
