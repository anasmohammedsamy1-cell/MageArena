package com.magearena.world.build;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * Durable, immutable snapshot of a scheduled placement job. The remaining operations are saved in
 * {@link com.magearena.world.MageArenaWorldData}; no ServerLevel or chunk reference is persisted.
 */
public record PlacementJobState(
		String jobName,
		String dimensionId,
		int flagIndex,
		BlockPos origin,
		List<BlockOp> remainingOps) {

	public static final Codec<PlacementJobState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("job_name").forGetter(PlacementJobState::jobName),
			Codec.STRING.fieldOf("dimension_id").forGetter(PlacementJobState::dimensionId),
			Codec.INT.fieldOf("flag_index").forGetter(PlacementJobState::flagIndex),
			BlockPos.CODEC.fieldOf("origin").forGetter(PlacementJobState::origin),
			BlockOp.CODEC.listOf().fieldOf("remaining_ops").forGetter(PlacementJobState::remainingOps)
	).apply(i, PlacementJobState::new));

	public PlacementJobState {
		jobName = java.util.Objects.requireNonNull(jobName, "jobName");
		dimensionId = java.util.Objects.requireNonNull(dimensionId, "dimensionId");
		origin = java.util.Objects.requireNonNull(origin, "origin").immutable();
		remainingOps = List.copyOf(remainingOps);
	}

	public PlacementJobState withRemainingOps(List<BlockOp> nextRemainingOps) {
		return new PlacementJobState(jobName, dimensionId, flagIndex, origin, nextRemainingOps);
	}
}
