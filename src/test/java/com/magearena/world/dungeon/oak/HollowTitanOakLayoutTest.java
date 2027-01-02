package com.magearena.world.dungeon.oak;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HollowTitanOakLayoutTest {
	@Test
	void footprintAndVerticalDimensionsMatchSpec() {
		var plan = HollowTitanOakLayout.plan(20270101L);
		assertEquals(130, plan.footprintWidth());
		assertEquals(130, plan.footprintDepth());
		assertEquals(40, HollowTitanOakLayout.ROOT_DEPTH);
		assertEquals(90, HollowTitanOakLayout.CANOPY_HEIGHT);
		assertEquals(HollowTitanOakLayout.STRUCTURE_ID, "mage_arena:hollow_titan_oak");
	}

	@Test
	void hasFiveAscendingChambersThreeNestsAndThreeHiddenRooms() {
		var plan = HollowTitanOakLayout.plan(123456L);
		assertEquals(5, plan.chambers().size());
		assertEquals(3, plan.nests().size());
		assertEquals(3, plan.hiddenRooms().size());
		assertTrue(plan.roots().size() >= 4);
		assertTrue(plan.branches().size() >= 4);
		assertTrue(plan.platforms().size() >= 3);

		int prevY = Integer.MIN_VALUE;
		for (var ch : plan.chambers()) {
			assertTrue(ch.center().y() > prevY, "Chambers must ascend vertically");
			prevY = ch.center().y();
		}
		assertTrue(plan.bossSpawnPos().y() > prevY, "Boss arena must sit above chamber 5 in the canopy");
		assertTrue(plan.altarPos().z() > plan.bossSpawnPos().z());
		assertTrue(plan.exitGateCenter().z() > plan.altarPos().z());
	}

	@Test
	void deterministicPerSeedAndVariesAcrossSeeds() {
		var a1 = HollowTitanOakLayout.plan(999L);
		var a2 = HollowTitanOakLayout.plan(999L);
		var b = HollowTitanOakLayout.plan(1001L);
		assertEquals(a1, a2);
		assertNotEquals(a1.yawOffsetRad(), b.yawOffsetRad());
		assertNotEquals(a1.nests().get(0).center(), b.nests().get(0).center());
	}

	@Test
	void allSubRoomsStayInsideFootprint() {
		var plan = HollowTitanOakLayout.plan(42L);
		for (var nest : plan.nests()) {
			assertInFootprint(nest.center());
		}
		for (var room : plan.hiddenRooms()) {
			assertInFootprint(room.center());
			assertInFootprint(room.chestPos());
		}
		assertInFootprint(plan.entranceLanding());
		assertInFootprint(plan.gateCenter());
		assertInFootprint(plan.mirrorPos());
		assertInFootprint(plan.bossSpawnPos());
		assertInFootprint(plan.altarPos());
		assertInFootprint(plan.chestPos());
		assertInFootprint(plan.exitGateCenter());
	}

	private static void assertInFootprint(HollowTitanOakLayout.Vec3i p) {
		assertTrue(p.x() >= HollowTitanOakLayout.MIN_X && p.x() <= HollowTitanOakLayout.MAX_X, "x out of bounds: " + p);
		assertTrue(p.z() >= HollowTitanOakLayout.MIN_Z && p.z() <= HollowTitanOakLayout.MAX_Z, "z out of bounds: " + p);
		assertTrue(p.y() >= -HollowTitanOakLayout.ROOT_DEPTH && p.y() <= HollowTitanOakLayout.CANOPY_HEIGHT, "y out of bounds: " + p);
	}
}
