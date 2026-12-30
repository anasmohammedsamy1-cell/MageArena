package com.magearena.client.catalogue;

import com.magearena.items.MageItemCatalogue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared "mini-wiki" tooltip lines for every registered Mage Arena item (S11 feedback pass).
 *
 * <p>Translation key scheme:
 * <ul>
 *   <li>{@code tooltip.mage_arena.<item_path>} — the always-visible 1–2 line summary.</li>
 *   <li>{@code tooltip.mage_arena.<item_path>.more} — optional extra detail, shown only
 *       while Shift is held.</li>
 * </ul>
 *
 * <p>Used both by the global {@code ItemTooltipCallback} handler (live inventories) and by
 * the Survival catalogue screen, so the two surfaces never disagree. Missing keys degrade
 * gracefully: no line is appended and the vanilla tooltip is left untouched.
 */
public final class MageItemInfo {
	private MageItemInfo() {
	}

	public static String baseKey(ItemStack stack) {
		return "tooltip.mage_arena." + MageItemCatalogue.pathOf(stack.getItem());
	}

	/**
	 * Appends this mod's tooltip lines for {@code stack} to {@code lines}. The main line is
	 * always shown; the optional {@code .more} line only appears while Shift is held.
	 */
	public static void appendLines(ItemStack stack, List<Component> lines) {
		appendLines(stack, lines, Screen.hasShiftDown());
	}

	public static void appendLines(ItemStack stack, List<Component> lines, boolean shiftHeld) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		Language language = Language.getInstance();
		String base = baseKey(stack);
		if (language.has(base)) {
			lines.add(Component.translatable(base));
		}
		if (shiftHeld && language.has(base + ".more")) {
			lines.add(Component.translatable(base + ".more"));
		}
	}

	/** Full catalogue tooltip: item name first, then the mini-wiki lines. */
	public static List<Component> catalogueTooltip(ItemStack stack) {
		List<Component> lines = new ArrayList<>();
		lines.add(stack.getHoverName());
		appendLines(stack, lines, true);
		if (MageItemCatalogue.isCraftable(stack.getItem())) {
			lines.add(Component.translatable("gui.mage_arena.catalogue.craftable_hint"));
		}
		return lines;
	}

	/** Whether Shift is currently held (used by the tooltip callback once per line build). */
	public static boolean shiftHeld() {
		return Minecraft.getInstance() != null && Screen.hasShiftDown();
	}
}
