package com.magearena.world.dungeon.oak;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure zero-Minecraft deterministic layout planner for Flag Dungeon 1: the Hollow Titan Oak.
 *
 * <p>Spec 11.1 row 1 geometry (relative to {@code origin = (0, 0, 0)}):
 * <ul>
 *   <li>Footprint: {@code 130 x 130} ({@code [-65, +64]} on X and Z)</li>
 *   <li>Vertical span: {@code -40} deep buttress roots to {@code +90} canopy crown</li>
 *   <li>Open south entrance courtyard with arch and Talking Mirror</li>
 *   <li>5 ascending sealed combat chambers (Root Vault -> Crown Belfry)</li>
 *   <li>3 spider/ant nest cavities with bounded spawn anchors</li>
 *   <li>3 hidden loot rooms tucked into roots, trunk cleft, and upper canopy branch</li>
 *   <li>Hanging wooden platforms and bridges linking chambers to the canopy boss arena</li>
 * </ul>
 */
public final class HollowTitanOakLayout {
	public static final String STRUCTURE_ID = "mage_arena:hollow_titan_oak";
	public static final int HALF_FOOTPRINT = 65; // -65..+64 = 130 blocks span
	public static final int MIN_X = -65;
	public static final int MAX_X = 64;
	public static final int MIN_Z = -65;
	public static final int MAX_Z = 64;
	public static final int ROOT_DEPTH = 40;
	public static final int CANOPY_HEIGHT = 90;
	public static final int TRUNK_OUTER_RADIUS = 18;
	public static final int TRUNK_INNER_RADIUS = 13;
	public static final int CHAMBER_COUNT = 5;
	public static final int NEST_COUNT = 3;
	public static final int HIDDEN_ROOM_COUNT = 3;

	public record Vec3i(int x, int y, int z) {
		public Vec3i offset(int dx, int dy, int dz) {
			return new Vec3i(x + dx, y + dy, z + dz);
		}
	}

	public record RootArm(double angleRad, int length, int depth, int baseRadius) {
	}

	public record BranchArm(double angleRad, int startY, int endY, int length, int radius) {
	}

	public record ChamberSpec(int index, Vec3i center, int radius, int height, int totalWaves) {
	}

	public record NestSpec(int index, Vec3i center, int radius, Vec3i bridgeTarget) {
	}

	public record HiddenRoomSpec(int index, Vec3i center, int radius, Vec3i chestPos, Vec3i accessFrom) {
	}

	public record PlatformSpec(Vec3i center, int radius, boolean hasBridgeToCenter) {
	}

	public record Plan(
			long seed,
			int baseRotationSteps,
			double yawOffsetRad,
			Vec3i entranceLanding,
			Vec3i gateCenter,
			Vec3i mirrorPos,
			Vec3i bossSpawnPos,
			Vec3i altarPos,
			Vec3i chestPos,
			Vec3i exitGateCenter,
			List<RootArm> roots,
			List<BranchArm> branches,
			List<ChamberSpec> chambers,
			List<NestSpec> nests,
			List<HiddenRoomSpec> hiddenRooms,
			List<PlatformSpec> platforms) {

		public int footprintWidth() {
			return MAX_X - MIN_X + 1;
		}

		public int footprintDepth() {
			return MAX_Z - MIN_Z + 1;
		}
	}

	private HollowTitanOakLayout() {
	}

	/** Deterministic splitmix64 PRNG so layouts match identically across JVM/platforms. */
	private static final class SeededRng {
		private long state;

		SeededRng(long seed) {
			this.state = seed ^ 0x9E37_79B9_7F4A_7C15L;
		}

		long nextLong() {
			long z = (state += 0x9E37_79B9_7F4A_7C15L);
			z = (z ^ (z >>> 30)) * 0xBF58_476D_1CE4_E5B9L;
			z = (z ^ (z >>> 27)) * 0x94D0_49BB_1331_11EBL;
			return z ^ (z >>> 31);
		}

		double nextDouble() {
			return ((nextLong() >>> 11) * 0x1.0p-53);
		}

		double range(double min, double max) {
			return min + nextDouble() * (max - min);
		}

		int rangeInt(int min, int maxInclusive) {
			if (maxInclusive <= min) {
				return min;
			}
			return min + (int) Math.floor(nextDouble() * (maxInclusive - min + 1));
		}
	}

	public static Plan plan(long seed) {
		SeededRng rng = new SeededRng(seed);
		int baseRot = rng.rangeInt(0, 3);
		double yawOffset = rng.range(0.0, Math.PI * 2.0);

		// 6 massive flared buttress roots reaching deep underground (-40) and out near ±60.
		List<RootArm> roots = new ArrayList<>(6);
		for (int i = 0; i < 6; i++) {
			double angle = yawOffset + i * (Math.PI * 2.0 / 6.0) + rng.range(-0.22, 0.22);
			int len = rng.rangeInt(42, 58);
			int depth = i % 2 == 0 ? ROOT_DEPTH : rng.rangeInt(28, 37);
			int radius = rng.rangeInt(4, 6);
			roots.add(new RootArm(angle, len, depth, radius));
		}

		// 6 sweeping canopy boughs supporting crown dome and exterior traversal.
		List<BranchArm> branches = new ArrayList<>(6);
		for (int i = 0; i < 6; i++) {
			double angle = yawOffset + Math.PI / 6.0 + i * (Math.PI * 2.0 / 6.0) + rng.range(-0.20, 0.20);
			int startY = rng.rangeInt(46, 56);
			int endY = rng.rangeInt(68, 79);
			int len = rng.rangeInt(40, 54);
			int radius = rng.rangeInt(3, 5);
			branches.add(new BranchArm(angle, startY, endY, len, radius));
		}

		// Entrance on the south (-Z) face so player walks directly north (+Z) into the hollow trunk.
		Vec3i entranceLanding = new Vec3i(0, 1, -26);
		Vec3i gateCenter = new Vec3i(0, 1, -17);
		Vec3i mirrorPos = new Vec3i(4, 1, -22);

		// 5 ascending combat/seal chambers: Root Vault -> Lower Hollow -> Mid Heartwood -> Upper Bough -> Crown Belfry.
		List<ChamberSpec> chambers = List.of(
				new ChamberSpec(1, new Vec3i(0, -18, 0), 11, 8, 2),
				new ChamberSpec(2, new Vec3i(0, 2, 0), 12, 8, 2),
				new ChamberSpec(3, new Vec3i(0, 18, 0), 12, 8, 2),
				new ChamberSpec(4, new Vec3i(0, 34, 0), 12, 8, 2),
				new ChamberSpec(5, new Vec3i(0, 50, 0), 12, 8, 2)
		);

		// 3 nest rooms (spider/ant themes) branching off the trunk/roots/canopy.
		List<NestSpec> nests = new ArrayList<>(NEST_COUNT);
		int[] nestYs = {-16, 20, 48};
		int[] nestDist = {28, 26, 30};
		for (int i = 0; i < NEST_COUNT; i++) {
			double a = yawOffset + 0.55 + i * (Math.PI * 2.0 / NEST_COUNT) + rng.range(-0.18, 0.18);
			int nx = clampXZ((int) Math.round(Math.cos(a) * nestDist[i]), 5);
			int nz = clampXZ((int) Math.round(Math.sin(a) * nestDist[i]), 5);
			int bx = clampXZ((int) Math.round(Math.cos(a) * (TRUNK_INNER_RADIUS - 2)), 2);
			int bz = clampXZ((int) Math.round(Math.sin(a) * (TRUNK_INNER_RADIUS - 2)), 2);
			nests.add(new NestSpec(i + 1, new Vec3i(nx, nestYs[i], nz), 6, new Vec3i(bx, nestYs[i], bz)));
		}

		// 3 hidden loot rooms (opposite azimuths from nests) containing barrels with hollow_titan_oak_hidden loot.
		List<HiddenRoomSpec> hiddenRooms = new ArrayList<>(HIDDEN_ROOM_COUNT);
		int[] hiddenYs = {-14, 14, 52};
		int[] hiddenDist = {27, 25, 31};
		for (int i = 0; i < HIDDEN_ROOM_COUNT; i++) {
			double a = yawOffset + 1.60 + i * (Math.PI * 2.0 / HIDDEN_ROOM_COUNT) + rng.range(-0.16, 0.16);
			int hx = clampXZ((int) Math.round(Math.cos(a) * hiddenDist[i]), 4);
			int hz = clampXZ((int) Math.round(Math.sin(a) * hiddenDist[i]), 4);
			int ax = clampXZ((int) Math.round(Math.cos(a) * (TRUNK_INNER_RADIUS - 1)), 2);
			int az = clampXZ((int) Math.round(Math.sin(a) * (TRUNK_INNER_RADIUS - 1)), 2);
			Vec3i center = new Vec3i(hx, hiddenYs[i], hz);
			hiddenRooms.add(new HiddenRoomSpec(i + 1, center, 4, center.offset(0, 1, 0), new Vec3i(ax, hiddenYs[i], az)));
		}

		// Hanging wooden platforms around the vertical shaft and exterior canopy overlooks.
		List<PlatformSpec> platforms = new ArrayList<>();
		int[] platYs = {8, 26, 42, 62};
		for (int i = 0; i < platYs.length; i++) {
			double a = yawOffset + i * 1.45 + rng.range(-0.2, 0.2);
			int dist = i == 3 ? 22 : 8;
			int px = clampXZ((int) Math.round(Math.cos(a) * dist), 4);
			int pz = clampXZ((int) Math.round(Math.sin(a) * dist), 4);
			platforms.add(new PlatformSpec(new Vec3i(px, platYs[i], pz), i == 3 ? 4 : 3, true));
		}

		// Canopy boss arena (elevated open-air / vaulted dome at y=66..84).
		Vec3i bossSpawnPos = new Vec3i(0, 67, 0);
		Vec3i altarPos = new Vec3i(0, 67, 14);
		Vec3i chestPos = new Vec3i(4, 67, 14);
		Vec3i exitGateCenter = new Vec3i(0, 67, 18);

		return new Plan(
				seed,
				baseRot,
				yawOffset,
				entranceLanding,
				gateCenter,
				mirrorPos,
				bossSpawnPos,
				altarPos,
				chestPos,
				exitGateCenter,
				List.copyOf(roots),
				List.copyOf(branches),
				List.copyOf(chambers),
				List.copyOf(nests),
				List.copyOf(hiddenRooms),
				List.copyOf(platforms));
	}

	private static int clampXZ(int v, int margin) {
		return Math.max(MIN_X + margin, Math.min(MAX_X - margin, v));
	}
}
