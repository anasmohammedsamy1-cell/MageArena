package com.magearena.world.build;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProceduralBuilderTest {
	@Test
	void palettePickAtIsDeterministicAndRespectsEntries() {
		Palette<String> p = Palette.<String>builder()
				.add("stone", 5)
				.add("mossy", 3)
				.add("cracked", 2)
				.build();
		String first = p.pickAt(123L, 10, 64, -5);
		assertEquals(first, p.pickAt(123L, 10, 64, -5));
		assertTrue(List.of("stone", "mossy", "cracked").contains(first));
	}

	@Test
	void geometryPrimitivesMatchExpectedShapes() {
		assertTrue(GeometryMath.inSphere(0, 0, 0, 4.0, false));
		assertFalse(GeometryMath.inSphere(0, 0, 0, 4.0, true));
		assertTrue(GeometryMath.inSphere(4, 0, 0, 4.0, true));

		assertTrue(GeometryMath.inCylinder(3, 0, 3.0, true));
		assertFalse(GeometryMath.inCylinder(0, 0, 3.0, true));

		assertTrue(GeometryMath.inArch(4, 0, 4, 1));
		assertFalse(GeometryMath.inArch(0, 0, 4, 1));

		var spiral = GeometryMath.spiralPoints(3.0, 12, 2.0);
		assertTrue(spiral.size() > 12);
		assertEquals(0, spiral.get(0).y());
		assertEquals(12, spiral.get(spiral.size() - 1).y());
	}

	@Test
	void noiseAndMirrorAreDeterministic() {
		double a = GeometryMath.valueNoise2d(999L, 12.5, -7.25, 6.0);
		double b = GeometryMath.valueNoise2d(999L, 12.5, -7.25, 6.0);
		assertEquals(a, b);
		assertTrue(a >= 0.0 && a <= 1.0);

		var mirrored = GeometryMath.mirror(List.of(new GeometryMath.IntPos(2, 1, 3)), true, true);
		assertEquals(4, mirrored.size());
	}
}
