package com.magearena.core;

import com.magearena.config.ConfigManager;
import com.magearena.net.ManaSync;
import com.magearena.spell.ManaMath;
import net.minecraft.server.level.ServerPlayer;

/** Reads and writes mana on the player's persistent data (spec 02 2.1). Every write syncs the HUD. */
public final class PlayerMana {
	private PlayerMana() {
	}

	/**
	 * Max mana for this player. The armor bonus (spec 08, Arcane Rank) is not implemented yet, so it is 0 here.
	 * See CONTEXT.md open question.
	 */
	public static int maxMana(ServerPlayer player) {
		int armorBonus = 0; // Arcane Rank armor bonus (spec 08) is not implemented in S01.
		return ManaMath.maxMana(ConfigManager.get().mana.baseMax, armorBonus, ConfigManager.get().mana.cap);
	}

	public static int mana(ServerPlayer player) {
		return ManaMath.clamp(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).mana(), 0, maxMana(player));
	}

	/** Sets mana (clamped to the player's max), saves it and syncs the HUD. */
	public static void setMana(ServerPlayer player, int value) {
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		int clamped = ManaMath.clamp(value, 0, maxMana(player));
		player.setAttached(MageAttachments.PLAYER_DATA, data.withMana(clamped));
		ManaSync.send(player);
	}
}
