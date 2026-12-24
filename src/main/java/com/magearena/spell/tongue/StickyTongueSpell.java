package com.magearena.spell.tongue;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.freeze.FreezeMath;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sticky Tongue (S06, spec 05 / 06).
 *
 * <ul>
 *   <li>Mana: 20 (base I). Cooldown: 10 s (base I).</li>
 *   <li>I: range 15, pulls target toward caster (including frozen targets). Bosses are NOT pulled.</li>
 *   <li>II: range 22, pulls dropped items along the ray & disarms mob-held main-hand items.</li>
 *   <li>III: range 30, grapples caster to solid blocks (swing + fall-distance reset).</li>
 * </ul>
 */
public final class StickyTongueSpell implements Spell {
	public static final String ID = "sticky_tongue";
	private static final int FROZEN_PULL_GRACE_TICKS = 14;

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.stickyTongue.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.stickyTongue.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig.StickyTongue cfg = ConfigManager.get().spells.stickyTongue;
		MageArenaConfig.Book book = ConfigManager.get().fx.book;

		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 bookPos = eye.add(bookOff[0], bookOff[1], bookOff[2]);
		FxSync.sendCastBook(caster, ID, level.number(), bookPos, look, level == SpellLevel.III);

		double range = StickyTongueMath.range(level.number(), cfg.rangeLevel1, cfg.rangeLevel2, cfg.rangeLevel3);
		Vec3 maxEnd = eye.add(look.scale(range));
		BlockHitResult blockHit = world.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, caster));
		Vec3 rayEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : maxEnd;

		LivingEntity hitLiving = findFirstLiving(world, caster, eye, rayEnd, cfg.hitMargin);
		if (hitLiving != null) {
			Vec3 targetCenter = hitLiving.position().add(0.0, hitLiving.getBbHeight() * 0.5, 0.0);
			FxSync.sendTongueBeam(world, level.number(), bookPos, targetCenter);
			pullLivingTarget(world, caster, hitLiving, level.number());
			// Also pull nearby dropped items on Level II+.
			if (StickyTongueMath.canPullItemsAndDisarm(level.number())) {
				pullItemsAlongRay(world, caster, eye, targetCenter, cfg.itemPullRadius, cfg.pullSpeed, cfg.pullLift);
			}
			return;
		}

		int pulledItems = 0;
		if (StickyTongueMath.canPullItemsAndDisarm(level.number())) {
			pulledItems = pullItemsAlongRay(world, caster, eye, rayEnd, cfg.itemPullRadius, cfg.pullSpeed, cfg.pullLift);
		}

		if (StickyTongueMath.canGrappleBlocks(level.number()) && blockHit.getType() == HitResult.Type.BLOCK) {
			Vec3 anchor = blockHit.getLocation();
			FxSync.sendTongueBeam(world, level.number(), bookPos, anchor);
			grappleToPoint(world, caster, anchor);
			return;
		}

		FxSync.sendTongueBeam(world, level.number(), bookPos, rayEnd);
		if (pulledItems > 0) {
			FxSync.sendTongueHit(world, level.number(), rayEnd);
		}
	}

	/** Pulls a single living target toward {@code caster} (public for GameTests). */
	public static boolean pullLivingTarget(ServerLevel world, ServerPlayer caster, LivingEntity target, int rawLevel) {
		if (world == null || caster == null || target == null || !target.isAlive() || target.isSpectator()) {
			return false;
		}
		if (SpellRules.isBoss(target)) {
			LocalizedMessages.sendThrottled(caster, "sticky_tongue:boss",
					"mage_arena.spell.sticky_tongue.boss_immune", target.getDisplayName());
			return false;
		}
		MageArenaConfig.StickyTongue cfg = ConfigManager.get().spells.stickyTongue;
		int level = StickyTongueMath.clampLevel(rawLevel);
		Vec3 targetPos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);

		// Allow frozen targets to slide toward the caster while staying frozen.
		if (FreezeManager.isFrozen(target)) {
			FreezeManager.grantMotionGrace(target, world.getGameTime(), FROZEN_PULL_GRACE_TICKS);
		}

		double[] vel = StickyTongueMath.pullVelocity(
				target.getX(), target.getY(), target.getZ(),
				caster.getX(), caster.getY() + 0.5, caster.getZ(),
				cfg.pullSpeed, cfg.pullLift);
		applyVelocity(target, vel[0], vel[1], vel[2]);

		// Level II+: disarm mob main-hand item and pull it toward the caster.
		if (StickyTongueMath.canPullItemsAndDisarm(level) && target instanceof Mob mob) {
			disarmMobMainHand(world, caster, mob, cfg.pullSpeed, cfg.pullLift);
		}

		FxSync.sendTongueHit(world, level, targetPos);
		return true;
	}

	/** Disarms a mob's main-hand item into a pulled {@link ItemEntity}. Returns true if an item was removed. */
	public static boolean disarmMobMainHand(ServerLevel world, ServerPlayer caster, Mob mob,
			double pullSpeed, double pullLift) {
		ItemStack held = mob.getItemBySlot(EquipmentSlot.MAINHAND);
		if (held == null || held.isEmpty()) {
			return false;
		}
		ItemStack droppedCopy = held.copy();
		mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		ItemEntity itemEntity = new ItemEntity(world, mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(), droppedCopy);
		double[] vel = StickyTongueMath.pullVelocity(
				itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(),
				caster.getX(), caster.getY() + 0.8, caster.getZ(),
				pullSpeed, pullLift);
		itemEntity.setDeltaMovement(vel[0], vel[1], vel[2]);
		world.addFreshEntity(itemEntity);
		LocalizedMessages.sendThrottled(caster, "sticky_tongue:disarm",
				"mage_arena.spell.sticky_tongue.disarmed", mob.getDisplayName());
		return true;
	}

	/** Pulls dropped {@link ItemEntity} stacks within {@code radius} of segment {@code [start, end]}. */
	public static int pullItemsAlongRay(ServerLevel world, ServerPlayer caster, Vec3 start, Vec3 end,
			double radius, double pullSpeed, double pullLift) {
		double r = Math.max(0.5, radius);
		double rSq = r * r;
		AABB box = new AABB(start, end).inflate(r);
		int count = 0;
		for (ItemEntity item : world.getEntitiesOfClass(ItemEntity.class, box)) {
			if (!item.isAlive()) {
				continue;
			}
			double dSq = FreezeMath.distanceSqPointToSegment(
					item.getX(), item.getY(), item.getZ(),
					start.x, start.y, start.z, end.x, end.y, end.z);
			if (dSq > rSq) {
				continue;
			}
			double[] vel = StickyTongueMath.pullVelocity(
					item.getX(), item.getY(), item.getZ(),
					caster.getX(), caster.getY() + 0.6, caster.getZ(),
					pullSpeed, pullLift);
			applyVelocity(item, vel[0], vel[1], vel[2]);
			count++;
		}
		return count;
	}

	/** Level III grapple: swings {@code caster} toward a solid anchor point and resets fall distance. */
	public static void grappleToPoint(ServerLevel world, ServerPlayer caster, Vec3 anchor) {
		MageArenaConfig.StickyTongue cfg = ConfigManager.get().spells.stickyTongue;
		caster.resetFallDistance();
		double[] vel = StickyTongueMath.grappleVelocity(
				caster.getX(), caster.getY(), caster.getZ(),
				anchor.x, anchor.y, anchor.z,
				cfg.grappleSpeed, cfg.grappleLift);
		applyVelocity(caster, vel[0], vel[1], vel[2]);
		FxSync.sendTongueHit(world, 3, anchor);
	}

	private static LivingEntity findFirstLiving(ServerLevel world, ServerPlayer caster, Vec3 start, Vec3 end, double margin) {
		AABB sweep = new AABB(start, end).inflate(margin + 0.5);
		LivingEntity best = null;
		double bestDistSq = Double.MAX_VALUE;
		for (LivingEntity entity : world.getEntitiesOfClass(LivingEntity.class, sweep)) {
			if (!entity.isAlive() || entity.isSpectator() || entity.getUUID().equals(caster.getUUID())) {
				continue;
			}
			Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
			double hitR = Math.max(margin, entity.getBbWidth() * 0.5 + 0.35);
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

	private static void applyVelocity(Entity entity, double vx, double vy, double vz) {
		entity.setDeltaMovement(vx, vy, vz);
		entity.syncVelocity = true;
		if (entity instanceof ServerPlayer player && player.connection != null) {
			try {
				player.connection.send(new ClientboundSetEntityMotionPacket(player));
			} catch (RuntimeException ignored) {
				// Guard mock GameTest players lacking full networking state.
			}
		}
	}
}
