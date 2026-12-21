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
		FORWARD(0.05, 0.1, 2.5, b -> b.forward, (b, v) -> b.forward = v),
		RIGHT(0.05, -1.5, 1.5, b -> b.right, (b, v) -> b.right = v),
		DOWN(0.05, -1.5, 1.5, b -> b.down, (b, v) -> b.down = v),
		HOVER(0.05, -1.5, 1.5, b -> b.hoverHeight, (b, v) -> b.hoverHeight = v),
		TILT(1.0, -180.0, 180.0, b -> b.tiltDegrees, (b, v) -> b.tiltDegrees = v),
		BOOK_ROT_Y(1.0, -180.0, 180.0, b -> b.bookRotY, (b, v) -> b.bookRotY = v),
		BOOK_ROT_Z(1.0, -180.0, 180.0, b -> b.bookRotZ, (b, v) -> b.bookRotZ = v),
		SCALE(0.05, 0.05, 3.0, b -> b.scale, (b, v) -> b.scale = v),

		// Page 2: Book bob, open state, camera follow, and sway.
		BOB_AMPLITUDE(0.005, 0.0, 0.2, b -> b.bobAmplitude, (b, v) -> b.bobAmplitude = v),
		BOB_PERIOD(0.5, 0.1, 20.0, b -> b.bobPeriodSeconds, (b, v) -> b.bobPeriodSeconds = v),
		BOOK_STAY_OPEN(1.0, 0.0, 1.0, b -> b.bookStayOpen, (b, v) -> b.bookStayOpen = v),
		BOOK_IDLE_OPEN(0.05, 0.0, 1.0, b -> b.bookIdleOpen, (b, v) -> b.bookIdleOpen = v),
		BOOK_CAST_OPEN(0.05, 0.0, 1.0, b -> b.bookCastOpen, (b, v) -> b.bookCastOpen = v),
		SWAY(0.1, 0.0, 5.0, b -> b.swayFactor, (b, v) -> b.swayFactor = v),
		YAW_FOLLOW(0.05, 0.0, 1.0, b -> b.yawFollow, (b, v) -> b.yawFollow = v),
		PITCH_FOLLOW(0.05, 0.0, 1.0, b -> b.pitchFollow, (b, v) -> b.pitchFollow = v),

		// Page 3: Turn spring and hand position/scale/hold X-Y.
		SWAY_SMOOTH_TIME(0.01, 0.02, 0.6, b -> b.swaySmoothSeconds, (b, v) -> b.swaySmoothSeconds = v),
		SWAY_MAX_DEGREES(0.5, 0.0, 45.0, b -> b.swayMaxDegrees, (b, v) -> b.swayMaxDegrees = v),
		HAND_SCALE(0.05, 0.05, 2.0, b -> b.handScale, (b, v) -> b.handScale = v),
		HAND_X(0.02, -1.5, 1.5, b -> b.handX, (b, v) -> b.handX = v),
		HAND_Y(0.02, -1.5, 1.5, b -> b.handY, (b, v) -> b.handY = v),
		HAND_Z(0.02, -1.5, 1.5, b -> b.handZ, (b, v) -> b.handZ = v),
		HOLD_X(0.01, -1.5, 1.5, b -> b.handHoldX, (b, v) -> b.handHoldX = v),
		HOLD_Y(0.01, -1.5, 1.5, b -> b.handHoldY, (b, v) -> b.handHoldY = v),

		// Page 4: Hold Z, hand 3-axis rotation, and hand spin basics.
		HOLD_Z(0.01, -1.5, 1.5, b -> b.handHoldZ, (b, v) -> b.handHoldZ = v),
		HAND_ROT_X(1.0, -180.0, 180.0, b -> b.handRotX, (b, v) -> b.handRotX = v),
		HAND_ROT_Y(1.0, -180.0, 180.0, b -> b.handRotY, (b, v) -> b.handRotY = v),
		HAND_ROT_Z(1.0, -180.0, 180.0, b -> b.handRotZ, (b, v) -> b.handRotZ = v),
		HAND_SPIN_ON(1.0, 0.0, 1.0, b -> b.handSpinOn, (b, v) -> b.handSpinOn = v),
		HAND_SPIN_MODE(1.0, 0.0, 1.0, b -> b.handSpinMode, (b, v) -> b.handSpinMode = v),
		HAND_SPIN_DEGREES(1.0, 0.0, 180.0, b -> b.handSpinDegrees, (b, v) -> b.handSpinDegrees = v),
		HAND_SPIN_PERIOD(0.5, 0.2, 30.0, b -> b.handSpinPeriodSeconds, (b, v) -> b.handSpinPeriodSeconds = v),

		// Page 5: Spin axis/ease and cast feel/glow.
		HAND_SPIN_AXIS(1.0, 0.0, 2.0, b -> b.handSpinAxis, (b, v) -> b.handSpinAxis = v),
		HAND_SPIN_EASE(1.0, 0.0, 1.0, b -> b.handSpinEase, (b, v) -> b.handSpinEase = v),
		CAST_SPEED(0.1, 0.2, 4.0, b -> b.castSpeed, (b, v) -> b.castSpeed = v),
		CAST_SPIN_MULT(0.25, 1.0, 12.0, b -> b.castSpinMultiplier, (b, v) -> b.castSpinMultiplier = v),
		CAST_KICK_DEG(0.2, 0.0, 15.0, b -> b.castKickDegrees, (b, v) -> b.castKickDegrees = v),
		CAST_RECOIL_DEG(1.0, 0.0, 60.0, b -> b.castRecoilDegrees, (b, v) -> b.castRecoilDegrees = v),
		CAST_COOLDOWN_DIM(0.05, 0.0, 1.0, b -> b.castCooldownDim, (b, v) -> b.castCooldownDim = v),
		CAST_GLOW_BLEND(0.05, 0.0, 1.0, b -> b.castGlowBlend, (b, v) -> b.castGlowBlend = v),

		// Page 6: Cast phase durations and flip pages.
		CAST_FLASH_SEC(0.02, 0.02, 1.0, b -> b.castFlashSeconds, (b, v) -> b.castFlashSeconds = v),
		CAST_FLIP_SEC(0.05, 0.05, 2.0, b -> b.castFlipSeconds, (b, v) -> b.castFlipSeconds = v),
		CAST_CHARGE_SEC(0.02, 0.02, 2.0, b -> b.castChargeSeconds, (b, v) -> b.castChargeSeconds = v),
		CAST_RELEASE_SEC(0.02, 0.02, 1.0, b -> b.castReleaseSeconds, (b, v) -> b.castReleaseSeconds = v),
		CAST_RECOIL_SEC(0.02, 0.02, 2.0, b -> b.castRecoilSeconds, (b, v) -> b.castRecoilSeconds = v),
		CAST_FIZZLE_SEC(0.05, 0.05, 2.0, b -> b.castFizzleSeconds, (b, v) -> b.castFizzleSeconds = v),
		CAST_FLIP_PAGES(0.5, 0.5, 20.0, b -> b.castFlipPages, (b, v) -> b.castFlipPages = v),
		TP_BOB_MULT(0.1, 0.0, 5.0, b -> b.tpBobMultiplier, (b, v) -> b.tpBobMultiplier = v),

		// Page 7: Third-person floating book position, 3-axis rotation, and scale.
		TP_X(0.05, -2.0, 2.0, b -> b.tpX, (b, v) -> b.tpX = v),
		TP_Y(0.05, -2.0, 2.0, b -> b.tpY, (b, v) -> b.tpY = v),
		TP_Z(0.05, -2.0, 2.0, b -> b.tpZ, (b, v) -> b.tpZ = v),
		TP_ROT_X(1.0, -180.0, 180.0, b -> b.tpRotX, (b, v) -> b.tpRotX = v),
		TP_ROT_Y(1.0, -180.0, 180.0, b -> b.tpRotY, (b, v) -> b.tpRotY = v),
		TP_ROT_Z(1.0, -180.0, 180.0, b -> b.tpRotZ, (b, v) -> b.tpRotZ = v),
		TP_SCALE(0.05, 0.05, 3.0, b -> b.tpScale, (b, v) -> b.tpScale = v);

		public final double step;
		public final double min;
		public final double max;
		private final Function<MageArenaConfig.Book, Double> fromConfig;
		private final BiConsumer<MageArenaConfig.Book, Double> toConfig;

		Param(double step, double min, double max, Function<MageArenaConfig.Book, Double> fromConfig,
				BiConsumer<MageArenaConfig.Book, Double> toConfig) {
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
		return override != null ? override : p.fromConfig.apply(ConfigManager.get().fx.book);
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
		MageArenaConfig.Book defaults = new MageArenaConfig.Book();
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
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		for (Param p : Param.values()) {
			p.toConfig.accept(book, get(p));
		}
		ConfigManager.save();
		reset();
	}
}
