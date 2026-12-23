package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
import com.magearena.fx.FxEmitters;
import com.magearena.net.FireBallVisualPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client-side tracker rendering a bright, unmistakable layered Fire Ball core for every live
 * projectile synced via {@link FireBallVisualPayload} (visible in 1P, 3P, and to other players)
 * as well as dev {@code /mage fx fire_ball} previews.
 *
 * <p>Core size scales by spell level multiplied by {@code fx.fireballScale}, independent of the
 * global {@code fx.particleSize} setting (default 0.5), so ambient spell motes stay compact while
 * the flying Fire Ball orb reads clearly across the arena. Level III renders as a huge blazing
 * "walking meteor" with a volumetric molten core, dual spinning orbital flame rings, showering
 * lava embers, micro-explosion puffs, and a thick billowing smoke-and-fire comet tail.
 */
public final class FireBallVisualClient {
	private static final int MAX_STALE_TICKS = 30;
	private static final int WHITE_HOT_RGB = 0xFFF6C2;
	private static final int GOLD_RGB = 0xFFB000;
	private static final int ORANGE_RGB = 0xFF5E00;
	private static final int RED_RGB = 0xC81D00;
	private static final int DARK_EMBER_RGB = 0x6E0B00;

	private static final class Visual {
		int spellLevel;
		Vec3 pos;
		Vec3 vel;
		int staleTicks;
		int ageTicks;

		Visual(int spellLevel, Vec3 pos, Vec3 vel) {
			this.spellLevel = spellLevel;
			this.pos = pos;
			this.vel = vel;
		}
	}

	private static final Map<Integer, Visual> ACTIVE = new HashMap<>();

	private FireBallVisualClient() {
	}

	public static synchronized void handle(FireBallVisualPayload payload) {
		if (!payload.alive()) {
			ACTIVE.remove(payload.id());
			return;
		}
		Visual v = ACTIVE.get(payload.id());
		Vec3 pos = new Vec3(payload.x(), payload.y(), payload.z());
		Vec3 vel = new Vec3(payload.vx(), payload.vy(), payload.vz());
		if (v == null) {
			ACTIVE.put(payload.id(), new Visual(payload.spellLevel(), pos, vel));
		} else {
			v.spellLevel = payload.spellLevel();
			v.pos = pos;
			v.vel = vel;
			v.staleTicks = 0;
		}
	}

	/** Injects or updates a synthetic local-only Fire Ball orb (used by dev {@code /mage fx fire_ball}). */
	public static synchronized void updateSynthetic(int id, int spellLevel, Vec3 pos, Vec3 vel, boolean alive) {
		if (!alive) {
			ACTIVE.remove(id);
			return;
		}
		Visual v = ACTIVE.get(id);
		if (v == null) {
			ACTIVE.put(id, new Visual(spellLevel, pos, vel));
		} else {
			v.spellLevel = spellLevel;
			v.pos = pos;
			v.vel = vel;
			v.staleTicks = 0;
		}
	}

	public static synchronized void clear() {
		ACTIVE.clear();
	}

	public static synchronized void tick(Minecraft mc) {
		if (ACTIVE.isEmpty() || mc.level == null) {
			return;
		}
		Level level = mc.level;
		double scaleMul = Math.max(0.2, Math.min(4.0, ConfigManager.get().fx.fireballScale));
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		Iterator<Map.Entry<Integer, Visual>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Visual v = it.next().getValue();
			v.staleTicks++;
			v.ageTicks++;
			if (v.staleTicks > MAX_STALE_TICKS) {
				it.remove();
				continue;
			}
			// Interpolate slightly between server packets so fast/slow orbs look continuous.
			if (v.staleTicks > 1) {
				v.pos = v.pos.add(v.vel.scale(0.5));
			}
			spawnCore(level, v.pos, v.vel, v.spellLevel, v.ageTicks, scaleMul, reduceMotion);
		}
	}

	private static void spawnCore(Level level, Vec3 pos, Vec3 vel, int spellLevel, int ageTicks,
			double scaleMul, boolean reduceMotion) {
		int lvl = Math.max(1, Math.min(3, spellLevel));
		if (lvl >= 3) {
			spawnWalkingMeteor(level, pos, vel, ageTicks, scaleMul, reduceMotion);
			return;
		}
		double levelSize = (lvl == 1) ? 1.0 : 1.32;
		float coreSize = clampDust(0.95 * levelSize * scaleMul);
		float auraSize = clampDust(1.38 * levelSize * scaleMul);
		float haloSize = clampDust(1.90 * levelSize * scaleMul);

		DustParticleOptions whiteCore = new DustParticleOptions(WHITE_HOT_RGB, coreSize);
		DustParticleOptions orangeAura = new DustParticleOptions(ORANGE_RGB, auraSize);
		DustParticleOptions redHalo = new DustParticleOptions(RED_RGB, haloSize);

		// Layered luminous core (white-hot center -> bright orange shell -> crimson outer halo).
		level.addParticle(whiteCore, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
		level.addParticle(orangeAura, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
		level.addParticle(redHalo, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);

		double spread = 0.16 * levelSize * scaleMul;
		int flames = 3 + lvl * 2;
		for (int i = 0; i < flames; i++) {
			double ox = jitter(level, spread);
			double oy = jitter(level, spread);
			double oz = jitter(level, spread);
			level.addParticle(ParticleTypes.FLAME, pos.x + ox, pos.y + oy, pos.z + oz,
					-vel.x * 0.08, 0.015, -vel.z * 0.08);
		}
		// Interpolate one trailing midpoint behind the core for a dense fiery silhouette.
		Vec3 back = pos.subtract(vel.scale(0.45));
		level.addParticle(orangeAura, back.x, back.y, back.z, 0.0, 0.01, 0.0);
		if (lvl >= 2) {
			level.addParticle(ParticleTypes.SMOKE, back.x, back.y + 0.06, back.z, 0.0, 0.025, 0.0);
			level.addParticle(ParticleTypes.LAVA, pos.x + jitter(level, spread), pos.y + jitter(level, spread),
					pos.z + jitter(level, spread), -vel.x * 0.05, 0.02, -vel.z * 0.05);
		}
	}

	private static void spawnWalkingMeteor(Level level, Vec3 pos, Vec3 vel, int ageTicks,
			double scaleMul, boolean reduceMotion) {
		double s = Math.max(0.5, Math.min(2.6, scaleMul));
		Vec3 fwd = vel.lengthSqr() > 1e-6 ? vel.normalize() : new Vec3(0.0, 0.0, 1.0);
		double phase = ageTicks * 0.42;

		// Independent of fx.particleSize so the meteor reads as a colossal rolling ball of fire.
		DustParticleOptions whiteCore = new DustParticleOptions(WHITE_HOT_RGB, clampDust(2.6 * s));
		DustParticleOptions goldShell = new DustParticleOptions(GOLD_RGB, clampDust(3.3 * s));
		DustParticleOptions orangeBody = new DustParticleOptions(ORANGE_RGB, clampDust(3.9 * s));
		DustParticleOptions redAura = new DustParticleOptions(RED_RGB, clampDust(4.0 * s));
		DustParticleOptions darkRim = new DustParticleOptions(DARK_EMBER_RGB, clampDust(3.2 * s));

		// 1. Massive volumetric molten core (blazing center + 3D sphere shell of fiery clusters).
		level.addParticle(whiteCore, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
		level.addParticle(goldShell, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
		level.addParticle(orangeBody, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);

		int shellCount = reduceMotion ? 4 : 9;
		double shellRadius = 0.58 * s;
		List<double[]> shell = FxEmitters.sphere(shellRadius, shellCount);
		for (int i = 0; i < shell.size(); i++) {
			double[] off = shell.get(i);
			DustParticleOptions opt = (i % 4 == 0) ? whiteCore : (i % 3 == 0 ? goldShell : (i % 2 == 0 ? orangeBody : redAura));
			level.addParticle(opt, pos.x + off[0], pos.y + off[1], pos.z + off[2],
					jitter(level, 0.02), jitter(level, 0.02), jitter(level, 0.02));
		}

		// 2. Dual spinning orbital fire rings hugging the meteor head (perpendicular + tilted corona).
		if (!reduceMotion) {
			int ringPts = 12;
			double r1 = 1.05 * s;
			for (double[] off : FxEmitters.ring(r1, ringPts, fwd.x, fwd.y, fwd.z, phase)) {
				level.addParticle(orangeBody, pos.x + off[0], pos.y + off[1], pos.z + off[2],
						off[0] * 0.06, off[1] * 0.06, off[2] * 0.06);
			}
			double r2 = 0.88 * s;
			double nx = -fwd.z * 0.7 + 0.3;
			double ny = 0.75;
			double nz = fwd.x * 0.7 + 0.25;
			for (double[] off : FxEmitters.ring(r2, 10, nx, ny, nz, -phase * 1.35)) {
				level.addParticle(goldShell, pos.x + off[0], pos.y + off[1], pos.z + off[2],
						0.0, 0.015, 0.0);
			}
		}

		// 3. Roaring flame corona + bouncing lava droplets flying off the molten surface.
		int flames = reduceMotion ? 6 : 16;
		double flameSpread = 0.72 * s;
		for (int i = 0; i < flames; i++) {
			double ox = jitter(level, flameSpread);
			double oy = jitter(level, flameSpread);
			double oz = jitter(level, flameSpread);
			level.addParticle(ParticleTypes.FLAME, pos.x + ox, pos.y + oy, pos.z + oz,
					-fwd.x * 0.14 + jitter(level, 0.06),
					0.04 + jitter(level, 0.05),
					-fwd.z * 0.14 + jitter(level, 0.06));
		}
		int lavaDrops = reduceMotion ? 1 : 4;
		for (int i = 0; i < lavaDrops; i++) {
			level.addParticle(ParticleTypes.LAVA,
					pos.x + jitter(level, 0.55 * s),
					pos.y + jitter(level, 0.55 * s),
					pos.z + jitter(level, 0.55 * s),
					-fwd.x * 0.12 + jitter(level, 0.10),
					0.08 + level.getRandom().nextDouble() * 0.08,
					-fwd.z * 0.12 + jitter(level, 0.10));
		}

		// 4. Multi-station blazing comet tail & volcanic billowing smoke plume behind the meteor.
		double[] tailDists = reduceMotion ? new double[]{0.55} : new double[]{0.45, 1.05, 1.75};
		for (int t = 0; t < tailDists.length; t++) {
			double d = tailDists[t] * s;
			Vec3 tail = pos.subtract(fwd.scale(d));
			double jitterAmt = (0.28 + t * 0.22) * s;
			level.addParticle(t == 0 ? orangeBody : (t == 1 ? redAura : darkRim),
					tail.x + jitter(level, jitterAmt * 0.5),
					tail.y + jitter(level, jitterAmt * 0.5),
					tail.z + jitter(level, jitterAmt * 0.5),
					0.0, 0.02, 0.0);
			level.addParticle(ParticleTypes.LARGE_SMOKE,
					tail.x + jitter(level, jitterAmt),
					tail.y + jitter(level, jitterAmt * 0.6) + 0.1,
					tail.z + jitter(level, jitterAmt),
					jitter(level, 0.02), 0.045, jitter(level, 0.02));
			if (!reduceMotion) {
				level.addParticle(t == 2 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.FLAME,
						tail.x + jitter(level, jitterAmt),
						tail.y + jitter(level, jitterAmt * 0.7),
						tail.z + jitter(level, jitterAmt),
						jitter(level, 0.03), t == 2 ? 0.05 : 0.025, jitter(level, 0.03));
				level.addParticle(ParticleTypes.ASH,
						tail.x + jitter(level, jitterAmt * 1.4),
						tail.y + jitter(level, jitterAmt),
						tail.z + jitter(level, jitterAmt * 1.4),
						jitter(level, 0.03), -0.02, jitter(level, 0.03));
			}
		}

		// 5. Volatile micro-explosion puff crackling off the meteor head every 4 ticks.
		if (!reduceMotion && (ageTicks % 4 == 0)) {
			level.addParticle(ParticleTypes.EXPLOSION,
					pos.x + jitter(level, 0.45 * s),
					pos.y + jitter(level, 0.45 * s),
					pos.z + jitter(level, 0.45 * s),
					0.0, 0.0, 0.0);
		}
	}

	private static float clampDust(double size) {
		return (float) Math.max(0.25, Math.min(4.0, size));
	}

	private static double jitter(Level level, double amp) {
		return (level.getRandom().nextDouble() - 0.5) * 2.0 * amp;
	}
}
