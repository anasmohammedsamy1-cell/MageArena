package com.magearena.spell.breath;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Server-authoritative manager for Dragon's Breath cones and lingering purple clouds (S07, spec 05 / 06).
 *
 * <ul>
 *   <li>Active stream follows the caster's aim for 2 / 3 / 4 s and distributes total damage across pulses.</li>
 *   <li>At the end of the cone (and at the impact focus), leaves a 4 s lingering purple cloud.</li>
 *   <li>Level III cloud remains an active damage pool.</li>
 *   <li>Does not place or break blocks (safe under spawn protection and {@code mobGriefing}).</li>
 *   <li>Respects {@link SpellRules#mayDamage} (PvP) and deals normal damage to bosses per spec 06.</li>
 * </ul>
 */
public final class DragonsBreathManager {
	private static final double CLOUD_SPAWN_FRACTION = 0.55;
	private static final double CLOUD_HEIGHT = 2.0;
	private static final int CLOUD_FX_INTERVAL = 5;

	private static final List<BreathStream> STREAMS = new ArrayList<>();
	private static final List<BreathCloud> CLOUDS = new ArrayList<>();
	private static int coneFxEventCount = 0;

	private DragonsBreathManager() {
	}

	public static int activeStreamCount() {
		return STREAMS.size();
	}

	public static int activeCloudCount() {
		return CLOUDS.size();
	}

	/** Lightweight counter of emitted BREATH_CONE FX events (for automated verification without log spam). */
	public static int coneFxEventCount() {
		return coneFxEventCount;
	}

	/** Read-only summary of the first active lingering cloud for GameTest diagnostics. */
	public static String firstCloudDebugInfo() {
		if (CLOUDS.isEmpty()) {
			return "none";
		}
		BreathCloud c = CLOUDS.get(0);
		return "center=" + c.center + " radius=" + c.radius + " remaining=" + c.remainingTicks
				+ " elapsed=" + c.elapsedTicks + " dealsDamage=" + c.dealsDamage
				+ " dmgPerPulse=" + c.damagePerPulse;
	}

	/** Returns true if the given world coordinate lies inside the first active lingering cloud's effective volume. */
	public static boolean firstCloudContains(double x, double y, double z) {
		if (CLOUDS.isEmpty()) {
			return false;
		}
		BreathCloud c = CLOUDS.get(0);
		if (y < c.center.y - CLOUD_HEIGHT || y > c.center.y + CLOUD_HEIGHT) {
			return false;
		}
		double dx = x - c.center.x;
		double dz = z - c.center.z;
		return dx * dx + dz * dz <= c.radius * c.radius;
	}

	public static void clear() {
		STREAMS.clear();
		CLOUDS.clear();
		coneFxEventCount = 0;
	}

	public static void forgetPlayer(UUID playerId) {
		if (playerId == null) {
			return;
		}
		STREAMS.removeIf(s -> playerId.equals(s.casterId));
	}

	/** Starts a Dragon's Breath stream from the caster and immediately fires the opening pulse. */
	public static void startBreath(ServerPlayer caster, SpellLevel level) {
		startBreathFused(caster, level.number(), 1.0);
	}

	/** Starts a fused or orbiting Dragon's Breath stream (S10). L1-L3 at areaMultiplier=1.0 match {@link #startBreath}. */
	public static void startBreathFused(ServerPlayer caster, int effectiveLevel, double orbitAreaMultiplier) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.DragonsBreath db = cfg.spells.dragonsBreath;
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		double orbitMul = Math.max(1.0, orbitAreaMultiplier);

		int duration = DragonsBreathMath.durationTicks(baseLevel, db);
		int interval = Math.max(1, db.tickInterval);
		double range = Math.min(24.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
				com.magearena.spell.fusion.FusionMath.scaledArea(
						DragonsBreathMath.range(baseLevel, db), db.rangeLevel1, eff, orbitMul, cfg.fusion, cfg.spells.levels)));
		double cloudRadius = Math.min(12.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
				com.magearena.spell.fusion.FusionMath.scaledArea(
						DragonsBreathMath.cloudRadius(baseLevel, db), db.cloudRadiusLevel1, eff, orbitMul, cfg.fusion, cfg.spells.levels)));
		double halfAngle = DragonsBreathMath.halfAngleDegrees(baseLevel, db);
		double dmgMult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(DragonsBreathSpell.ID, eff, cfg);
		dmgMult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, dmgMult);
		int pulses = DragonsBreathMath.pulseCount(duration, interval);
		float pulseDamage = (float) Math.max(0.0, (db.totalDamage * dmgMult) / pulses);

		BreathStream stream = new BreathStream(
				caster.getUUID(),
				world.dimension(),
				baseLevel,
				duration,
				0,
				interval,
				range,
				cloudRadius,
				halfAngle,
				pulseDamage,
				caster.getEyePosition(),
				normalizeOrForward(caster.getLookAngle())
		);
		STREAMS.add(stream);
		pulseStream(world, caster, stream, true);
	}

	public static void tick(MinecraftServer server) {
		if (STREAMS.isEmpty() && CLOUDS.isEmpty()) {
			return;
		}
		MageArenaConfig.DragonsBreath db = ConfigManager.get().spells.dragonsBreath;
		int interval = Math.max(1, db.tickInterval);

		Iterator<BreathCloud> cit = CLOUDS.iterator();
		while (cit.hasNext()) {
			BreathCloud cloud = cit.next();
			ServerLevel world = server.getLevel(cloud.dimension);
			if (world == null) {
				cit.remove();
				continue;
			}
			cloud.remainingTicks--;
			int cloudFxInterval = cloud.level == SpellLevel.III
					? DragonsBreathMath.LEVEL3_CLOUD_FX_INTERVAL_TICKS
					: CLOUD_FX_INTERVAL;
			if (cloud.remainingTicks % cloudFxInterval == 0) {
				FxSync.sendBreathCloud(world, cloud.level.number(), cloud.center, cloud.radius);
			}
			if (cloud.dealsDamage && cloud.elapsedTicks % interval == 0) {
				pulseCloud(world, server, cloud);
			}
			cloud.elapsedTicks++;
			if (cloud.remainingTicks <= 0) {
				cit.remove();
			}
		}

		// Tick streams after existing clouds so a newly spawned cloud starts cleanly on the next tick
		// with its full remainingTicks duration and elapsedTicks == 0.
		Iterator<BreathStream> sit = STREAMS.iterator();
		while (sit.hasNext()) {
			BreathStream stream = sit.next();
			ServerLevel world = server.getLevel(stream.dimension);
			ServerPlayer caster = server.getPlayerList().getPlayer(stream.casterId);
			if (world == null || caster == null || !caster.isAlive() || caster.isRemoved()
					|| caster.level() != world) {
				spawnCloud(world, stream, db);
				sit.remove();
				continue;
			}
			stream.elapsedTicks++;
			stream.lastOrigin = caster.getEyePosition();
			stream.lastDir = normalizeOrForward(caster.getLookAngle());

			if (stream.elapsedTicks % DragonsBreathMath.CONE_FX_INTERVAL_TICKS == 0) {
				emitConeFx(world, stream, false);
			}
			if (stream.elapsedTicks % stream.tickInterval == 0) {
				pulseStream(world, caster, stream, false);
			}
			if (stream.elapsedTicks >= stream.durationTicks) {
				spawnCloud(world, stream, db);
				sit.remove();
			}
		}
	}

	private static void emitConeFx(ServerLevel world, BreathStream stream, boolean withSound) {
		Vec3 origin = stream.lastOrigin;
		Vec3 dir = stream.lastDir;
		double[] fxOrigin = DragonsBreathMath.coneFxOrigin(
				origin.x, origin.y, origin.z,
				dir.x, dir.y, dir.z,
				DragonsBreathMath.CONE_FX_FORWARD_OFFSET,
				DragonsBreathMath.CONE_FX_DOWN_OFFSET);
		FxSync.sendBreathCone(world, stream.level.number(),
				new Vec3(fxOrigin[0], fxOrigin[1], fxOrigin[2]),
				dir.scale(stream.range), withSound);
		coneFxEventCount++;
	}

	private static void pulseStream(ServerLevel world, ServerPlayer caster, BreathStream stream, boolean withSound) {
		Vec3 origin = stream.lastOrigin;
		Vec3 dir = stream.lastDir;
		if (withSound) {
			emitConeFx(world, stream, true);
		}

		if (stream.damagePerPulse <= 0.0F) {
			return;
		}
		AABB search = new AABB(origin, origin).inflate(stream.range);
		List<LivingEntity> candidates = world.getEntitiesOfClass(LivingEntity.class, search,
				e -> e != caster && e.isAlive() && !e.isRemoved() && !e.isSpectator());
		DamageSource source = SpellDamage.source(world, SpellDamage.MAGIC_DARK, caster);
		for (LivingEntity target : candidates) {
			if (!SpellRules.mayDamage(world, target)) {
				continue;
			}
			Vec3 sample = target.getBoundingBox().getCenter();
			if (DragonsBreathMath.coneContains(
					origin.x, origin.y, origin.z,
					dir.x, dir.y, dir.z,
					sample.x, sample.y, sample.z,
					stream.range, stream.halfAngleDeg)) {
				target.hurtServer(world, source, stream.damagePerPulse);
			}
		}
	}

	private static void spawnCloud(ServerLevel world, BreathStream stream, MageArenaConfig.DragonsBreath db) {
		if (world == null) {
			return;
		}
		double radius = stream.cloudRadius;
		Vec3 center = stream.lastOrigin.add(stream.lastDir.scale(stream.range * CLOUD_SPAWN_FRACTION));
		int duration = DragonsBreathMath.cloudDurationTicks(db);
		boolean activePool = DragonsBreathMath.cloudDealsDamage(stream.level);
		float poolDamage = activePool
				? DragonsBreathMath.poolDamagePerPulse(db.poolDamagePerSecond, db.tickInterval)
				: 0.0F;
		BreathCloud cloud = new BreathCloud(
				stream.casterId,
				stream.dimension,
				stream.level,
				center,
				radius,
				duration,
				activePool,
				poolDamage
		);
		CLOUDS.add(cloud);
		FxSync.sendBreathCloud(world, stream.level.number(), center, radius);
	}

	private static void pulseCloud(ServerLevel world, MinecraftServer server, BreathCloud cloud) {
		if (cloud.damagePerPulse <= 0.0F) {
			return;
		}
		ServerPlayer caster = server.getPlayerList().getPlayer(cloud.casterId);
		DamageSource source = SpellDamage.source(world, SpellDamage.MAGIC_DARK, caster);
		AABB box = new AABB(
				cloud.center.x - cloud.radius, cloud.center.y - CLOUD_HEIGHT, cloud.center.z - cloud.radius,
				cloud.center.x + cloud.radius, cloud.center.y + CLOUD_HEIGHT, cloud.center.z + cloud.radius
		);
		double rSq = cloud.radius * cloud.radius;
		List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class, box,
				e -> e.isAlive() && !e.isRemoved() && !e.isSpectator()
						&& (caster == null || e != caster));
		for (LivingEntity target : targets) {
			if (!SpellRules.mayDamage(world, target)) {
				continue;
			}
			double dx = target.getX() - cloud.center.x;
			double dz = target.getZ() - cloud.center.z;
			if (dx * dx + dz * dz <= rSq) {
				target.hurtServer(world, source, cloud.damagePerPulse);
			}
		}
	}

	private static Vec3 normalizeOrForward(Vec3 look) {
		if (look == null || look.lengthSqr() < 1e-6) {
			return new Vec3(0.0, 0.0, 1.0);
		}
		return look.normalize();
	}

	private static final class BreathStream {
		final UUID casterId;
		final ResourceKey<Level> dimension;
		final SpellLevel level;
		final int durationTicks;
		int elapsedTicks;
		final int tickInterval;
		final double range;
		final double cloudRadius;
		final double halfAngleDeg;
		final float damagePerPulse;
		Vec3 lastOrigin;
		Vec3 lastDir;

		BreathStream(UUID casterId, ResourceKey<Level> dimension, SpellLevel level,
				int durationTicks, int elapsedTicks, int tickInterval,
				double range, double cloudRadius, double halfAngleDeg, float damagePerPulse,
				Vec3 lastOrigin, Vec3 lastDir) {
			this.casterId = casterId;
			this.dimension = dimension;
			this.level = level;
			this.durationTicks = durationTicks;
			this.elapsedTicks = elapsedTicks;
			this.tickInterval = tickInterval;
			this.range = range;
			this.cloudRadius = cloudRadius;
			this.halfAngleDeg = halfAngleDeg;
			this.damagePerPulse = damagePerPulse;
			this.lastOrigin = lastOrigin;
			this.lastDir = lastDir;
		}
	}

	private static final class BreathCloud {
		final UUID casterId;
		final ResourceKey<Level> dimension;
		final SpellLevel level;
		final Vec3 center;
		final double radius;
		int remainingTicks;
		int elapsedTicks;
		final boolean dealsDamage;
		final float damagePerPulse;

		BreathCloud(UUID casterId, ResourceKey<Level> dimension, SpellLevel level,
				Vec3 center, double radius, int remainingTicks, boolean dealsDamage, float damagePerPulse) {
			this.casterId = casterId;
			this.dimension = dimension;
			this.level = level;
			this.center = center;
			this.radius = radius;
			this.remainingTicks = remainingTicks;
			this.elapsedTicks = 0;
			this.dealsDamage = dealsDamage;
			this.damagePerPulse = damagePerPulse;
		}
	}
}
