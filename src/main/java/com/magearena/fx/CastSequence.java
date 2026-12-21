package com.magearena.fx;

/**
 * Pure maths for the S03b Spell Book cast and fizzle animation sequence (spec 04).
 * Free of Minecraft types so every phase, curve, camera kick, and hard rule can be unit-tested with JUnit.
 *
 * <p>Active cast sequence (~0.8 s) plus recoil settle:
 * <ul>
 *   <li>0.00–0.15 s: {@link Phase#FLASH} — recognition flash, book begins opening</li>
 *   <li>0.15–0.50 s: {@link Phase#PAGE_FLIP} — rapid page flip to target spell page</li>
 *   <li>0.50–0.70 s: {@link Phase#CHARGE} — page ignites, energy gathers, hand spin speeds up (NO hand dip or translation)</li>
 *   <li>0.70–0.80 s: {@link Phase#RELEASE} — release from the book, camera kick scaled by spell power (respects reduceMotion)</li>
 *   <li>0.80–1.05 s: {@link Phase#RECOIL} — settle, book closes smoothly, cooldown glow/dimming begins</li>
 * </ul>
 * Fizzle sequence (0.00–0.45 s): {@link Phase#FIZZLE} — brief burnt-edge crack open, smoke puff, no cooldown dim.
 *
 * <p>Hard rule for the hand (user decision, overrides spec 04 "hand dips slightly"):
 * the hand NEVER translates by itself. During a cast, {@link #spinSpeedMultiplier} speeds up rotation and
 * {@link #glowIntensity} increases glow, with zero positional offset.
 */
public final class CastSequence {
	public enum Phase {
		IDLE,
		FLASH,
		PAGE_FLIP,
		CHARGE,
		RELEASE,
		RECOIL,
		FIZZLE
	}

	/** Phase boundary timestamps in seconds (spec 04). */
	public static final double FLASH_END = 0.15;
	public static final double PAGE_FLIP_END = 0.50;
	public static final double CHARGE_END = 0.70;
	public static final double RELEASE_END = 0.80;
	public static final double TOTAL_CAST_SECONDS = 1.05;
	public static final double FIZZLE_SECONDS = 0.45;

	/** Max cooldown dimming applied to page brightness (0 = full bright, 1 = completely dark). */
	public static final double MAX_COOLDOWN_DIM = 0.65;

	/** Max hand spin speed multiplier during charge/release (rotation speed only, never translation). */
	public static final double MAX_SPIN_SPEED_MULTIPLIER = 4.0;

	/** Immutable snapshot of the animation state at a given elapsed time. */
	public record Sample(
			Phase phase,
			/** 0 = closed (idle), 1 = fully open (for BookModel / open-book rendering). */
			double openAmount,
			/** Continuous page-flip progress in [0, 1] during PAGE_FLIP (number of full turns encoded separately). */
			double flipProgress,
			/** Additive page flip position matching vanilla BookModel flip semantics (advances rapidly during PAGE_FLIP). */
			double flipPosition,
			/** 0..1 emissive glow intensity for the page and cast energy. */
			double glowIntensity,
			/** Rotation speed multiplier for the floating hand (always >= 1.0; NEVER causes hand translation). */
			double spinSpeedMultiplier,
			/** Camera pitch kick in degrees (0 when reduceMotion is true; positive tilts up slightly then settles). */
			double cameraKickDegrees,
			/** Book visual recoil pitch in degrees (tilts book back slightly at release and settles). */
			double bookRecoilDegrees,
			/** 0..1 burnt-edge darkening/smoke factor during a fizzle. */
			double fizzleBurn
	) {
		public static final Sample IDLE = new Sample(Phase.IDLE, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0);
	}

	private CastSequence() {
	}

	/** Classifies elapsed seconds into the current cast phase (or {@link Phase#IDLE} once finished). */
	public static Phase castPhase(double elapsedSeconds) {
		if (elapsedSeconds < 0.0 || elapsedSeconds >= TOTAL_CAST_SECONDS) {
			return Phase.IDLE;
		}
		if (elapsedSeconds < FLASH_END) {
			return Phase.FLASH;
		}
		if (elapsedSeconds < PAGE_FLIP_END) {
			return Phase.PAGE_FLIP;
		}
		if (elapsedSeconds < CHARGE_END) {
			return Phase.CHARGE;
		}
		if (elapsedSeconds < RELEASE_END) {
			return Phase.RELEASE;
		}
		return Phase.RECOIL;
	}

	/**
	 * Evaluates the full cast animation at {@code elapsedSeconds} for a spell of {@code spellLevel} (1..3)
	 * and target {@code pageIndex} (0..15). When {@code reduceMotion} is true, camera kick and strong flash
	 * intensity are suppressed (spec 01 accessibility).
	 */
	public static Sample sampleCast(double elapsedSeconds, int spellLevel, int pageIndex, boolean reduceMotion) {
		Phase phase = castPhase(elapsedSeconds);
		if (phase == Phase.IDLE) {
			return Sample.IDLE;
		}
		double powerScale = levelPowerScale(spellLevel);
		double pageBase = Math.max(0, pageIndex);

		double open;
		double flipProgress = 0.0;
		double flipPos = pageBase;
		double glow;
		double spinSpeed;
		double kick = 0.0;
		double recoil = 0.0;

		switch (phase) {
			case FLASH -> {
				double u = norm(elapsedSeconds, 0.0, FLASH_END);
				open = smoothstep(u) * 0.55;
				// Recognition flash peaks early and fades before flipping begins.
				double flashCurve = Math.sin(u * Math.PI);
				glow = reduceMotion ? flashCurve * 0.25 : flashCurve * 0.9;
				spinSpeed = 1.0 + u * 0.8;
			}
			case PAGE_FLIP -> {
				double u = norm(elapsedSeconds, FLASH_END, PAGE_FLIP_END);
				open = 0.55 + smoothstep(u) * 0.45;
				flipProgress = u;
				// Flip rapidly across ~4.5 pages to settle on the target spell page.
				double eased = easeOutCubic(u);
				flipPos = pageBase + (eased * 4.5);
				glow = 0.25 + 0.35 * u;
				spinSpeed = 1.8 + 1.2 * u;
			}
			case CHARGE -> {
				double u = norm(elapsedSeconds, PAGE_FLIP_END, CHARGE_END);
				open = 1.0;
				flipProgress = 1.0;
				flipPos = pageBase + 4.5;
				// Energy gathers; hand spin speeds up smoothly (NO hand dip/translation!).
				glow = 0.60 + 0.40 * smoothstep(u);
				spinSpeed = 3.0 + (MAX_SPIN_SPEED_MULTIPLIER - 3.0) * smoothstep(u);
			}
			case RELEASE -> {
				double u = norm(elapsedSeconds, CHARGE_END, RELEASE_END);
				open = 1.0;
				flipProgress = 1.0;
				flipPos = pageBase + 4.5;
				glow = reduceMotion ? 0.5 * (1.0 - u) : 1.0 - 0.35 * u;
				spinSpeed = MAX_SPIN_SPEED_MULTIPLIER - 1.0 * u;
				// Sharp release kick, then easing back; zero under reduceMotion.
				double kickPulse = Math.sin(u * Math.PI);
				kick = reduceMotion ? 0.0 : kickPulse * 2.2 * powerScale;
				recoil = kickPulse * 14.0 * powerScale;
			}
			case RECOIL -> {
				double u = norm(elapsedSeconds, RELEASE_END, TOTAL_CAST_SECONDS);
				double settle = 1.0 - smoothstep(u);
				open = settle;
				flipProgress = 1.0;
				flipPos = pageBase + 4.5;
				glow = 0.35 * settle;
				spinSpeed = 1.0 + 2.0 * settle;
				kick = 0.0;
				recoil = 4.0 * powerScale * settle * (1.0 - u);
			}
			default -> {
				return Sample.IDLE;
			}
		}

		return new Sample(
				phase,
				BookMath.clamp(open, 0.0, 1.0),
				BookMath.clamp(flipProgress, 0.0, 1.0),
				flipPos,
				BookMath.clamp(glow, 0.0, 1.0),
				Math.max(1.0, spinSpeed),
				kick,
				recoil,
				0.0
		);
	}

	/** Evaluates the burnt-edge fizzle animation (low mana, spec 02 & 04). No cooldown dimming, no camera kick. */
	public static Sample sampleFizzle(double elapsedSeconds) {
		if (elapsedSeconds < 0.0 || elapsedSeconds >= FIZZLE_SECONDS) {
			return Sample.IDLE;
		}
		double u = norm(elapsedSeconds, 0.0, FIZZLE_SECONDS);
		double pulse = Math.sin(u * Math.PI);
		double open = 0.28 * pulse;
		double burn = 1.0 - u * u;
		return new Sample(Phase.FIZZLE, open, 0.0, 0.0, 0.15 * burn, 1.0, 0.0, -4.0 * pulse, burn);
	}

	/**
	 * Cooldown dimming factor for the spell page glow (spec 02 2.2 / spec 04).
	 * Returns 0.0 when ready, up to {@link #MAX_COOLDOWN_DIM} right after a cast.
	 */
	public static double cooldownDim(double remainingSeconds, double totalCooldownSeconds) {
		if (totalCooldownSeconds <= 0.0 || remainingSeconds <= 0.0) {
			return 0.0;
		}
		double ratio = BookMath.clamp(remainingSeconds / totalCooldownSeconds, 0.0, 1.0);
		return ratio * MAX_COOLDOWN_DIM;
	}

	/** Power scaling for camera kick and recoil by spell level (matches spec 02 2.3 area/intensity progression). */
	public static double levelPowerScale(int spellLevel) {
		return switch (spellLevel) {
			case 2 -> 1.35;
			case 3 -> 1.75;
			default -> 1.0;
		};
	}

	private static double norm(double t, double start, double end) {
		if (end <= start) {
			return 1.0;
		}
		return BookMath.clamp((t - start) / (end - start), 0.0, 1.0);
	}

	private static double smoothstep(double x) {
		double c = BookMath.clamp(x, 0.0, 1.0);
		return c * c * (3.0 - 2.0 * c);
	}

	private static double easeOutCubic(double x) {
		double inv = 1.0 - BookMath.clamp(x, 0.0, 1.0);
		return 1.0 - inv * inv * inv;
	}
}
