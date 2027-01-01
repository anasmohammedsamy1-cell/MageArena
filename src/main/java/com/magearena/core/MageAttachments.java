package com.magearena.core;

import com.magearena.MageArena;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;

/** Fabric Data Attachments registered by the mod. Attached to players, saved with the player, copied on death. */
public final class MageAttachments {
	public static final AttachmentType<PlayerMageData> PLAYER_DATA = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "player_data"),
			builder -> builder
					.initializer(() -> PlayerMageData.EMPTY)
					.persistent(PlayerMageData.CODEC)
					.copyOnDeath());

	public static final AttachmentType<PlayerSoupData> SOUP_DATA = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "soup_data"),
			builder -> builder
					.initializer(() -> PlayerSoupData.EMPTY)
					.persistent(PlayerSoupData.CODEC));

	public static final AttachmentType<NpcPlayerData> NPC_DATA = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "npc_data"),
			builder -> builder
					.initializer(() -> NpcPlayerData.EMPTY)
					.persistent(NpcPlayerData.CODEC)
					.copyOnDeath());

	public static final AttachmentType<VillagerTradeData> VILLAGER_TRADE_DATA = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "villager_trade_data"),
			builder -> builder
					.initializer(() -> VillagerTradeData.EMPTY)
					.persistent(VillagerTradeData.CODEC));

	public static final AttachmentType<com.magearena.companion.CompanionPlayerData> COMPANION_DATA = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "companion_data"),
			builder -> builder
					.initializer(() -> com.magearena.companion.CompanionPlayerData.EMPTY)
					.persistent(com.magearena.companion.CompanionPlayerData.CODEC)
					.copyOnDeath());

	private MageAttachments() {
	}

	/** Forces class initialization so the attachment is registered before any player loads. */
	public static void register() {
		MageArena.LOGGER.debug("Registered attachments {}, {}, {}, {}, {}",
				PLAYER_DATA, SOUP_DATA, NPC_DATA, VILLAGER_TRADE_DATA, COMPANION_DATA);
	}
}
