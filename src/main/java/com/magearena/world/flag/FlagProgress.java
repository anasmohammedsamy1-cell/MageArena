package com.magearena.world.flag;

import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import net.minecraft.server.level.ServerPlayer;

/**
 * Per-player flag progression backed by {@link PlayerMageData#flagProgress()} (copied on death & persisted).
 */
public final class FlagProgress {
	private FlagProgress() {
	}

	public static boolean hasFlag(ServerPlayer player, int flagIndex) {
		if (player == null) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		return data.flagProgress().getOrDefault(FlagDefinition.progressKey(flagIndex), 0) > 0;
	}

	public static boolean canEnter(ServerPlayer player, int flagIndex) {
		if (flagIndex <= 1) {
			return true;
		}
		if (player == null) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		return FlagChainMath.canEnterDungeon(flagIndex, data.flagProgress());
	}

	public static boolean grantFlag(ServerPlayer player, int flagIndex) {
		if (player == null || flagIndex < 1 || flagIndex > FlagDefinition.ALL.size()) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		String key = FlagDefinition.progressKey(flagIndex);
		if (data.flagProgress().getOrDefault(key, 0) > 0) {
			return false;
		}
		player.setAttached(MageAttachments.PLAYER_DATA, data.withFlagProgress(key, 1));
		com.magearena.items.CompassItems.refreshPlayer(player);
		return true;
	}

	public static void resetAll(ServerPlayer player) {
		if (player == null) {
			return;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		player.setAttached(MageAttachments.PLAYER_DATA, data.withoutFlags());
		com.magearena.items.CompassItems.refreshPlayer(player);
	}

	public static int countCaptured(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		int count = 0;
		for (int i = 1; i <= FlagDefinition.ALL.size(); i++) {
			if (data.flagProgress().getOrDefault(FlagDefinition.progressKey(i), 0) > 0) {
				count++;
			}
		}
		return count;
	}
}
