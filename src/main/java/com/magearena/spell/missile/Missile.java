package com.magearena.spell.missile;

/**
 * One Magic Missile inside a bolt. It has its own damage (spec 02 level multipliers) and its own hit.
 * Level I and II bolts hold one missile each. Level III holds seven missiles that spiral around one axis.
 */
final class Missile {
	final float damage;
	/** Helix phase in radians at launch. Ignored for single-missile bolts. */
	final double phase;

	Missile(float damage, double phase) {
		this.damage = damage;
		this.phase = phase;
	}
}
