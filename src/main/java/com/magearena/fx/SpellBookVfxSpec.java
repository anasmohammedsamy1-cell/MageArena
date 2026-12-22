package com.magearena.fx;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure per-spell book particle & VFX definitions for all 16 spells in {@link SpellBookPalette} (spec 04).
 * Free of Minecraft types so every spell's geometry, particle accent, and scaling can be unit-tested with JUnit.
 */
public final class SpellBookVfxSpec {
	/** Visual emitter geometry spawned above/around the floating Spell Book during cast & preview phases. */
	public enum Pattern {
		TRIPLE_GLOW,
		RING_RISE,
		SPIRAL_VORTEX,
		CRYSTAL_SPHERE,
		ELECTRIC_ARC,
		VOID_IMPLOSION,
		HALO_ASCEND,
		HELIX_STREAM,
		SCATTER_BURST
	}

	/** Logical vanilla particle key mapped to verified {@code ParticleTypes} on the client. */
	public enum Accent {
		FLAME,
		SOUL_FIRE_FLAME,
		SNOWFLAKE,
		PORTAL,
		ELECTRIC_SPARK,
		HAPPY_VILLAGER,
		END_ROD,
		ENCHANT,
		WITCH,
		SMOKE,
		ASH,
		POOF
	}

	/** Complete visual signature for one spell's book particles and VFX. */
	public record Entry(
			String spellId,
			Pattern pattern,
			Accent primaryAccent,
			Accent secondaryAccent,
			int baseChargeCount,
			int baseReleaseCount,
			double radius,
			double riseSpeed
	) {
	}

	private static final Entry DEFAULT_ENTRY = new Entry(
			"default", Pattern.TRIPLE_GLOW, Accent.ENCHANT, Accent.END_ROD, 10, 12, 0.32, 0.025);

	private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();

	static {
		// Distinct signature VFX for every single spell word (spec 04).
		register("fire_ball", Pattern.RING_RISE, Accent.FLAME, Accent.SMOKE, 14, 18, 0.36, 0.055);
		register("freeze", Pattern.CRYSTAL_SPHERE, Accent.SNOWFLAKE, Accent.END_ROD, 14, 16, 0.38, 0.015);
		register("worm_hole", Pattern.SPIRAL_VORTEX, Accent.PORTAL, Accent.SOUL_FIRE_FLAME, 16, 18, 0.42, 0.02);
		register("magic_missile", Pattern.TRIPLE_GLOW, Accent.WITCH, Accent.END_ROD, 12, 16, 0.34, 0.025);
		register("pixie_dust", Pattern.HALO_ASCEND, Accent.END_ROD, Accent.ENCHANT, 14, 16, 0.38, 0.045);
		register("polymorph", Pattern.SPIRAL_VORTEX, Accent.ENCHANT, Accent.POOF, 14, 16, 0.36, 0.03);
		register("sticky_tongue", Pattern.HELIX_STREAM, Accent.HAPPY_VILLAGER, Accent.POOF, 12, 15, 0.30, 0.02);
		register("dragons_breath", Pattern.HELIX_STREAM, Accent.WITCH, Accent.FLAME, 16, 20, 0.40, 0.035);
		register("thunderbolt", Pattern.ELECTRIC_ARC, Accent.ELECTRIC_SPARK, Accent.END_ROD, 16, 20, 0.42, 0.06);
		register("dark_blast", Pattern.VOID_IMPLOSION, Accent.SMOKE, Accent.PORTAL, 16, 20, 0.44, -0.02);
		register("wisp", Pattern.HALO_ASCEND, Accent.END_ROD, Accent.FLAME, 12, 14, 0.32, 0.04);
		register("rock", Pattern.SCATTER_BURST, Accent.ASH, Accent.SMOKE, 12, 16, 0.34, 0.01);
		register("divine_light", Pattern.HALO_ASCEND, Accent.END_ROD, Accent.ELECTRIC_SPARK, 16, 20, 0.45, 0.055);
		register("blink", Pattern.ELECTRIC_ARC, Accent.SOUL_FIRE_FLAME, Accent.PORTAL, 12, 16, 0.36, 0.03);
		register("doom", Pattern.VOID_IMPLOSION, Accent.SMOKE, Accent.FLAME, 18, 22, 0.48, -0.025);
		register("bubble", Pattern.CRYSTAL_SPHERE, Accent.SOUL_FIRE_FLAME, Accent.POOF, 12, 15, 0.35, 0.045);
	}

	private SpellBookVfxSpec() {
	}

	private static void register(String spellId, Pattern pattern, Accent primary, Accent secondary,
			int baseChargeCount, int baseReleaseCount, double radius, double riseSpeed) {
		BY_ID.put(spellId, new Entry(spellId, pattern, primary, secondary,
				baseChargeCount, baseReleaseCount, radius, riseSpeed));
	}

	public static Entry forSpell(String spellId) {
		if (spellId == null) {
			return DEFAULT_ENTRY;
		}
		return BY_ID.getOrDefault(spellId, DEFAULT_ENTRY);
	}

	public static int count() {
		return BY_ID.size();
	}

	public static List<String> allIds() {
		return List.copyOf(BY_ID.keySet());
	}

	/**
	 * Generates deterministic spiral vortex offsets around the book center (Y-up).
	 * Used by {@code worm_hole} and {@code polymorph} casts and previews.
	 */
	public static List<double[]> spiralOffsets(double maxRadius, double height, double turns, int count, double phase) {
		int n = Math.max(0, count);
		java.util.ArrayList<double[]> list = new java.util.ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			double t = n == 1 ? 0.5 : (double) i / (n - 1);
			double r = maxRadius * (0.2 + 0.8 * t);
			double angle = phase + t * turns * Math.PI * 2.0;
			double y = (t - 0.5) * height;
			list.add(new double[]{Math.cos(angle) * r, y, Math.sin(angle) * r});
		}
		return list;
	}

	/**
	 * Generates jagged vertical arc points above/around the book for electric/warp spells
	 * ({@code thunderbolt}, {@code blink}).
	 */
	public static List<double[]> arcOffsets(double radius, double height, int count, double phase) {
		int n = Math.max(0, count);
		java.util.ArrayList<double[]> list = new java.util.ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			double t = n == 1 ? 0.5 : (double) i / (n - 1);
			double zig = Math.sin(phase * 3.0 + i * 2.35) * radius;
			double zag = Math.cos(phase * 2.1 + i * 1.9) * radius * 0.65;
			double y = -0.15 + t * height;
			list.add(new double[]{zig, y, zag});
		}
		return list;
	}
}
