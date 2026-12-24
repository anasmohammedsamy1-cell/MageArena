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
		boolean clearedOnce) {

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
			Codec.BOOL.optionalFieldOf("cleared_once", false).forGetter(FlagSite::clearedOnce)
	).apply(i, FlagSite::new));

	public FlagSite withPlaced(boolean placed) {
		return new FlagSite(index, id, dimensionId, x, y, z, biomeId, biomeFallback, placed, clearedOnce);
	}

	public FlagSite withClearedOnce(boolean cleared) {
		return new FlagSite(index, id, dimensionId, x, y, z, biomeId, biomeFallback, structurePlaced, cleared);
	}
}
