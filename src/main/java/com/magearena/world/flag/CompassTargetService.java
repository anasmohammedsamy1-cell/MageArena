package com.magearena.world.flag;

import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.world.MageArenaWorldData;
import net.minecraft.server.level.ServerPlayer;

/**
 * Target resolution service for the Flag Compass and Nether Flag Compass (items arrive in S13, spec 08).
 */
public final class CompassTargetService {
	private CompassTargetService() {
	}

	public static FlagChainMath.CompassResolution resolveFlagCompass(ServerPlayer player) {
		return resolve(player, false);
	}

	public static FlagChainMath.CompassResolution resolveNetherFlagCompass(ServerPlayer player) {
		return resolve(player, true);
	}

	private static FlagChainMath.CompassResolution resolve(ServerPlayer player, boolean netherOnly) {
		if (player == null || player.level().getServer() == null) {
			return new FlagChainMath.CompassResolution(
					FlagChainMath.CompassResolution.Status.UNAVAILABLE, -1, "", "", 0, 0, 0);
		}
		MageArenaWorldData worldData = MageArenaWorldData.get(player.level().getServer());
		if (!worldData.isInitialized()) {
			FlagChainService.ensureInitialized(player.level().getServer());
		}
		PlayerMageData playerData = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		String dimId = player.level().dimension().identifier().toString();
		return FlagChainMath.resolveCompassTarget(worldData.flagSites(), playerData.flagProgress(), dimId, netherOnly);
	}
}
