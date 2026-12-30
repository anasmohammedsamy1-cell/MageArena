package com.magearena.spell.thunderbolt;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.ThawHook;
import com.magearena.spell.wormhole.WormHoleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.villager.Villager;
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
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative Thunderbolt manager (S08, spec 05.2 / 06).
 *
 * <ul>
 *   <li>Spawns a real {@link LightningBolt} with {@code visualOnly = true} so no duplicate vanilla 5 HP fire
 *       damage or unwanted block fires occur, while invoking genuine vanilla {@code thunderHit} conversions
 *       on Creepers (charged), Villagers (Witch), and Pigs (Zombified Piglin).</li>
 *   <li>Deals custom {@code mage_arena:magic_lightning} damage (~20 HP * level mult, capped), respecting PvP rules.</li>
 *   <li>Blocked by solid roofs (sky visibility + vertical collision scan).</li>
 *   <li>Triggers {@link ThawHook} immediately on every strike so Freeze melts cleanly.</li>
 *   <li>Level II / III schedule bounded staggered multi-strikes cleared on {@code SERVER_STOPPING}.</li>
 * </ul>
 */
public final class ThunderboltManager {
	/**
	 * A staggered follow-up strike. {@code ticksUntilFire} counts down on every {@link #tick(MinecraftServer)}
	 * call (one per server tick), so the schedule stays deterministic even when the game clock does not
	 * advance between calls (GameTests, lag spikes).
	 */
	private static final class PendingStrike {
		final ResourceKey<Level> dimension;
		final UUID casterId;
		final BlockPos targetPos;
		final int spellLevel;
		final double areaMultiplier;
		int ticksUntilFire;

		PendingStrike(ResourceKey<Level> dimension, UUID casterId, BlockPos targetPos, int spellLevel, int ticksUntilFire) {
			this(dimension, casterId, targetPos, spellLevel, 1.0, ticksUntilFire);
		}

		PendingStrike(ResourceKey<Level> dimension, UUID casterId, BlockPos targetPos, int spellLevel,
				double areaMultiplier, int ticksUntilFire) {
			this.dimension = dimension;
			this.casterId = casterId;
			this.targetPos = targetPos;
			this.spellLevel = spellLevel;
			this.areaMultiplier = areaMultiplier;
			this.ticksUntilFire = ticksUntilFire;
		}
	}

	private static final List<PendingStrike> PENDING = new ArrayList<>();
	private static int lastSpawnedBoltCount = 0;

	private ThunderboltManager() {
	}

	/** Number of scheduled multi-strikes still waiting to fire (used by tests). */
	public static synchronized int pendingCount() {
		return PENDING.size();
	}

	/** Total LightningBolt entities spawned since last {@link #clear()} (used by GameTests). */
	public static synchronized int spawnedBoltCount() {
		return lastSpawnedBoltCount;
	}

	public static synchronized void clear() {
		PENDING.clear();
		lastSpawnedBoltCount = 0;
	}

	/** Finds the targeted ground/surface block along the caster's aim ray. */
	public static BlockPos findTargetPos(ServerPlayer caster, SpellLevel level) {
		MageArenaConfig cfg = ConfigManager.get();
		double range = ThunderboltMath.targetRange(level, cfg.spells.thunderbolt, cfg.spells.levels);
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 end = eye.add(look.scale(range));
		ServerLevel world = (ServerLevel) caster.level();
		BlockHitResult hit = world.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return hit.getBlockPos().above();
		}
		return BlockPos.containing(end);
	}

	/**
	 * Returns true when {@code pos} has a solid roof overhead blocking sky lightning.
	 *
	 * <p>The vertical collision scan runs first: a solid block above the strike spot always blocks the
	 * bolt, even when the chunk's {@code MOTION_BLOCKING} heightmap is stale (newly generated or
	 * script-built structures). {@code canSeeSky} is only the fallback when nothing solid was found
	 * within {@code roofCheckHeight}, so a roof can never be "missed" by the scan.
	 */
	public static boolean isBlockedByRoof(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null || !level.isLoaded(pos)) {
			return true;
		}
		int roofCheckHeight = Math.max(1, ConfigManager.get().spells.thunderbolt.roofCheckHeight);
		int maxScan = Math.min(level.getMaxY() - 1, pos.getY() + roofCheckHeight);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(pos.getX(), pos.getY(), pos.getZ());
		for (int y = pos.getY() + 1; y <= maxScan; y++) {
			cursor.setY(y);
			BlockState state = level.getBlockState(cursor);
			if (!state.isAir() && !state.getCollisionShape(level, cursor).isEmpty()) {
				return true;
			}
		}
		return !level.canSeeSky(pos);
	}

	/** Pre-cast check: rejects casts aimed directly under a solid roof without spending mana/cooldown/scroll. */
	public static boolean canCast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		BlockPos target = findTargetPos(caster, level);
		if (isBlockedByRoof(world, target)) {
			LocalizedMessages.sendThrottled(caster, "spell:thunderbolt:roof", "mage_arena.spell.thunderbolt.roof_blocked");
			return false;
		}
		return true;
	}

	/** Casts Thunderbolt at the caster's aim spot, scheduling extra strikes for levels II and III. */
	public static void cast(ServerPlayer caster, SpellLevel level) {
		castFused(caster, level.number(), 1.0);
	}

	/** Casts a fused or orbiting Thunderbolt (S10). L1-L3 at areaMultiplier=1.0 match {@link #cast}. */
	public static void castFused(ServerPlayer caster, int effectiveLevel, double orbitAreaMultiplier) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Thunderbolt tb = cfg.spells.thunderbolt;
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		double areaMul = Math.max(1.0, orbitAreaMultiplier);

		BlockPos center = findTargetPos(caster, baseLevel);
		int count = ThunderboltMath.strikeCount(baseLevel, tb);
		double spreadRadius = Math.min(16.0, com.magearena.spell.fusion.FusionMath.scaledArea(
				tb.strikeSpreadRadius, tb.strikeSpreadRadius, eff, areaMul, cfg.fusion, cfg.spells.levels));
		List<double[]> offsets = ThunderboltMath.strikeOffsets(count, spreadRadius);

		// Strike 0 fires immediately.
		strikeAtFused(world, caster, center, eff, areaMul);

		// Levels II / III (and fused IV-VI) schedule bounded staggered extra strikes around the center spot.
		int interval = Math.max(1, tb.strikeIntervalTicks);
		synchronized (ThunderboltManager.class) {
			for (int i = 1; i < offsets.size(); i++) {
				double[] off = offsets.get(i);
				BlockPos strikePos = BlockPos.containing(
						center.getX() + 0.5 + off[0],
						center.getY(),
						center.getZ() + 0.5 + off[1]);
				PENDING.add(new PendingStrike(
						world.dimension(),
						caster.getUUID(),
						strikePos,
						eff,
						areaMul,
						i * interval));
			}
		}
	}

	/** Executes one real LightningBolt strike at {@code pos}; returns false if blocked by a solid roof or unloaded. */
	public static boolean strikeAt(ServerLevel level, ServerPlayer caster, BlockPos pos, SpellLevel spellLevel) {
		return strikeAtFused(level, caster, pos, spellLevel.number(), 1.0);
	}

	/** Executes one fused or orbiting Thunderbolt strike (S10). */
	public static boolean strikeAtFused(ServerLevel level, ServerPlayer caster, BlockPos pos,
			int effectiveLevel, double orbitAreaMultiplier) {
		if (level == null || pos == null || !level.isLoaded(pos)) {
			return false;
		}
		if (caster != null && level.getServer().isUnderSpawnProtection(level, pos, caster)) {
			return false;
		}
		if (isBlockedByRoof(level, pos)) {
			return false;
		}

		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Thunderbolt tb = cfg.spells.thunderbolt;
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		double areaMul = Math.max(1.0, orbitAreaMultiplier);
		Vec3 strikeVec = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);

		// Real Minecraft LightningBolt (visualOnly avoids duplicate 5 HP vanilla fire damage & random block fires).
		LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
		bolt.setPos(strikeVec.x, strikeVec.y, strikeVec.z);
		bolt.setVisualOnly(true);
		if (caster != null) {
			bolt.setCause(caster);
		}
		level.addFreshEntity(bolt);
		synchronized (ThunderboltManager.class) {
			lastSpawnedBoltCount++;
		}

		// Immediately thaw Freeze within thawRadius (spec 05 / 06).
		ThawHook.trigger(level, caster, pos, tb.thawRadius);

		// Collect living targets in strike radius.
		double r = Math.max(1.0, Math.min(16.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
				com.magearena.spell.fusion.FusionMath.scaledArea(
						tb.strikeRadius, tb.strikeRadius, eff, areaMul, cfg.fusion, cfg.spells.levels))));
		AABB box = AABB.ofSize(strikeVec, r * 2.0, r * 2.0 + 2.0, r * 2.0);
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box);
		Set<UUID> skipDamage = new HashSet<>();
		double dmgMult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(ThunderboltSpell.ID, eff, cfg);
		dmgMult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, dmgMult);
		float damage = (float) Math.max(0.0, tb.baseDamage * dmgMult);
		DamageSource source = SpellDamage.source(level, SpellDamage.MAGIC_LIGHTNING, caster);

		// 1. Trigger authentic vanilla thunderHit conversions (Creeper -> charged, Villager -> Witch, Pig -> Zombified Piglin).
		for (LivingEntity target : targets) {
			if (!target.isAlive() || target.isSpectator() || target == caster) {
				continue;
			}
			if (target instanceof Creeper creeper) {
				boolean wasPowered = creeper.isPowered();
				creeper.thunderHit(level, bolt);
				// Preserve vanilla's charged-Creeper moment on the first strike rather than vaporizing a 20 HP Creeper instantly.
				if (!wasPowered && creeper.isPowered() && creeper.getHealth() > 1.0F && damage >= creeper.getHealth()) {
					float nonLethal = Math.max(0.0F, Math.min(damage, creeper.getHealth() - 1.0F));
					if (nonLethal > 0.0F) {
						creeper.hurtServer(level, source, nonLethal);
					}
					skipDamage.add(creeper.getUUID());
				}
			} else if (target instanceof Villager || target instanceof Pig) {
				target.thunderHit(level, bolt);
				// Entity was converted and removed; never double-hurt the original or freshly spawned replacement.
				skipDamage.add(target.getUUID());
			}
		}

		// 2. Apply custom magic_lightning damage once per remaining valid target.
		for (LivingEntity target : targets) {
			if (!target.isAlive() || target.isRemoved() || target.isSpectator()) {
				continue;
			}
			if (target == caster || skipDamage.contains(target.getUUID())) {
				continue;
			}
			if (!SpellRules.mayDamage(level, target)) {
				continue;
			}
			target.hurtServer(level, source, damage);
		}

		// 3. Level III (and fused IV-VI) summons scorching lightning fires around the impact spot.
		if (baseLevel == SpellLevel.III) {
			igniteLevel3Fires(level, caster, pos, tb);
		}

		FxSync.sendThunderboltStrike(level, baseLevel.number(), strikeVec);
		return true;
	}

	/** Places bounded vanilla fire around a Level III strike, honoring game rules and protection. */
	private static int igniteLevel3Fires(ServerLevel level, ServerPlayer caster, BlockPos center,
			MageArenaConfig.Thunderbolt tb) {
		if (tb.level3MaxFires <= 0 || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return 0;
		}
		BlockState fireState = Blocks.FIRE.defaultBlockState();
		int placed = 0;
		for (int[] off : ThunderboltMath.fireOffsets(tb.level3FireRadius, tb.level3MaxFires)) {
			if (placed >= tb.level3MaxFires) {
				break;
			}
			BlockPos base = center.offset(off[0], 0, off[1]);
			for (int dy : new int[]{0, 1, -1}) {
				BlockPos candidate = base.offset(0, dy, 0);
				if (!level.isLoaded(candidate)) {
					continue;
				}
				if (!level.getBlockState(candidate).isAir()) {
					continue;
				}
				if (WormHoleManager.isForbiddenStructure(level, candidate)) {
					continue;
				}
				if (caster != null && level.getServer().isUnderSpawnProtection(level, candidate, caster)) {
					continue;
				}
				if (fireState.canSurvive(level, candidate)) {
					level.setBlock(candidate, fireState, 3);
					placed++;
					break;
				}
			}
		}
		return placed;
	}

	/** Fires scheduled staggered Level II / III strikes. */
	public static void tick(MinecraftServer server) {
		List<PendingStrike> due = new ArrayList<>();
		synchronized (ThunderboltManager.class) {
			if (PENDING.isEmpty()) {
				return;
			}
			Iterator<PendingStrike> it = PENDING.iterator();
			while (it.hasNext()) {
				PendingStrike s = it.next();
				if (server.getLevel(s.dimension) == null) {
					it.remove();
					continue;
				}
				if (--s.ticksUntilFire <= 0) {
					due.add(s);
					it.remove();
				}
			}
		}
		for (PendingStrike s : due) {
			ServerLevel level = server.getLevel(s.dimension);
			if (level == null) {
				continue;
			}
			ServerPlayer caster = server.getPlayerList().getPlayer(s.casterId);
			strikeAtFused(level, caster, s.targetPos, s.spellLevel, s.areaMultiplier);
		}
	}
}
