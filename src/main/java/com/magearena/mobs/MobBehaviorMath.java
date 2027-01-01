package com.magearena.mobs;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, Minecraft-independent rules and math for S15 regular mobs (spec 10).
 * Keeps combat formulas, threat tiers, spawn-weight ratios, ballistic leap trajectories,
 * Boggart burrow state machine, Frog tongue animation curve, and wind-push clamps unit-testable.
 */
public final class MobBehaviorMath {
	/** Ordered canonical roster of all 10 S15 regular mob IDs. */
	public static final List<String> ROSTER_IDS = List.of(
			"shadow_wizard",
			"ember_wizard",
			"skeleton_army",
			"bone_dog",
			"boggart",
			"frog_warrior",
			"thorn_treant",
			"sporeling",
			"crystal_golem",
			"storm_hawk");

	/** Shadow/Ember Wizard spell rotation (exact spec 10: Fire Ball, Magic Missile, Freeze). */
	public static final List<String> WIZARD_SPELLS = List.of("fire_ball", "magic_missile", "freeze");

	/** Overworld-native mobs must never be added to #mage_arena:nether_mobs. */
	public static final Set<String> NON_NETHER_TAG_MOBS = Set.copyOf(ROSTER_IDS);

	/** Vanilla Overworld baseline monster spawn weight (Creeper / Skeleton / Spider = 100). */
	public static final int VANILLA_COMMON_HOSTILE_WEIGHT = 100;

	/** Threat tiers driving combat stats and Minecraft-style spawn rarity ratios. */
	public enum ThreatTier {
		COMMON,
		INTERMEDIATE,
		DANGEROUS,
		RARE_ELITE
	}

	/** Explicit synchronized state machine phases for the Boggart ambush/burrow lifecycle. */
	public enum BoggartPhase {
		SURFACED,
		TELEGRAPHING,
		SINKING,
		BURROWED,
		EMERGING;

		public static BoggartPhase fromOrdinal(int ordinal) {
			BoggartPhase[] values = values();
			if (ordinal < 0 || ordinal >= values.length) {
				return SURFACED;
			}
			return values[ordinal];
		}
	}

	/** Canonical S15 threat-tier assignments used for balance verification and spawn-weight checks. */
	public static final Map<String, ThreatTier> THREAT_TIERS = Map.ofEntries(
			Map.entry("sporeling", ThreatTier.COMMON),
			Map.entry("skeleton_army", ThreatTier.COMMON),
			Map.entry("bone_dog", ThreatTier.COMMON),
			Map.entry("boggart", ThreatTier.INTERMEDIATE),
			Map.entry("frog_warrior", ThreatTier.INTERMEDIATE),
			Map.entry("shadow_wizard", ThreatTier.DANGEROUS),
			Map.entry("ember_wizard", ThreatTier.DANGEROUS),
			Map.entry("thorn_treant", ThreatTier.DANGEROUS),
			Map.entry("storm_hawk", ThreatTier.RARE_ELITE),
			Map.entry("crystal_golem", ThreatTier.RARE_ELITE));

	private MobBehaviorMath() {
	}

	/** Returns the threat tier assigned to a canonical S15 mob ID. */
	public static ThreatTier threatTierFor(String mobId) {
		ThreatTier tier = THREAT_TIERS.get(mobId);
		if (tier == null) {
			throw new IllegalArgumentException("Unknown S15 mob ID: " + mobId);
		}
		return tier;
	}

	/** Ratio of a mob's spawn weight against a reference baseline (e.g. vanilla Creeper=100 or common S15=45). */
	public static double spawnWeightRatio(int weight, int baselineWeight) {
		if (baselineWeight <= 0 || weight <= 0) {
			return 0.0;
		}
		return (double) weight / (double) baselineWeight;
	}

	/** True when a spawn weight sits inside the expected relative band for its threat tier. */
	public static boolean isWeightInTierBand(int weight, ThreatTier tier, int commonBaseline) {
		if (weight <= 0 || commonBaseline <= 0) {
			return false;
		}
		double r = spawnWeightRatio(weight, commonBaseline);
		return switch (tier) {
			case COMMON -> r >= 0.70 && r <= 1.15;
			case INTERMEDIATE -> r >= 0.40 && r <= 0.70;
			case DANGEROUS -> r >= 0.15 && r <= 0.35;
			case RARE_ELITE -> r >= 0.05 && r <= 0.20;
		};
	}

	/** Minecraft Java armor mitigation formula matching vanilla LivingEntity combat math. */
	public static double vanillaArmorDamage(double rawDamage, double armor, double toughness) {
		if (rawDamage <= 0.0 || !Double.isFinite(rawDamage)) {
			return 0.0;
		}
		double a = Math.max(0.0, Math.min(30.0, Double.isFinite(armor) ? armor : 0.0));
		double t = Math.max(0.0, Math.min(20.0, Double.isFinite(toughness) ? toughness : 0.0));
		double effectiveArmor = Math.max(a * 0.2, a - rawDamage / (2.0 + t * 0.25));
		double reduction = Math.max(0.0, Math.min(20.0, effectiveArmor)) / 25.0;
		return rawDamage * (1.0 - reduction);
	}

	/** Number of full-charge attacks of {@code rawDamage} needed to defeat a target with given HP/armor/toughness. */
	public static int expectedHitsToKill(double maxHp, double rawDamage, double armor, double toughness) {
		double perHit = vanillaArmorDamage(rawDamage, armor, toughness);
		if (perHit <= 1e-6 || maxHp <= 0.0) {
			return Integer.MAX_VALUE;
		}
		return (int) Math.ceil(maxHp / perHit);
	}

	/** Deterministic rotation index for Shadow/Ember Wizard spell selection. */
	public static String selectWizardSpell(int castIndex) {
		int idx = Math.floorMod(castIndex, WIZARD_SPELLS.size());
		return WIZARD_SPELLS.get(idx);
	}

	/** True when a wizard should trigger Blink retreat away from an approaching target. */
	public static boolean shouldWizardBlink(double distance, double triggerRange, int blinkCooldownTicks) {
		return blinkCooldownTicks <= 0 && Double.isFinite(distance) && distance >= 0.0 && distance <= triggerRange;
	}

	/** Computes a bounded horizontal retreat vector away from the threat, normalized and scaled. */
	public static double[] retreatOffset(double selfX, double selfZ, double threatX, double threatZ, double distance) {
		double dx = selfX - threatX;
		double dz = selfZ - threatZ;
		double len = Math.hypot(dx, dz);
		if (len < 1e-6) {
			return new double[] { distance, 0.0 };
		}
		return new double[] { (dx / len) * distance, (dz / len) * distance };
	}

	/** Applies Thorn Treant fire weakness multiplier cleanly (never lowers damage below input). */
	public static double applyFireWeakness(double damage, boolean isFireDamage, double multiplier) {
		if (!isFireDamage || damage <= 0.0 || !Double.isFinite(damage)) {
			return damage;
		}
		double safeMult = Double.isFinite(multiplier) ? Math.max(1.0, Math.min(4.0, multiplier)) : 1.0;
		return damage * safeMult;
	}

	/** True when Crystal Golem crosses into its one-shot shatter state. */
	public static boolean shouldCrystalGolemShatter(boolean alreadyShattered, double currentHp, double maxHp, double thresholdFraction) {
		if (alreadyShattered || currentHp <= 0.0 || maxHp <= 0.0) {
			return false;
		}
		double clamped = Math.max(0.05, Math.min(0.75, thresholdFraction));
		return (currentHp / maxHp) <= clamped;
	}

	/** Clamps Storm Hawk wind-push or dive velocity components to a safe upper magnitude. */
	public static double[] clampHorizontalVelocity(double vx, double vy, double vz, double maxMagnitude) {
		double cap = Math.max(0.1, Math.min(2.0, Double.isFinite(maxMagnitude) ? maxMagnitude : 0.85));
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (len <= cap || len < 1e-9) {
			return new double[] { vx, vy, vz };
		}
		double s = cap / len;
		return new double[] { vx * s, vy * s, vz * s };
	}

	/**
	 * Computes a stronger, bounded wind-charge-like knockback impulse away from the diving Storm Hawk
	 * with both horizontal push and vertical lift, capped cleanly to avoid void-launching.
	 */
	public static double[] computeStormHawkWindPush(double hawkX, double hawkZ, double targetX, double targetZ,
			double horizontalStrength, double verticalLift, double maxMagnitude) {
		double safeHoriz = Math.max(0.1, Math.min(1.8, Double.isFinite(horizontalStrength) ? horizontalStrength : 1.15));
		double safeVert = Math.max(0.05, Math.min(0.9, Double.isFinite(verticalLift) ? verticalLift : 0.52));
		double[] away = retreatOffset(targetX, targetZ, hawkX, hawkZ, safeHoriz);
		return clampHorizontalVelocity(away[0], safeVert, away[1], maxMagnitude);
	}

	/**
	 * Ballistic leap trajectory solver for Bone Dog. Computes {@code [vx, vy, vz]} so the hound
	 * visibly arcs upward and reaches the target's actual 3D position (including elevation delta).
	 * Uses Minecraft living-entity gravity (~0.08 blocks/tick^2) and drag-compensated flight time.
	 */
	public static double[] ballisticLeapVelocity(double fromX, double fromY, double fromZ,
			double toX, double toY, double toZ,
			double maxSpeed, double minLift, double maxLift) {
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		double horizDist = Math.hypot(dx, dz);
		double safeMax = Math.max(0.35, Math.min(1.65, Double.isFinite(maxSpeed) ? maxSpeed : 1.10));
		double safeMinLift = Math.max(0.20, Math.min(0.75, Double.isFinite(minLift) ? minLift : 0.42));
		double safeMaxLift = Math.max(safeMinLift, Math.min(0.95, Double.isFinite(maxLift) ? maxLift : 0.72));

		if (horizDist < 1e-4) {
			return new double[] { 0.0, safeMinLift, 0.0 };
		}
		// Scale flight ticks smoothly with horizontal distance (drag compensation ~1.18x).
		double flightTicks = Math.max(6.0, Math.min(18.0, horizDist * 1.65 + 3.0));
		double g = 0.08;
		double vx = (dx / flightTicks) * 1.18;
		double vz = (dz / flightTicks) * 1.18;
		double vy = (dy + 0.5 * g * flightTicks * flightTicks) / flightTicks;
		vy = Math.max(safeMinLift, Math.min(safeMaxLift, vy));

		double horizLen = Math.hypot(vx, vz);
		double maxHoriz = Math.max(0.25, safeMax * 0.92);
		if (horizLen > maxHoriz) {
			double scale = maxHoriz / horizLen;
			vx *= scale;
			vz *= scale;
		}
		double total = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (total > safeMax) {
			double scale = safeMax / total;
			vx *= scale;
			vy = Math.max(safeMinLift * 0.85, vy * scale);
			vz *= scale;
		}
		return new double[] { vx, vy, vz };
	}

	/** Explicit next-state transition helper for Boggart's ambush/burrow lifecycle. */
	public static BoggartPhase nextBoggartPhase(BoggartPhase current, int phaseTicksRemaining, boolean ambushReady) {
		if (phaseTicksRemaining > 0) {
			return current;
		}
		return switch (current) {
			case SURFACED -> ambushReady ? BoggartPhase.TELEGRAPHING : BoggartPhase.SURFACED;
			case TELEGRAPHING -> BoggartPhase.SINKING;
			case SINKING -> BoggartPhase.BURROWED;
			case BURROWED -> BoggartPhase.EMERGING;
			case EMERGING -> BoggartPhase.SURFACED;
		};
	}

	/** Returns true only when Boggart is allowed to execute normal melee attacks. */
	public static boolean boggartCanMelee(BoggartPhase phase) {
		return phase == BoggartPhase.SURFACED;
	}

	/** Smooth 0..1 progress within a Boggart burrow phase. */
	public static float boggartPhaseProgress(int ticksRemaining, int totalTicks) {
		if (totalTicks <= 0) {
			return 1.0F;
		}
		float elapsed = (float) (totalTicks - Math.max(0, Math.min(totalTicks, ticksRemaining)));
		return Math.max(0.0F, Math.min(1.0F, elapsed / (float) totalTicks));
	}

	/** Triangular extend→hold→retract curve (0..1) for the Frog Warrior's animated mouth tongue. */
	public static double tongueExtensionFraction(int ticksRemaining, int totalTicks) {
		if (ticksRemaining <= 0 || totalTicks <= 0) {
			return 0.0;
		}
		double p = 1.0 - Math.max(0.0, Math.min(1.0, (double) ticksRemaining / (double) totalTicks));
		if (p < 0.25) {
			return p / 0.25;
		}
		if (p < 0.60) {
			return 1.0;
		}
		return Math.max(0.0, (1.0 - p) / 0.40);
	}

	/** Bone Dog circling tangent direction around a target (clockwise or counter-clockwise). */
	public static double[] boneDogCircleVector(double selfX, double selfZ, double targetX, double targetZ,
			double preferredRange, boolean clockwise) {
		double dx = targetX - selfX;
		double dz = targetZ - selfZ;
		double dist = Math.hypot(dx, dz);
		if (dist < 1e-6) {
			return new double[] { 1.0, 0.0 };
		}
		double nx = dx / dist;
		double nz = dz / dist;
		double tx = clockwise ? -nz : nz;
		double tz = clockwise ? nx : -nx;
		double radialBias = Math.max(-0.6, Math.min(0.6, (dist - preferredRange) * 0.25));
		double rx = tx + nx * radialBias;
		double rz = tz + nz * radialBias;
		double rLen = Math.hypot(rx, rz);
		return rLen < 1e-6 ? new double[] { tx, tz } : new double[] { rx / rLen, rz / rLen };
	}

	/** Bounded pack ally count clamp for Skeleton Army (prevents unlimited/recursive rallying). */
	public static int clampPackAllies(int requested, int maxAllowed) {
		int cap = Math.max(1, Math.min(8, maxAllowed));
		return Math.max(0, Math.min(cap, requested));
	}

	/** Bounded spawn group validation (min >= 1, max >= min, max <= 6). */
	public static boolean isValidSpawnGroup(int weight, int minGroup, int maxGroup) {
		return weight >= 0 && minGroup >= 1 && maxGroup >= minGroup && maxGroup <= 6;
	}

	/** Computes safe horizontal pull/leap vector clamped by {@code maxSpeed}. */
	public static double[] scaledDirection(double fromX, double fromY, double fromZ,
			double toX, double toY, double toZ, double speed, double yLift) {
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1e-6) {
			return new double[] { 0.0, yLift, 0.0 };
		}
		double safeSpeed = Math.max(0.05, Math.min(1.5, speed));
		return new double[] { (dx / len) * safeSpeed, Math.max(-0.7, Math.min(0.8, (dy / len) * safeSpeed + yLift)), (dz / len) * safeSpeed };
	}
}
