package com.magearena.spell.darkblast;

import com.magearena.block.TempBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.wormhole.WormHoleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative Dark Blast manager (S08, spec 05.2 / 06).
 *
 * <ul>
 *   <li>Instantaneous long narrow beam along aim direction originating from the floating Spell Book.</li>
 *   <li>Pierces multiple living entities with zero duplicate hits per cast (~30 HP * level mult, magic_dark).</li>
 *   <li>Pierces weak blocks when {@code mobGriefing} is enabled, respecting spawn protection, forbidden structures,
 *       and the per-cast block cap. Always stops at obsidian, crying obsidian, bedrock, and unbreakable blocks.</li>
 *   <li>Knocks the caster backward safely on release.</li>
 *   <li>Beam thickness widens substantially at Levels II and III.</li>
 * </ul>
 */
public final class DarkBlastManager {
	private static final double STEP_BLOCKS = 0.5;
	private static final int[] AFTERGLOW_DELAYS = {2, 4, 6};

	private static final class AfterglowBeam {
		final ResourceKey<Level> dimension;
		final int spellLevel;
		final Vec3 start;
		final Vec3 end;
		final int rockFlags;
		int ticksUntilFire;

		AfterglowBeam(ResourceKey<Level> dimension, int spellLevel, Vec3 start, Vec3 end, int ticksUntilFire) {
			this(dimension, spellLevel, start, end, ticksUntilFire, 0);
		}

		AfterglowBeam(ResourceKey<Level> dimension, int spellLevel, Vec3 start, Vec3 end, int ticksUntilFire, int rockFlags) {
			this.dimension = dimension;
			this.spellLevel = spellLevel;
			this.start = start;
			this.end = end;
			this.ticksUntilFire = ticksUntilFire;
			this.rockFlags = rockFlags;
		}
	}

	private static final List<AfterglowBeam> AFTERGLOW = new ArrayList<>();
	private static int beamFxEventCount = 0;

	private DarkBlastManager() {
	}

	/** Total Dark Blast beam FX events emitted since last {@link #clear()} (used by GameTests). */
	public static synchronized int beamFxEventCount() {
		return beamFxEventCount;
	}

	/** Pending afterglow echo pulses waiting to fire (used by GameTests). */
	public static synchronized int pendingAfterglowCount() {
		return AFTERGLOW.size();
	}

	public static synchronized void clear() {
		AFTERGLOW.clear();
		beamFxEventCount = 0;
	}

	/** Emits scheduled silent afterglow echo pulses so the beam stays visible after caster recoil. */
	public static void tick(MinecraftServer server) {
		List<AfterglowBeam> due = new ArrayList<>();
		synchronized (DarkBlastManager.class) {
			if (AFTERGLOW.isEmpty()) {
				return;
			}
			Iterator<AfterglowBeam> it = AFTERGLOW.iterator();
			while (it.hasNext()) {
				AfterglowBeam b = it.next();
				if (server.getLevel(b.dimension) == null) {
					it.remove();
					continue;
				}
				if (--b.ticksUntilFire <= 0) {
					due.add(b);
					it.remove();
				}
			}
		}
		for (AfterglowBeam b : due) {
			ServerLevel level = server.getLevel(b.dimension);
			if (level == null) {
				continue;
			}
			FxSync.sendDarkBlastBeamPulse(level, b.spellLevel, b.start, b.end, false, false, b.rockFlags);
			synchronized (DarkBlastManager.class) {
				beamFxEventCount++;
			}
		}
	}

	/** Fires a Dark Blast from {@code caster}'s book along their aim direction. */
	public static Result cast(ServerPlayer caster, SpellLevel level) {
		return castFused(caster, level.number(), 1.0);
	}

	/** Fires a fused or orbiting Dark Blast beam (S10). L1-L3 at areaMultiplier=1.0 match {@link #cast}. */
	public static Result castFused(ServerPlayer caster, int effectiveLevel, double orbitAreaMultiplier) {
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 origin = eye.add(bookOff[0], bookOff[1], bookOff[2]);
		return fireBeamFused((ServerLevel) caster.level(), caster, origin, look,
				effectiveLevel, orbitAreaMultiplier, null);
	}

	/**
	 * Executes the instantaneous piercing beam from {@code origin} along {@code direction}.
	 * Public so GameTests can assert exact geometry, piercing, hardness stops, PvP, and budgets.
	 */
	public static Result fireBeam(ServerLevel world, ServerPlayer caster, Vec3 origin, Vec3 direction,
			SpellLevel spellLevel, CastBudget budgetOverride) {
		return fireBeamFused(world, caster, origin, direction, spellLevel.number(), 1.0, budgetOverride);
	}

	/** Executes a fused or orbiting piercing Dark Blast beam (S10). */
	public static Result fireBeamFused(ServerLevel world, ServerPlayer caster, Vec3 origin, Vec3 direction,
			int effectiveLevel, double orbitAreaMultiplier, CastBudget budgetOverride) {
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.DarkBlast db = cfg.spells.darkBlast;
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		double areaMul = Math.max(1.0, orbitAreaMultiplier);
		Vec3 dir = direction.lengthSqr() > 1e-6 ? direction.normalize() : new Vec3(0.0, 0.0, 1.0);
		double maxRange = Math.max(4.0, Math.min(64.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
				com.magearena.spell.fusion.FusionMath.scaledArea(
						DarkBlastMath.beamRange(baseLevel, db, cfg.spells.levels), db.range, eff, areaMul,
						cfg.fusion, cfg.spells.levels))));
		double radius = Math.max(0.2, Math.min(6.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
				com.magearena.spell.fusion.FusionMath.scaledAreaFromLevel3(
						DarkBlastMath.beamRadius(baseLevel, db), Math.max(0.2, db.widthLevel3), eff, areaMul,
						cfg.fusion, cfg.spells.levels))));
		double baseDmgMult = eff <= 3
				? Math.min(cfg.combat.damageMultiplierCap, com.magearena.spell.SpellBalance.effectiveDamageMultiplier(DarkBlastSpell.ID, eff, cfg))
				: com.magearena.spell.SpellBalance.effectiveDamageMultiplier(DarkBlastSpell.ID, eff, cfg);
		double effectiveDmgMult = com.magearena.items.SoupService.adjustFireOrDarkMultiplier(caster, baseDmgMult);
		effectiveDmgMult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, effectiveDmgMult);
		float damage = (float) Math.max(0.0, db.baseDamage * effectiveDmgMult);
		boolean mobGriefing = world.getGameRules().get(GameRules.MOB_GRIEFING);
		int cap = DarkBlastMath.effectiveBlockCap(db.maxBlocksModified, cfg.fx.tempBlockCapPerCast);
		CastBudget budget = budgetOverride != null ? budgetOverride : new CastBudget(cap);
		DamageSource source = SpellDamage.source(world, SpellDamage.MAGIC_DARK, caster);

		Set<UUID> consideredEntities = new HashSet<>();
		Set<BlockPos> checkedBlocks = new HashSet<>();
		int entitiesHit = 0;
		int blocksBroken = 0;
		Vec3 lastHitPos = null;
		Vec3 end = origin.add(dir.scale(maxRange));

		double traveled = 0.0;
		int blockRadius = Math.min(3, Math.max(0, (int) Math.floor(radius * 0.6)));
		boolean stopped = false;

		while (traveled <= maxRange && !stopped) {
			Vec3 sample = origin.add(dir.scale(traveled));
			BlockPos samplePos = BlockPos.containing(sample);
			if (!world.isLoaded(samplePos)) {
				end = sample;
				break;
			}

			// 1. Check blocks in the beam cross-section.
			for (int ox = -blockRadius; ox <= blockRadius && !stopped; ox++) {
				for (int oy = -blockRadius; oy <= blockRadius && !stopped; oy++) {
					for (int oz = -blockRadius; oz <= blockRadius && !stopped; oz++) {
						BlockPos bp = samplePos.offset(ox, oy, oz);
						if (!checkedBlocks.add(bp)) {
							continue;
						}
						if (!world.isLoaded(bp)) {
							end = sample;
							stopped = true;
							break;
						}
						BlockState state = world.getBlockState(bp);
						if (state.isAir() || state.canBeReplaced()) {
							continue;
						}
						if (isHardStopBlock(state)
								|| !DarkBlastMath.isPierceableHardness(state.getDestroySpeed(world, bp), db.maxBreakableHardness)
								|| WormHoleManager.isForbiddenStructure(world, bp)
								|| (caster != null && world.getServer().isUnderSpawnProtection(world, bp, caster))) {
							end = sample;
							stopped = true;
							break;
						}
						if (!mobGriefing) {
							end = sample;
							stopped = true;
							break;
						}
						if (!budget.spend(1)) {
							end = sample;
							stopped = true;
							break;
						}
						// Do not silently destroy active temp-block structures without restoring them properly.
						TempBlocks.restorePositionsNow(world, List.of(bp));
						if (world.destroyBlock(bp, true, caster)) {
							blocksBroken++;
						}
					}
				}
			}

			// 2. Collect piercing living entity hits along this segment (strictly deduplicated by UUID).
			double checkR = radius + 0.5;
			AABB hitBox = AABB.ofSize(sample, checkR * 2.0, checkR * 2.0, checkR * 2.0);
			List<LivingEntity> nearby = world.getEntitiesOfClass(LivingEntity.class, hitBox);
			for (LivingEntity target : nearby) {
				if (!target.isAlive() || target.isRemoved() || target.isSpectator() || target == caster) {
					continue;
				}
				if (!consideredEntities.add(target.getUUID())) {
					continue;
				}
				if (!SpellRules.mayDamage(world, target)) {
					continue;
				}
				Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
				double dist = DarkBlastMath.pointToSegmentDistance(
						center.x, center.y, center.z,
						origin.x, origin.y, origin.z,
						end.x, end.y, end.z);
				if (dist <= radius + Math.max(target.getBbWidth(), target.getBbHeight()) * 0.5) {
					if (target.hurtServer(world, source, damage)) {
						entitiesHit++;
						lastHitPos = center;
					}
				}
			}

			traveled += STEP_BLOCKS;
		}

		// 3. Controlled recoil knockback on the caster.
		if (caster != null) {
			double[] kb = DarkBlastMath.casterKnockback(dir.x, dir.y, dir.z, db.knockbackHorizontal, db.knockbackVertical);
			caster.setDeltaMovement(caster.getDeltaMovement().add(kb[0], kb[1], kb[2]));
			caster.syncVelocity = true;
		}

		// Rock Soup tiers 2/3: violet-enhanced beam visuals (visual-only flag; no damage/range/width change).
		int rockFlags = 0;
		if (caster != null) {
			int rockStacks = com.magearena.items.SoupService.stacks(caster, com.magearena.items.SoupRules.ROCK_SOUP);
			if (rockStacks >= 3) {
				rockFlags = com.magearena.net.FxEventPayload.FLAG_ROCK_TIER3;
			} else if (rockStacks == 2) {
				rockFlags = com.magearena.net.FxEventPayload.FLAG_ROCK_TIER2;
			}
		}
		// Prism Core relic (S12, spec 08): ricochet once to nearest other target (no recursion).
		if (caster != null && lastHitPos != null
				&& com.magearena.relic.RelicService.hasRelic(caster, com.magearena.relic.RelicType.PRISM_CORE)) {
			LivingEntity bounceTarget = com.magearena.relic.RelicService.findRicochetTarget(
					world, caster, lastHitPos, consideredEntities, cfg.relics.prismCoreRicochetRange);
			if (bounceTarget != null && bounceTarget.hurtServer(world, source, damage)) {
				entitiesHit++;
				Vec3 bouncePos = bounceTarget.position().add(0.0, bounceTarget.getBbHeight() * 0.5, 0.0);
				FxSync.sendDarkBlastBeamPulse(world, baseLevel.number(), lastHitPos, bouncePos, true, false, rockFlags);
			}
		}
		FxSync.sendDarkBlastBeamPulse(world, baseLevel.number(), origin, end, true, true, rockFlags);
		synchronized (DarkBlastManager.class) {
			beamFxEventCount++;
			for (int delay : AFTERGLOW_DELAYS) {
				AFTERGLOW.add(new AfterglowBeam(world.dimension(), baseLevel.number(), origin, end, delay, rockFlags));
			}
		}
		return new Result(origin, end, entitiesHit, blocksBroken, stopped);
	}

	/** Hard-coded unbreakable / blast-stopping blocks that Dark Blast must NEVER pierce. */
	public static boolean isHardStopBlock(BlockState state) {
		return state.is(Blocks.OBSIDIAN)
				|| state.is(Blocks.CRYING_OBSIDIAN)
				|| state.is(Blocks.BEDROCK)
				|| state.is(Blocks.REINFORCED_DEEPSLATE)
				|| state.is(Blocks.BARRIER)
				|| state.is(Blocks.END_PORTAL_FRAME)
				|| state.is(Blocks.END_PORTAL)
				|| state.is(Blocks.NETHER_PORTAL)
				|| state.is(Blocks.COMMAND_BLOCK)
				|| state.is(Blocks.CHAIN_COMMAND_BLOCK)
				|| state.is(Blocks.REPEATING_COMMAND_BLOCK);
	}

	/** Diagnostic summary returned by {@link #fireBeam} (used by GameTests). */
	public record Result(Vec3 start, Vec3 end, int entitiesHit, int blocksBroken, boolean stoppedEarly) {
	}
}
