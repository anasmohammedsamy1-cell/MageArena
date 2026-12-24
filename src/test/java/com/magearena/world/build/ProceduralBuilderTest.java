package com.magearena.world.build;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProceduralBuilderTest {
	@Test
	void hollowSphereHasFewerBlocksThanSolidSphere() {
		List<GeometryMath.Point> solid = GeometryMath.sphereOffsets(4, false);
		List<GeometryMath.Point> hollow = GeometryMath.sphereOffsets(4, true);
		assertFalse(hollow.isEmpty());
		assertTrue(hollow.size() < solid.size());
	}

	@Test
	void cylinderHeightAndRadiusAreRespected() {
		List<GeometryMath.Point> cyl = GeometryMath.cylinderOffsets(3, 7, false);
		assertFalse(cyl.isEmpty());
		for (GeometryMath.Point p : cyl) {
			assertTrue(p.y() >= 0 && p.y() < 7);
			assertTrue(p.x() * p.x() + p.z() * p.z() <= 9);
		}
	}

	@Test
	void archAndSpiralProduceNonEmptyUniquePoints() {
		assertFalse(GeometryMath.archOffsets(5, 1, 2, false).isEmpty());
		List<GeometryMath.Point> spiral = GeometryMath.spiralOffsets(3.5, 14, 2.5);
		assertFalse(spiral.isEmpty());
		assertEquals(spiral.size(), new HashSet<>(spiral).size());
	}

	@Test
	void valueNoiseIsDeterministicAndBounded() {
		for (int x = -10; x <= 10; x++) {
			for (int z = -10; z <= 10; z++) {
				double a = GeometryMath.valueNoise2D(12345L, x * 0.27, z * 0.31);
				double b = GeometryMath.valueNoise2D(12345L, x * 0.27, z * 0.31);
				assertEquals(a, b);
				assertTrue(a >= 0.0 && a <= 1.0);
			}
		}
	}

	@Test
	void symmetryHelpersProduceExpectedCounts() {
		GeometryMath.Point p = new GeometryMath.Point(3, 2, 4);
		assertEquals(2, GeometryMath.mirrorX(p).size());
		assertEquals(2, GeometryMath.mirrorZ(p).size());
		assertEquals(4, new HashSet<>(GeometryMath.mirror4Way(p)).size());
		assertEquals(1, GeometryMath.mirrorX(new GeometryMath.Point(0, 2, 4)).size());
	}

	@Test
	void paletteIsDeterministicAndRejectsInvalidWeights() {
		Palette<String> p = Palette.<String>builder()
				.add("stone", 5)
				.add("moss", 3)
				.add("cracked", 2)
				.build();
		assertEquals(3, p.size());
		assertEquals(10, p.totalWeight());
		String first = p.pickAt(99L, 12, 64, -8);
		assertEquals(first, p.pickAt(99L, 12, 64, -8));

		Set<String> seen = new HashSet<>();
		for (int i = 0; i < 64; i++) {
			seen.add(p.pickAt(99L, i, 64, i * 3));
		}
		assertEquals(3, seen.size());

		assertThrows(IllegalArgumentException.class, () -> Palette.<String>builder().add("bad", 0));
		assertThrows(IllegalStateException.class, () -> Palette.<String>builder().build());
	}
}
