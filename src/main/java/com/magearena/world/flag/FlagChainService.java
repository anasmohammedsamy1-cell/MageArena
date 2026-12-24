package com.magearena.world.flag;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.world.MageArenaWorldData;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import java.util.List;
import java.util.function.Predicate;

/**
 * Generates and persists the deterministic 5-flag dungeon chain on first world load.
 * Uses {@code ServerLevel.getRespawnData().pos()} and {@code findClosestBiome3d(...)} (verified MC 26.4.1).
 */
public final class FlagChainService {
	private FlagChainService() {
	}

	/** Ensures the world's 5 flag sites are generated once and persisted in {@link MageArenaWorldData}. */
	public static List<FlagSite> ensureInitialized(MinecraftServer server) {
		MageArenaWorldData data = MageArenaWorldData.get(server);
		if (data.isInitialized() && data.flagSites().size() == FlagDefinition.ALL.size()) {
			return data.flagSites();
		}
		ServerLevel overworld = server.overworld();
		long seed = overworld.getSeed();
		BlockPos spawn = overworld.getRespawnData().pos();
		MageArenaConfig.World w = ConfigManager.get().world;

		FlagChainMath.ChainParams params = new FlagChainMath.ChainParams(
				w.flagFirstMinDistance,
				w.flagFirstMaxDistance,
				w.flagSpacing,
				w.flagSpacingVariance,
				w.netherFlagCount,
				w.netherFlagMinDistance,
				w.netherFlagMaxDistance,
				w.biomeSearchRadius,
				w.biomeSearchStep);

		List<FlagSite> sites = FlagChainMath.generateChain(
				seed, spawn.getX(), spawn.getY(), spawn.getZ(), params,
				(flagIndex, dimId, targetX, targetZ, radius, step) ->
						findBiome(server, flagIndex, dimId, targetX, targetZ, radius, step));
		data.setFlagChain(seed, sites);
		MageArena.LOGGER.info("Initialized deterministic 5-flag chain for seed {} ({} sites)", seed, sites.size());
		return sites;
	}

	private static FlagChainMath.BiomeMatch findBiome(MinecraftServer server, int flagIndex,
			String dimId, int targetX, int targetZ, int radius, int step) {
		boolean isNether = FlagDefinition.NETHER_ID.equals(dimId);
		ServerLevel level = server.getLevel(isNether ? Level.NETHER : Level.OVERWORLD);
		if (level == null) {
			return null;
		}
		Predicate<Holder<Biome>> matcher = predicateForFlag(flagIndex, isNether);
		int searchY = isNether ? 64 : 68;
		int verticalStep = isNether ? 16 : 64;
		BlockPos start = new BlockPos(targetX, searchY, targetZ);
		try {
			Pair<BlockPos, Holder<Biome>> hit = level.findClosestBiome3d(matcher, start, radius, step, verticalStep);
			if (hit == null && flagIndex == 5 && !isNether) {
				// Spec 11.4 fallback: widen to any forest if dark_forest wasn't found inside the search radius.
				hit = level.findClosestBiome3d(b -> b.is(BiomeTags.IS_FOREST), start, radius, step, verticalStep);
			}
			if (hit == null) {
				return null;
			}
			BlockPos pos = hit.getFirst();
			Identifier biomeId = hit.getSecond().unwrapKey().map(k -> k.identifier()).orElse(Identifier.fromNamespaceAndPath("minecraft", "unknown"));
			int surfaceY = isNether ? Math.max(48, Math.min(96, pos.getY())) : Math.max(64, pos.getY());
			return new FlagChainMath.BiomeMatch(pos.getX(), surfaceY, pos.getZ(), biomeId.toString());
		} catch (RuntimeException ex) {
			MageArena.LOGGER.debug("Biome search fallback for flag {}: {}", flagIndex, ex.getMessage());
			return null;
		}
	}

	private static Predicate<Holder<Biome>> predicateForFlag(int flagIndex, boolean isNether) {
		if (isNether) {
			return b -> b.is(Biomes.NETHER_WASTES) || b.is(Biomes.BASALT_DELTAS) || b.is(Biomes.CRIMSON_FOREST);
		}
		return switch (flagIndex) {
			case 1 -> b -> b.is(BiomeTags.IS_FOREST);
			case 2 -> b -> b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP);
			case 3 -> b -> b.is(Biomes.DRIPSTONE_CAVES) || b.is(Biomes.LUSH_CAVES) || b.is(Biomes.DEEP_DARK);
			case 5 -> b -> b.is(Biomes.DARK_FOREST) || b.is(Biomes.PALE_GARDEN);
			default -> b -> b.is(BiomeTags.IS_OVERWORLD);
		};
	}
}
