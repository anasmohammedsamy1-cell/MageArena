package com.magearena.client.catalogue;

import com.magearena.items.MageItemCatalogue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Survival-inventory "Mage Items" catalogue (S11 feedback pass): a browse-only,
 * scrollable, searchable grid of every registered Mage Arena item.
 *
 * <p>Strictly read-only: rendering uses throwaway {@link ItemStack}s purely as icons;
 * nothing here touches the player inventory, so items can never be granted, duplicated,
 * or lost through this screen. Opened from the button injected into the survival
 * inventory screen (see {@link MageCatalogueButton}); closing returns to that screen.
 *
 * <p>Layout is derived from the current window size in {@link #init()} (re-run on resize
 * by the framework), so it adapts to GUI scale. Scrolling works via mouse wheel and
 * PageUp/PageDown/arrow keys; the search box filters by item name and registry path.
 */
public final class MageCatalogueScreen extends Screen {
	private static final int PANEL_MAX_W = 480;
	private static final int CELL_W = 176;
	private static final int ROW_H = 20;
	private static final int HEADER_H = 26;
	private static final int TOP_PAD = 44;
	private static final int BOTTOM_PAD = 30;

	private final Screen parent;
	private final List<Item> allItems = new ArrayList<>();
	private final List<Item> shownItems = new ArrayList<>();
	private EditBox searchBox;
	private String searchText = "";
	private double scrollPx;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int gridTop;
	private int gridBottom;

	public MageCatalogueScreen(Screen parent) {
		super(Component.translatable("gui.mage_arena.catalogue.title"));
		this.parent = parent;
		this.allItems.addAll(MageItemCatalogue.orderedItems());
		this.shownItems.addAll(this.allItems);
	}

	@Override
	protected void init() {
		panelW = Math.min(PANEL_MAX_W, Math.max(220, width - 24));
		panelH = Math.max(140, height - 24);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		gridTop = panelY + TOP_PAD;
		gridBottom = panelY + panelH - BOTTOM_PAD;

		int searchW = Math.min(190, panelW - 24);
		searchBox = new EditBox(font, panelX + panelW - searchW - 10, panelY + 8, searchW, 16,
				Component.translatable("gui.mage_arena.catalogue.search"));
		searchBox.setMaxLength(48);
		searchBox.setHint(Component.translatable("gui.mage_arena.catalogue.search_hint"));
		searchBox.setValue(searchText);
		searchBox.setResponder(text -> {
			searchText = text;
			scrollPx = 0;
			refilter();
		});
		addRenderableWidget(searchBox);

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(panelX + panelW - 70, panelY + panelH - 24, 60, 18)
				.build());

		clampScroll();
		refilter();
	}

	private void refilter() {
		shownItems.clear();
		String needle = searchText == null ? "" : searchText.trim().toLowerCase(Locale.ROOT);
		for (Item item : allItems) {
			if (needle.isEmpty()) {
				shownItems.add(item);
				continue;
			}
			String name = new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT);
			String path = MageItemCatalogue.pathOf(item).toLowerCase(Locale.ROOT);
			if (name.contains(needle) || path.contains(needle)) {
				shownItems.add(item);
			}
		}
		clampScroll();
	}

	private int columns() {
		int inner = panelW - 20;
		return Math.max(1, inner / CELL_W);
	}

	private int contentHeight() {
		int cols = columns();
		int rows = (shownItems.size() + cols - 1) / Math.max(1, cols);
		return rows * ROW_H;
	}

	private int viewportHeight() {
		return Math.max(0, gridBottom - gridTop);
	}

	private void clampScroll() {
		double max = Math.max(0, contentHeight() - viewportHeight());
		if (scrollPx < 0) {
			scrollPx = 0;
		}
		if (scrollPx > max) {
			scrollPx = max;
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		// Panel backdrop.
		graphics.fill(panelX - 2, panelY - 2, panelX + panelW + 2, panelY + panelH + 2, 0xFF0B0B12);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xE61A1A26);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFF8A7A3A);

		graphics.text(font, title, panelX + 10, panelY + 10, 0xFFFFE9A8, true);
		graphics.text(font, Component.translatable("gui.mage_arena.catalogue.browse_only"),
				panelX + 10, panelY + panelH - 20, 0xFF9A9AB0, true);

		int cols = columns();
		int originX = panelX + 10;
		int startRow = (int) (scrollPx / ROW_H);
		ItemStack hovered = null;
		int hoverX = 0;
		int hoverY = 0;

		for (int i = startRow * cols; i < shownItems.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			int cellX = originX + col * CELL_W;
			int cellY = gridTop + row * ROW_H - (int) scrollPx;
			if (cellY + ROW_H < gridTop || cellY > gridBottom) {
				continue;
			}
			ItemStack stack = new ItemStack(shownItems.get(i));
			graphics.item(stack, cellX, cellY + 2);
			String name = stack.getHoverName().getString();
			String clipped = font.plainSubstrByWidth(name, CELL_W - 24);
			graphics.text(font, Component.literal(clipped), cellX + 20, cellY + 6, 0xFFFFFFFF, true);

			// Hover tracking must use the latest mouse position.
			Minecraft mc = Minecraft.getInstance();
			double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getWidth();
			double my = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getHeight();
			if (mx >= cellX && mx < cellX + CELL_W && my >= cellY && my < cellY + ROW_H) {
				hovered = stack;
				hoverX = (int) mx;
				hoverY = (int) my;
			}
		}

		// Scrollbar.
		int content = contentHeight();
		int view = viewportHeight();
		if (content > view && view > 0) {
			int trackX = panelX + panelW - 6;
			int trackH = view;
			int thumbH = Math.max(10, (int) ((long) view * view / content));
			int thumbY = gridTop + (int) ((content - thumbH) * (scrollPx / Math.max(1.0, content - view)));
			graphics.fill(trackX, gridTop, trackX + 3, gridTop + trackH, 0xFF2A2A3A);
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF8A7A3A);
		}

		if (shownItems.isEmpty() && searchText != null && !searchText.isBlank()) {
			graphics.text(font, Component.translatable("gui.mage_arena.catalogue.no_results"),
					originX, gridTop + 6, 0xFFB0B0C0, true);
		}

		if (hovered != null) {
			graphics.setTooltipForNextFrame(MageItemInfo.catalogueTooltip(hovered), hoverX, hoverY);
		}
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		super.mouseMoved(mouseX, mouseY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		if (verticalAmount != 0.0) {
			scrollPx -= verticalAmount * ROW_H * 3;
			clampScroll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (searchBox != null && searchBox.isFocused()) {
			return super.keyPressed(event);
		}
		int page = Math.max(ROW_H, viewportHeight());
		// Raw GLFW key tokens (org.lwjgl.glfw is not on the compile classpath).
		switch (event.key()) {
			case 267 -> scrollPx += page; // PAGE_DOWN
			case 266 -> scrollPx -= page; // PAGE_UP
			case 264 -> scrollPx += ROW_H; // DOWN
			case 265 -> scrollPx -= ROW_H; // UP
			case 268 -> scrollPx = 0; // HOME
			case 269 -> scrollPx = contentHeight(); // END
			default -> {
				return super.keyPressed(event);
			}
		}
		clampScroll();
		return true;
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
