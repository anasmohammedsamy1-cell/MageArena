package com.magearena.spell;

/** Per-cast budget for particles or temporary block changes. Spend returns false when empty. */
public final class CastBudget {
	private int remaining;

	public CastBudget(int total) {
		this.remaining = Math.max(0, total);
	}

	public synchronized boolean spend(int amount) {
		if (amount > remaining) {
			return false;
		}
		remaining -= amount;
		return true;
	}

	public synchronized int remaining() {
		return remaining;
	}
}
