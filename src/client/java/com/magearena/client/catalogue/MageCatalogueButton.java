package com.magearena.client.catalogue;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Injects the "Mage Items" button into the survival inventory screen using Fabric's
 * supported {@link ScreenEvents#AFTER_INIT} hook (no mixin): the official idiom adds the
 * widget via {@link Screens#getWidgets(Screen)}, which renders and activates buttons.
 *
 * <p>Duplicate-safe: screens re-init on resize/return, so the widget list is scanned for
 * an existing catalogue button (matched by translation key) before adding another.
 */
public final class MageCatalogueButton {
	public static final String BUTTON_KEY = "gui.mage_arena.catalogue.button";

	private MageCatalogueButton() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			// Survival inventory only (exact class; creative inventory is a different screen).
			if (screen.getClass() != InventoryScreen.class) {
				return;
			}
			install(client, screen, scaledWidth);
		});
	}

	private static void install(Minecraft client, Screen screen, int scaledWidth) {
		for (AbstractWidget widget : Screens.getWidgets(screen)) {
			if (widget instanceof Button button
					&& button.getMessage().getContents() instanceof TranslatableContents contents
					&& BUTTON_KEY.equals(contents.getKey())) {
				return; // already installed on this screen instance
			}
		}
		int buttonW = 104;
		int x = Math.max(8, scaledWidth / 2 - 92 - buttonW - 6);
		Button button = Button.builder(Component.translatable(BUTTON_KEY), b ->
				client.setScreenAndShow(new MageCatalogueScreen(screen)))
				.bounds(x, 8, buttonW, 20)
				.build();
		Screens.getWidgets(screen).add(button);
	}
}
