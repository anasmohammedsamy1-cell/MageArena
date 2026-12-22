package com.magearena.block;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.items.SpellBook;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Ephemeral server-side dynamic light for held Spell Books using vanilla invisible {@link Blocks#LIGHT}.
 * Illuminates nearby cave walls, floors, ceilings, entities, and hands with zero client shaders required.
 *
 * <p>Safety rules:
 * <ul>
 *   <li>Only replaces pure air or still water source blocks (preserving waterlogging).</li>
 *   <li>Uses {@link Block#UPDATE_CLIENTS} so redstone/observers/neighbours are never disturbed.</li>
 *   <li>Never persisted to disk; immediately restores original block on move, unequip, disconnect, or shutdown.</li>
 *   <li>Never overwrites a block the player placed over the light position.</li>
 * </ul>
 */
public final class BookDynamicLight {
	private static final int IDLE_LIGHT_LEVEL = 11;
	private static final int CAST_LIGHT_LEVEL = 15;
	private static final int OPEN_RAMP_TICKS = 12;
	private static final int CAST_RISE_TICKS = 4;
	private static final int CAST_FALL_TICKS = 16;
	private static final int FADE_OUT_TICKS = 8;

	private static final class Entry {
		final ResourceKey<Level> dimension;
		final BlockPos pos;
		final BlockState original;
		int level;
		long openStartTick;
		long fadeStartTick = -1L;
		int fadeStartLevel;

		Entry(ResourceKey<Level> dimension, BlockPos pos, BlockState original, int level, long openStartTick) {
			this.dimension = dimension;
			this.pos = pos;
			this.original = original;
			this.level = level;
			this.openStartTick = openStartTick;
		}
	}

	private static final Map<UUID, Entry> ACTIVE = new HashMap<>();
	private static final Map<UUID, Long> OPEN_START_TICKS = new HashMap<>();
	private static final Map<UUID, Long> CAST_START_TICKS = new HashMap<>();

	private BookDynamicLight() {
	}

	/** Triggers a smooth light burst (rise + fall) around the caster's floating book when casting a spell. */
	public static void pulseCast(ServerPlayer player) {
		if (player == null || player.level() == null) {
			return;
		}
		CAST_START_TICKS.put(player.getUUID(), player.level().getGameTime());
	}

	/** Updates dynamic book light blocks for all online players holding a Spell Book. */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		Map<UUID, ServerPlayer> online = new HashMap<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			online.put(id, player);
			ServerLevel level = (ServerLevel) player.level();
			long gameTime = level.getGameTime();
			Entry existing = ACTIVE.get(id);

			if (!SpellBook.held(player)) {
				OPEN_START_TICKS.remove(id);
				CAST_START_TICKS.remove(id);
				if (existing == null) {
					continue;
				}
				if (existing.fadeStartTick < 0L) {
					existing.fadeStartTick = gameTime;
					existing.fadeStartLevel = existing.level;
				}
				int fadeLevel = com.magearena.fx.BookVisualMath.dynamicWorldFadeOutLevel(
						existing.fadeStartLevel, gameTime - existing.fadeStartTick, FADE_OUT_TICKS);
				if (fadeLevel <= 0) {
					restore(server, existing);
					ACTIVE.remove(id);
				} else if (existing.level != fadeLevel) {
					updateLevel(server, existing, fadeLevel);
				}
				continue;
			}

			// Resume smoothly from existing level if player re-equipped mid fade-out.
			long openStart = OPEN_START_TICKS.computeIfAbsent(id, k -> {
				if (existing != null && existing.fadeStartTick >= 0L && existing.level > 0) {
					double frac = BookMath.clamp((double) existing.level / IDLE_LIGHT_LEVEL, 0.0, 1.0);
					return gameTime - Math.round(frac * OPEN_RAMP_TICKS);
				}
				return gameTime;
			});
			if (existing != null) {
				existing.fadeStartTick = -1L;
				existing.openStartTick = openStart;
			}

			BlockPos targetPos = chooseLightPos(level, player);
			int desiredLevel = computeLevel(id, gameTime, openStart);

			if (targetPos == null) {
				if (existing != null) {
					restore(server, existing);
					ACTIVE.remove(id);
				}
				continue;
			}

			if (desiredLevel <= 0) {
				// Keep waiting cleanly on tick 0 so the light fades up from 0 rather than snapping in.
				continue;
			}

			if (existing != null
					&& existing.dimension.equals(level.dimension())
					&& existing.pos.equals(targetPos)) {
				if (existing.level != desiredLevel && level.isLoaded(targetPos)
						&& level.getBlockState(targetPos).is(Blocks.LIGHT)) {
					boolean waterlogged = existing.original.is(Blocks.WATER);
					level.setBlock(targetPos, lightState(desiredLevel, waterlogged), Block.UPDATE_CLIENTS);
					existing.level = desiredLevel;
				}
				continue;
			}

			if (existing != null) {
				restore(server, existing);
				ACTIVE.remove(id);
			}
			place(level, id, targetPos, desiredLevel, openStart);
		}

		// Clean up any stale entries for players no longer in the online list.
		Iterator<Map.Entry<UUID, Entry>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Entry> e = it.next();
			if (!online.containsKey(e.getKey())) {
				restore(server, e.getValue());
				it.remove();
			}
		}
		OPEN_START_TICKS.keySet().removeIf(id -> !online.containsKey(id));
		CAST_START_TICKS.keySet().removeIf(id -> !online.containsKey(id));
	}

	/** Removes and restores a player's active light block immediately (e.g. on disconnect). */
	public static void remove(ServerPlayer player) {
		if (player == null || player.level() == null) {
			return;
		}
		UUID id = player.getUUID();
		OPEN_START_TICKS.remove(id);
		CAST_START_TICKS.remove(id);
		Entry existing = ACTIVE.remove(id);
		if (existing != null) {
			restore(player.level().getServer(), existing);
		}
	}

	/** Restores every active dynamic light block across all dimensions (call on server stop). */
	public static void clearAll(MinecraftServer server) {
		if (server != null) {
			for (Entry e : ACTIVE.values()) {
				restore(server, e);
			}
		}
		ACTIVE.clear();
		OPEN_START_TICKS.clear();
		CAST_START_TICKS.clear();
	}

	private static int computeLevel(UUID playerId, long gameTime, long openStartTick) {
		Long castStart = CAST_START_TICKS.get(playerId);
		long castElapsed = -1L;
		if (castStart != null) {
			castElapsed = gameTime - castStart;
			if (castElapsed >= (long) CAST_RISE_TICKS + CAST_FALL_TICKS) {
				CAST_START_TICKS.remove(playerId);
				castElapsed = -1L;
			}
		}
		return com.magearena.fx.BookVisualMath.dynamicWorldLightLevel(
				Math.max(0L, gameTime - openStartTick), OPEN_RAMP_TICKS,
				castElapsed, CAST_RISE_TICKS, CAST_FALL_TICKS,
				IDLE_LIGHT_LEVEL, CAST_LIGHT_LEVEL);
	}

	private static void updateLevel(MinecraftServer server, Entry existing, int desiredLevel) {
		ServerLevel level = server.getLevel(existing.dimension);
		if (level != null && level.isLoaded(existing.pos) && level.getBlockState(existing.pos).is(Blocks.LIGHT)) {
			boolean waterlogged = existing.original.is(Blocks.WATER);
			level.setBlock(existing.pos, lightState(desiredLevel, waterlogged), Block.UPDATE_CLIENTS);
			existing.level = desiredLevel;
		}
	}

	private static BlockPos chooseLightPos(ServerLevel level, ServerPlayer player) {
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		double[] off = BookMath.bookWorldOffset(player.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 bookPos = player.getEyePosition().add(off[0], off[1], off[2]);
		BlockPos preferred = BlockPos.containing(bookPos.x, bookPos.y, bookPos.z);
		if (canHostLight(level, preferred)) {
			return preferred.immutable();
		}
		BlockPos eye = BlockPos.containing(player.getEyePosition().x, player.getEyePosition().y, player.getEyePosition().z);
		if (canHostLight(level, eye)) {
			return eye.immutable();
		}
		BlockPos feet = player.blockPosition();
		if (canHostLight(level, feet)) {
			return feet.immutable();
		}
		return null;
	}

	private static boolean canHostLight(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		return state.isAir()
				|| state.is(Blocks.LIGHT)
				|| (state.is(Blocks.WATER) && state.getFluidState().isSource());
	}

	private static void place(ServerLevel level, UUID playerId, BlockPos pos, int lightLevel, long openStartTick) {
		if (!level.isLoaded(pos)) {
			return;
		}
		BlockState current = level.getBlockState(pos);
		if (current.is(Blocks.LIGHT)) {
			// Avoid claiming an existing map-maker light block or another player's light block.
			return;
		}
		boolean waterlogged = current.is(Blocks.WATER) && current.getFluidState().isSource();
		if (!current.isAir() && !waterlogged) {
			return;
		}
		level.setBlock(pos, lightState(lightLevel, waterlogged), Block.UPDATE_CLIENTS);
		ACTIVE.put(playerId, new Entry(level.dimension(), pos.immutable(), current, lightLevel, openStartTick));
	}

	private static void restore(MinecraftServer server, Entry entry) {
		if (server == null) {
			return;
		}
		ServerLevel level = server.getLevel(entry.dimension);
		if (level == null || !level.isLoaded(entry.pos)) {
			return;
		}
		if (level.getBlockState(entry.pos).is(Blocks.LIGHT)) {
			level.setBlock(entry.pos, entry.original, Block.UPDATE_CLIENTS);
		}
	}

	private static BlockState lightState(int level, boolean waterlogged) {
		int clamped = Math.max(0, Math.min(15, level));
		return Blocks.LIGHT.defaultBlockState()
				.setValue(LightBlock.LEVEL, clamped)
				.setValue(LightBlock.WATERLOGGED, waterlogged);
	}
}
