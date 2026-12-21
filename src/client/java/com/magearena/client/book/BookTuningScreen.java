package com.magearena.client.book;

import com.magearena.MageArena;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * Dev-build side panel to move the Spell Book and the first-person hand live. It sits on the right, and the
 * background is not dimmed, so the book stays visible while you edit. Pages: book, camera and hand, calibration and
 * debug switches. Values are session-only until "Save as defaults".
 */
public final class BookTuningScreen extends Screen {
	private static final int PANEL_WIDTH = 240;
	private static final int ROW_HEIGHT = 20;
	private static final int TOP = 40;
	private static final int TOGGLE_ROWS = 8;
	private final Screen parent;
	private int page;

	public BookTuningScreen(Screen parent) {
		super(Component.translatable("mage_arena.book.tune.title"));
		this.parent = parent;
	}

	private int panelX() {
		return width - PANEL_WIDTH - 8;
	}

	@Override
	protected void init() {
		int px = panelX();
		boolean togglesPage = page == BookTuning.paramPageCount();
		List<BookTuning.Param> rows = BookTuning.page(page);
		int rowCount = togglesPage ? TOGGLE_ROWS : rows.size();
		for (int i = 0; i < rows.size(); i++) {
			BookTuning.Param p = rows.get(i);
			int y = TOP + i * ROW_HEIGHT;
			addRenderableWidget(Button.builder(Component.literal("-"), b -> BookTuning.adjust(p, -1))
					.bounds(px + 196, y, 18, 18).build());
			addRenderableWidget(Button.builder(Component.literal("+"), b -> BookTuning.adjust(p, 1))
					.bounds(px + 218, y, 18, 18).build());
		}
		if (togglesPage) {
			addToggle(px, TOP, 0, () -> BookDiagnostics.overlay, v -> BookDiagnostics.overlay = v);
			addToggle(px, TOP + ROW_HEIGHT, 1, () -> BookDiagnostics.triad, v -> BookDiagnostics.triad = v);
			addToggle(px, TOP + 2 * ROW_HEIGHT, 2, () -> BookDiagnostics.vanillaHand, v -> BookDiagnostics.vanillaHand = v);
			addToggle(px, TOP + 3 * ROW_HEIGHT, 3, () -> BookDiagnostics.calibrationMarker,
					v -> BookDiagnostics.calibrationMarker = v);
			addToggle(px, TOP + 4 * ROW_HEIGHT, 4, () -> BookDiagnostics.hideHand, v -> BookDiagnostics.hideHand = v);
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.reset_hand"),
					b -> BookTuning.resetHand()).bounds(px + 150, TOP + 5 * ROW_HEIGHT, 84, 18).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preset_a"),
					b -> BookTuning.applyPreset(BookTuning.presetA())).bounds(px + 6, TOP + 6 * ROW_HEIGHT, 70, 18).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preset_b"),
					b -> BookTuning.applyPreset(BookTuning.presetB())).bounds(px + 80, TOP + 6 * ROW_HEIGHT, 70, 18).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preset_final"),
					b -> BookTuning.applyPreset(BookTuning.presetFinal())).bounds(px + 154, TOP + 6 * ROW_HEIGHT, 70, 18).build());
			boolean spinOn = BookTuning.get(BookTuning.Param.HAND_SPIN_ON) >= 0.5;
			addRenderableWidget(Button.builder(Component.translatable(spinOn
							? "mage_arena.book.tune.spin_on" : "mage_arena.book.tune.spin_off"),
					b -> {
						BookTuning.set(BookTuning.Param.HAND_SPIN_ON, spinOn ? 0.0 : 1.0);
						rebuildWidgets();
					}).bounds(px + 6, TOP + 7 * ROW_HEIGHT, 228, 18).build());
		}
		int bottom = TOP + rowCount * ROW_HEIGHT + 8;
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.prev"), b -> {
			page = Math.max(0, page - 1);
			rebuildWidgets();
		}).bounds(px + 6, bottom, 70, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.next"), b -> {
			page = Math.min(BookTuning.pageCount() - 1, page + 1);
			rebuildWidgets();
		}).bounds(px + 164, bottom, 70, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.copy"), b -> copyValues())
				.bounds(px + 6, bottom + 26, 228, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.save"), b -> {
			BookTuning.saveAsDefaults();
			notify(Component.translatable("mage_arena.book.tune.saved"));
			rebuildWidgets();
		}).bounds(px + 6, bottom + 50, 228, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.reset"),
				b -> BookTuning.reset()).bounds(px + 6, bottom + 74, 228, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(px + 6, bottom + 98, 228, 20).build());
	}

	private void addToggle(int px, int y, int index, java.util.function.BooleanSupplier value,
			java.util.function.Consumer<Boolean> set) {
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.toggle." + toggleKey(index)),
				b -> {
					set.accept(!value.getAsBoolean());
					rebuildWidgets();
				}).bounds(px + 150, y, 84, 18).build());
	}

	private static String toggleKey(int index) {
		switch (index) {
			case 0: return "overlay";
			case 1: return "triad";
			case 2: return "vanilla";
			case 3: return "marker";
			default: return "hide";
		}
	}

	private void copyValues() {
		String text = BookTuning.describeAll();
		Minecraft mc = Minecraft.getInstance();
		mc.keyboardHandler.setClipboard(text);
		if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal(text));
		}
		MageArena.LOGGER.info("Spell Book values: {}", text);
		notify(Component.translatable("mage_arena.book.tune.copied"));
	}

	private void notify(Component message) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.sendSystemMessage(message);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		// No dimming or blur: the book stays visible while editing.
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int px = panelX();
		graphics.fill(px - 2, 2, px + PANEL_WIDTH + 2, height - 2, 0xCC000000);
		graphics.text(font, title, px + 6, 10, 0xFFFFFFFF, true);
		List<BookTuning.Param> rows = BookTuning.page(page);
		for (int i = 0; i < rows.size(); i++) {
			BookTuning.Param p = rows.get(i);
			int y = TOP + i * ROW_HEIGHT + 6;
			String value = String.format(Locale.ROOT, "%.3f", BookTuning.get(p));
			Component label = Component.translatable("mage_arena.book.tune." + p.key());
			Component line = Component.translatable("mage_arena.book.tune.value", label, value);
			int color = BookTuning.overridden(p) ? 0xFFFFD27F : 0xFFFFFFFF;
			graphics.text(font, line, px + 6, y, color, true);
		}
		boolean togglesPage = page == BookTuning.paramPageCount();
		if (togglesPage) {
			String[] names = {"overlay", "triad", "vanilla", "marker", "hide"};
			for (int i = 0; i < names.length; i++) {
				graphics.text(font, Component.translatable("mage_arena.book.tune.toggle." + names[i]),
						px + 6, TOP + i * ROW_HEIGHT + 6, 0xFFFFFFFF, true);
			}
		}
		int bottom = TOP + (togglesPage ? TOGGLE_ROWS : rows.size()) * ROW_HEIGHT + 8;
		graphics.text(font, Component.translatable("mage_arena.book.tune.page", page + 1,
				BookTuning.pageCount()), px + 80, bottom + 6, 0xFFB0C8FF, true);
	}

	@Override
	public void onClose() {
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
