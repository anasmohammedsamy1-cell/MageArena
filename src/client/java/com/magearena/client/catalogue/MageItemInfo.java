package com.magearena.client.catalogue;

import com.magearena.config.ConfigManager;
import com.magearena.items.MageItemCatalogue;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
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
		appendLines(stack, lines, shiftDown());
	}

	public static void appendLines(ItemStack stack, List<Component> lines, boolean shiftHeld) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		String base = baseKey(stack);
		String path = MageItemCatalogue.pathOf(stack.getItem());
		if (hasTranslation(base)) {
			lines.add(mainLine(path, base));
		}
		if (shiftHeld && hasTranslation(base + ".more")) {
			lines.add(moreLine(path, base + ".more"));
		}
	}

	/**
	 * Translation presence check without a Language lookup (the 26.4 mappings have no
	 * client Language class on this classpath): an untranslated key renders as itself.
	 */
	private static boolean hasTranslation(String key) {
		return !Component.translatable(key).getString().equals(key);
	}

	private static final java.util.Set<String> FRUITS = java.util.Set.of(
			"ember_berry", "frostbloom", "voidcap", "stormleaf", "dawnpetal", "stonebud", "wildroot");

	/** Main tooltip line; numeric placeholders are filled from live config where practical. */
	private static Component mainLine(String path, String key) {
		var cfg = ConfigManager.get();
		if (FRUITS.contains(path)) {
			return Component.translatable(key,
					cfg.items.fruits.costLevel2, cfg.items.fruits.costLevel3);
		}
		int durationMin = Math.max(1, cfg.items.soups.durationSeconds / 60);
		return switch (path) {
			case "log_soup" -> Component.translatable(key,
					formatNumber(cfg.items.soups.logSoupHealthPerStack), durationMin);
			case "rock_soup" -> Component.translatable(key,
					Math.round(cfg.items.soups.rockSoupDamageBonusPerStack * 100.0F), durationMin);
			case "crystal_soup", "mushroom_soup", "frog_soup" -> Component.translatable(key, durationMin);
			default -> Component.translatable(key);
		};
	}

	private static Component moreLine(String path, String key) {
		var cfg = ConfigManager.get();
		if ("frog_soup".equals(path)) {
			double range = Math.max(2.0, Math.min(16.0, cfg.items.soups.frogSoupRange));
			return Component.translatable(key, formatNumber(range), formatNumber(cfg.items.soups.frogSoupCooldownSeconds));
		}
		return Component.translatable(key);
	}

	private static String formatNumber(double value) {
		if (value == Math.rint(value) && Math.abs(value) < 1.0e15) {
			return Long.toString(Math.round(value));
		}
		return Double.toString(value);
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
		return shiftDown();
	}

	/** Shift held state via raw window key polling (Screen.hasShiftDown is gone in 26.4). */
	private static boolean shiftDown() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getWindow() == null) {
			return false;
		}
		long handle = mc.getWindow().handle();
		return InputConstants.isKeyDown(handle, InputConstants.KEY_LSHIFT)
				|| InputConstants.isKeyDown(handle, InputConstants.KEY_RSHIFT);
	}
}
