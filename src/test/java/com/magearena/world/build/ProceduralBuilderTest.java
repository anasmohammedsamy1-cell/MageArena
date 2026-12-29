package com.magearena.world.build;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure JVM unit tests for {@link Palette} and {@link GeometryMath} (no Minecraft runtime required). */
class ProceduralBuilderTest {
	@Test
	void paletteSingleAlwaysReturnsValue() {
		Palette<String> p = Palette.single("stone");
		assertEquals(1, p.size());
		assertEquals(1, p.totalWeight());
		for (int i = -20; i <= 20; i++) {
			assertEquals("stone", p.pickAt(1234L, i, i + 1, i - 3));
		}
	}

	@Test
	void palettePickIsDeterministicAndFollowsWeights() {
		Palette<String> p = Palette.<String>builder()
				.add("common", 8)
				.add("rare", 2)
				.build();
		assertEquals(p.pickAt(42L, 10, 64, -5), p.pickAt(42L, 10, 64, -5));

		Map<String, Integer> counts = new HashMap<>();
		for (int x = 0; x < 50; x++) {
			for (int z = 0; z < 40; z++) {
				counts.merge(p.pickAt(99L, x, 64, z), 1, Integer::sum);
			}
		}
		int common = counts.getOrDefault("common", 0);
		int rare = counts.getOrDefault("rare", 0);
		assertEquals(2000, common + rare);
		assertTrue(common > rare * 2, "Expected common (" + common + ") to greatly exceed rare (" + rare + ")");
	}

	@Test
	void paletteRejectsInvalidWeightsAndEmptyBuild() {
		assertThrows(IllegalArgumentException.class, () -> Palette.<String>builder().add("bad", 0));
		assertThrows(IllegalStateException.class, () -> Palette.<String>builder().build());
	}

	@Test
	void noiseAndFbmAreDeterministicAndBounded() {
		for (int i = 0; i < 100; i++) {
			double x = i * 0.37 - 12.5;
			double z = i * 0.19 + 7.25;
			double n1 = GeometryMath.valueNoise2D(777L, x, z);
			double n2 = GeometryMath.valueNoise2D(777L, x, z);
			assertEquals(n1, n2);
			assertTrue(n1 >= 0.0 && n1 <= 1.0, "valueNoise2D out of [0,1]: " + n1);

			double f = GeometryMath.fbm2D(777L, x, z, 4);
			assertTrue(f >= 0.0 && f <= 1.0, "fbm2D out of [0,1]: " + f);
		}
	}

	@Test
	void shapeGeneratorsProduceExpectedBounds() {
		List<GeometryMath.Point3i> hollowSphere = GeometryMath.sphereOffsets(4, true);
		List<GeometryMath.Point3i> solidSphere = GeometryMath.sphereOffsets(4, false);
		assertFalse(hollowSphere.isEmpty());
		assertTrue(hollowSphere.size() < solidSphere.size());
		assertFalse(hollowSphere.contains(new GeometryMath.Point3i(0, 0, 0)));
		assertTrue(solidSphere.contains(new GeometryMath.Point3i(0, 0, 0)));

		List<GeometryMath.Point3i> cylinder = GeometryMath.cylinderOffsets(4, 8, true);
		assertFalse(cylinder.isEmpty());
		assertTrue(cylinder.stream().allMatch(p -> p.y() >= 0 && p.y() < 8));

		List<GeometryMath.Point3i> arch = GeometryMath.archOffsets(3, 1, 1, false);
		assertTrue(arch.contains(new GeometryMath.Point3i(-3, 0, 0)));
		assertTrue(arch.contains(new GeometryMath.Point3i(3, 0, 0)));
		assertTrue(arch.stream().anyMatch(p -> p.x() == 0 && p.y() == 4));

		List<GeometryMath.Point3i> spiral = GeometryMath.spiralOffsets(3.5, 14, 2.5);
		assertFalse(spiral.isEmpty());
		assertTrue(spiral.stream().allMatch(p -> p.y() >= 0 && p.y() <= 13));
	}

	@Test
	void symmetryMirror4WayIncludesAllQuadrants() {
		List<GeometryMath.Point3i> mirrored = GeometryMath.mirror4Way(List.of(new GeometryMath.Point3i(2, 5, 3)));
		assertEquals(4, mirrored.size());
		assertTrue(mirrored.contains(new GeometryMath.Point3i(2, 5, 3)));
		assertTrue(mirrored.contains(new GeometryMath.Point3i(-2, 5, 3)));
		assertTrue(mirrored.contains(new GeometryMath.Point3i(2, 5, -3)));
		assertTrue(mirrored.contains(new GeometryMath.Point3i(-2, 5, -3)));
	}
}
