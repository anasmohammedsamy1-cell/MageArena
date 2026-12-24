package com.magearena.spell.freeze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class FreezeMathTest {
	@Test
	void durationsAndRadiiMatchSpecPerLevel() {
		assertEquals(4.0, FreezeMath.durationSeconds(1, 4.0, 5.0, 6.0), 1e-6);
		assertEquals(5.0, FreezeMath.durationSeconds(2, 4.0, 5.0, 6.0), 1e-6);
		assertEquals(6.0, FreezeMath.durationSeconds(3, 4.0, 5.0, 6.0), 1e-6);
		assertEquals(80, FreezeMath.secondsToTicks(4.0));
		assertEquals(100, FreezeMath.secondsToTicks(5.0));
		assertEquals(120, FreezeMath.secondsToTicks(6.0));
		assertEquals(0.0, FreezeMath.radius(1, 3.0, 6.0), 1e-6);
		assertEquals(3.0, FreezeMath.radius(2, 3.0, 6.0), 1e-6);
		assertEquals(6.0, FreezeMath.radius(3, 3.0, 6.0), 1e-6);
	}

	@Test
	void damageScalesAndRespectsCap() {
		assertEquals(4.0, FreezeMath.damage(4.0, 1.0, 4.0), 1e-6);
		assertEquals(6.0, FreezeMath.damage(4.0, 1.5, 4.0), 1e-6);
		assertEquals(8.0, FreezeMath.damage(4.0, 2.0, 4.0), 1e-6);
		assertEquals(16.0, FreezeMath.damage(4.0, 9.0, 4.0), 1e-6);
	}

	@Test
	void cageShellSurroundsBodyWithoutBlockingInterior() {
		List<int[]> offsets = FreezeMath.cageShellOffsets(0.6, 1.95);
		assertFalse(offsets.isEmpty());
		boolean hasCap = false;
		for (int[] o : offsets) {
			assertFalse(o[0] == 0 && o[2] == 0 && o[1] < 2, "cage must not place ice inside target body center");
			if (o[1] == 2 && o[0] == 0 && o[2] == 0) {
				hasCap = true;
			}
		}
		assertTrue(hasCap, "cage should include a cap block above target head");
	}

	@Test
	void adjacentWaterScanCoversFeetAndBelow() {
		List<int[]> offsets = FreezeMath.adjacentWaterOffsets(2);
		assertTrue(offsets.stream().anyMatch(o -> o[0] == 1 && o[1] == 0 && o[2] == 0));
		assertTrue(offsets.stream().anyMatch(o -> o[0] == 0 && o[1] == -1 && o[2] == 2));
		assertTrue(offsets.stream().noneMatch(o -> o[0] == 2 && o[2] == 2));
	}

	@Test
	void pointToSegmentDistanceMatchesGeometry() {
		assertEquals(0.0, FreezeMath.distanceSqPointToSegment(5, 0, 0, 0, 0, 0, 10, 0, 0), 1e-6);
		assertEquals(4.0, FreezeMath.distanceSqPointToSegment(5, 2, 0, 0, 0, 0, 10, 0, 0), 1e-6);
		assertEquals(9.0, FreezeMath.distanceSqPointToSegment(13, 0, 0, 0, 0, 0, 10, 0, 0), 1e-6);
	}
}
