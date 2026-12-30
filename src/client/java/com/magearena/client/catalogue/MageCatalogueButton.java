package com.magearena.client.catalogue;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Adds a duplicate-safe native Minecraft "Mage Items" button to the Survival inventory screen
 * ({@link InventoryScreen}) that opens the browse-only {@link MageCatalogueScreen}.
 *
 * <p>Anchored cleanly below the standard 176x166 inventory frame so it never overlaps the armor
 * slots, crafting grid, hotbar, or Recipe Book side panel.
 */
public final class MageCatalogueButton {
	public static final String BUTTON_KEY = "mage_arena.catalogue.open_button";
	private static final int BUTTON_WIDTH = 86;
	private static final int BUTTON_HEIGHT = 18;
	private static final int INVENTORY_HALF_HEIGHT = 83;
	private static final int VERTICAL_GAP = 4;

	private MageCatalogueButton() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof InventoryScreen)) {
				return;
			}
			List<AbstractWidget> widgets = Screens.getWidgets(screen);
			Component label = Component.translatable(BUTTON_KEY);
			for (AbstractWidget widget : widgets) {
				if (widget instanceof Button && widget.getMessage().equals(label)) {
					return;
				}
			}
			int x = (scaledWidth - BUTTON_WIDTH) / 2;
			int y = Math.min(scaledHeight - BUTTON_HEIGHT - 2,
					scaledHeight / 2 + INVENTORY_HALF_HEIGHT + VERTICAL_GAP);
			if (y < 2) {
				y = 2;
			}
			widgets.add(Button.builder(label, button ->
							client.setScreenAndShow(new MageCatalogueScreen(screen)))
					.bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
					.build());
		});
	}
}
