package com.magearena.world.flag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Persisted location and generation status for one Flag Dungeon site.
 */
public record FlagSite(
		int index,
		String id,
		String dimensionId,
		int x,
		int y,
		int z,
		String biomeId,
		boolean biomeFallback,
		boolean structurePlaced,
		boolean clearedOnce,
		String placementState,
		String structureId) {

	public static final String STATE_UNPLACED = "UNPLACED";
	public static final String STATE_PLACING = "PLACING";
	public static final String STATE_PLACED = "PLACED";

	public static final Codec<FlagSite> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("index").forGetter(FlagSite::index),
			Codec.STRING.fieldOf("id").forGetter(FlagSite::id),
			Codec.STRING.fieldOf("dimension_id").forGetter(FlagSite::dimensionId),
			Codec.INT.fieldOf("x").forGetter(FlagSite::x),
			Codec.INT.fieldOf("y").forGetter(FlagSite::y),
			Codec.INT.fieldOf("z").forGetter(FlagSite::z),
			Codec.STRING.optionalFieldOf("biome_id", "unknown").forGetter(FlagSite::biomeId),
			Codec.BOOL.optionalFieldOf("biome_fallback", false).forGetter(FlagSite::biomeFallback),
			Codec.BOOL.optionalFieldOf("structure_placed", false).forGetter(FlagSite::structurePlaced),
			Codec.BOOL.optionalFieldOf("cleared_once", false).forGetter(FlagSite::clearedOnce),
			Codec.STRING.optionalFieldOf("placement_state", "").forGetter(FlagSite::placementState),
			Codec.STRING.optionalFieldOf("structure_id", "").forGetter(FlagSite::structureId)
	).apply(i, FlagSite::new));

	public FlagSite {
		if (placementState == null || placementState.isEmpty()) {
			placementState = structurePlaced ? STATE_PLACED : STATE_UNPLACED;
		}
		if (STATE_PLACED.equals(placementState)) {
			structurePlaced = true;
		}
		structureId = structureId == null ? "" : structureId;
	}

	/** Legacy 10-arg constructor kept for FlagChainMath and existing tests. */
	public FlagSite(int index, String id, String dimensionId, int x, int y, int z,
			String biomeId, boolean biomeFallback, boolean structurePlaced, boolean clearedOnce) {
		this(index, id, dimensionId, x, y, z, biomeId, biomeFallback, structurePlaced, clearedOnce,
				structurePlaced ? STATE_PLACED : STATE_UNPLACED, "");
	}

	public boolean isPlaced() {
		return structurePlaced || STATE_PLACED.equals(placementState);
	}

	public boolean isPlacing() {
		return STATE_PLACING.equals(placementState);
	}

	public FlagSite withPlaced(boolean placed) {
		return new FlagSite(index, id, dimensionId, x, y, z, biomeId, biomeFallback, placed, clearedOnce,
				placed ? STATE_PLACED : STATE_UNPLACED, structureId);
	}

	public FlagSite withPlacement(String nextState, String nextStructureId, int resolvedY) {
		boolean placed = STATE_PLACED.equals(nextState);
		return new FlagSite(index, id, dimensionId, x, resolvedY, z, biomeId, biomeFallback, placed, clearedOnce,
				nextState, nextStructureId == null ? structureId : nextStructureId);
	}

	public FlagSite withClearedOnce(boolean cleared) {
		return new FlagSite(index, id, dimensionId, x, y, z, biomeId, biomeFallback, structurePlaced, cleared,
				placementState, structureId);
	}
}
