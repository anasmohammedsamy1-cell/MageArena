package com.magearena.world.build;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProceduralBuilderTest {
	@Test
	void paletteIsDeterministicAndSingleReturnsSameValue() {
		Palette<String> single = Palette.single("stone");
		assertEquals("stone", single.pickAt(123L, 1, 2, 3));

		Palette<String> weighted = Palette.<String>builder()
				.add("a", 5)
				.add("b", 3)
				.add("c", 2)
				.build();
		String first = weighted.pickAt(99L, 10, 64, -7);
		assertEquals(first, weighted.pickAt(99L, 10, 64, -7));
	}

	@Test
	void geometryPrimitivesMatchBounds() {
		assertTrue(GeometryMath.inSphere(0, 0, 0, 4, false));
		assertFalse(GeometryMath.inSphere(0, 0, 0, 4, true));
		assertTrue(GeometryMath.inSphere(4, 0, 0, 4, true));
		assertFalse(GeometryMath.inSphere(5, 0, 0, 4, false));

		assertTrue(GeometryMath.inCylinder(4, 0, 4, true));
		assertFalse(GeometryMath.inCylinder(0, 0, 4, true));
		assertTrue(GeometryMath.inArchRing(3, 0, 3, 1));
		assertFalse(GeometryMath.inArchRing(0, 0, 3, 1));

		double n = GeometryMath.valueNoise2D(42L, 3.5, -2.25, 4.0);
		assertTrue(n >= 0.0 && n <= 1.0);
	}
}
