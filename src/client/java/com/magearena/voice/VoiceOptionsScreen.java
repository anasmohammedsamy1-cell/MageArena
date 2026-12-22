package com.magearena.voice;

import com.magearena.MageArena;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Voice options (spec 03): master mute, input device, and a way back to the consent screen if the player declined.
 * Opened from the options menu or with {@code /mage voice}. Changes take effect when the screen closes.
 */
public final class VoiceOptionsScreen extends Screen {
	private final Screen parent;
	private final List<String> devices = new ArrayList<>();
	private int deviceIndex;
	private Button muteButton;
	private Button deviceButton;

	public VoiceOptionsScreen(Screen parent) {
		super(Component.translatable("mage_arena.voice.options.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		devices.clear();
		devices.add(""); // system default
		// Every capture mixer Java sees (not only the ones that accept 16 kHz): /mage voice is the place to check them.
		devices.addAll(MicCapture.captureMixerNames());
		MageArena.LOGGER.info("Voice options: capture mixers seen by Java: {}", devices);
		String current = VoiceSettings.device();
		deviceIndex = Math.max(0, devices.indexOf(current));

		int cx = width / 2;
		int y = height / 2 - 42;
		muteButton = addRenderableWidget(Button.builder(muteLabel(), b -> {
			VoiceSettings.setMuted(!VoiceSettings.muted());
			b.setMessage(muteLabel());
		}).bounds(cx - 100, y, 200, 20).build());
		deviceButton = addRenderableWidget(Button.builder(deviceLabel(), b -> {
			deviceIndex = (deviceIndex + 1) % devices.size();
			VoiceSettings.setDevice(devices.get(deviceIndex));
			b.setMessage(deviceLabel());
		}).bounds(cx - 100, y + 26, 200, 20).build());
		addRenderableWidget(Button.builder(sensitivityLabel(), b -> {
			VoiceSettings.setSensitivity(VoiceSettings.sensitivity().next());
			b.setMessage(sensitivityLabel());
		}).bounds(cx - 100, y + 52, 200, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.voice.options.redo_consent"), b -> {
			minecraft.setScreenAndShow(new ConsentScreen(this));
		}).bounds(cx - 100, y + 78, 200, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(cx - 100, y + 110, 200, 20).build());
	}

	private Component muteLabel() {
		return Component.translatable("mage_arena.voice.options.mute",
				Component.translatable(VoiceSettings.muted() ? "options.on" : "options.off"));
	}

	private Component deviceLabel() {
		String name = devices.isEmpty() || devices.get(deviceIndex).isEmpty()
				? Component.translatable("mage_arena.voice.options.default_device").getString()
				: devices.get(deviceIndex);
		return Component.translatable("mage_arena.voice.options.device", name);
	}

	private Component sensitivityLabel() {
		return Component.translatable("mage_arena.voice.options.sensitivity",
				Component.translatable(VoiceSettings.sensitivity().translationKey()));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		Component t = title;
		graphics.text(font, t, width / 2 - font.width(t) / 2, height / 2 - 62, 0xFFFFFFFF, true);
	}

	@Override
	public void onClose() {
		VoiceController.get().restart();
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
