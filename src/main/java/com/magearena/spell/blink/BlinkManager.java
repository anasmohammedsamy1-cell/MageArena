package com.magearena.spell.blink;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.wormhole.WormHoleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative Blink logic (S09, spec 05.2 / 06).
 *
 * <p>Teleports in the caster's look direction, passing through walls and floors while enforcing
 * safe landing checks (no solid suffocation, no void, no hazardous fluid/cactus, respects forbidden
 * structures and spawn protection). Level III chains a second hop safely after a short delay.
 */
public final class BlinkManager {
	private static final int MAX_VOID_DROP_CHECK = 64;
	private static final List<PendingHop> PENDING_HOPS = new ArrayList<>();
	private static final Map<UUID, Long> LAST_BLINK_TICK = new ConcurrentHashMap<>();

	private static final class PendingHop {
		final UUID playerId;
		final ResourceKey<Level> dimension;
		final int spellLevel;
		final int remainingHops;
		int ticksUntilFire;

		PendingHop(UUID playerId, ResourceKey<Level> dimension, int spellLevel, int remainingHops, int ticksUntilFire) {
			this.playerId = playerId;
			this.dimension = dimension;
			this.spellLevel = spellLevel;
			this.remainingHops = remainingHops;
			this.ticksUntilFire = ticksUntilFire;
		}
	}

	private BlinkManager() {
	}

	public static boolean canCast(ServerPlayer caster, SpellLevel level) {
		if (caster == null || !caster.isAlive() || !(caster.level() instanceof ServerLevel world)) {
			return false;
		}
		MageArenaConfig.Blink cfg = ConfigManager.get().spells.blink;
		long now = world.getGameTime();
		Long last = LAST_BLINK_TICK.get(caster.getUUID());
		if (last != null && !BlinkMath.passesAntiExploit(last, now, cfg.minTicksBetweenBlinks)) {
			return false;
		}
		if (hasPendingHop(caster.getUUID())) {
			return false;
		}
		if (isProtected(world, caster.blockPosition(), caster)) {
			LocalizedMessages.sendThrottled(caster, "blink:forbidden", "mage_arena.spell.blink.forbidden");
			return false;
		}
		Vec3 landing = findSafeDestination(world, caster, BlinkMath.hopDistance(level, cfg), cfg);
		if (landing == null) {
			LocalizedMessages.sendThrottled(caster, "blink:unsafe", "mage_arena.spell.blink.unsafe");
			return false;
		}
		return true;
	}

	public static boolean cast(ServerPlayer caster, SpellLevel level) {
		if (caster == null || !caster.isAlive() || !(caster.level() instanceof ServerLevel world)) {
			return false;
		}
		MageArenaConfig.Blink cfg = ConfigManager.get().spells.blink;
		double distance = BlinkMath.hopDistance(level, cfg);
		Vec3 landing = findSafeDestination(world, caster, distance, cfg);
		if (landing == null) {
			LocalizedMessages.sendThrottled(caster, "blink:unsafe", "mage_arena.spell.blink.unsafe");
			return false;
		}

		performTeleport(world, caster, level.number(), landing);
		LAST_BLINK_TICK.put(caster.getUUID(), world.getGameTime());

		int totalHops = BlinkMath.hopCount(level, cfg);
		if (totalHops > 1) {
			synchronized (BlinkManager.class) {
				removePendingFor(caster.getUUID());
				PENDING_HOPS.add(new PendingHop(caster.getUUID(), world.dimension(), level.number(),
						totalHops - 1, BlinkMath.hopDelayTicks(cfg)));
			}
		}
		return true;
	}

	public static void tick(MinecraftServer server) {
		List<PendingHop> ready = new ArrayList<>();
		synchronized (BlinkManager.class) {
			if (PENDING_HOPS.isEmpty()) {
				return;
			}
			Iterator<PendingHop> it = PENDING_HOPS.iterator();
			while (it.hasNext()) {
				PendingHop hop = it.next();
				hop.ticksUntilFire--;
				if (hop.ticksUntilFire <= 0) {
					ready.add(hop);
					it.remove();
				}
			}
		}

		MageArenaConfig.Blink cfg = ConfigManager.get().spells.blink;
		for (PendingHop hop : ready) {
			ServerLevel hopWorld = server.getLevel(hop.dimension);
			ServerPlayer player = server.getPlayerList().getPlayer(hop.playerId);
			if (player == null && hopWorld != null) {
				for (ServerPlayer wp : hopWorld.players()) {
					if (wp.getUUID().equals(hop.playerId)) {
						player = wp;
						break;
					}
				}
			}
			if (player == null || !player.isAlive() || !(player.level() instanceof ServerLevel world)) {
				continue;
			}
			if (!world.dimension().equals(hop.dimension)) {
				continue;
			}
			SpellLevel lvl = SpellLevel.ofNumber(hop.spellLevel);
			Vec3 landing = findSafeDestination(world, player, BlinkMath.hopDistance(lvl, cfg), cfg);
			if (landing == null) {
				// Second hop failed safely: keep player at their valid first-hop location.
				LocalizedMessages.sendThrottled(player, "blink:hop_cancelled", "mage_arena.spell.blink.unsafe");
				continue;
			}
			performTeleport(world, player, hop.spellLevel, landing);
			LAST_BLINK_TICK.put(player.getUUID(), world.getGameTime());
			if (hop.remainingHops > 1) {
				synchronized (BlinkManager.class) {
					PENDING_HOPS.add(new PendingHop(player.getUUID(), world.dimension(), hop.spellLevel,
							hop.remainingHops - 1, BlinkMath.hopDelayTicks(cfg)));
				}
			}
		}
	}

	public static void forgetPlayer(UUID playerId) {
		if (playerId == null) {
			return;
		}
		LAST_BLINK_TICK.remove(playerId);
		synchronized (BlinkManager.class) {
			removePendingFor(playerId);
		}
	}

	public static void clear() {
		LAST_BLINK_TICK.clear();
		synchronized (BlinkManager.class) {
			PENDING_HOPS.clear();
		}
	}

	public static boolean hasPendingHop(UUID playerId) {
		if (playerId == null) {
			return false;
		}
		synchronized (BlinkManager.class) {
			for (PendingHop hop : PENDING_HOPS) {
				if (hop.playerId.equals(playerId)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Finds a safe 2-block-tall non-suffocating destination along/near the requested blink endpoint.
	 * Returns {@code null} if no safe non-void, non-protected landing exists.
	 */
	public static Vec3 findSafeDestination(ServerLevel world, ServerPlayer caster, double distance,
			MageArenaConfig.Blink cfg) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle();
		if (look.lengthSqr() < 1.0e-6) {
			return null;
		}
		look = look.normalize();
		Vec3 raw = eye.add(look.scale(distance));

		if (!world.getWorldBorder().isWithinBounds(BlockPos.containing(raw))) {
			return null;
		}
		if (!BlinkMath.isWithinWorldBounds(raw.y, world.getMinY(), world.getMaxY())) {
			return null;
		}

		BlockPos base = BlockPos.containing(raw.x, Math.floor(raw.y - 1.0), raw.z);
		if (isProtected(world, base, caster)) {
			return null;
		}

		// Try exact feet position first, then search vertically and slightly horizontally.
		if (isSafeStandingOrAirPos(world, base, caster)) {
			return new Vec3(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
		}

		int maxV = Math.max(1, cfg.safeSearchVertical);
		int maxH = Math.max(0, cfg.safeSearchHorizontal);
		for (int dv = 0; dv <= maxV; dv++) {
			int[] ys = dv == 0 ? new int[]{0} : new int[]{dv, -dv};
			for (int dy : ys) {
				for (int dx = -maxH; dx <= maxH; dx++) {
					for (int dz = -maxH; dz <= maxH; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}
						BlockPos candidate = base.offset(dx, dy, dz);
						if (!BlinkMath.isWithinWorldBounds(candidate.getY(), world.getMinY(), world.getMaxY())) {
							continue;
						}
						if (!world.getWorldBorder().isWithinBounds(candidate)) {
							continue;
						}
						if (isProtected(world, candidate, caster)) {
							continue;
						}
						if (isSafeStandingOrAirPos(world, candidate, caster)) {
							return new Vec3(candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5);
						}
					}
				}
			}
		}
		return null;
	}

	private static boolean isProtected(ServerLevel world, BlockPos pos, ServerPlayer caster) {
		return WormHoleManager.isForbiddenStructure(world, pos)
				|| world.getServer().isUnderSpawnProtection(world, pos, caster);
	}

	private static boolean isSafeStandingOrAirPos(ServerLevel world, BlockPos feet, ServerPlayer caster) {
		if (!world.hasChunkAt(feet)) {
			return false;
		}
		BlockPos head = feet.above();
		if (!BlinkMath.isWithinWorldBounds(feet.getY(), world.getMinY(), world.getMaxY())
				|| head.getY() >= world.getMaxY()) {
			return false;
		}
		if (isProtected(world, feet, caster) || isProtected(world, head, caster)) {
			return false;
		}
		BlockState feetState = world.getBlockState(feet);
		BlockState headState = world.getBlockState(head);
		if (!feetState.getCollisionShape(world, feet).isEmpty()
				|| !headState.getCollisionShape(world, head).isEmpty()) {
			return false;
		}
		if (isDangerous(feetState) || isDangerous(headState)) {
			return false;
		}
		// Never blink directly over bottomless void: require solid ground somewhere within a sane drop below.
		int lowestCheck = Math.max(world.getMinY(), feet.getY() - MAX_VOID_DROP_CHECK);
		for (int y = feet.getY() - 1; y >= lowestCheck; y--) {
			BlockPos belowPos = new BlockPos(feet.getX(), y, feet.getZ());
			BlockState below = world.getBlockState(belowPos);
			if (!below.getCollisionShape(world, belowPos).isEmpty()) {
				return !isDangerous(below);
			}
			if (below.is(Blocks.WATER)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isDangerous(BlockState state) {
		return state.is(Blocks.LAVA)
				|| state.is(Blocks.FIRE)
				|| state.is(Blocks.SOUL_FIRE)
				|| state.is(Blocks.MAGMA_BLOCK)
				|| state.is(Blocks.CACTUS)
				|| state.is(Blocks.SWEET_BERRY_BUSH)
				|| state.is(Blocks.POWDER_SNOW)
				|| state.is(Blocks.WITHER_ROSE);
	}

	private static void performTeleport(ServerLevel world, ServerPlayer player, int spellLevel, Vec3 landing) {
		Vec3 from = player.position();
		player.resetFallDistance();
		player.teleportTo(world, landing.x, landing.y, landing.z,
				Set.<Relative>of(), player.getYRot(), player.getXRot(), true);
		FxSync.sendBlinkSmoke(world, spellLevel, from, landing);
	}

	private static void removePendingFor(UUID playerId) {
		PENDING_HOPS.removeIf(hop -> hop.playerId.equals(playerId));
	}
}
