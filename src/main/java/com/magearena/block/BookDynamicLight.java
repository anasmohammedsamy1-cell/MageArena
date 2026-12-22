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
	private static final int CAST_PULSE_TICKS = 16;

	private static final class Entry {
		final ResourceKey<Level> dimension;
		final BlockPos pos;
		final BlockState original;
		int level;

		Entry(ResourceKey<Level> dimension, BlockPos pos, BlockState original, int level) {
			this.dimension = dimension;
			this.pos = pos;
			this.original = original;
			this.level = level;
		}
	}

	private static final Map<UUID, Entry> ACTIVE = new HashMap<>();
	private static final Map<UUID, Long> CAST_PULSE_UNTIL = new HashMap<>();

	private BookDynamicLight() {
	}

	/** Triggers a short full-brightness light burst around the caster's floating book when casting a spell. */
	public static void pulseCast(ServerPlayer player) {
		if (player == null || player.level() == null) {
			return;
		}
		CAST_PULSE_UNTIL.put(player.getUUID(), player.level().getGameTime() + CAST_PULSE_TICKS);
	}

	/** Updates dynamic book light blocks for all online players holding a Spell Book. */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		Map<UUID, ServerPlayer> online = new HashMap<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			online.put(player.getUUID(), player);
			if (!SpellBook.held(player)) {
				remove(server, player.getUUID());
				continue;
			}
			ServerLevel level = (ServerLevel) player.level();
			BlockPos targetPos = chooseLightPos(level, player);
			int desiredLevel = computeLevel(player, level.getGameTime());
			Entry existing = ACTIVE.get(player.getUUID());

			if (targetPos == null) {
				if (existing != null) {
					restore(server, existing);
					ACTIVE.remove(player.getUUID());
				}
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
				ACTIVE.remove(player.getUUID());
			}
			place(level, player.getUUID(), targetPos, desiredLevel);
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
		CAST_PULSE_UNTIL.keySet().removeIf(id -> !online.containsKey(id));
	}

	/** Removes and restores a player's active light block immediately (e.g. on disconnect). */
	public static void remove(ServerPlayer player) {
		if (player == null || player.level() == null) {
			return;
		}
		UUID id = player.getUUID();
		CAST_PULSE_UNTIL.remove(id);
		Entry existing = ACTIVE.remove(id);
		if (existing != null) {
			restore(player.level().getServer(), existing);
		}
	}

	private static void remove(MinecraftServer server, UUID id) {
		Entry existing = ACTIVE.remove(id);
		if (existing != null) {
			restore(server, existing);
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
		CAST_PULSE_UNTIL.clear();
	}

	private static int computeLevel(ServerPlayer player, long gameTime) {
		Long until = CAST_PULSE_UNTIL.get(player.getUUID());
		if (until == null) {
			return IDLE_LIGHT_LEVEL;
		}
		long remaining = until - gameTime;
		if (remaining <= 0L) {
			CAST_PULSE_UNTIL.remove(player.getUUID());
			return IDLE_LIGHT_LEVEL;
		}
		double frac = BookMath.clamp((double) remaining / CAST_PULSE_TICKS, 0.0, 1.0);
		return (int) Math.round(IDLE_LIGHT_LEVEL + (CAST_LIGHT_LEVEL - IDLE_LIGHT_LEVEL) * frac);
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

	private static void place(ServerLevel level, UUID playerId, BlockPos pos, int lightLevel) {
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
		ACTIVE.put(playerId, new Entry(level.dimension(), pos.immutable(), current, lightLevel));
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
