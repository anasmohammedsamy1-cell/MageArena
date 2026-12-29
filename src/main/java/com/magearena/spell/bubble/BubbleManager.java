package com.magearena.spell.bubble;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.items.BubbleVisualItems;
import com.magearena.mixin.DisplayInvoker;
import com.magearena.mixin.ItemDisplayInvoker;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellLevel;
import com.mojang.math.Transformation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative Bubble protective shield manager (S09, spec 05.2 / 06).
 *
 * <p>Each entity can hold at most one active Bubble (recasting refreshes instead of stacking).
 * Renders a real translucent 3D soap-bubble shell (plus a counter-rotating halo ring at Level III)
 * via {@code Display.ItemDisplay} that tracks and floats smoothly with the protected entity every
 * tick. Absorbs incoming damage via {@code ServerLivingEntityEvents.ALLOW_DAMAGE}, resists DOOM
 * pull and damage completely, and at Level III reflects incoming projectiles safely with loop guards.
 */
public final class BubbleManager {
	private static final int SPHERE_FX_INTERVAL_TICKS = 6;
	private static final int TRACK_EXPIRY_TICKS = 200;
	private static final int PULSE_TICKS = 6;
	private static final Set<String> UNREFLECTABLE_IDS = Set.of(
			"fishing_bobber", "ender_pearl", "eye_of_ender");

	private static final Map<UUID, ActiveBubble> ACTIVE = new ConcurrentHashMap<>();
	private static final Map<UUID, ReflectTrack> REFLECT_TRACK = new ConcurrentHashMap<>();

	private static final class ActiveBubble {
		final UUID entityId;
		final ResourceKey<Level> dimension;
		final SpellLevel spellLevel;
		double remainingPool;
		int remainingTicks;
		int ageTicks;
		int fxCounter;
		int hitPulseTicks;
		int reflectPulseTicks;
		Display.ItemDisplay shieldDisplay;
		Display.ItemDisplay ringDisplay;

		ActiveBubble(UUID entityId, ResourceKey<Level> dimension, SpellLevel spellLevel,
				double absorbPool, int durationTicks) {
			this.entityId = entityId;
			this.dimension = dimension;
			this.spellLevel = spellLevel;
			this.remainingPool = absorbPool;
			this.remainingTicks = durationTicks;
		}
	}

	private static final class ReflectTrack {
		int count;
		long lastTick;

		ReflectTrack(int count, long lastTick) {
			this.count = count;
			this.lastTick = lastTick;
		}
	}

	private BubbleManager() {
	}

	public static void activate(LivingEntity entity, SpellLevel level) {
		if (entity == null || !entity.isAlive() || !(entity.level() instanceof ServerLevel world)) {
			return;
		}
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.Bubble cfg = rootCfg.spells.bubble;
		int duration = BubbleMath.durationTicks(level, cfg);
		double pool = BubbleMath.absorbPool(level, cfg);

		// Replace any existing bubble cleanly — never stack duplicates or leak old 3D displays.
		ActiveBubble previous = ACTIVE.remove(entity.getUUID());
		if (previous != null) {
			discardDisplays(previous);
		}

		ActiveBubble bubble = new ActiveBubble(entity.getUUID(), world.dimension(), level, pool, duration);
		Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
		spawnDisplays(world, entity, center, bubble, rootCfg);
		ACTIVE.put(entity.getUUID(), bubble);
		FxSync.sendBubbleSphere(world, level.number(), center, true);
	}

	public static boolean isProtected(UUID entityId) {
		return entityId != null && ACTIVE.containsKey(entityId);
	}

	public static double remainingPool(UUID entityId) {
		ActiveBubble b = entityId == null ? null : ACTIVE.get(entityId);
		return b == null ? 0.0 : b.remainingPool;
	}

	public static int activeCount() {
		return ACTIVE.size();
	}

	/**
	 * Hooked into {@code ServerLivingEntityEvents.ALLOW_DAMAGE}.
	 * Returns {@code false} to cancel incoming damage while the Bubble absorbs it.
	 */
	public static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (entity == null || amount <= 0.0F) {
			return true;
		}
		ActiveBubble bubble = ACTIVE.get(entity.getUUID());
		if (bubble == null || bubble.remainingTicks <= 0) {
			return true;
		}
		if (!(entity.level() instanceof ServerLevel world)) {
			return true;
		}
		if (!world.dimension().equals(bubble.dimension)) {
			ActiveBubble removed = ACTIVE.remove(entity.getUUID());
			if (removed != null) {
				discardDisplays(removed);
			}
			return true;
		}

		Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
		bubble.remainingPool -= amount;
		if (bubble.remainingPool <= 0.0) {
			ActiveBubble removed = ACTIVE.remove(entity.getUUID());
			if (removed != null) {
				discardDisplays(removed);
			}
			FxSync.sendBubblePop(world, bubble.spellLevel.number(), center);
		} else {
			bubble.hitPulseTicks = PULSE_TICKS;
			FxSync.sendBubbleAbsorb(world, bubble.spellLevel.number(), center);
		}
		// Cancel the incoming hit while Bubble absorbed it (trade-off documented in CONTEXT.md:
		// final breaking hit is absorbed cleanly without fragile Mixin damage mutation).
		return false;
	}

	public static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty() && REFLECT_TRACK.isEmpty()) {
			return;
		}
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.Bubble cfg = rootCfg.spells.bubble;
		long now = server.getTickCount();

		// Purge old reflection tracking records to keep memory strictly bounded.
		if (now % 40 == 0 && !REFLECT_TRACK.isEmpty()) {
			REFLECT_TRACK.entrySet().removeIf(entry -> (now - entry.getValue().lastTick) > TRACK_EXPIRY_TICKS);
		}

		List<ActiveBubble> expired = new ArrayList<>();
		Iterator<Map.Entry<UUID, ActiveBubble>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			ActiveBubble bubble = it.next().getValue();
			bubble.remainingTicks--;
			bubble.ageTicks++;
			if (bubble.hitPulseTicks > 0) {
				bubble.hitPulseTicks--;
			}
			if (bubble.reflectPulseTicks > 0) {
				bubble.reflectPulseTicks--;
			}
			ServerLevel world = server.getLevel(bubble.dimension);
			if (world == null) {
				discardDisplays(bubble);
				it.remove();
				continue;
			}
			ServerPlayer player = server.getPlayerList().getPlayer(bubble.entityId);
			LivingEntity entity = player != null ? player
					: (world.getEntity(bubble.entityId) instanceof LivingEntity living ? living : null);
			if (entity == null) {
				for (ServerPlayer wp : world.players()) {
					if (wp.getUUID().equals(bubble.entityId)) {
						entity = wp;
						break;
					}
				}
			}
			if (entity == null || !entity.isAlive() || !entity.level().dimension().equals(bubble.dimension)) {
				discardDisplays(bubble);
				it.remove();
				continue;
			}
			if (bubble.remainingTicks <= 0) {
				discardDisplays(bubble);
				expired.add(bubble);
				it.remove();
				continue;
			}

			Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
			updateDisplays(world, entity, center, bubble, rootCfg);

			bubble.fxCounter++;
			if (bubble.fxCounter >= SPHERE_FX_INTERVAL_TICKS) {
				bubble.fxCounter = 0;
				FxSync.sendBubbleSphere(world, bubble.spellLevel.number(), center, false);
			}

			if (bubble.spellLevel == SpellLevel.III) {
				reflectIncomingProjectiles(world, entity, center, bubble, cfg, now);
			}
		}

		for (ActiveBubble bubble : expired) {
			ServerLevel world = server.getLevel(bubble.dimension);
			if (world != null) {
				var ent = world.getEntity(bubble.entityId);
				if (ent != null) {
					FxSync.sendBubblePop(world, bubble.spellLevel.number(),
							ent.position().add(0.0, ent.getBbHeight() * 0.5, 0.0));
				}
			}
		}
	}

	private static void reflectIncomingProjectiles(ServerLevel world, LivingEntity owner, Vec3 center,
			ActiveBubble bubble, MageArenaConfig.Bubble cfg, long now) {
		SpellLevel level = bubble.spellLevel;
		double r = Math.max(1.0, cfg.reflectRadius);
		AABB box = new AABB(center.x - r, center.y - r, center.z - r,
				center.x + r, center.y + r, center.z + r);
		List<Projectile> projectiles = world.getEntitiesOfClass(Projectile.class, box,
				p -> p.isAlive() && p.getDeltaMovement().lengthSqr() > 1.0e-4);

		for (Projectile proj : projectiles) {
			String typePath = proj.getType().builtInRegistryHolder().key().identifier().getPath();
			if (UNREFLECTABLE_IDS.contains(typePath)) {
				continue;
			}
			if (proj.getOwner() != null && proj.getOwner().getUUID().equals(owner.getUUID())) {
				continue;
			}
			Vec3 vel = proj.getDeltaMovement();
			if (!BubbleMath.isMovingToward(proj.getX(), proj.getY(), proj.getZ(),
					vel.x, vel.y, vel.z, center.x, center.y, center.z)) {
				continue;
			}
			ReflectTrack track = REFLECT_TRACK.get(proj.getUUID());
			int priorCount = track == null ? 0 : track.count;
			long lastTick = track == null ? -1L : track.lastTick;
			if (!BubbleMath.canReflectProjectile(level, priorCount, cfg.maxReflectionsPerProjectile,
					lastTick, now, cfg.reflectCooldownTicks)) {
				continue;
			}

			double[] refl = BubbleMath.reflectVelocity(vel.x, vel.y, vel.z, cfg.reflectSpeedMultiplier);
			proj.setDeltaMovement(refl[0], refl[1], refl[2]);
			proj.syncVelocity = true;
			// Re-attribute ownership safely to the reflecting entity so attribution stays sensible.
			proj.setOwner(owner);
			REFLECT_TRACK.put(proj.getUUID(), new ReflectTrack(priorCount + 1, now));
			bubble.reflectPulseTicks = PULSE_TICKS;
			FxSync.sendBubbleReflect(world, level.number(), proj.position());
		}
	}

	private static void spawnDisplays(ServerLevel level, LivingEntity owner, Vec3 center,
			ActiveBubble bubble, MageArenaConfig rootCfg) {
		try {
			float s = (float) BubbleMath.shieldScale(
					owner.getBbWidth(), owner.getBbHeight(), bubble.spellLevel, rootCfg.spells.bubble.visualScale);
			bubble.shieldDisplay = createDisplay(level, BubbleVisualItems.SHIELD, center, s, new Quaternionf());
			if (bubble.spellLevel == SpellLevel.III) {
				float rs = (float) BubbleMath.ringScale(s, 0, rootCfg.accessibility.reduceMotion);
				bubble.ringDisplay = createDisplay(level, BubbleVisualItems.RING, center, rs,
						new Quaternionf().rotationXYZ(0.28F, 0.0F, -0.22F));
			}
		} catch (RuntimeException ex) {
			MageArena.LOGGER.debug("Skipping 3D ItemDisplay for Bubble on {}: {}", owner.getUUID(), ex.getMessage());
			discardDisplays(bubble);
		}
	}

	private static Display.ItemDisplay createDisplay(ServerLevel level, Item item, Vec3 pos,
			float scale, Quaternionf rot) {
		Display.ItemDisplay display = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		display.setPos(pos.x, pos.y, pos.z);
		display.setNoGravity(true);
		display.addTag("mage_arena_bubble_visual");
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

	private static void updateDisplays(ServerLevel level, LivingEntity owner, Vec3 center,
			ActiveBubble bubble, MageArenaConfig rootCfg) {
		boolean reduceMotion = rootCfg.accessibility.reduceMotion;
		double baseScale = BubbleMath.shieldScale(
				owner.getBbWidth(), owner.getBbHeight(), bubble.spellLevel, rootCfg.spells.bubble.visualScale);
		double[] wobble = BubbleMath.wobbleFactors(bubble.ageTicks, bubble.hitPulseTicks, reduceMotion);
		float t = bubble.ageTicks;

		// Re-spawn silently only if the display was externally removed/unloaded while the shield is still active.
		if (bubble.shieldDisplay == null || bubble.shieldDisplay.isRemoved()) {
			spawnDisplays(level, owner, center, bubble, rootCfg);
			return;
		}

		// Gentle floating rotation + organic soap-bubble wobble following the entity every tick.
		bubble.shieldDisplay.setPos(center.x, center.y, center.z);
		float sx = (float) (baseScale * wobble[0]);
		float sy = (float) (baseScale * wobble[1]);
		float sz = (float) (baseScale * wobble[2]);
		Quaternionf rot = reduceMotion
				? new Quaternionf()
				: new Quaternionf().rotationXYZ(
						0.08F * (float) Math.sin(t * 0.09F),
						t * 0.035F,
						0.08F * (float) Math.cos(t * 0.07F));
		DisplayInvoker dispInv = (DisplayInvoker) (Object) bubble.shieldDisplay;
		dispInv.magearena$setTransformationInterpolationDelay(0);
		dispInv.magearena$setTransformation(new Transformation(
				new Vector3f(0.0F, 0.0F, 0.0F), rot, new Vector3f(sx, sy, sz), new Quaternionf()));

		if (bubble.ringDisplay != null && !bubble.ringDisplay.isRemoved()) {
			bubble.ringDisplay.setPos(center.x, center.y, center.z);
			float rs = (float) BubbleMath.ringScale(baseScale, bubble.reflectPulseTicks, reduceMotion);
			float spinBoost = (bubble.reflectPulseTicks > 0 && !reduceMotion) ? 0.16F : 0.085F;
			Quaternionf ringRot = reduceMotion
					? new Quaternionf().rotationXYZ(0.28F, 0.0F, -0.22F)
					: new Quaternionf().rotationXYZ(
							0.28F + 0.16F * (float) Math.sin(t * 0.11F),
							-t * spinBoost,
							-0.22F + 0.16F * (float) Math.cos(t * 0.09F));
			DisplayInvoker ringInv = (DisplayInvoker) (Object) bubble.ringDisplay;
			ringInv.magearena$setTransformationInterpolationDelay(0);
			ringInv.magearena$setTransformation(new Transformation(
					new Vector3f(0.0F, 0.0F, 0.0F), ringRot, new Vector3f(rs, rs, rs), new Quaternionf()));
		}
	}

	private static void discardDisplays(ActiveBubble bubble) {
		if (bubble.shieldDisplay != null) {
			if (!bubble.shieldDisplay.isRemoved()) {
				bubble.shieldDisplay.discard();
			}
			bubble.shieldDisplay = null;
		}
		if (bubble.ringDisplay != null) {
			if (!bubble.ringDisplay.isRemoved()) {
				bubble.ringDisplay.discard();
			}
			bubble.ringDisplay = null;
		}
	}

	public static void forget(UUID entityId) {
		if (entityId != null) {
			ActiveBubble removed = ACTIVE.remove(entityId);
			if (removed != null) {
				discardDisplays(removed);
			}
		}
	}

	public static void clear() {
		for (ActiveBubble bubble : ACTIVE.values()) {
			discardDisplays(bubble);
		}
		ACTIVE.clear();
		REFLECT_TRACK.clear();
	}
}
