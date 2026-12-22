package com.magearena.fx;

/**
 * Compact network IDs for server-to-client FX events (S03c / spec 04).
 * Packets carry only these ids and numeric parameters; the client renders particles, glow, shake and sound.
 */
public enum FxKind {
	CAST_BOOK(0),
	MISSILE_TRAIL(1),
	MISSILE_HIT(2),
	MISSILE_SPLIT(3),
	FIZZLE(4),
	RING_BURST(5),
	HELIX_PULSE(6),
	SPHERE_BURST(7),
	PREVIEW(8),
	FIREBALL_IMPACT(9);

	private final int id;

	FxKind(int id) {
		this.id = id;
	}

	public int id() {
		return id;
	}

	public static FxKind fromId(int id) {
		for (FxKind kind : values()) {
			if (kind.id == id) {
				return kind;
			}
		}
		return PREVIEW;
	}
}
