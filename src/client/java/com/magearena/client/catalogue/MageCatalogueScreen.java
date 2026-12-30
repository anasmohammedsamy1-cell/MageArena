package com.magearena.client.catalogue;

import com.magearena.items.MageCatalogueModel;
import com.magearena.items.MageCreativeTab;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Browse-only Survival catalogue styled like a native Minecraft inventory container:
 * beveled {@code #C6C6C6} frame, recessed {@code #8B8B8B} 18x18 item slots, native {@link EditBox}
 * search, category tabs, draggable SDL3-compatible scrollbar, selected-item mini-Wiki preview bar,
 * and extended native tooltips on hover.
 *
 * <p>Strictly read-only: never sends network packets, modifies player inventory, or grants items.
 */
public final class MageCatalogueScreen extends Screen {
	// Classic Minecraft inventory palette (opaque ARGB)
	private static final int BACKDROP_DIM = 0xC0101010;
	private static final int OUTER_BORDER = 0xFF000000;
	private static final int PANEL_FACE = 0xFFC6C6C6;
	private static final int BEVEL_LIGHT = 0xFFFFFFFF;
	private static final int BEVEL_SHADOW = 0xFF555555;
	private static final int SLOT_BG = 0xFF8B8B8B;
	private static final int SLOT_SHADOW = 0xFF373737;
	private static final int SLOT_LIGHT = 0xFFFFFFFF;
	private static final int SLOT_HOVER = 0x80FFFFFF;
	private static final int SLOT_SELECTED_RING = 0xFFFFD84D;
	private static final int TEXT_DARK = 0xFF404040;
	private static final int TEXT_MUTED = 0xFF5E5E5E;
	private static final int DIVIDER = 0xFF8B8B8B;
	private static final int SCROLL_TRACK_BG = 0xFF5A5A5A;
	private static final int SCROLL_THUMB_FACE = 0xFFC6C6C6;
	private static final int SCROLL_THUMB_DISABLED = 0xFF8B8B8B;
	private static final int PREVIEW_BG = 0xFFAFAFAF;

	private static final int COLUMNS = 9;
	private static final int SLOT_SIZE = 18;
	private static final int GRID_WIDTH = COLUMNS * SLOT_SIZE;
	private static final int ROW_HEIGHT = 18;
	private static final int SCROLLBAR_WIDTH = 14;
	private static final int SIDEBAR_WIDTH = 68;
	private static final int HEADER_HEIGHT = 38;
	private static final int PREVIEW_HEIGHT = 34;
	private static final int FOOTER_HEIGHT = 24;
	private static final int TOOLTIP_WRAP_WIDTH = 196;

	private final Screen parent;
	private final List<MageCatalogueModel.CatalogueEntry> masterEntries = MageCatalogueModel.allEntries();
	private final Map<String, ItemStack> iconCache = new LinkedHashMap<>();

	private EditBox searchBox;
	private Button clearSearchButton;
	private Button cycleCategoryButton;

	private String query = "";
	private MageCatalogueModel.Category activeCategory;
	private List<MageCatalogueModel.CatalogueEntry> filteredEntries = List.of();
	private List<MageCatalogueModel.GridRow> gridRows = List.of();
	private MageCatalogueModel.CatalogueEntry selectedEntry;
	private MageCatalogueModel.CatalogueEntry hoveredEntry;

	private int scrollRow;
	private double wheelRemainder;
	private boolean draggingScrollbar;
	private double dragGrabOffsetY;

	// Responsive layout geometry recomputed on init()
	private boolean compactMode;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int gridX;
	private int gridY;
	private int gridHeight;
	private int visibleRows;
	private int scrollTrackX;
	private int scrollTrackY;
	private int scrollTrackHeight;
	private int previewX;
	private int previewY;
	private int previewWidth;

	public MageCatalogueScreen(Screen parent) {
		super(Component.translatable("mage_arena.catalogue.title"));
		this.parent = parent;
		for (MageCatalogueModel.CatalogueEntry entry : masterEntries) {
			iconCache.put(entry.id(), MageCreativeTab.stackFor(entry));
		}
		if (!masterEntries.isEmpty()) {
			selectedEntry = masterEntries.get(0);
		}
	}

	@Override
	protected void init() {
		compactMode = width < 330 || height < 230;
		int sideSpace = compactMode ? 0 : SIDEBAR_WIDTH + 6;
		panelWidth = 8 + sideSpace + GRID_WIDTH + 4 + SCROLLBAR_WIDTH + 8;
		int maxPanelHeight = Math.max(170, height - 14);
		int chromeHeight = HEADER_HEIGHT + 4 + PREVIEW_HEIGHT + 4 + FOOTER_HEIGHT;
		int availGrid = Math.max(ROW_HEIGHT * 4, maxPanelHeight - chromeHeight - 6);
		visibleRows = Math.max(4, Math.min(7, availGrid / ROW_HEIGHT));
		gridHeight = visibleRows * ROW_HEIGHT;
		panelHeight = chromeHeight + gridHeight + 6;

		panelX = Math.max(2, (width - panelWidth) / 2);
		panelY = Math.max(2, (height - panelHeight) / 2);

		int contentX = panelX + 8;
		gridX = contentX + sideSpace;
		gridY = panelY + HEADER_HEIGHT;
		scrollTrackX = gridX + GRID_WIDTH + 4;
		scrollTrackY = gridY;
		scrollTrackHeight = gridHeight;

		previewX = contentX;
		previewY = gridY + gridHeight + 4;
		previewWidth = panelWidth - 16;

		// Native search EditBox (setResponder only — EditBox.setFilter does not exist in MC 26.4.1)
		int searchX = contentX;
		int searchY = panelY + 19;
		int rightControlsWidth = compactMode ? 76 : 18;
		int searchWidth = Math.max(72, panelWidth - 16 - rightControlsWidth);
		searchBox = new EditBox(font, searchX, searchY, searchWidth, 14,
				Component.translatable("mage_arena.catalogue.search_label"));
		searchBox.setMaxLength(48);
		searchBox.setHint(Component.translatable("mage_arena.catalogue.search_hint"));
		searchBox.setValue(query);
		searchBox.setResponder(text -> {
			query = text == null ? "" : text;
			scrollRow = 0;
			wheelRemainder = 0.0;
			rebuildFiltered();
			if (clearSearchButton != null) {
				clearSearchButton.active = !query.isEmpty();
			}
		});
		addRenderableWidget(searchBox);

		int clearX = searchX + searchWidth + 2;
		clearSearchButton = Button.builder(Component.literal("x"), b -> searchBox.setValue(""))
				.bounds(clearX, searchY - 1, 14, 16)
				.build();
		clearSearchButton.active = !query.isEmpty();
		addRenderableWidget(clearSearchButton);

		if (compactMode) {
			cycleCategoryButton = Button.builder(categoryButtonLabel(activeCategory), b -> {
				cycleCategory();
				b.setMessage(categoryButtonLabel(activeCategory));
			}).bounds(clearX + 16, searchY - 1, 58, 16).build();
			addRenderableWidget(cycleCategoryButton);
		} else {
			int tabY = gridY;
			int tabH = 14;
			int tabGap = 1;
			addCategoryButton(contentX, tabY, SIDEBAR_WIDTH, tabH, null);
			tabY += tabH + tabGap;
			for (MageCatalogueModel.Category cat : MageCatalogueModel.Category.values()) {
				addCategoryButton(contentX, tabY, SIDEBAR_WIDTH, tabH, cat);
				tabY += tabH + tabGap;
			}
		}

		// Browse-only close button
		int doneW = 72;
		int doneH = 18;
		int doneX = panelX + panelWidth - 8 - doneW;
		int doneY = panelY + panelHeight - 6 - doneH;
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(doneX, doneY, doneW, doneH)
				.build());

		rebuildFiltered();
	}

	private void addCategoryButton(int x, int y, int w, int h, MageCatalogueModel.Category category) {
		if (y + h > previewY - 2) {
			return;
		}
		Button btn = Button.builder(categoryButtonLabel(category), b -> {
			activeCategory = category;
			scrollRow = 0;
			wheelRemainder = 0.0;
			rebuildWidgets();
		}).bounds(x, y, w, h).build();
		btn.active = activeCategory != category;
		addRenderableWidget(btn);
	}

	private void cycleCategory() {
		MageCatalogueModel.Category[] values = MageCatalogueModel.Category.values();
		if (activeCategory == null) {
			activeCategory = values[0];
		} else {
			int idx = activeCategory.ordinal();
			activeCategory = (idx + 1 >= values.length) ? null : values[idx + 1];
		}
		scrollRow = 0;
		wheelRemainder = 0.0;
		rebuildFiltered();
	}

	private Component categoryButtonLabel(MageCatalogueModel.Category category) {
		return category == null
				? Component.translatable("mage_arena.catalogue.tab.all")
				: Component.translatable(category.shortTitleKey());
	}

	private void rebuildFiltered() {
		filteredEntries = MageCatalogueModel.filter(
				masterEntries,
				query,
				activeCategory,
				entry -> entryDisplayName(entry).getString(),
				entry -> Component.translatable(entry.category().titleKey()).getString(),
				entry -> Component.translatable(entry.descKey()).getString());
		gridRows = MageCatalogueModel.computeGridRows(filteredEntries, COLUMNS);
		scrollRow = MageCatalogueModel.clampScrollRow(scrollRow, gridRows.size(), visibleRows);
		if (selectedEntry != null && !filteredEntries.contains(selectedEntry)) {
			selectedEntry = filteredEntries.isEmpty() ? null : filteredEntries.get(0);
		} else if (selectedEntry == null && !filteredEntries.isEmpty()) {
			selectedEntry = filteredEntries.get(0);
		}
	}

	private ItemStack iconFor(MageCatalogueModel.CatalogueEntry entry) {
		return iconCache.getOrDefault(entry.id(), ItemStack.EMPTY);
	}

	private Component entryDisplayName(MageCatalogueModel.CatalogueEntry entry) {
		if (entry.isSpellOrb()) {
			return Component.translatable("item.mage_arena.spell_orb.named",
					Component.translatable("mage_arena.spell." + entry.spellId() + ".name"));
		}
		return Component.translatable(entry.nameKey());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		graphics.fill(0, 0, width, height, BACKDROP_DIM);
		drawBeveledPanel(graphics, panelX, panelY, panelWidth, panelHeight);
		// Recessed well behind item slot grid
		drawRecessedBox(graphics, gridX - 1, gridY - 1, GRID_WIDTH + 2, gridHeight + 2, SLOT_BG);
		// Scrollbar track
		drawRecessedBox(graphics, scrollTrackX, scrollTrackY - 1, SCROLLBAR_WIDTH, scrollTrackHeight + 2, SCROLL_TRACK_BG);
		// Recessed mini-Wiki preview bar
		drawRecessedBox(graphics, previewX, previewY, previewWidth, PREVIEW_HEIGHT, PREVIEW_BG);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();

		// Native container header title + live item count
		graphics.text(font, title, panelX + 8, panelY + 7, TEXT_DARK, false);
		Component countText = Component.translatable("mage_arena.catalogue.count", filteredEntries.size());
		graphics.text(font, countText, panelX + panelWidth - 8 - font.width(countText), panelY + 7, TEXT_MUTED, false);

		// Browse-only label beside Done button
		Component browseNote = Component.translatable("mage_arena.catalogue.browse_only");
		graphics.text(font, browseNote, panelX + 8, panelY + panelHeight - 18, TEXT_MUTED, false);

		// Clipped scrollable native slot grid
		hoveredEntry = null;
		graphics.enableScissor(gridX, gridY, gridX + GRID_WIDTH, gridY + gridHeight);
		if (gridRows.isEmpty()) {
			Component empty = Component.translatable("mage_arena.catalogue.empty");
			int emptyX = gridX + (GRID_WIDTH - font.width(empty)) / 2;
			int emptyY = gridY + (gridHeight - font.lineHeight) / 2;
			graphics.text(font, empty, emptyX, emptyY, BEVEL_LIGHT, true);
		} else {
			for (int v = 0; v < visibleRows; v++) {
				int rowIndex = scrollRow + v;
				if (rowIndex >= gridRows.size()) {
					break;
				}
				int rowY = gridY + v * ROW_HEIGHT;
				MageCatalogueModel.GridRow row = gridRows.get(rowIndex);
				if (row instanceof MageCatalogueModel.GridRow.Header header) {
					graphics.fill(gridX, rowY, gridX + GRID_WIDTH, rowY + ROW_HEIGHT, 0xFF9C9C9C);
					graphics.fill(gridX, rowY + ROW_HEIGHT - 1, gridX + GRID_WIDTH, rowY + ROW_HEIGHT, DIVIDER);
					graphics.text(font, Component.translatable(header.category().titleKey()),
							gridX + 4, rowY + 5, TEXT_DARK, false);
				} else if (row instanceof MageCatalogueModel.GridRow.Slots slotsRow) {
					List<MageCatalogueModel.CatalogueEntry> items = slotsRow.entries();
					for (int col = 0; col < COLUMNS; col++) {
						int slotX = gridX + col * SLOT_SIZE;
						drawSlot(graphics, slotX, rowY);
						if (col < items.size()) {
							MageCatalogueModel.CatalogueEntry entry = items.get(col);
							ItemStack stack = iconFor(entry);
							if (selectedEntry == entry) {
								drawSlotRing(graphics, slotX, rowY, SLOT_SELECTED_RING);
							}
							graphics.item(stack, slotX + 1, rowY + 1);
							boolean hovered = mouseX >= gridX && mouseX < gridX + GRID_WIDTH
									&& mouseY >= gridY && mouseY < gridY + gridHeight
									&& mouseX >= slotX && mouseX < slotX + SLOT_SIZE
									&& mouseY >= rowY && mouseY < rowY + SLOT_SIZE;
							if (hovered) {
								hoveredEntry = entry;
								graphics.fill(slotX + 1, rowY + 1, slotX + SLOT_SIZE - 1, rowY + SLOT_SIZE - 1, SLOT_HOVER);
							}
						}
					}
				}
			}
		}
		graphics.disableScissor();

		// Scrollbar thumb
		drawScrollbarThumb(graphics);

		// Selected/hovered mini-Wiki preview bar inside the native frame
		drawPreviewBar(graphics, hoveredEntry != null ? hoveredEntry : selectedEntry);

		// Full extended native tooltip when hovering an item slot
		if (hoveredEntry != null) {
			graphics.setTooltipForNextFrame(font, buildTooltipLines(hoveredEntry), mouseX, mouseY);
		}
	}

	private void drawScrollbarThumb(GuiGraphicsExtractor graphics) {
		int maxRow = MageCatalogueModel.maxScrollRow(gridRows.size(), visibleRows);
		MageCatalogueModel.ThumbMetrics thumb =
				MageCatalogueModel.thumbMetrics(scrollTrackHeight, visibleRows, gridRows.size(), scrollRow);
		int x = scrollTrackX + 1;
		int y = scrollTrackY + thumb.offsetY();
		int w = SCROLLBAR_WIDTH - 2;
		int h = thumb.height();
		int face = maxRow > 0 ? SCROLL_THUMB_FACE : SCROLL_THUMB_DISABLED;
		graphics.fill(x, y, x + w, y + h, face);
		graphics.fill(x, y, x + w, y + 1, BEVEL_LIGHT);
		graphics.fill(x, y, x + 1, y + h, BEVEL_LIGHT);
		graphics.fill(x, y + h - 1, x + w, y + h, BEVEL_SHADOW);
		graphics.fill(x + w - 1, y, x + w, y + h, BEVEL_SHADOW);
	}

	private void drawPreviewBar(GuiGraphicsExtractor graphics, MageCatalogueModel.CatalogueEntry entry) {
		if (entry == null) {
			return;
		}
		int iconX = previewX + 4;
		int iconY = previewY + (PREVIEW_HEIGHT - 16) / 2;
		drawSlot(graphics, iconX - 1, iconY - 1);
		graphics.item(iconFor(entry), iconX, iconY);

		int textX = iconX + 22;
		int maxTextW = Math.max(40, previewWidth - (textX - previewX) - 6);
		graphics.text(font, entryDisplayName(entry), textX, previewY + 4, TEXT_DARK, false);
		List<FormattedCharSequence> lines = font.split(Component.translatable(entry.descKey()), maxTextW);
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			graphics.text(font, lines.get(i), textX, previewY + 14 + i * 9, TEXT_MUTED, false);
		}
	}

	private List<FormattedCharSequence> buildTooltipLines(MageCatalogueModel.CatalogueEntry entry) {
		List<FormattedCharSequence> lines = new ArrayList<>();
		Component titleLine = entryDisplayName(entry).copy()
				.withStyle(entry.isSpellOrb() ? ChatFormatting.GOLD : ChatFormatting.WHITE);
		lines.addAll(font.split(titleLine, TOOLTIP_WRAP_WIDTH));

		Component categoryLine = Component.translatable(entry.category().titleKey())
				.withStyle(ChatFormatting.GRAY);
		lines.addAll(font.split(categoryLine, TOOLTIP_WRAP_WIDTH));

		Component descLine = Component.translatable(entry.descKey())
				.withStyle(ChatFormatting.AQUA);
		lines.addAll(font.split(descLine, TOOLTIP_WRAP_WIDTH));

		if (!entry.sourceKey().isEmpty()) {
			Component sourceLine = Component.translatable("mage_arena.catalogue.obtain_prefix",
					Component.translatable(entry.sourceKey()))
					.withStyle(ChatFormatting.YELLOW);
			lines.addAll(font.split(sourceLine, TOOLTIP_WRAP_WIDTH));
		}

		lines.addAll(font.split(
				Component.translatable("mage_arena.catalogue.browse_only_hint")
						.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC),
				TOOLTIP_WRAP_WIDTH));
		return lines;
	}

	private void drawBeveledPanel(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
		graphics.fill(x, y, x + w, y + h, OUTER_BORDER);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, PANEL_FACE);
		graphics.fill(x + 1, y + 1, x + w - 2, y + 3, BEVEL_LIGHT);
		graphics.fill(x + 1, y + 1, x + 3, y + h - 2, BEVEL_LIGHT);
		graphics.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, BEVEL_SHADOW);
		graphics.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, BEVEL_SHADOW);
	}

	private void drawRecessedBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int fill) {
		graphics.fill(x, y, x + w, y + h, fill);
		graphics.fill(x, y, x + w - 1, y + 1, SLOT_SHADOW);
		graphics.fill(x, y, x + 1, y + h - 1, SLOT_SHADOW);
		graphics.fill(x + 1, y + h - 1, x + w, y + h, SLOT_LIGHT);
		graphics.fill(x + w - 1, y + 1, x + w, y + h, SLOT_LIGHT);
	}

	private void drawSlot(GuiGraphicsExtractor graphics, int x, int y) {
		drawRecessedBox(graphics, x, y, SLOT_SIZE, SLOT_SIZE, SLOT_BG);
	}

	private void drawSlotRing(GuiGraphicsExtractor graphics, int x, int y, int color) {
		graphics.fill(x, y, x + SLOT_SIZE, y + 1, color);
		graphics.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, color);
		graphics.fill(x, y, x + 1, y + SLOT_SIZE, color);
		graphics.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, color);
	}

	private boolean isOverScrollbar(double mouseX, double mouseY) {
		return mouseX >= scrollTrackX && mouseX < scrollTrackX + SCROLLBAR_WIDTH
				&& mouseY >= scrollTrackY && mouseY < scrollTrackY + scrollTrackHeight;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int maxRow = MageCatalogueModel.maxScrollRow(gridRows.size(), visibleRows);
		if (maxRow > 0 && mouseX >= panelX && mouseX < panelX + panelWidth
				&& mouseY >= panelY && mouseY < panelY + panelHeight) {
			double[] rem = new double[1];
			int deltaRows = MageCatalogueModel.consumeWheelRows(wheelRemainder + scrollY, rem);
			wheelRemainder = rem[0];
			if (deltaRows != 0) {
				scrollRow = MageCatalogueModel.clampScrollRow(scrollRow + deltaRows, gridRows.size(), visibleRows);
			}
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			double mx = event.x();
			double my = event.y();
			int maxRow = MageCatalogueModel.maxScrollRow(gridRows.size(), visibleRows);
			if (maxRow > 0 && isOverScrollbar(mx, my)) {
				MageCatalogueModel.ThumbMetrics thumb =
						MageCatalogueModel.thumbMetrics(scrollTrackHeight, visibleRows, gridRows.size(), scrollRow);
				double localY = my - scrollTrackY;
				draggingScrollbar = true;
				if (localY >= thumb.offsetY() && localY <= thumb.offsetY() + thumb.height()) {
					dragGrabOffsetY = localY - thumb.offsetY();
				} else {
					dragGrabOffsetY = thumb.height() / 2.0;
					scrollRow = MageCatalogueModel.scrollRowFromThumbOffset(
							localY - dragGrabOffsetY, scrollTrackHeight, thumb.height(), maxRow);
				}
				return true;
			}
			MageCatalogueModel.CatalogueEntry clicked = entryAt(mx, my);
			if (clicked != null) {
				selectedEntry = clicked;
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (draggingScrollbar && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			int maxRow = MageCatalogueModel.maxScrollRow(gridRows.size(), visibleRows);
			MageCatalogueModel.ThumbMetrics thumb =
					MageCatalogueModel.thumbMetrics(scrollTrackHeight, visibleRows, gridRows.size(), scrollRow);
			double localY = event.y() - scrollTrackY - dragGrabOffsetY;
			scrollRow = MageCatalogueModel.scrollRowFromThumbOffset(
					localY, scrollTrackHeight, thumb.height(), maxRow);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (draggingScrollbar && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			draggingScrollbar = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	private MageCatalogueModel.CatalogueEntry entryAt(double mouseX, double mouseY) {
		if (mouseX < gridX || mouseX >= gridX + GRID_WIDTH || mouseY < gridY || mouseY >= gridY + gridHeight) {
			return null;
		}
		int v = (int) ((mouseY - gridY) / ROW_HEIGHT);
		int col = (int) ((mouseX - gridX) / SLOT_SIZE);
		int rowIndex = scrollRow + v;
		if (rowIndex < 0 || rowIndex >= gridRows.size() || col < 0 || col >= COLUMNS) {
			return null;
		}
		if (gridRows.get(rowIndex) instanceof MageCatalogueModel.GridRow.Slots slotsRow
				&& col < slotsRow.entries().size()) {
			return slotsRow.entries().get(col);
		}
		return null;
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
