package com.magearena.spell.fireball;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Fire Ball (S04 hero spell, levels I-III, spec 05).
 *
 * <ul>
 *   <li>Levels I-II: arcing projectile released from the floating Spell Book with orange/red glowing rings.</li>
 *   <li>Level III: slower, gravity-free straight projectile that gently homes onto a mob under the caster's crosshair.</li>
 *   <li>Mana cost: 20 (I) / 25 (II) / 30 (III). Cooldown: 5 s (I/II), 4 s (III, x0.8).</li>
 *   <li>Tracks the "Apprentice" advancement counter (10 casts).</li>
 * </ul>
 */
public final class FireBallSpell implements Spell {
	public static final String ID = "fire_ball";
	/** Cosine threshold for crosshair lock-on (~19.9 degree half-cone). */
	private static final double LOCK_MIN_DOT = 0.94;

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.fireBall.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.fireBall.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		castFused(caster, level.number(), 1.0);
	}

	@Override
	public void castFused(ServerPlayer caster, int rawEffectiveLevel, double areaMultiplier) {
		int effectiveLevel = Math.max(1, Math.min(com.magearena.spell.fusion.FusionMath.MAX_EFFECTIVE_LEVEL, rawEffectiveLevel));
		SpellLevel visualBase = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(effectiveLevel);
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.FireBall fb = cfg.spells.fireBall;
		ServerLevel world = (ServerLevel) caster.level();

		// Increment "Apprentice" advancement counter (UI tab arrives in S25).
		PlayerMageData data = caster.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		caster.setAttached(MageAttachments.PLAYER_DATA, data.incrementCounter(PlayerMageData.COUNTER_APPRENTICE));
		com.magearena.core.MageArenaTriggers.counterChanged(caster, PlayerMageData.COUNTER_APPRENTICE);

		// Release from the floating Spell Book position (matching Magic Missile / spec 04).
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		MageArenaConfig.Book book = cfg.fx.book;
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 start = eye.add(bookOff[0], bookOff[1], bookOff[2]);

		boolean level3Plus = effectiveLevel >= 3;
		double speed = level3Plus ? fb.level3SpeedBlocksPerTick : fb.speedBlocksPerTick;
		double upward = level3Plus ? 0.0 : fb.upwardBoost;
		double[] vel = FireBallMath.launchVelocity(look.x, look.y, look.z, speed, upward);
		UUID lockedTarget = level3Plus ? findCrosshairTarget(world, caster, eye, look, fb.level3LockRange) : null;
		CastBudget particleBudget = new CastBudget(particleBudget(cfg, visualBase));
		CastBudget blockBudget = new CastBudget(cfg.fx.tempBlockCapPerCast);

		FxSync.sendCastBook(caster, ID, effectiveLevel, start, look, level3Plus);

		FireBall projectile = new FireBall(
				FireBallManager.nextId(),
				world,
				caster.getUUID(),
				effectiveLevel,
				start,
				new Vec3(vel[0], vel[1], vel[2]),
				level3Plus ? Math.max(fb.lifetimeTicks, 140) : fb.lifetimeTicks,
				particleBudget,
				blockBudget,
				level3Plus,
				speed,
				lockedTarget,
				areaMultiplier);
		FireBallManager.spawn(projectile);

		// Ghast Heart relic (S12, spec 08): launch a second Fire Ball at 50% power.
		if (com.magearena.relic.RelicService.hasRelic(caster, com.magearena.relic.RelicType.GHAST_HEART)) {
			double rad = Math.toRadians(cfg.relics.ghastHeartSpreadDegrees);
			double cos = Math.cos(rad);
			double sin = Math.sin(rad);
			Vec3 secondLook = new Vec3(look.x * cos - look.z * sin, look.y, look.x * sin + look.z * cos).normalize();
			double[] secondVel = FireBallMath.launchVelocity(secondLook.x, secondLook.y, secondLook.z, speed, upward);
			FireBall second = new FireBall(
					FireBallManager.nextId(),
					world,
					caster.getUUID(),
					effectiveLevel,
					start,
					new Vec3(secondVel[0], secondVel[1], secondVel[2]),
					level3Plus ? Math.max(fb.lifetimeTicks, 140) : fb.lifetimeTicks,
					new CastBudget(Math.max(1, particleBudget(cfg, visualBase) / 2)),
					new CastBudget(Math.max(1, cfg.fx.tempBlockCapPerCast / 2)),
					level3Plus,
					speed,
					null,
					areaMultiplier,
					cfg.relics.ghastHeartSecondPower);
			FireBallManager.spawn(second);
		}
	}

	private static UUID findCrosshairTarget(ServerLevel world, ServerPlayer caster, Vec3 eye, Vec3 look, double range) {
		double r = Math.max(4.0, range);
		AABB box = AABB.ofSize(eye.add(look.scale(r * 0.5)), r + 2.0, r + 2.0, r + 2.0);
		LivingEntity best = null;
		double bestScore = -1.0;
		for (LivingEntity candidate : world.getEntitiesOfClass(LivingEntity.class, box)) {
			if (!candidate.isAlive() || candidate.isSpectator() || candidate.getUUID().equals(caster.getUUID())) {
				continue;
			}
			Vec3 center = candidate.position().add(0.0, candidate.getBbHeight() * 0.5, 0.0);
			Vec3 toTarget = center.subtract(eye);
			double dist = toTarget.length();
			if (dist < 0.5 || dist > r) {
				continue;
			}
			double dot = FireBallMath.crosshairDot(look.x, look.y, look.z, toTarget.x, toTarget.y, toTarget.z);
			if (dot < LOCK_MIN_DOT) {
				continue;
			}
			if (!caster.hasLineOfSight(candidate)) {
				continue;
			}
			// Prefer mobs dead-center under the crosshair, breaking ties by proximity.
			double score = dot - dist * 0.0005;
			if (score > bestScore) {
				bestScore = score;
				best = candidate;
			}
		}
		return best != null ? best.getUUID() : null;
	}

	private static int particleBudget(MageArenaConfig cfg, SpellLevel level) {
		return switch (level) {
			case I -> cfg.fx.particleBudgetLevel1;
			case II -> (cfg.fx.particleBudgetLevel1 + cfg.fx.particleBudgetLevel3) / 2;
			case III -> cfg.fx.particleBudgetLevel3;
		};
	}
}
