package com.magearena.voice;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PreRollBufferTest {
	@Test
	void keepsTheNewestSamplesOldestFirst() {
		PreRollBuffer b = new PreRollBuffer(5);
		assertArrayEquals(new float[0], b.snapshot(), "empty before the first block");
		b.write(new float[] {1, 2, 3});
		assertArrayEquals(new float[] {1, 2, 3}, b.snapshot(), "only what was written, no padding");
		b.write(new float[] {4, 5, 6});
		assertArrayEquals(new float[] {2, 3, 4, 5, 6}, b.snapshot());
		b.write(new float[] {7, 8, 9, 10, 11, 12, 13});
		assertArrayEquals(new float[] {9, 10, 11, 12, 13}, b.snapshot(), "a block longer than the buffer keeps its end");
	}

	@Test
	void clearForgetsEverything() {
		PreRollBuffer b = new PreRollBuffer(4);
		b.write(new float[] {1, 2, 3});
		b.clear();
		assertArrayEquals(new float[0], b.snapshot());
		b.write(new float[] {4, 5});
		assertArrayEquals(new float[] {4, 5}, b.snapshot());
	}

	@Test
	void zeroCapacityKeepsNothing() {
		PreRollBuffer b = new PreRollBuffer(0);
		b.write(new float[] {1, 2});
		assertArrayEquals(new float[0], b.snapshot());
		assertThrows(IllegalArgumentException.class, () -> new PreRollBuffer(-1));
	}
}
