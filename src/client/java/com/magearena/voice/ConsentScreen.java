package com.magearena.voice;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * First-run consent (spec 03): the mic is needed for casting; nothing is recorded or sent. Shown once; the answer
 * is stored in {@link VoiceSettings}. "Not now" leaves casting unavailable and the game still runs.
 */
public final class ConsentScreen extends Screen {
	private final Screen parent;

	public ConsentScreen(Screen parent) {
		super(Component.translatable("mage_arena.voice.consent.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int cx = width / 2;
		int y = height / 2 + 30;
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.voice.consent.allow"), b -> {
			VoiceSettings.setConsent(VoiceSettings.Consent.GRANTED);
			VoiceController.get().start();
			onClose();
		}).bounds(cx - 105, y, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.voice.consent.decline"), b -> {
			VoiceSettings.setConsent(VoiceSettings.Consent.DECLINED);
			onClose();
		}).bounds(cx + 5, y, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int cx = width / 2;
		int y = height / 2 - 50;
		centered(graphics, title, cx, y, 0xFFFFFFFF);
		centered(graphics, Component.translatable("mage_arena.voice.consent.line1"), cx, y + 20, 0xFFDDDDDD);
		centered(graphics, Component.translatable("mage_arena.voice.consent.line2"), cx, y + 32, 0xFFDDDDDD);
		centered(graphics, Component.translatable("mage_arena.voice.consent.line3"), cx, y + 44, 0xFFDDDDDD);
	}

	private void centered(GuiGraphicsExtractor graphics, Component text, int cx, int y, int color) {
		graphics.text(font, text, cx - font.width(text) / 2, y, color, true);
	}

	@Override
	public void onClose() {
		// Esc or "Not now" both count as an answer, so the screen is not shown again on the next tick.
		if (VoiceSettings.consent() == VoiceSettings.Consent.UNSET) {
			VoiceSettings.setConsent(VoiceSettings.Consent.DECLINED);
		}
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
