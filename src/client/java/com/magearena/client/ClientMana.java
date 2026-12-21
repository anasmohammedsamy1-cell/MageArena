package com.magearena.client;

/** Client copy of the player's mana, updated by {@code ManaSyncPayload}. Read by the HUD. */
public final class ClientMana {
	private static volatile int mana;
	private static volatile int max;
	private static volatile boolean known;

	private ClientMana() {
	}

	public static void set(int newMana, int newMax) {
		mana = newMana;
		max = newMax;
		known = true;
	}

	public static void reset() {
		known = false;
	}

	public static boolean known() {
		return known;
	}

	public static int mana() {
		return mana;
	}

	public static int max() {
		return max;
	}
}
