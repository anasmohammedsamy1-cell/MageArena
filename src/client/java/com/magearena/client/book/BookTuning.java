package com.magearena.client.book;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.fx.CastSequence;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Live Spell Book, hand, cast animation, and third-person values for the dev tuning panel.
 * A value is either a session override (set in the panel) or the config value.
 * {@link #saveAsDefaults()} writes the overrides into config/mage_arena.json.
 * Nothing here is sent to the server.
 */
public final class BookTuning {
	/** Each parameter: panel step (kept for reference/config), allowed range, and config read/write hooks. */
	public enum Param {
		// Page 1: First-person book position, 3-axis rotation, and scale.
		FORWARD(0.05, 0.1, 2.5, c -> c.fx.book.forward, (c, v) -> c.fx.book.forward = v),
		RIGHT(0.05, -1.5, 1.5, c -> c.fx.book.right, (c, v) -> c.fx.book.right = v),
		DOWN(0.05, -1.5, 1.5, c -> c.fx.book.down, (c, v) -> c.fx.book.down = v),
		HOVER(0.05, -1.5, 1.5, c -> c.fx.book.hoverHeight, (c, v) -> c.fx.book.hoverHeight = v),
		TILT(1.0, -180.0, 180.0, c -> c.fx.book.tiltDegrees, (c, v) -> c.fx.book.tiltDegrees = v),
		BOOK_ROT_Y(1.0, -180.0, 180.0, c -> c.fx.book.bookRotY, (c, v) -> c.fx.book.bookRotY = v),
		BOOK_ROT_Z(1.0, -180.0, 180.0, c -> c.fx.book.bookRotZ, (c, v) -> c.fx.book.bookRotZ = v),
		SCALE(0.05, 0.05, 3.0, c -> c.fx.book.scale, (c, v) -> c.fx.book.scale = v),

		// Page 2: Book bob, open state, camera follow, and sway.
		BOB_AMPLITUDE(0.005, 0.0, 0.2, c -> c.fx.book.bobAmplitude, (c, v) -> c.fx.book.bobAmplitude = v),
		BOB_PERIOD(0.5, 0.1, 20.0, c -> c.fx.book.bobPeriodSeconds, (c, v) -> c.fx.book.bobPeriodSeconds = v),
		BOOK_STAY_OPEN(1.0, 0.0, 1.0, c -> c.fx.book.bookStayOpen, (c, v) -> c.fx.book.bookStayOpen = v),
		BOOK_IDLE_OPEN(0.05, 0.0, 1.0, c -> c.fx.book.bookIdleOpen, (c, v) -> c.fx.book.bookIdleOpen = v),
		BOOK_CAST_OPEN(0.05, 0.0, 1.0, c -> c.fx.book.bookCastOpen, (c, v) -> c.fx.book.bookCastOpen = v),
		SWAY(0.1, 0.0, 5.0, c -> c.fx.book.swayFactor, (c, v) -> c.fx.book.swayFactor = v),
		YAW_FOLLOW(0.05, 0.0, 1.0, c -> c.fx.book.yawFollow, (c, v) -> c.fx.book.yawFollow = v),
		PITCH_FOLLOW(0.05, 0.0, 1.0, c -> c.fx.book.pitchFollow, (c, v) -> c.fx.book.pitchFollow = v),

		// Page 3: Turn spring and hand position/scale/hold X-Y.
		SWAY_SMOOTH_TIME(0.01, 0.02, 0.6, c -> c.fx.book.swaySmoothSeconds, (c, v) -> c.fx.book.swaySmoothSeconds = v),
		SWAY_MAX_DEGREES(0.5, 0.0, 45.0, c -> c.fx.book.swayMaxDegrees, (c, v) -> c.fx.book.swayMaxDegrees = v),
		HAND_SCALE(0.05, 0.05, 2.0, c -> c.fx.book.handScale, (c, v) -> c.fx.book.handScale = v),
		HAND_X(0.02, -1.5, 1.5, c -> c.fx.book.handX, (c, v) -> c.fx.book.handX = v),
		HAND_Y(0.02, -1.5, 1.5, c -> c.fx.book.handY, (c, v) -> c.fx.book.handY = v),
		HAND_Z(0.02, -1.5, 1.5, c -> c.fx.book.handZ, (c, v) -> c.fx.book.handZ = v),
		HOLD_X(0.01, -1.5, 1.5, c -> c.fx.book.handHoldX, (c, v) -> c.fx.book.handHoldX = v),
		HOLD_Y(0.01, -1.5, 1.5, c -> c.fx.book.handHoldY, (c, v) -> c.fx.book.handHoldY = v),

		// Page 4: Hold Z, hand 3-axis rotation, and hand spin basics.
		HOLD_Z(0.01, -1.5, 1.5, c -> c.fx.book.handHoldZ, (c, v) -> c.fx.book.handHoldZ = v),
		HAND_ROT_X(1.0, -180.0, 180.0, c -> c.fx.book.handRotX, (c, v) -> c.fx.book.handRotX = v),
		HAND_ROT_Y(1.0, -180.0, 180.0, c -> c.fx.book.handRotY, (c, v) -> c.fx.book.handRotY = v),
		HAND_ROT_Z(1.0, -180.0, 180.0, c -> c.fx.book.handRotZ, (c, v) -> c.fx.book.handRotZ = v),
		HAND_SPIN_ON(1.0, 0.0, 1.0, c -> c.fx.book.handSpinOn, (c, v) -> c.fx.book.handSpinOn = v),
		HAND_SPIN_MODE(1.0, 0.0, 1.0, c -> c.fx.book.handSpinMode, (c, v) -> c.fx.book.handSpinMode = v),
		HAND_SPIN_DEGREES(1.0, 0.0, 180.0, c -> c.fx.book.handSpinDegrees, (c, v) -> c.fx.book.handSpinDegrees = v),
		HAND_SPIN_PERIOD(0.5, 0.2, 30.0, c -> c.fx.book.handSpinPeriodSeconds, (c, v) -> c.fx.book.handSpinPeriodSeconds = v),

		// Page 5: Spin axis/ease and cast feel/glow.
		HAND_SPIN_AXIS(1.0, 0.0, 2.0, c -> c.fx.book.handSpinAxis, (c, v) -> c.fx.book.handSpinAxis = v),
		HAND_SPIN_EASE(1.0, 0.0, 1.0, c -> c.fx.book.handSpinEase, (c, v) -> c.fx.book.handSpinEase = v),
		CAST_SPEED(0.1, 0.2, 4.0, c -> c.fx.book.castSpeed, (c, v) -> c.fx.book.castSpeed = v),
		CAST_SPIN_MULT(0.25, 1.0, 12.0, c -> c.fx.book.castSpinMultiplier, (c, v) -> c.fx.book.castSpinMultiplier = v),
		CAST_KICK_DEG(0.2, 0.0, 15.0, c -> c.fx.book.castKickDegrees, (c, v) -> c.fx.book.castKickDegrees = v),
		CAST_RECOIL_DEG(1.0, 0.0, 60.0, c -> c.fx.book.castRecoilDegrees, (c, v) -> c.fx.book.castRecoilDegrees = v),
		CAST_COOLDOWN_DIM(0.05, 0.0, 1.0, c -> c.fx.book.castCooldownDim, (c, v) -> c.fx.book.castCooldownDim = v),
		CAST_GLOW_BLEND(0.05, 0.0, 1.0, c -> c.fx.book.castGlowBlend, (c, v) -> c.fx.book.castGlowBlend = v),

		// Page 6: Cast phase durations and flip pages.
		CAST_FLASH_SEC(0.02, 0.02, 1.0, c -> c.fx.book.castFlashSeconds, (c, v) -> c.fx.book.castFlashSeconds = v),
		CAST_FLIP_SEC(0.05, 0.05, 2.0, c -> c.fx.book.castFlipSeconds, (c, v) -> c.fx.book.castFlipSeconds = v),
		CAST_CHARGE_SEC(0.02, 0.02, 2.0, c -> c.fx.book.castChargeSeconds, (c, v) -> c.fx.book.castChargeSeconds = v),
		CAST_RELEASE_SEC(0.02, 0.02, 1.0, c -> c.fx.book.castReleaseSeconds, (c, v) -> c.fx.book.castReleaseSeconds = v),
		CAST_RECOIL_SEC(0.02, 0.02, 2.0, c -> c.fx.book.castRecoilSeconds, (c, v) -> c.fx.book.castRecoilSeconds = v),
		CAST_FIZZLE_SEC(0.05, 0.05, 2.0, c -> c.fx.book.castFizzleSeconds, (c, v) -> c.fx.book.castFizzleSeconds = v),
		CAST_FLIP_PAGES(0.5, 0.5, 20.0, c -> c.fx.book.castFlipPages, (c, v) -> c.fx.book.castFlipPages = v),
		TP_BOB_MULT(0.1, 0.0, 5.0, c -> c.fx.book.tpBobMultiplier, (c, v) -> c.fx.book.tpBobMultiplier = v),

		// Page 7: Third-person floating book position, 3-axis rotation, and scale + global FX scale.
		TP_X(0.05, -2.0, 2.0, c -> c.fx.book.tpX, (c, v) -> c.fx.book.tpX = v),
		TP_Y(0.05, -2.0, 2.0, c -> c.fx.book.tpY, (c, v) -> c.fx.book.tpY = v),
		TP_Z(0.05, -2.0, 2.0, c -> c.fx.book.tpZ, (c, v) -> c.fx.book.tpZ = v),
		TP_ROT_X(1.0, -180.0, 180.0, c -> c.fx.book.tpRotX, (c, v) -> c.fx.book.tpRotX = v),
		TP_ROT_Y(1.0, -180.0, 180.0, c -> c.fx.book.tpRotY, (c, v) -> c.fx.book.tpRotY = v),
		TP_ROT_Z(1.0, -180.0, 180.0, c -> c.fx.book.tpRotZ, (c, v) -> c.fx.book.tpRotZ = v),
		TP_SCALE(0.05, 0.05, 3.0, c -> c.fx.book.tpScale, (c, v) -> c.fx.book.tpScale = v),
		FX_PARTICLE_SIZE(0.05, 0.05, 4.0, c -> c.fx.particleSize, (c, v) -> c.fx.particleSize = v),

		// Page 8: Global FX visual scale.
		FIREBALL_SCALE(0.05, 0.2, 4.0, c -> c.fx.fireballScale, (c, v) -> c.fx.fireballScale = v);

		public final double step;
		public final double min;
		public final double max;
		private final Function<MageArenaConfig, Double> fromConfig;
		private final BiConsumer<MageArenaConfig, Double> toConfig;

		Param(double step, double min, double max, Function<MageArenaConfig, Double> fromConfig,
				BiConsumer<MageArenaConfig, Double> toConfig) {
			this.step = step;
			this.min = min;
			this.max = max;
			this.fromConfig = fromConfig;
			this.toConfig = toConfig;
		}

		/** Translation key suffix, e.g. {@code mage_arena.book.tune.forward}. */
		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Number of parameter rows per panel page. */
	public static final int PAGE_SIZE = 8;

	private static final Map<Param, Double> OVERRIDES = new EnumMap<>(Param.class);

	private BookTuning() {
	}

	public static double get(Param p) {
		Double override = OVERRIDES.get(p);
		return override != null ? override : p.fromConfig.apply(ConfigManager.get());
	}

	public static void set(Param p, double value) {
		if (!Double.isFinite(value)) {
			return;
		}
		OVERRIDES.put(p, BookMath.clamp(value, p.min, p.max));
	}

	public static void adjust(Param p, int direction) {
		set(p, get(p) + direction * p.step);
	}

	public static void reset() {
		OVERRIDES.clear();
	}

	public static boolean overridden(Param p) {
		return OVERRIDES.containsKey(p);
	}

	/** Snapshot of all live cast animation parameters (live overrides or config defaults). */
	public static CastSequence.Params castParams() {
		return new CastSequence.Params(
				get(Param.CAST_SPEED),
				get(Param.CAST_FLASH_SEC),
				get(Param.CAST_FLIP_SEC),
				get(Param.CAST_CHARGE_SEC),
				get(Param.CAST_RELEASE_SEC),
				get(Param.CAST_RECOIL_SEC),
				get(Param.CAST_FIZZLE_SEC),
				get(Param.CAST_FLIP_PAGES),
				get(Param.CAST_SPIN_MULT),
				get(Param.CAST_KICK_DEG),
				get(Param.CAST_RECOIL_DEG),
				get(Param.CAST_COOLDOWN_DIM),
				get(Param.CAST_GLOW_BLEND),
				get(Param.BOOK_STAY_OPEN) >= 0.5,
				get(Param.BOOK_IDLE_OPEN),
				get(Param.BOOK_CAST_OPEN)
		);
	}

	/** Parameters on one panel page (0-based). */
	public static List<Param> page(int page) {
		Param[] all = Param.values();
		List<Param> out = new ArrayList<>();
		for (int i = page * PAGE_SIZE; i < Math.min(all.length, (page + 1) * PAGE_SIZE); i++) {
			out.add(all[i]);
		}
		return out;
	}

	/** Pages with parameter rows. */
	public static int paramPageCount() {
		return (Param.values().length + PAGE_SIZE - 1) / PAGE_SIZE;
	}

	/** Parameter pages plus one page of toggles, previews, and presets. */
	public static int pageCount() {
		return paramPageCount() + 1;
	}

	/** Translation key for the section label shown at the top of each page. */
	public static String pageSectionKey(int page) {
		return switch (page) {
			case 0 -> "mage_arena.book.tune.section.book_pose";
			case 1 -> "mage_arena.book.tune.section.book_motion";
			case 2 -> "mage_arena.book.tune.section.spring_hand";
			case 3 -> "mage_arena.book.tune.section.hand_rot_spin";
			case 4 -> "mage_arena.book.tune.section.spin_cast";
			case 5 -> "mage_arena.book.tune.section.cast_timing";
			case 6 -> "mage_arena.book.tune.section.third_person";
			case 7 -> "mage_arena.book.tune.section.fx";
			default -> "mage_arena.book.tune.section.toggles";
		};
	}

	/** Resets the hand parameters (placement, rotation, hold point, spin) to config values. */
	public static void resetHand() {
		for (Param p : Param.values()) {
			if (p.name().startsWith("HAND_") || p.name().startsWith("HOLD_")) {
				OVERRIDES.remove(p);
			}
		}
	}

	/** Preset "Final": the config defaults (the final set from the user + S03b defaults). */
	public static Map<Param, Double> presetFinal() {
		Map<Param, Double> out = new EnumMap<>(Param.class);
		MageArenaConfig defaults = new MageArenaConfig();
		for (Param p : Param.values()) {
			out.put(p, p.fromConfig.apply(defaults));
		}
		return out;
	}

	/** Preset B: the set before Final (round 10 second set, with spin added at its defaults). Fixed values. */
	public static Map<Param, Double> presetB() {
		Map<Param, Double> out = presetFinal();
		out.put(Param.FORWARD, 0.75);
		out.put(Param.RIGHT, 0.25);
		out.put(Param.HOVER, 0.0);
		out.put(Param.SCALE, 0.55);
		out.put(Param.HAND_ROT_X, 33.0);
		out.put(Param.HOLD_Y, -0.52);
		out.put(Param.HOLD_Z, -0.72);
		return out;
	}

	/** Preset A: the very first set, as far as it is known here. See CONTEXT.md, round 12 (gap). */
	public static Map<Param, Double> presetA() {
		Map<Param, Double> out = presetB();
		out.put(Param.SCALE, 0.65);
		out.put(Param.SWAY, 0.6);
		out.put(Param.PITCH_FOLLOW, 0.0);
		out.put(Param.HAND_X, 0.0);
		out.put(Param.HAND_Y, 0.0);
		out.put(Param.HAND_Z, 0.0);
		return out;
	}

	/** Sets every parameter as a session override from a preset map. */
	public static void applyPreset(Map<Param, Double> preset) {
		for (Map.Entry<Param, Double> e : preset.entrySet()) {
			set(e.getKey(), e.getValue());
		}
	}

	/** All current values as one line, for "Copy values". */
	public static String describeAll() {
		StringBuilder sb = new StringBuilder("SpellBook");
		for (Param p : Param.values()) {
			sb.append(' ').append(p.key()).append('=').append(String.format(Locale.ROOT, "%.3f", get(p)));
		}
		return sb.toString();
	}

	/** Writes the current values (overrides included) into the config file, then clears the overrides. */
	public static void saveAsDefaults() {
		MageArenaConfig config = ConfigManager.get();
		for (Param p : Param.values()) {
			p.toConfig.accept(config, get(p));
		}
		ConfigManager.save();
		reset();
	}
}
