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
	private static final int GOLD_RGB = 0xFFB000;
	private static final int ORANGE_RGB = 0xFF5E00;
	private static final int RED_RGB = 0xC81D00;
	private static final int DARK_EMBER_RGB = 0x6E0B00;

	private static final class Visual {
		int spellLevel;
		int rockTier = 1;
		Vec3 pos;
		Vec3 vel;
		int staleTicks;
		int ageTicks;

		Visual(int spellLevel, Vec3 pos, Vec3 vel) {
			this(spellLevel, 1, pos, vel);
		}

		Visual(int spellLevel, int rockTier, Vec3 pos, Vec3 vel) {
			this.spellLevel = spellLevel;
			this.rockTier = Math.max(1, Math.min(3, rockTier));
			this.pos = pos;
			this.vel = vel;
		}
	}

	/** Violet ember colours for Rock Soup tier 3 (tier 2 blends halfway, tier 1 = vanilla fire). */
	private static int emberColor(int rockTier, int baseRgb, int tier2Rgb, int tier3Rgb) {
		return rockTier >= 3 ? tier3Rgb : rockTier == 2 ? tier2Rgb : baseRgb;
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
			ACTIVE.put(payload.id(), new Visual(payload.spellLevel(), payload.rockTier(), pos, vel));
		} else {
			v.spellLevel = payload.spellLevel();
			v.rockTier = Math.max(1, Math.min(3, payload.rockTier()));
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
			spawnCore(level, v.pos, v.vel, v.spellLevel, v.rockTier, v.ageTicks, scaleMul, reduceMotion);
		}
	}

	private static void spawnCore(Level level, Vec3 pos, Vec3 vel, int spellLevel, int rockTier, int ageTicks,
			double scaleMul, boolean reduceMotion) {
		int lvl = Math.max(1, Math.min(3, spellLevel));
		if (lvl >= 3) {
			spawnWalkingMeteor(level, pos, vel, rockTier, ageTicks, scaleMul, reduceMotion);
			return;
		}
		// Keep the center clear so the sculpted 3D Fire Ball ItemDisplay model reads cleanly.
		double levelSize = (lvl == 1) ? 0.85 : 1.15;
		double spread = 0.28 * levelSize * scaleMul;
		int flames = 3 + lvl * 2;
		// Rock Soup: tier>=2 swaps flame sprites for violet dust; tier 3 fully violet.
		net.minecraft.core.particles.ParticleOptions flameParticle = rockTier >= 2
				? new DustParticleOptions(emberColor(rockTier, ORANGE_RGB, 0xE879F9, 0x9B30FF), clampDust(0.7 * levelSize * scaleMul))
				: ParticleTypes.FLAME;
		for (int i = 0; i < flames; i++) {
			double ox = jitter(level, spread);
			double oy = jitter(level, spread);
			double oz = jitter(level, spread);
			level.addParticle(flameParticle, pos.x + ox, pos.y + oy, pos.z + oz,
					-vel.x * 0.10 + jitter(level, 0.02),
					0.015 + jitter(level, 0.02),
					-vel.z * 0.10 + jitter(level, 0.02));
		}
		// Thin trailing ember & glow behind the spinning 3D fireball.
		Vec3 back = pos.subtract(vel.scale(0.5));
		DustParticleOptions orangeEmber = new DustParticleOptions(
				emberColor(rockTier, ORANGE_RGB, 0xC77DFF, 0x9B30FF), clampDust(0.85 * levelSize * scaleMul));
		level.addParticle(orangeEmber, back.x + jitter(level, 0.12), back.y + jitter(level, 0.12),
				back.z + jitter(level, 0.12), 0.0, 0.01, 0.0);
		if (lvl >= 2) {
			level.addParticle(ParticleTypes.SMOKE, back.x, back.y + 0.06, back.z, 0.0, 0.025, 0.0);
			level.addParticle(rockTier >= 3 ? orangeEmber : ParticleTypes.LAVA, pos.x + jitter(level, spread), pos.y + jitter(level, spread),
					pos.z + jitter(level, spread), -vel.x * 0.06, 0.03, -vel.z * 0.06);
		}
	}

	private static void spawnWalkingMeteor(Level level, Vec3 pos, Vec3 vel, int rockTier, int ageTicks,
			double scaleMul, boolean reduceMotion) {
		double s = Math.max(0.5, Math.min(2.6, scaleMul));
		Vec3 fwd = vel.lengthSqr() > 1e-6 ? vel.normalize() : new Vec3(0.0, 0.0, 1.0);
		double phase = ageTicks * 0.42;

		// Aura particles frame the sculpted 3D molten meteor & octagonal ring instead of hiding them.
		// Rock Soup tier 3: fully violet corona; tier 2: violet-shifted rim/outer layers, hot core kept.
		DustParticleOptions goldSpark = new DustParticleOptions(
				emberColor(rockTier, GOLD_RGB, GOLD_RGB, 0xC77DFF), clampDust(1.15 * s));
		DustParticleOptions orangeEmber = new DustParticleOptions(
				emberColor(rockTier, ORANGE_RGB, 0xC77DFF, 0x9B30FF), clampDust(1.35 * s));
		DustParticleOptions redAura = new DustParticleOptions(
				emberColor(rockTier, RED_RGB, 0x9B30FF, 0x7C1DFF), clampDust(1.65 * s));
		DustParticleOptions darkRim = new DustParticleOptions(
				emberColor(rockTier, DARK_EMBER_RGB, 0x6D28D9, 0x4C0E99), clampDust(1.85 * s));
		net.minecraft.core.particles.ParticleOptions meteorFlame = rockTier >= 3
				? new DustParticleOptions(0xB44DFF, clampDust(1.2 * s))
				: ParticleTypes.FLAME;

		// 1. Wide outer heat-corona ring hugging outside the 3D octagonal halo.
		if (!reduceMotion) {
			double rOuter = 1.65 * s;
			for (double[] off : FxEmitters.ring(rOuter, 10, fwd.x, fwd.y, fwd.z, phase)) {
				level.addParticle(meteorFlame, pos.x + off[0], pos.y + off[1], pos.z + off[2],
						off[0] * 0.035 - fwd.x * 0.08, off[1] * 0.035 + 0.02, off[2] * 0.035 - fwd.z * 0.08);
			}
			double rSpark = 1.35 * s;
			double nx = -fwd.z * 0.7 + 0.3;
			double ny = 0.75;
			double nz = fwd.x * 0.7 + 0.25;
			for (double[] off : FxEmitters.ring(rSpark, 6, nx, ny, nz, -phase * 1.4)) {
				level.addParticle(goldSpark, pos.x + off[0], pos.y + off[1], pos.z + off[2],
						0.0, 0.015, 0.0);
			}
		}

		// 2. Roaring flame corona + bouncing lava droplets flying off the molten 3D surface.
		int flames = reduceMotion ? 6 : 14;
		double minR = 0.82 * s;
		for (int i = 0; i < flames; i++) {
			double theta = level.getRandom().nextDouble() * Math.PI * 2.0;
			double zDir = level.getRandom().nextDouble() * 2.0 - 1.0;
			double radXY = Math.sqrt(Math.max(0.0, 1.0 - zDir * zDir));
			double r = minR + level.getRandom().nextDouble() * 0.48 * s;
			double ox = Math.cos(theta) * radXY * r;
			double oy = zDir * r;
			double oz = Math.sin(theta) * radXY * r;
			level.addParticle(meteorFlame, pos.x + ox, pos.y + oy, pos.z + oz,
					-fwd.x * 0.14 + jitter(level, 0.05),
					0.035 + jitter(level, 0.04),
					-fwd.z * 0.14 + jitter(level, 0.05));
		}
		int lavaDrops = reduceMotion ? 1 : 4;
		for (int i = 0; i < lavaDrops; i++) {
			level.addParticle((rockTier >= 3 ? orangeEmber : ParticleTypes.LAVA),
					pos.x + jitter(level, 0.95 * s),
					pos.y + jitter(level, 0.95 * s),
					pos.z + jitter(level, 0.95 * s),
					-fwd.x * 0.12 + jitter(level, 0.10),
					0.08 + level.getRandom().nextDouble() * 0.08,
					-fwd.z * 0.12 + jitter(level, 0.10));
		}

		// 3. Multi-station blazing comet tail & volcanic billowing smoke plume behind the meteor.
		double[] tailDists = reduceMotion ? new double[]{1.15} : new double[]{1.15, 1.85, 2.55};
		for (int t = 0; t < tailDists.length; t++) {
			double d = tailDists[t] * s;
			Vec3 tail = pos.subtract(fwd.scale(d));
			double jitterAmt = (0.34 + t * 0.24) * s;
			level.addParticle(t == 0 ? orangeEmber : (t == 1 ? redAura : darkRim),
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
				level.addParticle(t == 2 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : meteorFlame,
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

		// 4. Volatile micro-explosion puff crackling off the meteor rim every 5 ticks.
		if (!reduceMotion && (ageTicks % 5 == 0)) {
			level.addParticle(ParticleTypes.EXPLOSION,
					pos.x - fwd.x * (1.1 * s) + jitter(level, 0.55 * s),
					pos.y + jitter(level, 0.55 * s),
					pos.z - fwd.z * (1.1 * s) + jitter(level, 0.55 * s),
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
