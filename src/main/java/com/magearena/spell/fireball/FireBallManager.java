package com.magearena.spell.fireball;

import com.magearena.MageArena;
import com.magearena.block.ProjectileDynamicLight;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.items.FireBallVisualItems;
import com.magearena.items.SoupRules;
import com.magearena.items.SoupService;
import com.magearena.mixin.DisplayInvoker;
import com.magearena.mixin.ItemDisplayInvoker;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.ThawHook;
import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs all live Fire Ball projectiles and resolves detonation rules (S04, spec 05 / 06 / 07 / 08).
 *
 * <p>Server-authoritative: arcing projectile (I-II) or slow straight crosshair-locked homing projectile (III),
 * orange/red glowing core & ring FX, air-only moving dynamic light, sand/red sand to glass, snow/ice melt,
 * strictly flammable-only ignition, instant TNT ignition, Creeper power escalation (8/10/12 + Arcane Rank
 * capped at 16, charged-Creeper safe), Nether mob immunity with chat feedback, boss 50%, caster self-damage -70%,
 * explosion camera shake to nearby players, mobGriefing off, spawn protection, per-cast block cap, and the
 * {@link ThawHook} for Freeze (S06).
 */
public final class FireBallManager {
	private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
	private static final List<FireBall> ACTIVE = new ArrayList<>();
	private static final int SET_BLOCK_FLAGS = Block.UPDATE_ALL;
	private static final float TNT_EXPLOSION_POWER = 4.0F;

	/** Last measured detonation duration in nanoseconds (for performance reporting / tests). */
	private static volatile long lastDetonationNanos;

	private FireBallManager() {
	}

	static int nextId() {
		return NEXT_ID.getAndIncrement();
	}

	public static synchronized int activeCount() {
		return ACTIVE.size();
	}

	public static synchronized int activeCountFor(UUID caster) {
		int count = 0;
		for (FireBall f : ACTIVE) {
			if (f.caster.equals(caster)) {
				count++;
			}
		}
		return count;
	}

	public static long lastDetonationNanos() {
		return lastDetonationNanos;
	}

	static synchronized boolean spawn(FireBall fireBall) {
		if (ACTIVE.size() >= ConfigManager.get().spells.fireBall.maxActive) {
			return false;
		}
		ACTIVE.add(fireBall);
		MageArenaConfig rootCfg = ConfigManager.get();
		// Rock Soup violet tier is derived from authoritative server-side soup data (visuals only).
		fireBall.rockTier = fireBall.mobCaster ? 0 : rockStacksOf(fireBall);
		spawnDisplays(fireBall, rootCfg);
		FxSync.sendFireBallVisual(fireBall.level, fireBall.id, fireBall.spellLevel, fireBall.rockTier, fireBall.pos, fireBall.velocity, true);
		int lightLevel = rootCfg.fx.projectileLightLevel <= 0 ? 0
				: (fireBall.spellLevel >= 3 ? Math.max(rootCfg.fx.projectileLightLevel, 15) : rootCfg.fx.projectileLightLevel);
		ProjectileDynamicLight.update(fireBall.level, fireBall.id, BlockPos.containing(fireBall.pos), lightLevel);
		return true;
	}

	/** Spawns a real Fire Ball projectile cast directly by a hostile mob (no fake player). */
	public static synchronized boolean spawnForMob(ServerLevel level, LivingEntity mobCaster,
			Vec3 origin, Vec3 direction, int rawSpellLevel) {
		if (level == null || mobCaster == null || direction == null || direction.lengthSqr() < 1e-6) {
			return false;
		}
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.FireBall fb = rootCfg.spells.fireBall;
		int spellLevel = Math.max(1, Math.min(3, rawSpellLevel));
		boolean level3Plus = spellLevel >= 3;
		double speed = level3Plus ? fb.level3SpeedBlocksPerTick : fb.speedBlocksPerTick;
		Vec3 dir = direction.normalize();
		double[] vel = FireBallMath.launchVelocity(dir.x, dir.y, dir.z, speed, level3Plus ? 0.0 : fb.upwardBoost * 0.5);
		int particleCap = Math.max(1, spellLevel >= 3 ? rootCfg.fx.particleBudgetLevel3 : rootCfg.fx.particleBudgetLevel1);
		int blockCap = Math.max(1, rootCfg.fx.tempBlockCapPerCast);
		FireBall projectile = new FireBall(
				nextId(),
				level,
				mobCaster.getUUID(),
				spellLevel,
				origin,
				new Vec3(vel[0], vel[1], vel[2]),
				level3Plus ? Math.max(fb.lifetimeTicks, 140) : fb.lifetimeTicks,
				new CastBudget(particleCap),
				new CastBudget(blockCap),
				level3Plus,
				speed,
				null,
				1.0,
				1.0,
				true);
		return spawn(projectile);
	}

	public static synchronized void clear() {
		clear(null);
	}

	public static synchronized void clear(MinecraftServer server) {
		for (FireBall fb : ACTIVE) {
			discardDisplays(fb);
			FxSync.sendFireBallVisual(fb.level, fb.id, fb.spellLevel, fb.rockTier, fb.pos, Vec3.ZERO, false);
			ProjectileDynamicLight.remove(server != null ? server : fb.level.getServer(), fb.id);
		}
		ACTIVE.clear();
		ProjectileDynamicLight.clearAll(server);
	}

	public static synchronized void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		List<FireBall> remaining = new ArrayList<>(ACTIVE.size());
		for (FireBall fb : ACTIVE) {
			if (step(server, fb)) {
				remaining.add(fb);
			}
		}
		ACTIVE.clear();
		ACTIVE.addAll(remaining);
	}

	private static boolean step(MinecraftServer server, FireBall fb) {
		fb.ticksLeft--;
		fb.age++;
		if (fb.ticksLeft <= 0) {
			endProjectile(server, fb);
			return false;
		}
		ServerLevel level = fb.level;
		BlockPos currentBlock = BlockPos.containing(fb.pos);
		if (!level.isLoaded(currentBlock)) {
			endProjectile(server, fb);
			return false;
		}
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.FireBall cfg = rootCfg.spells.fireBall;

		if (fb.straight) {
			// Level III: gravity-free straight flight with gentle crosshair lock-on homing.
			if (fb.lockedTarget != null) {
				Entity targetEntity = level.getEntity(fb.lockedTarget);
				if (targetEntity instanceof LivingEntity living && living.isAlive() && !living.isSpectator()) {
					Vec3 targetCenter = living.position().add(0.0, living.getBbHeight() * 0.5, 0.0);
					Vec3 toTarget = targetCenter.subtract(fb.pos);
					double[] steered = FireBallMath.steerDirection(
							fb.velocity.x, fb.velocity.y, fb.velocity.z,
							toTarget.x, toTarget.y, toTarget.z,
							cfg.level3TurnRateDegrees, fb.speed);
					fb.velocity = new Vec3(steered[0], steered[1], steered[2]);
				} else {
					fb.lockedTarget = null;
				}
			}
		} else {
			double[] nextVel = FireBallMath.stepVelocity(fb.velocity.x, fb.velocity.y, fb.velocity.z, cfg.gravityPerTick);
			fb.velocity = new Vec3(nextVel[0], nextVel[1], nextVel[2]);
		}
		Vec3 nextPos = fb.pos.add(fb.velocity);
		ServerPlayer caster = fb.mobCaster ? null : server.getPlayerList().getPlayer(fb.caster);
		Entity attacker = fb.mobCaster ? level.getEntity(fb.caster) : caster;

		// Entity hit check along the step segment.
		AABB sweep = new AABB(fb.pos, nextPos).inflate(cfg.hitMargin);
		LivingEntity hitEntity = null;
		double bestDistSq = Double.MAX_VALUE;
		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
			if (!candidate.isAlive() || candidate.isSpectator()) {
				continue;
			}
			if (fb.caster != null && candidate.getUUID().equals(fb.caster) && fb.age <= 3) {
				continue;
			}
			double d = candidate.position().distanceToSqr(fb.pos);
			if (d < bestDistSq) {
				bestDistSq = d;
				hitEntity = candidate;
			}
		}
		if (hitEntity != null) {
			endProjectile(server, fb);
			detonateInternal(level, caster, attacker, fb.mobCaster, nextPos, fb.spellLevel, hitEntity,
					fb.blockBudget, fb.areaMultiplier, fb.rockTier, fb.powerMultiplier);
			return false;
		}

		// Block collision check.
		BlockPos nextBlock = BlockPos.containing(nextPos);
		if (!level.isLoaded(nextBlock)) {
			endProjectile(server, fb);
			return false;
		}
		if (!level.getBlockState(nextBlock).getCollisionShape(level, nextBlock).isEmpty()) {
			endProjectile(server, fb);
			detonateInternal(level, caster, attacker, fb.mobCaster, fb.pos, fb.spellLevel, null,
					fb.blockBudget, fb.areaMultiplier, fb.rockTier, fb.powerMultiplier);
			return false;
		}

		fb.pos = nextPos;
		updateDisplays(fb, rootCfg);
		int lightLevel = rootCfg.fx.projectileLightLevel <= 0 ? 0
				: (fb.spellLevel >= 3 ? Math.max(rootCfg.fx.projectileLightLevel, 15) : rootCfg.fx.projectileLightLevel);
		ProjectileDynamicLight.update(level, fb.id, nextBlock, lightLevel);
		FxSync.sendFireBallVisual(level, fb.id, fb.spellLevel, fb.rockTier, fb.pos, fb.velocity, true);
		if (fb.particleBudget.spend(1)) {
			Vec3 dir = fb.velocity.lengthSqr() > 1e-6 ? fb.velocity.normalize() : new Vec3(0, 0, 1);
			FxSync.sendTrail(level, FireBallSpell.ID, fb.spellLevel, fb.pos, dir, fb.spellLevel >= 2, fb.age % 8 == 0);
		}
		return true;
	}

	private static void endProjectile(MinecraftServer server, FireBall fb) {
		discardDisplays(fb);
		ProjectileDynamicLight.remove(server, fb.id);
		FxSync.sendFireBallVisual(fb.level, fb.id, fb.spellLevel, fb.rockTier, fb.pos, Vec3.ZERO, false);
	}

	/** Authoritative Rock Soup stacks for the Fire Ball's caster (0 when unknown/offline). */
	private static int rockStacksOf(FireBall fb) {
		try {
			if (fb.level == null || fb.level.getServer() == null || fb.caster == null) {
				return 0;
			}
			ServerPlayer caster = fb.level.getServer().getPlayerList().getPlayer(fb.caster);
			return caster != null ? SoupService.stacks(caster, SoupRules.ROCK_SOUP) : 0;
		} catch (RuntimeException ignored) {
			return 0;
		}
	}

	private static void spawnDisplays(FireBall fb, MageArenaConfig rootCfg) {
		try {
			float scaleMul = (float) Math.max(0.2, Math.min(4.0, rootCfg.fx.fireballScale));
			float coreScale = coreScaleForLevel(fb.spellLevel, rootCfg.fx.fireballLevel3CoreScale) * scaleMul;
			// Rock Soup visuals only: tier 3 = fully violet ball, tier 2 = violet ring (scales unchanged).
			Item coreItem = fb.rockTier >= 3 ? FireBallVisualItems.ORB_VIOLET : FireBallVisualItems.ORB;
			fb.coreDisplay = createDisplay(fb.level, coreItem, fb.pos, coreScale, new Quaternionf());
			if (fb.spellLevel >= 3) {
				float ringScale = com.magearena.spell.SpellBalance.fireBallRingScale(scaleMul);
				Item ringItem = fb.rockTier >= 2 ? FireBallVisualItems.RING_VIOLET : FireBallVisualItems.RING;
				fb.ringDisplay = createDisplay(fb.level, ringItem, fb.pos, ringScale,
						new Quaternionf().rotationXYZ(0.35F, 0.0F, 0.25F));
			}
		} catch (RuntimeException ex) {
			MageArena.LOGGER.debug("Skipping 3D ItemDisplay for Fire Ball {}: {}", fb.id, ex.getMessage());
			discardDisplays(fb);
		}
	}

	private static Display.ItemDisplay createDisplay(ServerLevel level, Item item, Vec3 pos,
			float scale, Quaternionf rot) {
		Display.ItemDisplay display = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		display.setPos(pos.x, pos.y, pos.z);
		display.setNoGravity(true);
		display.addTag("mage_arena_fb_visual");
		ItemDisplayInvoker itemInv = (ItemDisplayInvoker) (Object) display;
		itemInv.magearena$setItemStack(new ItemStack(item));
		itemInv.magearena$setItemTransform(ItemDisplayContext.FIXED);
		DisplayInvoker dispInv = (DisplayInvoker) (Object) display;
		dispInv.magearena$setBillboardConstraints(Display.BillboardConstraints.FIXED);
		dispInv.magearena$setBrightnessOverride(Brightness.FULL_BRIGHT);
		dispInv.magearena$setPosRotInterpolationDuration(1);
		dispInv.magearena$setTransformationInterpolationDuration(1);
		dispInv.magearena$setTransformationInterpolationDelay(0);
		dispInv.magearena$setTransformation(new Transformation(
				new Vector3f(0.0F, 0.0F, 0.0F), rot, new Vector3f(scale, scale, scale), new Quaternionf()));
		level.addFreshEntity(display);
		return display;
	}

	private static void updateDisplays(FireBall fb, MageArenaConfig rootCfg) {
		float scaleMul = (float) Math.max(0.2, Math.min(4.0, rootCfg.fx.fireballScale));
		float t = fb.age;
		if (fb.coreDisplay != null && !fb.coreDisplay.isRemoved()) {
			fb.coreDisplay.setPos(fb.pos.x, fb.pos.y, fb.pos.z);
			float pulse = (fb.spellLevel >= 3) ? (1.0F + 0.08F * (float) Math.sin(t * 0.55F)) : 1.0F;
			float s = coreScaleForLevel(fb.spellLevel, rootCfg.fx.fireballLevel3CoreScale) * scaleMul * pulse;
			float spinSpeed = (fb.spellLevel >= 3) ? 0.24F : 0.34F;
			Quaternionf rot = new Quaternionf().rotationXYZ(t * spinSpeed * 0.9F, t * spinSpeed * 1.25F, t * spinSpeed * 0.65F);
			DisplayInvoker dispInv = (DisplayInvoker) (Object) fb.coreDisplay;
			dispInv.magearena$setTransformationInterpolationDelay(0);
			dispInv.magearena$setTransformation(new Transformation(
					new Vector3f(0.0F, 0.0F, 0.0F), rot, new Vector3f(s, s, s), new Quaternionf()));
		}
		if (fb.ringDisplay != null && !fb.ringDisplay.isRemoved()) {
			fb.ringDisplay.setPos(fb.pos.x, fb.pos.y, fb.pos.z);
			float s = com.magearena.spell.SpellBalance.fireBallRingScale(scaleMul) * (1.0F + 0.05F * (float) Math.cos(t * 0.4F));
			Quaternionf ringRot = new Quaternionf().rotationXYZ(0.35F + 0.22F * (float) Math.sin(t * 0.14F),
					-t * 0.32F, 0.25F + 0.22F * (float) Math.cos(t * 0.14F));
			DisplayInvoker dispInv = (DisplayInvoker) (Object) fb.ringDisplay;
			dispInv.magearena$setTransformationInterpolationDelay(0);
			dispInv.magearena$setTransformation(new Transformation(
					new Vector3f(0.0F, 0.0F, 0.0F), ringRot, new Vector3f(s, s, s), new Quaternionf()));
		}
	}

	private static void discardDisplays(FireBall fb) {
		if (fb.coreDisplay != null) {
			if (!fb.coreDisplay.isRemoved()) {
				fb.coreDisplay.discard();
			}
			fb.coreDisplay = null;
		}
		if (fb.ringDisplay != null) {
			if (!fb.ringDisplay.isRemoved()) {
				fb.ringDisplay.discard();
			}
			fb.ringDisplay = null;
		}
	}

	private static float coreScaleForLevel(int spellLevel, double level3CoreScale) {
		return com.magearena.spell.SpellBalance.fireBallCoreScale(spellLevel, level3CoreScale);
	}

	/**
	 * Resolves a Fire Ball impact at {@code pos}. Exposed publicly so GameTests can verify every
	 * interaction rule deterministically without waiting on flight timing.
	 */
	public static void detonate(ServerLevel level, ServerPlayer caster, Vec3 pos, int rawSpellLevel,
			LivingEntity directHit, CastBudget blockBudgetOverride) {
		detonate(level, caster, pos, rawSpellLevel, directHit, blockBudgetOverride, 1.0);
	}

	/**
	 * Resolves a Fire Ball impact at {@code pos} honoring extended fusion levels I–VI and orbit {@code areaMultiplier}.
	 */
	public static void detonate(ServerLevel level, ServerPlayer caster, Vec3 pos, int rawSpellLevel,
			LivingEntity directHit, CastBudget blockBudgetOverride, double areaMultiplier) {
		detonate(level, caster, pos, rawSpellLevel, directHit, blockBudgetOverride, areaMultiplier, 1, 1.0);
	}

	/** Public overload allowing tests to verify Ghast Heart half-power Fire Ball detonations deterministically. */
	public static void detonateWithPower(ServerLevel level, ServerPlayer caster, Vec3 pos, int rawSpellLevel,
			LivingEntity directHit, CastBudget blockBudgetOverride, double powerMultiplier) {
		detonate(level, caster, pos, rawSpellLevel, directHit, blockBudgetOverride, 1.0, 1, powerMultiplier);
	}

	private static void detonate(ServerLevel level, ServerPlayer caster, Vec3 pos, int rawSpellLevel,
			LivingEntity directHit, CastBudget blockBudgetOverride, double areaMultiplier, int rockTier,
			double powerMultiplier) {
		detonateInternal(level, caster, caster, false, pos, rawSpellLevel, directHit, blockBudgetOverride,
				areaMultiplier, rockTier, powerMultiplier);
	}

	/** Public overload for mob-cast Fire Ball detonations (used by mobs and deterministic GameTests). */
	public static void detonateForMob(ServerLevel level, LivingEntity mobCaster, Vec3 pos, int rawSpellLevel,
			LivingEntity directHit, CastBudget blockBudgetOverride) {
		detonateInternal(level, null, mobCaster, true, pos, rawSpellLevel, directHit, blockBudgetOverride,
				1.0, 0, 1.0);
	}

	private static void detonateInternal(ServerLevel level, ServerPlayer caster, Entity attacker, boolean ignorePvp,
			Vec3 pos, int rawSpellLevel, LivingEntity directHit, CastBudget blockBudgetOverride,
			double areaMultiplier, int rockTier, double powerMultiplier) {
		long startNanos = System.nanoTime();
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.FireBall fb = rootCfg.spells.fireBall;
		double safePower = Double.isFinite(powerMultiplier) ? Math.max(0.1, Math.min(1.0, powerMultiplier)) : 1.0;
		int spellLevel = Math.max(1, Math.min(com.magearena.spell.fusion.FusionMath.MAX_EFFECTIVE_LEVEL, rawSpellLevel));
		double safeOrbitArea = com.magearena.spell.fusion.FusionMath.safeOrbitAreaMultiplier(areaMultiplier);
		double baseRadius = FireBallMath.glassRadius(spellLevel, fb.glassRadiusLevel1, fb.glassRadiusLevel2, fb.glassRadiusLevel3);
		double radius = com.magearena.spell.fusion.FusionMath.scaledArea(
				baseRadius, fb.glassRadiusLevel1, spellLevel, safeOrbitArea, rootCfg.fusion, rootCfg.spells.levels);
		radius = Math.min(10.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster, radius)
				* (safePower < 1.0 ? Math.sqrt(safePower) : 1.0));
		double dmgMult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(FireBallSpell.ID, spellLevel, rootCfg);
		dmgMult = com.magearena.items.SoupService.adjustFireOrDarkMultiplier(caster, dmgMult);
		dmgMult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, dmgMult);
		dmgMult = com.magearena.relic.RelicService.adjustFireBallDamageMultiplier(caster, dmgMult);
		double fullDamage = FireBallMath.directDamage(fb.directDamage, dmgMult, rootCfg.combat.damageMultiplierCap) * safePower;
		int burnTicks = Math.max(0, fb.burnSeconds) * 20;
		boolean mobGriefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
		CastBudget blockBudget = blockBudgetOverride != null
				? blockBudgetOverride
				: new CastBudget(rootCfg.fx.tempBlockCapPerCast);

		BlockPos centerBlock = BlockPos.containing(pos);

		// Hook for Freeze (S06): notify thaw listeners on every Fire Ball impact.
		ThawHook.trigger(level, attacker, centerBlock, radius);

		boolean explosionShakeSent = false;

		// 1. Block effects (only when mobGriefing is enabled).
		if (mobGriefing) {
			if (spellLevel >= 3 && fb.level3BreakBlocks && fb.level3CraterRadius > 0.0) {
				if (applyLevel3TntCrater(level, caster, centerBlock, fb.level3CraterRadius,
						fb.level3DropBlocks, blockBudget, rootCfg.fx.explosionShakeMaxDistance)) {
					explosionShakeSent = true;
				}
			}
			if (applyBlockEffects(level, caster, centerBlock, radius, blockBudget, rootCfg.fx.explosionShakeMaxDistance)) {
				explosionShakeSent = true;
			}
		}

		// 2. Entity effects: direct + splash damage, burn, Nether immunity, boss 50%, self -70%, Creeper escalation.
		DamageSource source = SpellDamage.source(level, SpellDamage.MAGIC_FIRE, attacker);
		AABB blastBox = AABB.ofSize(pos, radius * 2.0 + 1.0, radius * 2.0 + 1.0, radius * 2.0 + 1.0);
		List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, blastBox);
		if (directHit != null && directHit.isAlive() && !nearby.contains(directHit)) {
			nearby = new ArrayList<>(nearby);
			nearby.add(directHit);
		}
		int arcaneRank = caster != null ? com.magearena.armor.ArcaneRankService.rank(caster) : 0;
		List<Creeper> creepersToExplode = new ArrayList<>();

		for (LivingEntity target : nearby) {
			if (!target.isAlive() || target.isSpectator()) {
				continue;
			}
			boolean isDirect = directHit != null && target.getUUID().equals(directHit.getUUID());
			double dist = Math.sqrt(target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).distanceToSqr(pos));
			if (!isDirect && dist > radius + 0.5) {
				continue;
			}
			if (target instanceof Creeper creeper) {
				creepersToExplode.add(creeper);
				continue;
			}
			boolean isSelf = attacker != null && target.getUUID().equals(attacker.getUUID());
			if (!isSelf && !ignorePvp && !SpellRules.mayDamage(level, target)) {
				continue;
			}
			if (SpellRules.isNetherMob(target)) {
				if (caster != null) {
					LocalizedMessages.sendThrottled(caster, "fire_ball:immune",
							"mage_arena.spell.fire_ball.immune", target.getDisplayName());
				}
				continue;
			}
			double damage = isDirect
					? fullDamage
					: FireBallMath.splashDamage(fullDamage, dist, radius + 0.5, fb.splashDamageMultiplier);
			if (SpellRules.isBoss(target)) {
				damage = FireBallMath.bossDamage(damage, fb.bossDamageMultiplier);
			}
			if (isSelf) {
				damage = FireBallMath.casterSelfDamage(damage, fb.selfDamageReduction);
			}
			if (damage > 0.0) {
				target.hurtServer(level, source, (float) damage);
			}
			if (burnTicks > 0 && !isSelf) {
				target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), burnTicks));
			}
		}

		// 3. Creeper explosions (outside entity iteration to avoid concurrent modification).
		for (Creeper creeper : creepersToExplode) {
			if (!creeper.isAlive()) {
				continue;
			}
			double power = Math.min(rootCfg.combat.explosionPowerCap,
					computeCreeperExplosionPower(spellLevel, arcaneRank, creeper.isPowered(), rootCfg) * safePower);
			Vec3 cp = creeper.position().add(0.0, creeper.getBbHeight() * 0.5, 0.0);
			creeper.discard();
			if (caster != null) {
				PlayerMageData data = caster.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
				caster.setAttached(MageAttachments.PLAYER_DATA, data.incrementCounter(PlayerMageData.COUNTER_FIRST_BOOM));
				com.magearena.core.MageArenaTriggers.counterChanged(caster, PlayerMageData.COUNTER_FIRST_BOOM);
			}
			Level.ExplosionInteraction interaction = mobGriefing
					? Level.ExplosionInteraction.TNT
					: Level.ExplosionInteraction.NONE;
			level.explode(attacker, source, null, cp.x, cp.y, cp.z, (float) power, false, interaction);
			FxSync.sendExplosionShake(level, cp, (float) power, rootCfg.fx.explosionShakeMaxDistance);
			explosionShakeSent = true;
		}

		// 4. Broadcast TNT-grade camera shake for Level III meteor impact (deduped against Creeper/TNT shake).
		if (spellLevel >= 3 && !explosionShakeSent) {
			FxSync.sendExplosionShake(level, pos, 6.5F, rootCfg.fx.explosionShakeMaxDistance);
			explosionShakeSent = true;
		}
		// 5. Broadcast S03c orange/red impact VFX + deep whoosh/crackle sound + shake (skipped if an explosion already shook).
		FxSync.sendFireBallImpact(level, FireBallSpell.ID, spellLevel, pos, spellLevel >= 2 && !explosionShakeSent,
				com.magearena.net.FxEventPayload.rockTierFlags(rockTier));
		long elapsed = System.nanoTime() - startNanos;
		lastDetonationNanos = elapsed;
		MageArena.LOGGER.debug("Fire Ball L{} detonation took {} us (radius={}, mobGriefing={})",
				spellLevel, elapsed / 1000L, radius, mobGriefing);
	}

	/** Computes the exact Creeper explosion power honoring spec 07, spec 08 rank hook, charged cap, and hard cap 16. */
	public static double computeCreeperExplosionPower(int spellLevel, int arcaneRank, boolean charged, MageArenaConfig rootCfg) {
		MageArenaConfig.FireBall fb = rootCfg.spells.fireBall;
		double cap = rootCfg.combat.explosionPowerCap;
		double basePower = com.magearena.spell.fusion.FusionMath.explosionPower(spellLevel, fb, rootCfg.fusion, cap);
		double power = FireBallMath.creeperPower(
				spellLevel,
				arcaneRank,
				spellLevel == 1 ? basePower : fb.creeperPowerLevel1,
				spellLevel == 2 ? basePower : fb.creeperPowerLevel2,
				spellLevel >= 3 ? basePower : fb.creeperPowerLevel3,
				fb.creeperPowerPerArcaneRank,
				fb.creeperMaxArcaneRankBonus,
				cap);
		if (charged) {
			power = FireBallMath.chargedCreeperPower(power, fb.chargedCreeperBonus, cap);
		}
		return power;
	}

	private static boolean applyBlockEffects(ServerLevel level, ServerPlayer caster, BlockPos center,
			double radius, CastBudget budget, double shakeMaxDistance) {
		int r = (int) Math.ceil(radius);
		double rSq = radius * radius;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();
		boolean tntIgnited = false;

		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dy * dy + dz * dz > rSq) {
						continue;
					}
					cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (!level.isLoaded(cursor)) {
						continue;
					}
					if (caster != null && level.getServer().isUnderSpawnProtection(level, cursor, caster)) {
						continue;
					}
					BlockState state = level.getBlockState(cursor);
					if (state.isAir()) {
						continue;
					}
					String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
					above.set(cursor.getX(), cursor.getY() + 1, cursor.getZ());
					boolean airAbove = level.isLoaded(above) && level.getBlockState(above).isAir();
					boolean flammable = state.ignitedByLava() && !FireBallMath.isNonFlammableOrdinaryBlock(path);
					FireBallMath.BlockAction action = FireBallMath.classifyBlock(path, flammable, airAbove);
					if (action == FireBallMath.BlockAction.NONE) {
						continue;
					}
					if (!budget.spend(1)) {
						return tntIgnited;
					}
					switch (action) {
						case TO_GLASS -> level.setBlock(cursor, Blocks.GLASS.defaultBlockState(), SET_BLOCK_FLAGS);
						case MELT_AIR -> level.setBlock(cursor, Blocks.AIR.defaultBlockState(), SET_BLOCK_FLAGS);
						case MELT_WATER -> level.setBlock(cursor, Blocks.WATER.defaultBlockState(), SET_BLOCK_FLAGS);
						case IGNITE_TNT -> {
							igniteTntInstant(level, caster, cursor, shakeMaxDistance);
							tntIgnited = true;
						}
						case IGNITE_FLAMMABLE -> {
							BlockState fireState = Blocks.FIRE.defaultBlockState();
							if (fireState.canSurvive(level, above)
									&& (caster == null || !level.getServer().isUnderSpawnProtection(level, above, caster))) {
								level.setBlock(above, fireState, SET_BLOCK_FLAGS);
							}
						}
						case NONE -> {
						}
					}
				}
			}
		}
		return tntIgnited;
	}

	private static boolean applyLevel3TntCrater(ServerLevel level, ServerPlayer caster, BlockPos center,
			double craterRadius, boolean dropBlocks, CastBudget budget, double shakeMaxDistance) {
		int r = (int) Math.ceil(craterRadius);
		double rSq = craterRadius * craterRadius;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		boolean tntIgnited = false;

		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dy * dy + dz * dz > rSq) {
						continue;
					}
					cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (!level.isLoaded(cursor)) {
						continue;
					}
					if (caster != null && level.getServer().isUnderSpawnProtection(level, cursor, caster)) {
						continue;
					}
					BlockState state = level.getBlockState(cursor);
					if (state.isAir() || !state.getFluidState().isEmpty()) {
						continue;
					}
					String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
					if ("tnt".equals(path)) {
						if (!budget.spend(1)) {
							return tntIgnited;
						}
						igniteTntInstant(level, caster, cursor, shakeMaxDistance);
						tntIgnited = true;
						continue;
					}
					float destroySpeed = state.getDestroySpeed(level, cursor);
					if (!FireBallMath.shouldBreakInLevel3Crater(path, destroySpeed, dx, dy, dz, craterRadius)) {
						continue;
					}
					if (!budget.spend(1)) {
						return tntIgnited;
					}
					level.destroyBlock(cursor, dropBlocks, caster);
				}
			}
		}
		return tntIgnited;
	}

	private static void igniteTntInstant(ServerLevel level, ServerPlayer caster, BlockPos pos, double shakeMaxDistance) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), SET_BLOCK_FLAGS);
		PrimedTnt tnt = new PrimedTnt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, caster);
		tnt.setFuse(0);
		level.addFreshEntity(tnt);
		FxSync.sendExplosionShake(level, Vec3.atCenterOf(pos), TNT_EXPLOSION_POWER, shakeMaxDistance);
	}
}
