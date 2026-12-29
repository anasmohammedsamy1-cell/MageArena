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
	FIREBALL_IMPACT(9),
	FREEZE_IMPACT(10),
	FREEZE_NOVA(11),
	FREEZE_THAW(12),
	PORTAL_SWIRL(13),
	PORTAL_TRAVEL(14),
	PORTAL_CLOSE(15),
	TONGUE_BEAM(16),
	TONGUE_HIT(17),
	BREATH_CONE(18),
	BREATH_CLOUD(19),
	PIXIE_BURST(20),
	PIXIE_TRAIL(21),
	PIXIE_HOVER(22),
	POLYMORPH_START(23),
	POLYMORPH_END(24),
	THUNDERBOLT_STRIKE(25),
	DARK_BLAST_BEAM(26),
	WISP_TRAIL(27),
	WISP_IMPACT(28),
	ROCK_ERUPT(29),
	ROCK_SHATTER(30),
	DIVINE_LIGHT_BEAM(31),
	BLINK_SMOKE(32),
	DOOM_VORTEX(33),
	BUBBLE_SPHERE(34),
	BUBBLE_ABSORB(35),
	BUBBLE_REFLECT(36),
	BUBBLE_POP(37),
	DOOM_END(38),
	DOOM_PULL_TRAIL(39),
	FUSION_LOCK(40),
	FUSION_ORBIT(41);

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
