package com.magearena.spell.freeze;

import com.magearena.block.TempBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.wormhole.WormHoleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative runtime for Freeze (S06, spec 05 / 06).
 *
 * <ul>
 *   <li>Level I: narrow ray, single target, 4 s freeze + temporary air-only ice cage + adjacent water frosted ice.</li>
 *   <li>Level II: pulse r=3 freezes groups for 5 s.</li>
 *   <li>Level III: frost nova r=6 freezes groups for 6 s + ground frost layer.</li>
 *   <li>Bosses (#mage_arena:bosses): zero damage, zero freeze, zero cage, chat message.</li>
 *   <li>Respects {@code GameRules.MOB_GRIEFING}, spawn protection, {@code CastBudget}, and PvP rule.</li>
 *   <li>Registers with {@code ThawHook} so Fire Ball (and future Thunderbolt) thaws instantly.</li>
 *   <li>Closes Worm Hole portals hit by the ray or pulse.</li>
 * </ul>
 */
public final class FreezeManager {
	private static final double RAY_HIT_MARGIN = 0.65;
	private static final double THAW_PADDING = 1.5;

	private static final class FrozenEntry {
		final UUID entityId;
		final ResourceKey<Level> dimension;
		final long expiresGameTime;
		final boolean originalNoAi;
		final List<BlockPos> cagePositions;
		long motionGraceUntil;

		FrozenEntry(UUID entityId, ResourceKey<Level> dimension, long expiresGameTime,
				boolean originalNoAi, List<BlockPos> cagePositions) {
			this.entityId = entityId;
			this.dimension = dimension;
			this.expiresGameTime = expiresGameTime;
			this.originalNoAi = originalNoAi;
			this.cagePositions = cagePositions;
			this.motionGraceUntil = 0L;
		}
	}

	private static final Map<UUID, FrozenEntry> FROZEN = new HashMap<>();

	private FreezeManager() {
	}

	public static synchronized boolean isFrozen(Entity entity) {
		return entity != null && FROZEN.containsKey(entity.getUUID());
	}

	/** Lets a frozen target receive external movement (e.g. Sticky Tongue pull) for {@code graceTicks}. */
	public static synchronized void grantMotionGrace(Entity entity, long nowGameTime, int graceTicks) {
		if (entity == null || graceTicks <= 0) {
			return;
		}
		FrozenEntry entry = FROZEN.get(entity.getUUID());
		if (entry != null) {
			entry.motionGraceUntil = Math.max(entry.motionGraceUntil, nowGameTime + graceTicks);
		}
	}

	public static synchronized int activeCount() {
		return FROZEN.size();
	}

	/** Fires a Freeze ray from {@code caster}'s eye along look direction. */
	public static void castRay(ServerPlayer caster, SpellLevel level) {
		castRayFused(caster, level.number(), 1.0);
	}

	/** Fires a Freeze ray honoring S10 effective levels I–VI and orbit area multiplier. */
	public static void castRayFused(ServerPlayer caster, int rawEffectiveLevel, double areaMultiplier) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig cfg = ConfigManager.get();
		double range = cfg.spells.freeze.rayRange;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 end = eye.add(look.scale(range));

		BlockHitResult blockHit = world.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, caster));
		Vec3 clipEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;

		// Close any Worm Hole portals along the ray path (spec 05: "Freeze hit on a portal closes it").
		WormHoleManager.freezeCloseAlongRay(world, eye, clipEnd, cfg.spells.freeze.portalCloseRadius);

		LivingEntity hitTarget = findFirstEntityOnRay(world, caster, eye, clipEnd);
		Vec3 impactPos = hitTarget != null
				? hitTarget.position().add(0.0, hitTarget.getBbHeight() * 0.5, 0.0)
				: clipEnd;

		CastBudget blockBudget = new CastBudget(cfg.fx.tempBlockCapPerCast);
		castAtFused(world, caster, impactPos, rawEffectiveLevel, hitTarget, blockBudget, areaMultiplier);
	}

	/** Fires a real Freeze ray from a hostile mob caster toward {@code target} (no fake player). Returns true if Freeze applied. */
	public static boolean castRayForMob(ServerLevel world, LivingEntity mobCaster, LivingEntity target, int rawEffectiveLevel) {
		if (world == null || mobCaster == null || target == null || !target.isAlive() || target.isSpectator()) {
			return false;
		}
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Freeze fCfg = cfg.spells.freeze;
		Vec3 eye = mobCaster.getEyePosition();
		Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
		Vec3 delta = aim.subtract(eye);
		double maxRange = Math.max(4.0, fCfg.rayRange);
		boolean inRange = delta.lengthSqr() <= maxRange * maxRange;
		Vec3 end = inRange ? aim : eye.add(delta.normalize().scale(maxRange));
		BlockHitResult blockHit = world.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, mobCaster));
		boolean hitTarget = inRange && blockHit.getType() == HitResult.Type.MISS;
		Vec3 impactPos = hitTarget ? aim : blockHit.getLocation();
		WormHoleManager.freezeCloseAlongRay(world, eye, impactPos, fCfg.portalCloseRadius);
		int level = FreezeMath.clampLevel(rawEffectiveLevel);
		double durationSec = FreezeMath.durationSeconds(level, fCfg.durationLevel1, fCfg.durationLevel2, fCfg.durationLevel3);
		int durationTicks = FreezeMath.secondsToTicks(durationSec);
		double dmgMult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(FreezeSpell.ID, level, cfg);
		double dmg = FreezeMath.damage(fCfg.baseDamage, dmgMult, cfg.combat.damageMultiplierCap);
		boolean mobGriefing = world.getGameRules().get(GameRules.MOB_GRIEFING);
		CastBudget budget = new CastBudget(cfg.fx.tempBlockCapPerCast);
		boolean applied = false;
		if (hitTarget) {
			applied = applyToTargetInternal(world, null, mobCaster, true, target, dmg, durationTicks, mobGriefing, budget);
		}
		FxSync.sendFreezeImpact(world, level, impactPos);
		return applied;
	}

	/**
	 * Executes Freeze impact at {@code pos} (public for deterministic GameTests).
	 */
	public static void castAt(ServerLevel world, ServerPlayer caster, Vec3 pos, int rawLevel,
			LivingEntity directTarget, CastBudget budgetOverride) {
		castAtFused(world, caster, pos, rawLevel, directTarget, budgetOverride, 1.0);
	}

	/**
	 * Executes Freeze impact honoring S10 extended fusion levels I–VI and different-spell orbit area multipliers.
	 */
	public static void castAtFused(ServerLevel world, ServerPlayer caster, Vec3 pos, int rawLevel,
			LivingEntity directTarget, CastBudget budgetOverride, double areaMultiplier) {
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Freeze fCfg = cfg.spells.freeze;
		int effectiveLevel = Math.max(1, Math.min(com.magearena.spell.fusion.FusionMath.MAX_EFFECTIVE_LEVEL, rawLevel));
		int level = FreezeMath.clampLevel(effectiveLevel);
		double baseRadius = FreezeMath.radius(level, fCfg.radiusLevel2, fCfg.radiusLevel3);
		double radius = baseRadius > 0.0
				? Math.min(16.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
						com.magearena.spell.fusion.FusionMath.scaledAreaFromLevel3(
								baseRadius, fCfg.radiusLevel3, effectiveLevel, areaMultiplier, cfg.fusion, cfg.spells.levels)))
				: 0.0;
		double durationSec = FreezeMath.durationSeconds(level, fCfg.durationLevel1, fCfg.durationLevel2, fCfg.durationLevel3);
		int durationTicks = FreezeMath.secondsToTicks(durationSec);
		double dmgMult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(FreezeSpell.ID, effectiveLevel, cfg);
		dmgMult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, dmgMult);
		double dmg = FreezeMath.damage(fCfg.baseDamage, dmgMult, cfg.combat.damageMultiplierCap);
		boolean mobGriefing = world.getGameRules().get(GameRules.MOB_GRIEFING);
		CastBudget budget = budgetOverride != null ? budgetOverride : new CastBudget(cfg.fx.tempBlockCapPerCast);

		double closeRadius = Math.max(fCfg.portalCloseRadius, radius);
		WormHoleManager.freezeCloseNear(world, pos, closeRadius);

		Set<UUID> handled = new HashSet<>();
		if (directTarget != null && directTarget.isAlive() && !directTarget.isSpectator()) {
			handled.add(directTarget.getUUID());
			applyToTarget(world, caster, directTarget, dmg, durationTicks, mobGriefing, budget);
		}

		if (radius > 0.0) {
			AABB box = AABB.ofSize(pos, radius * 2.0 + 1.0, radius * 2.0 + 1.0, radius * 2.0 + 1.0);
			double rSq = radius * radius;
			for (LivingEntity target : world.getEntitiesOfClass(LivingEntity.class, box)) {
				if (!target.isAlive() || target.isSpectator() || handled.contains(target.getUUID())) {
					continue;
				}
				if (caster != null && target.getUUID().equals(caster.getUUID())) {
					continue;
				}
				Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
				if (center.distanceToSqr(pos) <= rSq + 0.25) {
					handled.add(target.getUUID());
					applyToTarget(world, caster, target, dmg, durationTicks, mobGriefing, budget);
				}
			}
		}

		// Level III: frost nova ground frost & nearby water freezing (respects mobGriefing, spawn protection, budget).
		if (level >= 3 && mobGriefing) {
			int extraTicks = FreezeMath.secondsToTicks(fCfg.groundFrostExtraSeconds);
			applyGroundFrost(world, caster, BlockPos.containing(pos), radius, durationTicks + extraTicks, budget);
		} else if (mobGriefing && directTarget == null) {
			// Freeze adjacent water right around impact spot when hitting water or ground at I/II.
			int extraTicks = FreezeMath.secondsToTicks(fCfg.groundFrostExtraSeconds);
			freezeWaterAround(world, caster, BlockPos.containing(pos), level >= 2 ? 2 : 1,
					durationTicks + extraTicks, budget);
		}

		if (level >= 2) {
			FxSync.sendFreezeNova(world, level, pos);
		} else {
			FxSync.sendFreezeImpact(world, level, pos);
		}
	}

	/** Directly freezes a single entity (public for deterministic GameTests). */
	public static boolean applyToTarget(ServerLevel world, ServerPlayer caster, LivingEntity target,
			double damage, int durationTicks, boolean mobGriefing, CastBudget budget) {
		return applyToTargetInternal(world, caster, caster, false, target, damage, durationTicks, mobGriefing, budget);
	}

	private static boolean applyToTargetInternal(ServerLevel world, ServerPlayer caster, Entity attacker, boolean ignorePvp,
			LivingEntity target, double damage, int durationTicks, boolean mobGriefing, CastBudget budget) {
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return false;
		}
		if (SpellRules.isBoss(target)) {
			if (caster != null) {
				LocalizedMessages.sendThrottled(caster, "freeze:boss",
						"mage_arena.spell.freeze.boss_immune", target.getDisplayName());
			}
			return false;
		}
		if (target instanceof ServerPlayer && !ignorePvp && !SpellRules.mayDamage(world, target)) {
			return false;
		}

		if (damage > 0.0) {
			DamageSource source = SpellDamage.source(world, SpellDamage.MAGIC_FROST, attacker);
			target.hurtServer(world, source, (float) damage);
		}

		if (!target.isAlive()) {
			return true;
		}

		boolean originalNoAi = false;
		synchronized (FreezeManager.class) {
			FrozenEntry existing = FROZEN.get(target.getUUID());
			if (existing != null) {
				originalNoAi = existing.originalNoAi;
			} else if (target instanceof Mob mob) {
				originalNoAi = mob.isNoAi();
				mob.setNoAi(true);
			}
		}
		haltEntity(target);

		List<BlockPos> cagePositions = new ArrayList<>();
		if (mobGriefing) {
			BlockPos base = target.blockPosition();
			for (int[] off : FreezeMath.cageShellOffsets(target.getBbWidth(), target.getBbHeight())) {
				BlockPos p = base.offset(off[0], off[1], off[2]);
				if (!world.isLoaded(p)) {
					continue;
				}
				BlockState state = world.getBlockState(p);
				if (state.isAir()) {
					if (TempBlocks.place(world, caster, p, Blocks.ICE.defaultBlockState(), durationTicks, budget)) {
						cagePositions.add(p.immutable());
					}
				}
			}
			int extraTicks = FreezeMath.secondsToTicks(ConfigManager.get().spells.freeze.groundFrostExtraSeconds);
			freezeWaterAround(world, caster, base, 2, durationTicks + extraTicks, budget);
		}

		synchronized (FreezeManager.class) {
			FrozenEntry prev = FROZEN.get(target.getUUID());
			if (prev != null) {
				List<BlockPos> merged = new ArrayList<>(prev.cagePositions);
				merged.addAll(cagePositions);
				FROZEN.put(target.getUUID(), new FrozenEntry(target.getUUID(), world.dimension(),
						world.getGameTime() + Math.max(1, durationTicks), originalNoAi, merged));
			} else {
				FROZEN.put(target.getUUID(), new FrozenEntry(target.getUUID(), world.dimension(),
						world.getGameTime() + Math.max(1, durationTicks), originalNoAi, cagePositions));
			}
		}

		FxSync.sendFreezeImpact(world, 1, target.position().add(0.0, target.getBbHeight() * 0.5, 0.0));
		return true;
	}

	/** {@link com.magearena.spell.ThawHook} listener: melts ice and immediately thaws frozen targets in radius. */
	public static void onThaw(ServerLevel level, Entity source, BlockPos center, double radius) {
		double r = Math.max(0.5, radius) + THAW_PADDING;
		double rSq = r * r;
		Vec3 centerVec = Vec3.atCenterOf(center);
		List<FrozenEntry> toThaw = new ArrayList<>();

		synchronized (FreezeManager.class) {
			Iterator<FrozenEntry> it = FROZEN.values().iterator();
			while (it.hasNext()) {
				FrozenEntry entry = it.next();
				if (!entry.dimension.equals(level.dimension())) {
					continue;
				}
				Entity entity = level.getEntity(entry.entityId);
				if (entity == null || !entity.isAlive()) {
					toThaw.add(entry);
					it.remove();
					continue;
				}
				if (entity.position().distanceToSqr(centerVec) <= rSq) {
					toThaw.add(entry);
					it.remove();
				}
			}
		}

		for (FrozenEntry entry : toThaw) {
			thawEntry(level, entry, true);
		}
		int melted = TempBlocks.restoreInRadius(level, center, r,
				state -> state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) || state.is(Blocks.SNOW));
		if (melted > 0 || !toThaw.isEmpty()) {
			FxSync.sendFreezeThaw(level, centerVec);
		}
	}

	/** Ticks all frozen entities: enforces zero velocity and restores expired entries. */
	public static void tick(MinecraftServer server) {
		List<FrozenEntry> expired = new ArrayList<>();
		synchronized (FreezeManager.class) {
			if (FROZEN.isEmpty()) {
				return;
			}
			Iterator<FrozenEntry> it = FROZEN.values().iterator();
			while (it.hasNext()) {
				FrozenEntry entry = it.next();
				ServerLevel level = server.getLevel(entry.dimension);
				if (level == null) {
					it.remove();
					continue;
				}
				Entity entity = level.getEntity(entry.entityId);
				if (entity == null || !entity.isAlive() || level.getGameTime() >= entry.expiresGameTime) {
					expired.add(entry);
					it.remove();
					continue;
				}
				if (entity instanceof LivingEntity living && level.getGameTime() >= entry.motionGraceUntil) {
					haltEntity(living);
				}
			}
		}
		for (FrozenEntry entry : expired) {
			ServerLevel level = server.getLevel(entry.dimension);
			if (level != null) {
				thawEntry(level, entry, false);
			}
		}
	}

	/** Restores AI and clears runtime tracking on server stop. */
	public static void clear(MinecraftServer server) {
		List<FrozenEntry> all;
		synchronized (FreezeManager.class) {
			all = new ArrayList<>(FROZEN.values());
			FROZEN.clear();
		}
		if (server == null) {
			return;
		}
		for (FrozenEntry entry : all) {
			ServerLevel level = server.getLevel(entry.dimension);
			if (level != null) {
				Entity entity = level.getEntity(entry.entityId);
				if (entity instanceof Mob mob) {
					mob.setNoAi(entry.originalNoAi);
				}
			}
		}
	}

	private static void thawEntry(ServerLevel level, FrozenEntry entry, boolean sendFx) {
		Entity entity = level.getEntity(entry.entityId);
		if (entity instanceof Mob mob) {
			mob.setNoAi(entry.originalNoAi);
		}
		if (!entry.cagePositions.isEmpty()) {
			TempBlocks.restorePositionsNow(level, entry.cagePositions);
		}
		if (sendFx && entity != null) {
			FxSync.sendFreezeThaw(level, entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0));
		}
	}

	private static void haltEntity(LivingEntity entity) {
		entity.setDeltaMovement(0.0, 0.0, 0.0);
		entity.resetFallDistance();
		entity.syncVelocity = true;
		if (entity instanceof ServerPlayer player && player.connection != null) {
			try {
				player.connection.send(new ClientboundSetEntityMotionPacket(player));
			} catch (RuntimeException ignored) {
				// Guard mock GameTest players lacking full networking state.
			}
		}
	}

	private static void freezeWaterAround(ServerLevel world, ServerPlayer caster, BlockPos center,
			int radius, int durationTicks, CastBudget budget) {
		for (int[] off : FreezeMath.adjacentWaterOffsets(radius)) {
			BlockPos p = center.offset(off[0], off[1], off[2]);
			if (!world.isLoaded(p)) {
				continue;
			}
			if (world.getBlockState(p).is(Blocks.WATER)) {
				TempBlocks.place(world, caster, p, Blocks.FROSTED_ICE.defaultBlockState(), durationTicks, budget);
			}
		}
	}

	private static void applyGroundFrost(ServerLevel world, ServerPlayer caster, BlockPos center,
			double radius, int durationTicks, CastBudget budget) {
		int r = (int) Math.ceil(radius);
		double rSq = radius * radius;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > rSq) {
					continue;
				}
				for (int dy = -2; dy <= 2; dy++) {
					cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (!world.isLoaded(cursor)) {
						continue;
					}
					BlockState state = world.getBlockState(cursor);
					if (state.is(Blocks.WATER)) {
						TempBlocks.place(world, caster, cursor, Blocks.FROSTED_ICE.defaultBlockState(), durationTicks, budget);
						continue;
					}
					if (!state.isAir()) {
						continue;
					}
					BlockPos below = cursor.below();
					if (!world.isLoaded(below)) {
						continue;
					}
					BlockState belowState = world.getBlockState(below);
					if (!belowState.isAir() && belowState.getFluidState().isEmpty()
							&& Blocks.SNOW.defaultBlockState().canSurvive(world, cursor)) {
						TempBlocks.place(world, caster, cursor, Blocks.SNOW.defaultBlockState(), durationTicks, budget);
					}
				}
			}
		}
	}

	private static LivingEntity findFirstEntityOnRay(ServerLevel world, ServerPlayer caster, Vec3 start, Vec3 end) {
		AABB sweep = new AABB(start, end).inflate(RAY_HIT_MARGIN + 0.5);
		LivingEntity best = null;
		double bestDistSq = Double.MAX_VALUE;
		for (LivingEntity entity : world.getEntitiesOfClass(LivingEntity.class, sweep)) {
			if (!entity.isAlive() || entity.isSpectator() || entity.getUUID().equals(caster.getUUID())) {
				continue;
			}
			Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
			double hitR = Math.max(RAY_HIT_MARGIN, entity.getBbWidth() * 0.5 + 0.35);
			double segDistSq = FreezeMath.distanceSqPointToSegment(
					center.x, center.y, center.z,
					start.x, start.y, start.z,
					end.x, end.y, end.z);
			if (segDistSq <= hitR * hitR) {
				double dSq = center.distanceToSqr(start);
				if (dSq < bestDistSq) {
					bestDistSq = dSq;
					best = entity;
				}
			}
		}
		return best;
	}
}
