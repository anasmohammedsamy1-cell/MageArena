package com.magearena.voice;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Microphone icon above the mana bar (spec 03 mic icon states). Drawn with rectangles so no texture is needed.
 * States: OFF (grey, muted or not consented), IDLE (green), HEARING or just heard (bright flash), UNAVAILABLE (red).
 */
public final class VoiceHud implements HudElement {
	private static final int X = 6;
	private static final int BOTTOM_OFFSET = 40;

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
		if (c.muted()) {
			color = 0xFF777777;
			label = "mage_arena.voice.hud.muted";
		} else if (c.justHeard()) {
			color = 0xFFFFFFFF;
			label = "mage_arena.voice.hud.heard";
		} else {
			switch (state) {
				case IDLE -> { color = 0xFF3FD06A; label = "mage_arena.voice.hud.listening"; }
				case HEARING -> { color = 0xFFFFD23F; label = "mage_arena.voice.hud.hearing"; }
				case UNAVAILABLE -> { color = 0xFFE04848; label = "mage_arena.voice.hud.unavailable"; }
				default -> { color = 0xFF777777; label = "mage_arena.voice.hud.off"; }
			}
		}
		int y = mc.getWindow().getGuiScaledHeight() - BOTTOM_OFFSET;
		// Mic: capsule body, stand and base.
		graphics.fill(X + 2, y, X + 6, y + 6, color);
		graphics.fill(X, y + 3, X + 8, y + 4, color);
		graphics.fill(X + 3, y + 6, X + 5, y + 8, color);
		graphics.fill(X + 1, y + 8, X + 7, y + 9, color);
		if (state == VoiceEngine.State.UNAVAILABLE || c.muted()) {
			graphics.fill(X - 1, y + 9, X + 9, y + 10, 0xFFFF0000);
		}
		graphics.text(mc.font, Component.translatable(label), X + 12, y + 1, color, true);
	}
}
