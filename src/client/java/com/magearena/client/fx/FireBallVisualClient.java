package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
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
 * the flying Fire Ball orb itself reads clearly across the arena.
 */
public final class FireBallVisualClient {
	private static final int MAX_STALE_TICKS = 30;
	private static final int WHITE_HOT_RGB = 0xFFF3B0;
	private static final int ORANGE_RGB = 0xFF7B00;
	private static final int RED_RGB = 0xD92B04;

	private static final class Visual {
		int spellLevel;
		Vec3 pos;
		Vec3 vel;
		int staleTicks;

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
		Iterator<Map.Entry<Integer, Visual>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Visual v = it.next().getValue();
			v.staleTicks++;
			if (v.staleTicks > MAX_STALE_TICKS) {
				it.remove();
				continue;
			}
			// Interpolate slightly between server packets so fast/slow orbs look continuous.
			if (v.staleTicks > 1) {
				v.pos = v.pos.add(v.vel.scale(0.5));
			}
			spawnCore(level, v.pos, v.vel, v.spellLevel, scaleMul);
		}
	}

	private static void spawnCore(Level level, Vec3 pos, Vec3 vel, int spellLevel, double scaleMul) {
		int lvl = Math.max(1, Math.min(3, spellLevel));
		double levelSize = switch (lvl) {
			case 1 -> 1.0;
			case 2 -> 1.28;
			default -> 1.62;
		};
		float coreSize = (float) Math.max(0.25, Math.min(4.0, 0.95 * levelSize * scaleMul));
		float auraSize = (float) Math.max(0.35, Math.min(4.0, 1.35 * levelSize * scaleMul));
		float haloSize = (float) Math.max(0.45, Math.min(4.0, 1.85 * levelSize * scaleMul));

		DustParticleOptions whiteCore = new DustParticleOptions(WHITE_HOT_RGB, coreSize);
		DustParticleOptions orangeAura = new DustParticleOptions(ORANGE_RGB, auraSize);
		DustParticleOptions redHalo = new DustParticleOptions(RED_RGB, haloSize);

		// Layered luminous core (white-hot center -> bright orange shell -> crimson outer halo).
		level.addParticle(whiteCore, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
		level.addParticle(orangeAura, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
		level.addParticle(redHalo, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);

		double spread = 0.14 * levelSize * scaleMul;
		int flames = 2 + lvl;
		for (int i = 0; i < flames; i++) {
			double ox = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double oy = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double oz = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			level.addParticle(ParticleTypes.FLAME, pos.x + ox, pos.y + oy, pos.z + oz,
					-vel.x * 0.08, 0.015, -vel.z * 0.08);
		}
		// Interpolate one trailing midpoint behind the core for a dense fiery silhouette.
		Vec3 back = pos.subtract(vel.scale(0.45));
		level.addParticle(orangeAura, back.x, back.y, back.z, 0.0, 0.01, 0.0);
		if (lvl >= 2) {
			level.addParticle(ParticleTypes.SMOKE, back.x, back.y + 0.06, back.z, 0.0, 0.02, 0.0);
		}
	}
}
