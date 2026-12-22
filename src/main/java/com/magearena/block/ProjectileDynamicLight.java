package com.magearena.block;

import com.magearena.config.ConfigManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Ephemeral server-side dynamic light for flying spell projectiles (e.g. Level III Fire Ball).
 * Uses vanilla invisible {@link Blocks#LIGHT} in <strong>air blocks only</strong>, with its own
 * configurable light cap ({@code fx.projectileLightCap}, default 64) separate from temp blocks.
 *
 * <p>Always restores the original air block on move, impact, expiry, target/owner death, chunk unload,
 * and server stop so zero orphan light blocks are ever left behind.
 */
public final class ProjectileDynamicLight {
	private static final class Entry {
		final ResourceKey<Level> dimension;
		final BlockPos pos;
		final ChunkPos chunkPos;
		final BlockState original;
		int level;

		Entry(ResourceKey<Level> dimension, BlockPos pos, ChunkPos chunkPos, BlockState original, int level) {
			this.dimension = dimension;
			this.pos = pos;
			this.chunkPos = chunkPos;
			this.original = original;
			this.level = level;
		}
	}

	private static final Map<Integer, Entry> ACTIVE = new HashMap<>();

	private ProjectileDynamicLight() {
	}

	public static synchronized int activeCount() {
		return ACTIVE.size();
	}

	public static synchronized boolean hasLightAt(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		for (Entry e : ACTIVE.values()) {
			if (e.dimension.equals(level.dimension()) && e.pos.equals(pos)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Moves or places the ephemeral light block for projectile {@code projectileId}.
	 * Only replaces pure air; never replaces solid blocks, fluids, or pre-existing map light blocks.
	 */
	public static synchronized void update(ServerLevel level, int projectileId, BlockPos targetPos, int rawLightLevel) {
		if (level == null || targetPos == null) {
			return;
		}
		int lightLevel = Math.max(0, Math.min(15, rawLightLevel));
		if (lightLevel <= 0) {
			remove(level.getServer(), projectileId);
			return;
		}
		BlockPos pos = targetPos.immutable();
		Entry existing = ACTIVE.get(projectileId);
		if (existing != null
				&& existing.dimension.equals(level.dimension())
				&& existing.pos.equals(pos)) {
			if (existing.level != lightLevel && level.isLoaded(pos)
					&& level.getBlockState(pos).is(Blocks.LIGHT)) {
				level.setBlock(pos, lightState(lightLevel), Block.UPDATE_CLIENTS);
				existing.level = lightLevel;
			}
			return;
		}

		// Restore previous position before moving.
		if (existing != null) {
			restore(level.getServer(), existing);
			ACTIVE.remove(projectileId);
		}

		int cap = Math.max(0, ConfigManager.get().fx.projectileLightCap);
		if (ACTIVE.size() >= cap) {
			return;
		}
		if (!level.isLoaded(pos)) {
			return;
		}
		BlockState current = level.getBlockState(pos);
		// Air only: never overwrite fluids, solid blocks, or another light block.
		if (!current.isAir()) {
			return;
		}
		level.setBlock(pos, lightState(lightLevel), Block.UPDATE_CLIENTS);
		ACTIVE.put(projectileId, new Entry(level.dimension(), pos,
				new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4), current, lightLevel));
	}

	/** Restores and removes the dynamic light owned by {@code projectileId}. */
	public static synchronized void remove(MinecraftServer server, int projectileId) {
		Entry existing = ACTIVE.remove(projectileId);
		if (existing != null) {
			restore(server, existing);
		}
	}

	/** Restores and removes any projectile lights located in an unloading chunk. */
	public static synchronized void onChunkUnload(ServerLevel level, ChunkPos chunkPos) {
		if (level == null || chunkPos == null) {
			return;
		}
		ResourceKey<Level> dim = level.dimension();
		Iterator<Map.Entry<Integer, Entry>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Entry e = it.next().getValue();
			if (e.dimension.equals(dim) && e.chunkPos.equals(chunkPos)) {
				if (level.getBlockState(e.pos).is(Blocks.LIGHT)) {
					level.setBlock(e.pos, e.original, Block.UPDATE_CLIENTS);
				}
				it.remove();
			}
		}
	}

	/** Restores every active projectile light block across all dimensions (call on server stop or clear). */
	public static synchronized void clearAll(MinecraftServer server) {
		if (server != null) {
			for (Entry e : ACTIVE.values()) {
				restore(server, e);
			}
		}
		ACTIVE.clear();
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

	private static BlockState lightState(int level) {
		return Blocks.LIGHT.defaultBlockState()
				.setValue(LightBlock.LEVEL, Math.max(0, Math.min(15, level)))
				.setValue(LightBlock.WATERLOGGED, false);
	}
}
