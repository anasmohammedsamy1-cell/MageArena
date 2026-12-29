package com.magearena.spell.rock;

import com.magearena.block.TempBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.wormhole.WormHoleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Server-authoritative Rock manager (S08, spec 05.2 / 06).
 *
 * <ul>
 *   <li>Erupts temporary 3x3x6 {@link Blocks#STONE} pillars with vanilla climbable {@link Blocks#LADDER} faces
 *       through {@link TempBlocks}, so every block persists across chunk unload/restart and restores safely.</li>
 *   <li>Lifts mobs overlapping the emerging column onto the top without suffocating them.</li>
 *   <li>Hitting any pillar block accelerates shattering and restores all pillar blocks early when depleted.</li>
 *   <li>Respects {@code mobGriefing}, spawn protection, forbidden structures, and the per-cast block cap.</li>
 *   <li>Levels II and III erupt multiple pillars.</li>
 * </ul>
 */
public final class RockManager {
	private static final class ActivePillar {
		final ResourceKey<Level> dimension;
		final BlockPos baseCenter;
		final int height;
		final int spellLevel;
		final Set<BlockPos> positions;
		long expiresGameTime;

		ActivePillar(ResourceKey<Level> dimension, BlockPos baseCenter, int height,
				int spellLevel, Set<BlockPos> positions, long expiresGameTime) {
			this.dimension = dimension;
			this.baseCenter = baseCenter;
			this.height = height;
			this.spellLevel = spellLevel;
			this.positions = positions;
			this.expiresGameTime = expiresGameTime;
		}
	}

	private static final List<ActivePillar> ACTIVE = new ArrayList<>();

	private RockManager() {
	}

	public static synchronized int activePillarCount() {
		return ACTIVE.size();
	}

	/** Clears runtime pillar tracking (TempBlocks saved data still guarantees safe block restoration after restart). */
	public static synchronized void clear() {
		ACTIVE.clear();
	}

	/** Pre-cast check: rejects placing inside forbidden structures or when mobGriefing is disabled. */
	public static boolean canCast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		if (!world.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return false;
		}
		BlockPos target = findTargetBase(caster);
		return world.isLoaded(target)
				&& !world.getServer().isUnderSpawnProtection(world, target, caster)
				&& !WormHoleManager.isForbiddenStructure(world, target);
	}

	/** Finds the ground-anchored base position for Rock along the caster's look vector. */
	public static BlockPos findTargetBase(ServerPlayer caster) {
		MageArenaConfig.Rock rk = ConfigManager.get().spells.rock;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 end = eye.add(look.scale(rk.targetRange));
		ServerLevel world = (ServerLevel) caster.level();
		BlockHitResult hit = world.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return hit.getBlockPos().above();
		}
		return BlockPos.containing(end);
	}

	/** Casts Rock at {@code caster}'s target spot; returns number of pillars successfully erupted. */
	public static int cast(ServerPlayer caster, SpellLevel level) {
		return castFused(caster, level.number(), 1.0);
	}

	/** Casts a fused or orbiting Rock formation (S10). Keeps pillar count capped at L3 and scales spacing safely. */
	public static int castFused(ServerPlayer caster, int effectiveLevel, double orbitAreaMultiplier) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Rock rk = cfg.spells.rock;
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		BlockPos center = findTargetBase(caster);
		Vec3 look = caster.getLookAngle();
		int count = RockMath.pillarCount(baseLevel, rk);
		double spacing = Math.min(20.0, com.magearena.spell.fusion.FusionMath.scaledArea(
				rk.pillarSpacing, rk.pillarSpacing, eff, Math.max(1.0, orbitAreaMultiplier),
				cfg.fusion, cfg.spells.levels));
		List<int[]> offsets = RockMath.pillarOffsets(count, spacing, look.x, look.z);
		CastBudget budget = new CastBudget(cfg.fx.tempBlockCapPerCast);

		int erupted = 0;
		for (int[] off : offsets) {
			BlockPos base = center.offset(off[0], 0, off[1]);
			if (eruptPillar(world, caster, base, baseLevel, budget)) {
				erupted++;
			}
		}
		return erupted;
	}

	/** Erupts a single temporary pillar anchored at {@code baseCenter}. Public for deterministic GameTests. */
	public static boolean eruptPillar(ServerLevel level, ServerPlayer actor, BlockPos baseCenter,
			SpellLevel spellLevel, CastBudget budgetOverride) {
		if (level == null || baseCenter == null || !level.isLoaded(baseCenter)) {
			return false;
		}
		if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return false;
		}
		if (actor != null && level.getServer().isUnderSpawnProtection(level, baseCenter, actor)) {
			return false;
		}
		if (WormHoleManager.isForbiddenStructure(level, baseCenter)) {
			return false;
		}

		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Rock rk = cfg.spells.rock;
		int halfW = RockMath.halfWidth(rk.width);
		int height = Math.max(2, rk.height);
		int durationTicks = RockMath.durationTicks(rk);
		CastBudget budget = budgetOverride != null ? budgetOverride : new CastBudget(cfg.fx.tempBlockCapPerCast);

		// 1. Lift any living entities overlapping the pillar column safely to the top (avoid suffocation).
		double topY = baseCenter.getY() + height + 0.05;
		AABB volume = new AABB(
				baseCenter.getX() - halfW - 0.1, baseCenter.getY(), baseCenter.getZ() - halfW - 0.1,
				baseCenter.getX() + halfW + 1.1, baseCenter.getY() + height + 0.2, baseCenter.getZ() + halfW + 1.1);
		List<LivingEntity> toLift = level.getEntitiesOfClass(LivingEntity.class, volume,
				e -> e.isAlive() && !e.isSpectator());
		for (LivingEntity entity : toLift) {
			double safeY = findSafeLiftY(level, entity.blockPosition(), baseCenter.getY() + height);
			entity.setPos(entity.getX(), Math.max(topY, safeY), entity.getZ());
			entity.fallDistance = 0.0;
		}

		// 2. Place solid stone core via TempBlocks (never overwrites non-replaceable player blocks).
		Set<BlockPos> placed = new HashSet<>();
		BlockState stone = Blocks.STONE.defaultBlockState();
		for (int y = 0; y < height; y++) {
			for (int dx = -halfW; dx <= halfW; dx++) {
				for (int dz = -halfW; dz <= halfW; dz++) {
					BlockPos p = baseCenter.offset(dx, y, dz);
					if (WormHoleManager.isForbiddenStructure(level, p)) {
						continue;
					}
					if (TempBlocks.place(level, actor, p, stone, durationTicks, budget)) {
						placed.add(p.immutable());
					}
				}
			}
		}

		if (placed.isEmpty()) {
			return false;
		}

		// 3. Attach vanilla climbable ladders on the 4 cardinal center faces of the pillar (also tracked in TempBlocks).
		Direction[] faces = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
		for (Direction dir : faces) {
			for (int y = 0; y < height; y++) {
				BlockPos support = baseCenter.offset(dir.getStepX() * halfW, y, dir.getStepZ() * halfW);
				if (!placed.contains(support)) {
					continue;
				}
				BlockPos ladderPos = support.relative(dir);
				if (WormHoleManager.isForbiddenStructure(level, ladderPos)) {
					continue;
				}
				BlockState ladderState = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, dir);
				if (TempBlocks.place(level, actor, ladderPos, ladderState, durationTicks, budget)) {
					placed.add(ladderPos.immutable());
				}
			}
		}

		long expires = level.getGameTime() + durationTicks;
		synchronized (RockManager.class) {
			ACTIVE.add(new ActivePillar(level.dimension(), baseCenter.immutable(), height,
					spellLevel.number(), placed, expires));
		}

		Vec3 fxCenter = new Vec3(baseCenter.getX() + 0.5, baseCenter.getY(), baseCenter.getZ() + 0.5);
		FxSync.sendRockErupt(level, spellLevel.number(), fxCenter, height);
		return true;
	}

	/**
	 * Accelerates shattering when a player hits or attempts to break any block belonging to an active Rock pillar.
	 * Returns true if the position belonged to an active pillar.
	 */
	public static boolean onBlockHit(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		int reduction = RockMath.shatterReductionTicks(ConfigManager.get().spells.rock);
		ActivePillar shattered = null;
		boolean matched = false;

		synchronized (RockManager.class) {
			Iterator<ActivePillar> it = ACTIVE.iterator();
			while (it.hasNext()) {
				ActivePillar pillar = it.next();
				if (!pillar.dimension.equals(level.dimension()) || !pillar.positions.contains(pos)) {
					continue;
				}
				matched = true;
				pillar.expiresGameTime -= reduction;
				if (pillar.expiresGameTime <= level.getGameTime()) {
					shattered = pillar;
					it.remove();
				}
				break;
			}
		}

		if (shattered != null) {
			restorePillar(level, shattered);
		}
		return matched;
	}

	/**
	 * Returns true if {@code pos} is within {@code margin} blocks (horizontally and vertically)
	 * of any active Rock pillar in {@code level}. Used by DOOM for pillar resistance (spec 06).
	 */
	public static boolean isNearActivePillar(ServerLevel level, Vec3 pos, double margin) {
		if (level == null || pos == null) {
			return false;
		}
		double m = Math.max(0.0, margin);
		synchronized (RockManager.class) {
			for (ActivePillar pillar : ACTIVE) {
				if (!pillar.dimension.equals(level.dimension())) {
					continue;
				}
				double halfW = Math.max(1, ConfigManager.get().spells.rock.width / 2) + 0.5 + m;
				double cx = pillar.baseCenter.getX() + 0.5;
				double cz = pillar.baseCenter.getZ() + 0.5;
				double minY = pillar.baseCenter.getY() - m;
				double maxY = pillar.baseCenter.getY() + pillar.height + m + 1.0;
				if (Math.abs(pos.x - cx) <= halfW
						&& Math.abs(pos.z - cz) <= halfW
						&& pos.y >= minY && pos.y <= maxY) {
					return true;
				}
			}
		}
		return false;
	}

	/** Restores expired pillars promptly each tick (TempBlocks remains the persistent fallback across restarts). */
	public static void tick(MinecraftServer server) {
		List<ActivePillar> expired = new ArrayList<>();
		synchronized (RockManager.class) {
			if (ACTIVE.isEmpty()) {
				return;
			}
			Iterator<ActivePillar> it = ACTIVE.iterator();
			while (it.hasNext()) {
				ActivePillar pillar = it.next();
				ServerLevel level = server.getLevel(pillar.dimension);
				if (level == null) {
					it.remove();
					continue;
				}
				if (level.getGameTime() >= pillar.expiresGameTime) {
					expired.add(pillar);
					it.remove();
				}
			}
		}
		for (ActivePillar pillar : expired) {
			ServerLevel level = server.getLevel(pillar.dimension);
			if (level != null) {
				restorePillar(level, pillar);
			}
		}
	}

	/** Immediately restores a pillar's temporary blocks and emits stone shatter FX/SFX. */
	private static void restorePillar(ServerLevel level, ActivePillar pillar) {
		TempBlocks.restorePositionsNow(level, pillar.positions);
		Vec3 center = new Vec3(
				pillar.baseCenter.getX() + 0.5,
				pillar.baseCenter.getY() + pillar.height * 0.5,
				pillar.baseCenter.getZ() + 0.5);
		FxSync.sendRockShatter(level, pillar.spellLevel, center);
	}

	private static double findSafeLiftY(ServerLevel level, BlockPos entityPos, int targetY) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(entityPos.getX(), targetY, entityPos.getZ());
		int maxY = Math.min(level.getMaxY() - 2, targetY + 4);
		for (int y = targetY; y <= maxY; y++) {
			p.setY(y);
			boolean feetClear = level.getBlockState(p).getCollisionShape(level, p).isEmpty();
			p.setY(y + 1);
			boolean headClear = level.getBlockState(p).getCollisionShape(level, p).isEmpty();
			if (feetClear && headClear) {
				return y + 0.05;
			}
		}
		return targetY + 0.05;
	}
}
