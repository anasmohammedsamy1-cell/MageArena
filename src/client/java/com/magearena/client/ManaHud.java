package com.magearena.client;

import com.magearena.MageArena;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Small mana bar at the bottom-left of the hotbar (spec 02 2.1).
 * Uses the classic pixel-art textures {@code textures/gui/mana_bar_bg.png} (64x8) and
 * {@code textures/gui/mana_bar_fill.png} (60x4); replace either PNG at the same path & size to override.
 */
public final class ManaHud implements HudElement {
	private static final Identifier BAR_BG =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/gui/mana_bar_bg.png");
	private static final Identifier BAR_FILL =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/gui/mana_bar_fill.png");

	private static final int X = 6;
	private static final int BG_WIDTH = 64;
	private static final int BG_HEIGHT = 8;
	private static final int BAR_WIDTH = 60;
	private static final int BAR_HEIGHT = 4;
	private static final int BOTTOM_OFFSET = 24;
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
		graphics.blit(RenderPipelines.GUI_TEXTURED, BAR_BG, X - 2, y - 2, 0.0F, 0.0F,
				BG_WIDTH, BG_HEIGHT, BG_WIDTH, BG_HEIGHT);
		if (filled > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, BAR_FILL, X, y, 0.0F, 0.0F,
					filled, BAR_HEIGHT, filled, BAR_HEIGHT, BAR_WIDTH, BAR_HEIGHT);
		}
		graphics.text(mc.font, Component.translatable("mage_arena.hud.mana", mana, ClientMana.max()), X, y - 12, LABEL, true);
	}
}
