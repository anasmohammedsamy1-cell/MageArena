package com.magearena.spell.missile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MissileMathTest {
	private static final double EPS = 1e-9;

	@Test
	void turnNeverExceedsTheTurnRate() {
		Vec3 dir = new Vec3(0, 0, 1);
		Vec3 desired = new Vec3(1, 0, 0); // 90 degrees away
		Vec3 turned = MissileMath.turnToward(dir, desired, Math.toRadians(25));
		double angle = Math.toDegrees(Math.acos(turned.dot(dir)));
		assertEquals(25.0, angle, 1e-6, "one tick must turn exactly the turn rate");
		assertEquals(1.0, turned.length(), EPS, "result must be a unit vector");
	}

	@Test
	void turnReachesTheTargetAndDoesNotOvershoot() {
		Vec3 dir = new Vec3(0, 0, 1);
		Vec3 desired = new Vec3(1, 0, 0);
		Vec3 current = dir;
		int ticks = 0;
		while (current.dot(desired) < 1 - 1e-9 && ticks < 100) {
			current = MissileMath.turnToward(current, desired, Math.toRadians(25));
			ticks++;
		}
		assertEquals(4, ticks, "90 degrees at 25 degrees per tick takes 4 ticks");
		assertTrue(current.dot(desired) > 1 - 1e-9, "must land on the target direction");
		// Once on target, further turns change nothing (no orbiting).
		Vec3 after = MissileMath.turnToward(current, desired, Math.toRadians(25));
		assertEquals(1.0, after.dot(desired), 1e-9);
	}

	@Test
	void turnHandlesExactlyOppositeDirections() {
		Vec3 dir = new Vec3(0, 0, 1);
		Vec3 turned = MissileMath.turnToward(dir, new Vec3(0, 0, -1), Math.toRadians(30));
		assertEquals(1.0, turned.length(), EPS);
		assertEquals(30.0, Math.toDegrees(Math.acos(turned.dot(dir))), 1e-6, "must still turn by the rate");
	}

	@Test
	void splitSizesAreFairAndNearestGetsTheRemainder() {
		assertArrayEquals(new int[] {7}, MissileMath.splitSizes(7, 1));
		assertArrayEquals(new int[] {4, 3}, MissileMath.splitSizes(7, 2));
		assertArrayEquals(new int[] {3, 2, 2}, MissileMath.splitSizes(7, 3));
		assertArrayEquals(new int[] {2, 2, 2, 1}, MissileMath.splitSizes(7, 4));
		assertArrayEquals(new int[] {2, 2, 1, 1, 1}, MissileMath.splitSizes(7, 5));
		assertArrayEquals(new int[] {2, 1, 1, 1, 1, 1}, MissileMath.splitSizes(7, 6));
		assertArrayEquals(new int[] {1, 1, 1, 1, 1, 1, 1}, MissileMath.splitSizes(7, 7));
		assertArrayEquals(new int[0], MissileMath.splitSizes(7, 0));
	}

	@Test
	void splitSizesAlwaysSumToTheMemberCount() {
		for (int members = 1; members <= 7; members++) {
			for (int streams = 1; streams <= members; streams++) {
				int sum = 0;
				for (int s : MissileMath.splitSizes(members, streams)) {
					sum += s;
				}
				assertEquals(members, sum, "members " + members + " streams " + streams);
			}
		}
	}

	@Test
	void helixMembersStayOnTheirCircle() {
		Vec3 dir = new Vec3(0, 0, 1);
		for (int i = 0; i < 7; i++) {
			Vec3 offset = MissileMath.helixOffset(dir, 0.35, 2 * Math.PI * i / 7);
			assertEquals(0.35, offset.length(), 1e-9, "helix radius");
			assertEquals(0.0, offset.dot(dir), 1e-9, "helix offset must be perpendicular to the axis");
		}
		assertEquals(Vec3.ZERO, MissileMath.helixOffset(dir, 0.0, 1.0), "zero radius means a straight bolt");
	}
}
