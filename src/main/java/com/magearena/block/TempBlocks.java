package com.magearena.block;

import com.magearena.MageArena;
import com.magearena.spell.CastBudget;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.util.datafix.DataFixTypes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * Temporary block system (spec 05 Freeze and Rock, spec 06). Changes are saved, have a restore timer, drop no items,
 * respect spawn protection, and respect a per-cast budget. Callers pass the actor so protection can be checked.
 */
public final class TempBlocks {
	private static final SavedDataType<TempBlockData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "temp_blocks"),
			TempBlockData::new,
			TempBlockData.CODEC,
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** setBlock flags: notify neighbours and clients (no drops are produced by setBlock). */
	private static final int FLAGS = Block.UPDATE_ALL;

	private TempBlocks() {
	}

	public static SavedDataType<TempBlockData> type() {
		return TYPE;
	}

	/**
	 * Places a temporary block. Returns false (and changes nothing) when the budget is empty, the chunk is not loaded,
	 * the actor is under spawn protection, the target cannot be replaced, or a temporary change already exists there.
	 */
	public static boolean place(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState state,
			int durationTicks, CastBudget budget) {
		if (budget != null && !budget.spend(1)) {
			return false;
		}
		if (!level.isLoaded(pos)) {
			return false;
		}
		if (actor != null && level.getServer().isUnderSpawnProtection(level, pos, actor)) {
			return false;
		}
		BlockState original = level.getBlockState(pos);
		if (!original.canBeReplaced()) {
			return false;
		}
		TempBlockData data = data(level.getServer());
		Identifier dim = level.dimension().identifier();
		if (data.entries.stream().anyMatch(e -> e.dimension().equals(dim) && e.pos().equals(pos))) {
			return false;
		}
		level.setBlock(pos, state, FLAGS);
		data.add(new TempBlockData.Entry(dim, pos.immutable(), state, original,
				level.getGameTime() + Math.max(0, durationTicks)));
		return true;
	}

	/**
	 * Restores expired temporary blocks. Call every second from the server tick. Entries whose chunk is not loaded
	 * stay in the save and are restored on a later call. A block the player has changed since is left alone.
	 */
	public static void tick(MinecraftServer server) {
		TempBlockData data = data(server);
		List<TempBlockData.Entry> done = new ArrayList<>();
		for (TempBlockData.Entry e : data.entries()) {
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, e.dimension()));
			if (level == null) {
				done.add(e);
				continue;
			}
			if (level.getGameTime() < e.expiresGameTime() || !level.isLoaded(e.pos())) {
				continue;
			}
			if (level.getBlockState(e.pos()).equals(e.placed())) {
				level.setBlock(e.pos(), e.original(), FLAGS);
			}
			done.add(e);
		}
		done.forEach(data::remove);
	}

	/** Immediately restores specific temporary blocks if they still match what was placed (used by Freeze thaw). */
	public static int restorePositionsNow(ServerLevel level, Collection<BlockPos> positions) {
		if (positions == null || positions.isEmpty()) {
			return 0;
		}
		TempBlockData data = data(level.getServer());
		Identifier dim = level.dimension().identifier();
		List<TempBlockData.Entry> done = new ArrayList<>();
		int restored = 0;
		for (TempBlockData.Entry e : data.entries()) {
			if (!e.dimension().equals(dim) || !positions.contains(e.pos())) {
				continue;
			}
			if (level.isLoaded(e.pos()) && level.getBlockState(e.pos()).equals(e.placed())) {
				level.setBlock(e.pos(), e.original(), FLAGS);
				restored++;
			}
			done.add(e);
		}
		done.forEach(data::remove);
		return restored;
	}

	/** Immediately restores matching temporary blocks within {@code radius} of {@code center} (used by ThawHook). */
	public static int restoreInRadius(ServerLevel level, BlockPos center, double radius, Predicate<BlockState> matcher) {
		TempBlockData data = data(level.getServer());
		Identifier dim = level.dimension().identifier();
		double rSq = radius * radius;
		List<TempBlockData.Entry> done = new ArrayList<>();
		int restored = 0;
		for (TempBlockData.Entry e : data.entries()) {
			if (!e.dimension().equals(dim) || !matcher.test(e.placed())) {
				continue;
			}
			if (e.pos().distSqr(center) > rSq) {
				continue;
			}
			if (level.isLoaded(e.pos()) && level.getBlockState(e.pos()).equals(e.placed())) {
				level.setBlock(e.pos(), e.original(), FLAGS);
				restored++;
			}
			done.add(e);
		}
		done.forEach(data::remove);
		return restored;
	}

	/** Number of temporary changes still saved. Used by tests. */
	public static int pendingCount(MinecraftServer server) {
		return data(server).entries().size();
	}

	private static TempBlockData data(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}
}
