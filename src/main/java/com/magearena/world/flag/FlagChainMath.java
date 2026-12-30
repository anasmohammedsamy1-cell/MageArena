package com.magearena.world.flag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Pure deterministic math for the 5-flag dungeon chain, gating rules, and compass target resolution.
 * Zero Minecraft runtime dependencies so JUnit tests can run with a fake {@link BiomeFinder}.
 */
public final class FlagChainMath {
	private static final long CHAIN_SALT = 0x4D414745_464C4147L; // "MAGEFLAG"

	/** Horizontal search result returned by a real or fake biome source. */
	public record BiomeMatch(int x, int y, int z, String biomeId) {
	}

	/** Abstraction over {@code ServerLevel.findClosestBiome3d} for deterministic unit testing. */
	@FunctionalInterface
	public interface BiomeFinder {
		BiomeMatch find(int flagIndex, String dimensionId, int targetX, int targetZ, int radius, int step);
	}

	/** Immutable chain layout parameters copied from {@code MageArenaConfig.World}. */
	public record ChainParams(
			double firstMinDistance,
			double firstMaxDistance,
			double spacing,
			double spacingVariance,
			int netherFlagCount,
			double netherMinDistance,
			double netherMaxDistance,
			int biomeSearchRadius,
			int biomeSearchStep) {

		public static ChainParams defaults() {
			return new ChainParams(1500.0, 2500.0, 2000.0, 250.0, 1, 700.0, 900.0, 2048, 32);
		}
	}

	/** Result of resolving a player's next compass target (spec 08). */
	public record CompassResolution(
			Status status,
			int flagIndex,
			String flagId,
			String targetDimensionId,
			int x,
			int y,
			int z) {

		public enum Status {
			/** Target is in the player's current dimension. */
			TRACKING,
			/** Next uncaptured flag is in another dimension ("The next flag lies beyond the portal"). */
			BEYOND_PORTAL,
			/** Nether compass used outside the Nether. */
			REQUIRES_NETHER,
			/** All 5 flags have already been captured by this player. */
			ALL_CAPTURED,
			/** Flag sites have not been initialized yet. */
			UNAVAILABLE
		}
	}

	private FlagChainMath() {
	}

	/**
	 * Computes the deterministic 5-flag site chain from {@code worldSeed} and world spawn.
	 * Same seed + spawn + params always produces identical coordinates across restarts and singleplayer/server.
	 */
	public static List<FlagSite> generateChain(long worldSeed, int spawnX, int spawnY, int spawnZ,
			ChainParams params, BiomeFinder biomeFinder) {
		Random rng = new Random(worldSeed ^ CHAIN_SALT);
		List<FlagSite> sites = new ArrayList<>(FlagDefinition.ALL.size());

		int prevOwX = spawnX;
		int prevOwZ = spawnZ;
		double baseAngle = rng.nextDouble() * Math.PI * 2.0;
		int owStepIndex = 0;
		int netherSlot = 0;

		for (FlagDefinition def : FlagDefinition.ALL) {
			boolean inNether = FlagDefinition.isNetherForConfig(def.index(), params.netherFlagCount());
			String dimId = inNether ? FlagDefinition.NETHER_ID : FlagDefinition.OVERWORLD_ID;

			int targetX;
			int targetZ;
			int fallbackY;
			if (inNether) {
				double angle = (rng.nextDouble() * Math.PI * 2.0) + (netherSlot * Math.PI);
				double dist = lerp(params.netherMinDistance(), params.netherMaxDistance(), rng.nextDouble());
				targetX = (int) Math.round(Math.cos(angle) * dist);
				targetZ = (int) Math.round(Math.sin(angle) * dist);
				fallbackY = 64;
				netherSlot++;
			} else {
				double dist;
				double angle;
				if (owStepIndex == 0) {
					dist = lerp(params.firstMinDistance(), params.firstMaxDistance(), rng.nextDouble());
					angle = baseAngle;
				} else {
					double jitter = (rng.nextDouble() * 2.0 - 1.0) * params.spacingVariance();
					dist = Math.max(200.0, params.spacing() + jitter);
					// Sweep gently along a curved arc (~40..85 degrees) so flags stay ~2000 apart without backtracking.
					double delta = Math.toRadians(40.0 + rng.nextDouble() * 45.0);
					angle = baseAngle + delta;
					baseAngle = angle;
				}
				targetX = prevOwX + (int) Math.round(Math.cos(angle) * dist);
				targetZ = prevOwZ + (int) Math.round(Math.sin(angle) * dist);
				fallbackY = Math.max(64, spawnY);
				prevOwX = targetX;
				prevOwZ = targetZ;
				owStepIndex++;
			}

			BiomeMatch match = biomeFinder == null ? null
					: biomeFinder.find(def.index(), dimId, targetX, targetZ,
							params.biomeSearchRadius(), params.biomeSearchStep());
			boolean fallback = (match == null);
			int x = fallback ? targetX : match.x();
			int y = fallback ? fallbackY : match.y();
			int z = fallback ? targetZ : match.z();
			String biomeId = fallback ? "fallback:" + def.preferredBiomeHint() : match.biomeId();

			if (!inNether && !fallback) {
				prevOwX = x;
				prevOwZ = z;
			}
			sites.add(new FlagSite(def.index(), def.id(), dimId, x, y, z, biomeId, fallback, false, false));
		}
		return List.copyOf(sites);
	}

	/**
	 * Gate rule: Flag 1 is always open. Dungeon N (2..5) opens only if the player has progress for Flag N-1.
	 */
	public static boolean canEnterDungeon(int flagIndex, Map<String, Integer> flagProgress) {
		if (flagIndex <= 1) {
			return true;
		}
		if (flagProgress == null) {
			return false;
		}
		return flagProgress.getOrDefault(FlagDefinition.progressKey(flagIndex - 1), 0) > 0;
	}

	/** Returns the lowest flag index (1..5) the player has not yet captured, or -1 if all 5 are captured. */
	public static int nextUncapturedFlag(Map<String, Integer> flagProgress) {
		for (int i = 1; i <= FlagDefinition.ALL.size(); i++) {
			if (flagProgress == null || flagProgress.getOrDefault(FlagDefinition.progressKey(i), 0) <= 0) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Resolves the compass target for a player according to spec 08:
	 * <ul>
	 *   <li>Normal Flag Compass: points to next uncaptured flag in the current dimension; returns
	 *       {@link CompassResolution.Status#BEYOND_PORTAL} when the next flag lies in another dimension.</li>
	 *   <li>Nether Flag Compass ({@code netherCompassOnly=true}): works only in the Nether and always
	 *       points to Flag 4, including when the optional two-Nether-flag layout also contains Flag 3.</li>
	 * </ul>
	 */
	public static CompassResolution resolveCompassTarget(List<FlagSite> sites,
			Map<String, Integer> flagProgress,
			String playerDimensionId,
			boolean netherCompassOnly) {
		if (sites == null || sites.isEmpty()) {
			return new CompassResolution(CompassResolution.Status.UNAVAILABLE, -1, "", "", 0, 0, 0);
		}
		if (netherCompassOnly) {
			if (!FlagDefinition.NETHER_ID.equals(playerDimensionId)) {
				return new CompassResolution(CompassResolution.Status.REQUIRES_NETHER, -1, "", FlagDefinition.NETHER_ID, 0, 0, 0);
			}
			// The Nether compass is a dedicated Flag 4 tool, not a generic "next Nether
			// flag" selector. In a two-Nether-flag layout Flag 3 must not capture its target.
			for (FlagSite site : sites) {
				if (site.index() == 4 && FlagDefinition.NETHER_ID.equals(site.dimensionId())) {
					if (flagProgress != null && flagProgress.getOrDefault(FlagDefinition.progressKey(4), 0) > 0) {
						return new CompassResolution(CompassResolution.Status.ALL_CAPTURED, -1, "", FlagDefinition.NETHER_ID, 0, 0, 0);
					}
					return new CompassResolution(CompassResolution.Status.TRACKING, site.index(), site.id(),
							site.dimensionId(), site.x(), site.y(), site.z());
				}
			}
			return new CompassResolution(CompassResolution.Status.UNAVAILABLE, -1, "", FlagDefinition.NETHER_ID, 0, 0, 0);
		}

		int next = nextUncapturedFlag(flagProgress);
		if (next < 0) {
			return new CompassResolution(CompassResolution.Status.ALL_CAPTURED, -1, "", playerDimensionId, 0, 0, 0);
		}
		FlagSite target = null;
		for (FlagSite s : sites) {
			if (s.index() == next) {
				target = s;
				break;
			}
		}
		if (target == null) {
			return new CompassResolution(CompassResolution.Status.UNAVAILABLE, -1, "", playerDimensionId, 0, 0, 0);
		}
		if (!target.dimensionId().equals(playerDimensionId)) {
			return new CompassResolution(CompassResolution.Status.BEYOND_PORTAL, target.index(), target.id(),
					target.dimensionId(), target.x(), target.y(), target.z());
		}
		return new CompassResolution(CompassResolution.Status.TRACKING, target.index(), target.id(),
				target.dimensionId(), target.x(), target.y(), target.z());
	}

	/** 2D Euclidean distance between two XZ coordinates. */
	public static double distance2d(int ax, int az, int bx, int bz) {
		double dx = bx - ax;
		double dz = bz - az;
		return Math.hypot(dx, dz);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * Math.max(0.0, Math.min(1.0, t));
	}
}
