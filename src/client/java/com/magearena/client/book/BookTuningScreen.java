package com.magearena.client.book;

import com.magearena.MageArena;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dev-build side panel to edit every Spell Book, hand, cast animation, and third-person parameter live
 * using direct numeric text boxes (no +/- buttons). Background is not dimmed so the book stays visible.
 * Values are session-only until "Save as defaults".
 */
public final class BookTuningScreen extends Screen {
	private static final int PANEL_WIDTH = 256;
	private static final int ROW_HEIGHT = 19;
	private static final int TOP = 32;
	private static final int TOGGLE_ROWS = 8;
	private final Screen parent;
	private final List<EditBox> valueBoxes = new ArrayList<>();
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
		valueBoxes.clear();
		int px = panelX();
		boolean togglesPage = page == BookTuning.paramPageCount();
		List<BookTuning.Param> rows = BookTuning.page(page);
		int rowCount = togglesPage ? TOGGLE_ROWS : rows.size();

		for (int i = 0; i < rows.size(); i++) {
			BookTuning.Param p = rows.get(i);
			int y = TOP + i * ROW_HEIGHT;
			Component label = Component.translatable("mage_arena.book.tune." + p.key());
			EditBox box = new EditBox(font, px + 180, y, 70, 16, label);
			String initial = formatCompact(BookTuning.get(p));
			box.setMaxLength(16);
			box.setValue(initial);
			box.setTextColor(BookTuning.overridden(p) ? 0xFFFFD27F : 0xFFFFFFFF);
			String[] prev = {initial};
			boolean[] updating = {false};
			box.setResponder(text -> {
				if (updating[0]) {
					return;
				}
				if (!isNumericInput(text)) {
					updating[0] = true;
					try {
						box.setValue(prev[0]);
					} finally {
						updating[0] = false;
					}
					return;
				}
				prev[0] = text;
				onNumberTyped(p, box, text);
			});
			addRenderableWidget(box);
			valueBoxes.add(box);
		}

		if (togglesPage) {
			addToggle(px, TOP, 0, () -> BookDiagnostics.overlay, v -> BookDiagnostics.overlay = v);
			addToggle(px, TOP + ROW_HEIGHT, 1, () -> BookDiagnostics.triad, v -> BookDiagnostics.triad = v);
			addToggle(px, TOP + 2 * ROW_HEIGHT, 2, () -> BookDiagnostics.vanillaHand, v -> BookDiagnostics.vanillaHand = v);
			addToggle(px, TOP + 3 * ROW_HEIGHT, 3, () -> BookDiagnostics.calibrationMarker,
					v -> BookDiagnostics.calibrationMarker = v);
			addToggle(px, TOP + 4 * ROW_HEIGHT, 4, () -> BookDiagnostics.hideHand, v -> BookDiagnostics.hideHand = v);

			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preview_cast"), b -> {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) {
					BookCastState.onCast(mc.player.getId(), "magic_missile", 1, false, 120);
				}
			}).bounds(px + 6, TOP + 5 * ROW_HEIGHT, 118, 17).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preview_fizzle"), b -> {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) {
					BookCastState.onCast(mc.player.getId(), "magic_missile", 1, true, 0);
				}
			}).bounds(px + 128, TOP + 5 * ROW_HEIGHT, 122, 17).build());

			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preset_a"),
					b -> {
						BookTuning.applyPreset(BookTuning.presetA());
						rebuildWidgets();
					}).bounds(px + 6, TOP + 6 * ROW_HEIGHT, 58, 17).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preset_b"),
					b -> {
						BookTuning.applyPreset(BookTuning.presetB());
						rebuildWidgets();
					}).bounds(px + 68, TOP + 6 * ROW_HEIGHT, 58, 17).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.preset_final"),
					b -> {
						BookTuning.applyPreset(BookTuning.presetFinal());
						rebuildWidgets();
					}).bounds(px + 130, TOP + 6 * ROW_HEIGHT, 58, 17).build());
			addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.reset_hand"),
					b -> {
						BookTuning.resetHand();
						rebuildWidgets();
					}).bounds(px + 192, TOP + 6 * ROW_HEIGHT, 58, 17).build());

			boolean stayOpen = BookTuning.get(BookTuning.Param.BOOK_STAY_OPEN) >= 0.5;
			addRenderableWidget(Button.builder(Component.translatable(stayOpen
							? "mage_arena.book.tune.stay_open_on" : "mage_arena.book.tune.stay_open_off"),
					b -> {
						BookTuning.set(BookTuning.Param.BOOK_STAY_OPEN, stayOpen ? 0.0 : 1.0);
						rebuildWidgets();
					}).bounds(px + 6, TOP + 7 * ROW_HEIGHT, 118, 17).build());

			boolean spinOn = BookTuning.get(BookTuning.Param.HAND_SPIN_ON) >= 0.5;
			addRenderableWidget(Button.builder(Component.translatable(spinOn
							? "mage_arena.book.tune.spin_on" : "mage_arena.book.tune.spin_off"),
					b -> {
						BookTuning.set(BookTuning.Param.HAND_SPIN_ON, spinOn ? 0.0 : 1.0);
						rebuildWidgets();
					}).bounds(px + 128, TOP + 7 * ROW_HEIGHT, 122, 17).build());
		}

		int bottom = TOP + rowCount * ROW_HEIGHT + 6;
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.prev"), b -> {
			page = Math.max(0, page - 1);
			rebuildWidgets();
		}).bounds(px + 6, bottom, 76, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.next"), b -> {
			page = Math.min(BookTuning.pageCount() - 1, page + 1);
			rebuildWidgets();
		}).bounds(px + 174, bottom, 76, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.copy"), b -> copyValues())
				.bounds(px + 6, bottom + 22, 244, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.save"), b -> {
			BookTuning.saveAsDefaults();
			notify(Component.translatable("mage_arena.book.tune.saved"));
			rebuildWidgets();
		}).bounds(px + 6, bottom + 43, 244, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("mage_arena.book.tune.reset"),
				b -> {
					BookTuning.reset();
					rebuildWidgets();
				}).bounds(px + 6, bottom + 64, 244, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(px + 6, bottom + 85, 244, 18).build());
	}

	private void addToggle(int px, int y, int index, java.util.function.BooleanSupplier value,
			java.util.function.Consumer<Boolean> set) {
		String key = "mage_arena.book.tune.toggle." + toggleKey(index);
		String stateSuffix = value.getAsBoolean() ? "on" : "off";
		Component text = Component.translatable(key).copy().append(": ")
				.append(Component.translatable("mage_arena.book.tune." + stateSuffix));
		addRenderableWidget(Button.builder(text, b -> {
			set.accept(!value.getAsBoolean());
			rebuildWidgets();
		}).bounds(px + 148, y, 102, 17).build());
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

	private static boolean isNumericInput(String s) {
		if (s.isEmpty()) {
			return true;
		}
		int dots = 0;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '-') {
				if (i != 0) {
					return false;
				}
			} else if (c == '.') {
				if (++dots > 1) {
					return false;
				}
			} else if (c < '0' || c > '9') {
				return false;
			}
		}
		return true;
	}

	private static void onNumberTyped(BookTuning.Param p, EditBox box, String text) {
		if (text == null || text.isEmpty() || text.equals("-") || text.equals(".") || text.equals("-.")) {
			box.setTextColor(0xFFFF7A7A);
			return;
		}
		try {
			double parsed = Double.parseDouble(text);
			if (!Double.isFinite(parsed)) {
				box.setTextColor(0xFFFF7A7A);
				return;
			}
			BookTuning.set(p, parsed);
			box.setTextColor(0xFFFFD27F);
		} catch (NumberFormatException ignored) {
			box.setTextColor(0xFFFF7A7A);
		}
	}

	private static String formatCompact(double value) {
		String s = String.format(Locale.ROOT, "%.4f", value);
		int end = s.length();
		while (end > 0 && s.charAt(end - 1) == '0') {
			end--;
		}
		if (end > 0 && s.charAt(end - 1) == '.') {
			end--;
		}
		String out = s.substring(0, end);
		return out.equals("-0") ? "0" : out;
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
		graphics.text(font, title, px + 6, 8, 0xFFFFFFFF, true);
		graphics.text(font, Component.translatable(BookTuning.pageSectionKey(page)),
				px + 6, 20, 0xFFB0C8FF, true);
		List<BookTuning.Param> rows = BookTuning.page(page);
		for (int i = 0; i < rows.size(); i++) {
			BookTuning.Param p = rows.get(i);
			int y = TOP + i * ROW_HEIGHT + 4;
			Component label = Component.translatable("mage_arena.book.tune." + p.key());
			int color = BookTuning.overridden(p) ? 0xFFFFD27F : 0xFFFFFFFF;
			graphics.text(font, label, px + 6, y, color, true);
		}
		boolean togglesPage = page == BookTuning.paramPageCount();
		if (togglesPage) {
			String[] names = {"overlay", "triad", "vanilla", "marker", "hide"};
			for (int i = 0; i < names.length; i++) {
				graphics.text(font, Component.translatable("mage_arena.book.tune.toggle." + names[i]),
						px + 6, TOP + i * ROW_HEIGHT + 4, 0xFFFFFFFF, true);
			}
		}
		int bottom = TOP + (togglesPage ? TOGGLE_ROWS : rows.size()) * ROW_HEIGHT + 6;
		graphics.text(font, Component.translatable("mage_arena.book.tune.page", page + 1,
				BookTuning.pageCount()), px + 88, bottom + 5, 0xFFB0C8FF, true);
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
