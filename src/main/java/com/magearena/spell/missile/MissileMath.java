package com.magearena.spell.missile;

import net.minecraft.world.phys.Vec3;

/** Pure vector math for Magic Missile homing and the level III bolt. No game state, so it is unit tested. */
public final class MissileMath {
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final Vec3 EAST = new Vec3(1, 0, 0);

	private MissileMath() {
	}

	/**
	 * Turns {@code dir} toward {@code desired} by at most {@code maxRadians} (exact rotation around the turn axis).
	 * The result is a unit vector. It never overshoots, so a missile with a fast enough turn rate settles on its
	 * target instead of orbiting it.
	 */
	public static Vec3 turnToward(Vec3 dir, Vec3 desired, double maxRadians) {
		Vec3 d = dir.normalize();
		Vec3 t = desired.normalize();
		double angle = Math.acos(Math.max(-1.0, Math.min(1.0, d.dot(t))));
		if (angle <= maxRadians) {
			return t;
		}
		Vec3 axis = d.cross(t);
		if (axis.lengthSqr() < 1e-12) {
			// Exactly opposite: any axis perpendicular to d works.
			axis = d.cross(UP);
			if (axis.lengthSqr() < 1e-12) {
				axis = d.cross(EAST);
			}
		}
		Vec3 k = axis.normalize();
		double c = Math.cos(maxRadians);
		double s = Math.sin(maxRadians);
		return d.scale(c).add(k.cross(d).scale(s)).add(k.scale(k.dot(d) * (1 - c))).normalize();
	}

	/**
	 * Splits {@code members} missiles into {@code streams} groups as fairly as possible. Index 0 is the nearest
	 * target and gets the remainder, so 7 missiles over 2 targets give {4, 3}.
	 */
	public static int[] splitSizes(int members, int streams) {
		if (streams <= 0) {
			return new int[0];
		}
		int base = members / streams;
		int remainder = members % streams;
		int[] sizes = new int[streams];
		for (int i = 0; i < streams; i++) {
			sizes[i] = base + (i < remainder ? 1 : 0);
		}
		return sizes;
	}

	/**
	 * Offset of one missile of a helix around the axis {@code dir}. The helix radius is {@code radius} and the
	 * position on the circle is {@code phase} (radians). Used for both drawing and hit tests.
	 */
	public static Vec3 helixOffset(Vec3 dir, double radius, double phase) {
		if (radius == 0.0) {
			return Vec3.ZERO;
		}
		Vec3 d = dir.normalize();
		Vec3 u = d.cross(UP);
		if (u.lengthSqr() < 1e-12) {
			u = d.cross(EAST);
		}
		u = u.normalize();
		Vec3 v = d.cross(u).normalize();
		return u.scale(Math.cos(phase) * radius).add(v.scale(Math.sin(phase) * radius));
	}
}
