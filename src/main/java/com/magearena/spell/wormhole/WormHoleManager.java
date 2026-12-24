package com.magearena.spell.wormhole;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.mixin.DisplayInvoker;
import com.magearena.mixin.ItemDisplayInvoker;
import com.magearena.net.FxSync;
import com.magearena.spell.CastService;
import com.magearena.spell.CooldownMath;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.freeze.FreezeMath;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonState;
import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Brightness;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative runtime for Worm Hole (S06, spec 05 / 06).
 *
 * <ul>
 *   <li>Two-word voice cast ("worm" then "hole" within 5 s via {@code VoiceRouter}).</li>
 *   <li>Portal pair with {@code Display.ItemDisplay} visuals and periodic swirl FX.</li>
 *   <li>Players and non-boss mobs pass at Level I+; projectiles pass at Level II+.</li>
 *   <li>Bosses (#mage_arena:bosses) are blocked with a chat message.</li>
 *   <li>Forbidden inside Flag Dungeons and Obsidian Fortress (data tag + runtime dungeon bounds + hook).</li>
 *   <li>Level III grants Speed to allied players exiting the portal.</li>
 *   <li>Cooldown (15 s base) starts AFTER expiry or Freeze closure.</li>
 * </ul>
 */
public final class WormHoleManager {
	public static final TagKey<Structure> NO_WORM_HOLE = TagKey.create(
			Registries.STRUCTURE, Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "no_worm_hole"));

	@FunctionalInterface
	public interface StructureBanPredicate {
		boolean isForbidden(ServerLevel level, BlockPos pos);
	}

	private static final class PortalPair {
		final UUID casterId;
		final ResourceKey<Level> dimension;
		final Vec3 entrance;
		final Vec3 exit;
		final int spellLevel;
		final long expiresGameTime;
		final long cooldownTicks;
		final Map<UUID, Long> entityCooldownUntil = new HashMap<>();
		Display.ItemDisplay entranceDisplay;
		Display.ItemDisplay exitDisplay;
		int age;

		PortalPair(UUID casterId, ResourceKey<Level> dimension, Vec3 entrance, Vec3 exit,
				int spellLevel, long expiresGameTime, long cooldownTicks) {
			this.casterId = casterId;
			this.dimension = dimension;
			this.entrance = entrance;
			this.exit = exit;
			this.spellLevel = spellLevel;
			this.expiresGameTime = expiresGameTime;
			this.cooldownTicks = cooldownTicks;
		}
	}

	private static final Map<UUID, PortalPair> ACTIVE = new HashMap<>();
	private static final Map<UUID, Vec3> PENDING_ENTRANCES = new HashMap<>();
	private static volatile StructureBanPredicate extraBanHook;

	private WormHoleManager() {
	}

	/** Optional hook for future sessions (e.g. Obsidian Fortress) or GameTests to mark a position forbidden. */
	public static void setExtraBanHook(StructureBanPredicate hook) {
		extraBanHook = hook;
	}

	public static synchronized boolean hasActivePortal(UUID casterId) {
		return casterId != null && ACTIVE.containsKey(casterId);
	}

	public static synchronized int activeCount() {
		return ACTIVE.size();
	}

	/** Checks whether a Worm Hole portal is forbidden at {@code pos} (dungeons, Obsidian Fortress, data tag). */
	public static boolean isForbiddenStructure(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		StructureBanPredicate hook = extraBanHook;
		if (hook != null && hook.isForbidden(level, pos)) {
			return true;
		}
		String dimId = level.dimension().identifier().toString();
		MageArenaWorldData data = MageArenaWorldData.get(level.getServer());
		for (DungeonState dungeon : data.dungeons()) {
			if (!dungeon.dimensionId().equals(dimId)) {
				continue;
			}
			int r = Math.max(8, dungeon.detectRadius());
			BlockPos o = dungeon.origin();
			int dx = pos.getX() - o.getX();
			int dy = pos.getY() - o.getY();
			int dz = pos.getZ() - o.getZ();
			if (Math.abs(dy) <= r && (long) dx * dx + (long) dz * dz <= (long) r * r) {
				return true;
			}
		}
		try {
			StructureStart start = level.structureManager().getStructureWithPieceAt(pos, NO_WORM_HOLE);
			return start != null && start != StructureStart.INVALID_START && !start.getPieces().isEmpty();
		} catch (RuntimeException ignored) {
			return false;
		}
	}

	/** Records an explicit entrance step (helper for two-step flows and tests). */
	public static synchronized void openEntrance(UUID casterId, Vec3 entrance) {
		PENDING_ENTRANCES.put(casterId, entrance);
	}

	/** Completes a two-step portal cast using the previously saved entrance if present. */
	public static boolean openExit(ServerLevel level, ServerPlayer caster, Vec3 exit, int rawLevel) {
		Vec3 entrance;
		synchronized (WormHoleManager.class) {
			entrance = PENDING_ENTRANCES.remove(caster.getUUID());
		}
		if (entrance == null) {
			entrance = caster.position().add(0.0, 1.0, 0.0);
		}
		return openPair(level, caster, entrance, exit, rawLevel);
	}

	/** Casts a Worm Hole pair from {@code caster}: entrance ahead of caster, exit along aim ray up to level range. */
	public static boolean castFromPlayer(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig.WormHole cfg = ConfigManager.get().spells.wormHole;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double range = WormHoleMath.range(level.number(), cfg.rangeLevel1, cfg.rangeLevel2, cfg.rangeLevel3);

		Vec3 entrance = eye.add(look.scale(2.2));
		Vec3 target = eye.add(look.scale(range));
		BlockHitResult hit = world.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, caster));
		Vec3 exit = hit.getType() != HitResult.Type.MISS
				? hit.getLocation().subtract(look.scale(1.2))
				: eye.add(look.scale(Math.min(range, 24.0)));

		return openPair(world, caster, entrance, exit, level.number());
	}

	/** Opens a linked portal pair deterministically (public for GameTests). */
	public static boolean openPair(ServerLevel level, ServerPlayer caster, Vec3 rawEntrance, Vec3 rawExit, int rawLevel) {
		if (level == null || caster == null) {
			return false;
		}
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.WormHole wCfg = rootCfg.spells.wormHole;
		int spellLevel = WormHoleMath.clampLevel(rawLevel);
		double maxRange = WormHoleMath.range(spellLevel, wCfg.rangeLevel1, wCfg.rangeLevel2, wCfg.rangeLevel3);
		double[] clamped = WormHoleMath.clampToRange(
				rawEntrance.x, rawEntrance.y, rawEntrance.z,
				rawExit.x, rawExit.y, rawExit.z, maxRange);
		Vec3 exit = new Vec3(clamped[0], clamped[1], clamped[2]);

		if (isForbiddenStructure(level, BlockPos.containing(rawEntrance))
				|| isForbiddenStructure(level, BlockPos.containing(exit))) {
			LocalizedMessages.sendThrottled(caster, "worm_hole:forbidden",
					"mage_arena.spell.worm_hole.forbidden");
			return false;
		}

		// Close any existing pair belonging to this caster before replacing.
		closeForCaster(level.getServer(), caster.getUUID(), false);

		double durationSec = WormHoleMath.durationSeconds(spellLevel, wCfg.durationLevel1, wCfg.durationLevel2, wCfg.durationLevel3);
		int durationTicks = WormHoleMath.secondsToTicks(durationSec);
		LevelMultipliers mult = LevelMultipliers.forLevel(SpellLevel.ofNumber(spellLevel), rootCfg.spells.levels);
		long cooldownTicks = CooldownMath.cooldownTicks(wCfg.cooldownSeconds, mult.cooldown(), rootCfg.combat.cooldownMultiplierFloor);

		PortalPair pair = new PortalPair(
				caster.getUUID(),
				level.dimension(),
				rawEntrance,
				exit,
				spellLevel,
				level.getGameTime() + Math.max(1, durationTicks),
				cooldownTicks);

		pair.entranceDisplay = spawnPortalDisplay(level, rawEntrance, Items.ENDER_PEARL, 1.35F);
		pair.exitDisplay = spawnPortalDisplay(level, exit, Items.ENDER_EYE, 1.35F);

		synchronized (WormHoleManager.class) {
			ACTIVE.put(caster.getUUID(), pair);
		}
		FxSync.sendPortalSwirl(level, spellLevel, rawEntrance);
		FxSync.sendPortalSwirl(level, spellLevel, exit);
		return true;
	}

	/** Closes any portal near {@code center} within {@code radius} (called by Freeze). Returns number closed. */
	public static int freezeCloseNear(ServerLevel level, Vec3 center, double radius) {
		double rSq = Math.max(0.5, radius) * Math.max(0.5, radius);
		List<UUID> toClose = new ArrayList<>();
		synchronized (WormHoleManager.class) {
			for (PortalPair pair : ACTIVE.values()) {
				if (!pair.dimension.equals(level.dimension())) {
					continue;
				}
				if (pair.entrance.distanceToSqr(center) <= rSq || pair.exit.distanceToSqr(center) <= rSq) {
					toClose.add(pair.casterId);
				}
			}
		}
		for (UUID id : toClose) {
			closeForCaster(level.getServer(), id, true);
		}
		return toClose.size();
	}

	/** Closes any portal intersected by a Freeze ray segment {@code [start, end]}. */
	public static int freezeCloseAlongRay(ServerLevel level, Vec3 start, Vec3 end, double radius) {
		double rSq = Math.max(0.5, radius) * Math.max(0.5, radius);
		List<UUID> toClose = new ArrayList<>();
		synchronized (WormHoleManager.class) {
			for (PortalPair pair : ACTIVE.values()) {
				if (!pair.dimension.equals(level.dimension())) {
					continue;
				}
				double d1 = FreezeMath.distanceSqPointToSegment(
						pair.entrance.x, pair.entrance.y, pair.entrance.z,
						start.x, start.y, start.z, end.x, end.y, end.z);
				double d2 = FreezeMath.distanceSqPointToSegment(
						pair.exit.x, pair.exit.y, pair.exit.z,
						start.x, start.y, start.z, end.x, end.y, end.z);
				if (d1 <= rSq || d2 <= rSq) {
					toClose.add(pair.casterId);
				}
			}
		}
		for (UUID id : toClose) {
			closeForCaster(level.getServer(), id, true);
		}
		return toClose.size();
	}

	/** Closes a caster's active portal immediately and starts the post-expiry cooldown. */
	public static void closeForCaster(MinecraftServer server, UUID casterId, boolean closedByFreeze) {
		PortalPair removed;
		synchronized (WormHoleManager.class) {
			removed = ACTIVE.remove(casterId);
		}
		if (removed == null) {
			return;
		}
		discardDisplays(removed);
		if (server != null) {
			CastService.startCooldown(removed.casterId, WormHoleSpell.ID, server.getTickCount(), removed.cooldownTicks);
			ServerLevel level = server.getLevel(removed.dimension);
			if (level != null) {
				FxSync.sendPortalClose(level, removed.spellLevel, removed.entrance);
				FxSync.sendPortalClose(level, removed.spellLevel, removed.exit);
			}
			if (closedByFreeze) {
				ServerPlayer owner = server.getPlayerList().getPlayer(removed.casterId);
				if (owner != null) {
					LocalizedMessages.sendThrottled(owner, "worm_hole:closed",
							"mage_arena.spell.worm_hole.closed_by_freeze");
				}
			}
		}
	}

	/** Ticks all live portal pairs: swirl FX, expiry + cooldown start, and entity/projectile transport. */
	public static void tick(MinecraftServer server) {
		List<PortalPair> snapshot;
		synchronized (WormHoleManager.class) {
			if (ACTIVE.isEmpty()) {
				return;
			}
			snapshot = new ArrayList<>(ACTIVE.values());
		}

		MageArenaConfig.WormHole cfg = ConfigManager.get().spells.wormHole;
		for (PortalPair pair : snapshot) {
			ServerLevel level = server.getLevel(pair.dimension);
			if (level == null || level.getGameTime() >= pair.expiresGameTime) {
				closeForCaster(server, pair.casterId, false);
				continue;
			}
			pair.age++;
			if (pair.age % 4 == 0) {
				FxSync.sendPortalSwirl(level, pair.spellLevel, pair.entrance);
				FxSync.sendPortalSwirl(level, pair.spellLevel, pair.exit);
				spinDisplay(pair.entranceDisplay, pair.age, 0.14F);
				spinDisplay(pair.exitDisplay, pair.age, -0.14F);
			}
			long nowTick = level.getGameTime();
			pruneCooldowns(pair, nowTick);
			transportEntities(server, level, pair, pair.entrance, pair.exit, cfg, nowTick);
			transportEntities(server, level, pair, pair.exit, pair.entrance, cfg, nowTick);
		}
	}

	public static void clear(MinecraftServer server) {
		List<PortalPair> all;
		synchronized (WormHoleManager.class) {
			all = new ArrayList<>(ACTIVE.values());
			ACTIVE.clear();
			PENDING_ENTRANCES.clear();
		}
		for (PortalPair pair : all) {
			discardDisplays(pair);
		}
	}

	private static void transportEntities(MinecraftServer server, ServerLevel level, PortalPair pair,
			Vec3 from, Vec3 to, MageArenaConfig.WormHole cfg, long nowTick) {
		double r = Math.max(0.75, cfg.portalRadius);
		AABB box = AABB.ofSize(from, r * 2.0, r * 2.0, r * 2.0);
		boolean projectilesAllowed = WormHoleMath.allowsProjectiles(pair.spellLevel);
		boolean grantSpeed = WormHoleMath.grantsAllySpeed(pair.spellLevel);

		for (Entity entity : level.getEntitiesOfClass(Entity.class, box)) {
			if (!entity.isAlive() || entity instanceof Display) {
				continue;
			}
			Long until = pair.entityCooldownUntil.get(entity.getUUID());
			if (until != null && nowTick < until) {
				continue;
			}
			boolean isProjectile = entity instanceof Projectile;
			boolean isLiving = entity instanceof LivingEntity;
			if (!isLiving && !isProjectile) {
				continue;
			}
			if (isProjectile && !projectilesAllowed) {
				continue;
			}
			if (SpellRules.isBoss(entity)) {
				ServerPlayer owner = server.getPlayerList().getPlayer(pair.casterId);
				if (owner != null) {
					LocalizedMessages.sendThrottled(owner, "worm_hole:boss",
							"mage_arena.spell.worm_hole.boss_blocked", entity.getDisplayName());
				}
				pair.entityCooldownUntil.put(entity.getUUID(), nowTick + Math.max(10, cfg.entityCooldownTicks));
				continue;
			}

			Vec3 moveDir = entity.getDeltaMovement();
			if (moveDir.lengthSqr() < 1.0e-4) {
				moveDir = entity.getLookAngle();
			}
			double[] dest = WormHoleMath.exitPosition(to.x, to.y, to.z, moveDir.x, moveDir.y, moveDir.z, 0.9);
			if (entity instanceof ServerPlayer player) {
				player.resetFallDistance();
				player.teleportTo(level, dest[0], dest[1], dest[2],
						Set.<Relative>of(), player.getYRot(), player.getXRot(), true);
				if (grantSpeed) {
					int speedTicks = WormHoleMath.secondsToTicks(cfg.allySpeedSeconds);
					player.addEffect(new MobEffectInstance(MobEffects.SPEED, speedTicks,
							Math.max(0, cfg.allySpeedAmplifier)));
				}
			} else {
				entity.teleportTo(dest[0], dest[1], dest[2]);
			}
			pair.entityCooldownUntil.put(entity.getUUID(), nowTick + Math.max(5, cfg.entityCooldownTicks));
			FxSync.sendPortalTravel(level, pair.spellLevel, from);
			FxSync.sendPortalTravel(level, pair.spellLevel, new Vec3(dest[0], dest[1], dest[2]));
		}
	}

	private static void pruneCooldowns(PortalPair pair, long nowTick) {
		Iterator<Map.Entry<UUID, Long>> it = pair.entityCooldownUntil.entrySet().iterator();
		while (it.hasNext()) {
			if (nowTick >= it.next().getValue()) {
				it.remove();
			}
		}
	}

	private static Display.ItemDisplay spawnPortalDisplay(ServerLevel level, Vec3 pos, Item item, float scale) {
		try {
			Display.ItemDisplay display = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
			display.setPos(pos.x, pos.y, pos.z);
			display.setNoGravity(true);
			display.addTag("mage_arena_wormhole");
			ItemDisplayInvoker itemInv = (ItemDisplayInvoker) (Object) display;
			itemInv.magearena$setItemStack(new ItemStack(item));
			itemInv.magearena$setItemTransform(ItemDisplayContext.FIXED);
			DisplayInvoker dispInv = (DisplayInvoker) (Object) display;
			dispInv.magearena$setBillboardConstraints(Display.BillboardConstraints.CENTER);
			dispInv.magearena$setBrightnessOverride(Brightness.FULL_BRIGHT);
			dispInv.magearena$setTransformationInterpolationDuration(4);
			dispInv.magearena$setTransformationInterpolationDelay(0);
			dispInv.magearena$setTransformation(new Transformation(
					new Vector3f(0.0F, 0.0F, 0.0F), new Quaternionf(),
					new Vector3f(scale, scale, scale), new Quaternionf()));
			level.addFreshEntity(display);
			return display;
		} catch (RuntimeException ex) {
			MageArena.LOGGER.debug("Skipping 3D ItemDisplay for Worm Hole: {}", ex.getMessage());
			return null;
		}
	}

	private static void spinDisplay(Display.ItemDisplay display, int age, float speed) {
		if (display == null || display.isRemoved()) {
			return;
		}
		float s = 1.35F + 0.12F * (float) Math.sin(age * 0.18F);
		Quaternionf rot = new Quaternionf().rotationZ(age * speed);
		DisplayInvoker dispInv = (DisplayInvoker) (Object) display;
		dispInv.magearena$setTransformationInterpolationDelay(0);
		dispInv.magearena$setTransformation(new Transformation(
				new Vector3f(0.0F, 0.0F, 0.0F), rot, new Vector3f(s, s, s), new Quaternionf()));
	}

	private static void discardDisplays(PortalPair pair) {
		if (pair.entranceDisplay != null && !pair.entranceDisplay.isRemoved()) {
			pair.entranceDisplay.discard();
		}
		pair.entranceDisplay = null;
		if (pair.exitDisplay != null && !pair.exitDisplay.isRemoved()) {
			pair.exitDisplay.discard();
		}
		pair.exitDisplay = null;
	}
}
