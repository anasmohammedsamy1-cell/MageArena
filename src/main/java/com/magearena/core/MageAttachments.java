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

	private MageAttachments() {
	}

	/** Forces class initialization so the attachment is registered before any player loads. */
	public static void register() {
		MageArena.LOGGER.debug("Registered attachment {}", PLAYER_DATA);
	}
}
