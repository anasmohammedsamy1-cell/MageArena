package com.magearena.voice;

import com.magearena.MageArena;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Microphone icon above the mana bar (spec 03 mic icon states).
 * Uses the 16x16 pixel-art sprites {@code textures/gui/mic_*.png}; voice logic is unchanged.
 */
public final class VoiceHud implements HudElement {
	private static final Identifier MIC_OFF = icon("off");
	private static final Identifier MIC_LISTENING = icon("listening");
	private static final Identifier MIC_HEARING = icon("hearing");
	private static final Identifier MIC_HEARD = icon("heard");
	private static final Identifier MIC_MUTED = icon("muted");
	private static final Identifier MIC_UNAVAILABLE = icon("unavailable");

	private static final int X = 4;
	private static final int BOTTOM_OFFSET = 44;
	private static final int ICON_SIZE = 12;
	private static final int TEX_SIZE = 16;

	private static Identifier icon(String state) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/gui/mic_" + state + ".png");
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		VoiceController c = VoiceController.get();
		VoiceEngine.State state = c.state();
		int color;
		String label;
		Identifier tex;
		if (c.muted()) {
			color = 0xFF777777;
			label = "mage_arena.voice.hud.muted";
			tex = MIC_MUTED;
			graphics.blit(GuiPipeline.TEXTURED, tex, X, mc.getWindow().getGuiScaledHeight() - BOTTOM_OFFSET, 0.0F, 0.0F,
					ICON_SIZE, ICON_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE);
			graphics.text(mc.font, Component.translatable(label), X + ICON_SIZE + 3,
					mc.getWindow().getGuiScaledHeight() - BOTTOM_OFFSET + 2, color, true);
			return;
		}
		int y = mc.getWindow().getGuiScaledHeight() - BOTTOM_OFFSET;
		if (c.isWormArmed()) {
			color = 0xFF5CE1E6;
			tex = c.justHeard() ? MIC_HEARD : MIC_HEARING;
			graphics.blit(GuiPipeline.TEXTURED, tex, X, y, 0.0F, 0.0F,
					ICON_SIZE, ICON_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE);
			graphics.text(mc.font, Component.translatable("mage_arena.voice.hud.worm_armed", c.wormRemainingSeconds()),
					X + ICON_SIZE + 3, y + 2, color, true);
			return;
		}
		if (c.justHeard()) {
			color = 0xFFFFFFFF;
			label = "mage_arena.voice.hud.heard";
			tex = MIC_HEARD;
		} else {
			switch (state) {
				case IDLE -> { color = 0xFF3FD06A; label = "mage_arena.voice.hud.listening"; tex = MIC_LISTENING; }
				case HEARING -> { color = 0xFFFFD23F; label = "mage_arena.voice.hud.hearing"; tex = MIC_HEARING; }
				case UNAVAILABLE -> { color = 0xFFE04848; label = "mage_arena.voice.hud.unavailable"; tex = MIC_UNAVAILABLE; }
				default -> { color = 0xFF777777; label = "mage_arena.voice.hud.off"; tex = MIC_OFF; }
			}
		}
		graphics.blit(GuiPipeline.TEXTURED, tex, X, y, 0.0F, 0.0F,
				ICON_SIZE, ICON_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE);
		graphics.text(mc.font, Component.translatable(label), X + ICON_SIZE + 3, y + 2, color, true);
	}
}
