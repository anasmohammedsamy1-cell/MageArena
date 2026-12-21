package com.magearena.client.book;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Live Spell Book values for the dev tuning panel. A value is either a session override (set in the panel)
 * or the config value. {@link #saveAsDefaults()} writes the overrides into config/mage_arena.json.
 * Presets A and B are fixed value sets (session overrides). "Final" is the config default.
 * Nothing here is sent to the server.
 */
public final class BookTuning {
	/** Each parameter: panel step, allowed range, and how to read and write the config value. */
	public enum Param {
		// Page 1: book placement and motion.
		FORWARD(0.05, 0.1, 2.0, b -> b.forward, (b, v) -> b.forward = v),
		RIGHT(0.05, -1.0, 1.0, b -> b.right, (b, v) -> b.right = v),
		DOWN(0.05, -1.0, 1.5, b -> b.down, (b, v) -> b.down = v),
		HOVER(0.05, -1.0, 1.0, b -> b.hoverHeight, (b, v) -> b.hoverHeight = v),
		TILT(1.0, -90.0, 90.0, b -> b.tiltDegrees, (b, v) -> b.tiltDegrees = v),
		SCALE(0.05, 0.05, 3.0, b -> b.scale, (b, v) -> b.scale = v),
		BOB_AMPLITUDE(0.005, 0.0, 0.1, b -> b.bobAmplitude, (b, v) -> b.bobAmplitude = v),
		BOB_PERIOD(0.5, 0.5, 10.0, b -> b.bobPeriodSeconds, (b, v) -> b.bobPeriodSeconds = v),
		// Page 2: camera follow, turn spring, hand placement.
		SWAY(0.1, 0.0, 3.0, b -> b.swayFactor, (b, v) -> b.swayFactor = v),
		YAW_FOLLOW(0.05, 0.0, 1.0, b -> b.yawFollow, (b, v) -> b.yawFollow = v),
		PITCH_FOLLOW(0.05, 0.0, 1.0, b -> b.pitchFollow, (b, v) -> b.pitchFollow = v),
		SWAY_SMOOTH_TIME(0.01, 0.02, 0.6, b -> b.swaySmoothSeconds, (b, v) -> b.swaySmoothSeconds = v),
		SWAY_MAX_DEGREES(0.5, 0.0, 45.0, b -> b.swayMaxDegrees, (b, v) -> b.swayMaxDegrees = v),
		HAND_SCALE(0.05, 0.05, 1.5, b -> b.handScale, (b, v) -> b.handScale = v),
		HAND_X(0.02, -1.0, 1.0, b -> b.handX, (b, v) -> b.handX = v),
		HAND_Y(0.02, -1.0, 1.0, b -> b.handY, (b, v) -> b.handY = v),
		// Page 3: hand offset, rotation, hold point, spin amplitude.
		HAND_Z(0.02, -1.0, 1.0, b -> b.handZ, (b, v) -> b.handZ = v),
		HAND_ROT_X(1.0, -180.0, 180.0, b -> b.handRotX, (b, v) -> b.handRotX = v),
		HAND_ROT_Y(1.0, -180.0, 180.0, b -> b.handRotY, (b, v) -> b.handRotY = v),
		HAND_ROT_Z(1.0, -180.0, 180.0, b -> b.handRotZ, (b, v) -> b.handRotZ = v),
		HOLD_X(0.01, -1.5, 1.5, b -> b.handHoldX, (b, v) -> b.handHoldX = v),
		HOLD_Y(0.01, -1.5, 1.5, b -> b.handHoldY, (b, v) -> b.handHoldY = v),
		HOLD_Z(0.01, -1.5, 1.5, b -> b.handHoldZ, (b, v) -> b.handHoldZ = v),
		HAND_SPIN_DEGREES(1.0, 0.0, 90.0, b -> b.handSpinDegrees, (b, v) -> b.handSpinDegrees = v),
		// Page 4: spin timing and switches.
		HAND_SPIN_PERIOD(0.5, 0.5, 30.0, b -> b.handSpinPeriodSeconds, (b, v) -> b.handSpinPeriodSeconds = v),
		HAND_SPIN_AXIS(1.0, 0.0, 2.0, b -> b.handSpinAxis, (b, v) -> b.handSpinAxis = v),
		HAND_SPIN_EASE(1.0, 0.0, 1.0, b -> b.handSpinEase, (b, v) -> b.handSpinEase = v),
		HAND_SPIN_MODE(1.0, 0.0, 1.0, b -> b.handSpinMode, (b, v) -> b.handSpinMode = v),
		HAND_SPIN_ON(1.0, 0.0, 1.0, b -> b.handSpinOn, (b, v) -> b.handSpinOn = v);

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

	/** Parameter pages plus one page of toggles and actions. */
	public static int pageCount() {
		return paramPageCount() + 1;
	}

	/** Resets the hand parameters (placement, rotation, hold point, spin) to config values. */
	public static void resetHand() {
		for (Param p : Param.values()) {
			if (p.name().startsWith("HAND_") || p.name().startsWith("HOLD_")) {
				OVERRIDES.remove(p);
			}
		}
	}

	/** Preset "Final": the config defaults (the final set from the user). */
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
