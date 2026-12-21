package com.magearena.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Small mana bar at the bottom-left of the hotbar (spec 02 2.1). Client only; not runtime-tested yet. */
public final class ManaHud implements HudElement {
	/** Pixel layout. Proposal: the spec gives a "small" bar without a size. */
	private static final int X = 6;
	private static final int BAR_WIDTH = 60;
	private static final int BAR_HEIGHT = 4;
	private static final int BOTTOM_OFFSET = 24;
	private static final int BACKGROUND = 0xAA000000;
	private static final int FILL = 0xFF3F7CFF;
	private static final int LABEL = 0xFFB0C8FF;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		if (!ClientMana.known() || ClientMana.max() <= 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		int y = mc.getWindow().getGuiScaledHeight() - BOTTOM_OFFSET;
		int mana = Math.max(0, Math.min(ClientMana.mana(), ClientMana.max()));
		int filled = BAR_WIDTH * mana / ClientMana.max();
		graphics.fill(X - 1, y - 1, X + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, BACKGROUND);
		graphics.fill(X, y, X + filled, y + BAR_HEIGHT, FILL);
		graphics.text(mc.font, Component.translatable("mage_arena.hud.mana", mana, ClientMana.max()), X, y - 11, LABEL, true);
	}
}
