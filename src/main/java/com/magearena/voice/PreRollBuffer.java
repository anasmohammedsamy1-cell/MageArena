package com.magearena.voice;

/**
 * The last moments of audio before speech was detected. A new recognition stream gets them first, so the start of the
 * word is not cut off.
 *
 * <p>Order matters: feed {@link #snapshot()}, then the current block, and only then {@link #write} the current block.
 * Writing first puts the block into the snapshot as well, and the recognizer hears it twice. The game did that up to
 * the S04 fix pass, and it hid most spoken spells (see CONTEXT.md, "S04 voice tuning").
 */
public final class PreRollBuffer {
	private final float[] ring;
	private int pos;
	private int size;

	/** @param capacity number of samples to keep; 0 keeps nothing */
	public PreRollBuffer(int capacity) {
		if (capacity < 0) {
			throw new IllegalArgumentException("capacity must be 0 or more, got " + capacity);
		}
		this.ring = new float[capacity];
	}

	public void write(float[] samples) {
		int kept = Math.min(samples.length, ring.length);
		for (int i = samples.length - kept; i < samples.length; i++) {
			ring[pos] = samples[i];
			pos = (pos + 1) % ring.length;
		}
		size = Math.min(ring.length, size + kept);
	}

	/** The kept samples, oldest first. Empty until something was written. */
	public float[] snapshot() {
		float[] out = new float[size];
		for (int i = 0; i < size; i++) {
			out[i] = ring[Math.floorMod(pos - size + i, ring.length)];
		}
		return out;
	}

	public void clear() {
		pos = 0;
		size = 0;
	}
}
