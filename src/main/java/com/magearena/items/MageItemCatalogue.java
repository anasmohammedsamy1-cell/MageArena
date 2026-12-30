package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Single source of truth for listing every registered Mage Arena item in a logical,
 * stable order. Shared by the Creative "Mage Arena" tab (common registration) and the
 * client-side Survival catalogue screen, so both surfaces always agree.
 *
 * <p>The list is derived at runtime from {@link BuiltInRegistries#ITEM} filtered to this
 * mod's namespace, which means newly registered items appear automatically. Items are
 * grouped by category rank (spells &rarr; materials &rarr; fruits &rarr; soups &rarr; tools
 * &rarr; world &rarr; internal visuals &rarr; anything else) and ordered alphabetically
 * within each group. Internal display-only visuals (fire-ball/bubble effect models) sort
 * last; they are still listed because the Creative tab contract is "all registered items".
 */
public final class MageItemCatalogue {
	private static final Set<String> FRUITS = Set.of(
			"ember_berry", "frostbloom", "voidcap", "stormleaf", "dawnpetal", "stonebud", "wildroot");
	private static final Set<String> TOOLS = Set.of(
			"excalibur", "excalibur_broken_hilt", "excalibur_blade",
			"walking_stick", "fungal_walking_stick", "boinger", "ray_of_shrink", "levitator",
			"throwing_stone", "bramble_spikes", "spore_frog", "frog_balloon");
	private static final Set<String> WORLD = Set.of(
			"magic_ore", "talking_mirror", "flag_altar", "dungeon_chest", "dungeon_note",
			"flag_compass", "nether_flag_compass");
	private static final Set<String> MATERIALS = Set.of("mana_dust", "arcane_core", "toad");

	/** Result items of the craftable S11 recipes (see data/mage_arena/recipe/). */
	private static final Set<String> CRAFTABLE = Set.of(
			"empty_soup_bowl", "log_soup", "rock_soup", "crystal_soup", "mushroom_soup", "frog_soup",
			"walking_stick", "fungal_walking_stick", "boinger", "ray_of_shrink", "levitator",
			"throwing_stone", "bramble_spikes", "spore_frog", "frog_balloon", "spell_book");

	private MageItemCatalogue() {
	}

	public static String pathOf(Item item) {
		Identifier id = BuiltInRegistries.ITEM.getKey(item);
		return id == null ? "" : id.getPath();
	}

	/** Internal display-only effect items (no gameplay use; shown last). */
	public static boolean isInternalVisual(Item item) {
		String path = pathOf(item);
		return path.startsWith("fire_ball_") || path.startsWith("bubble_");
	}

	public static boolean isCraftable(Item item) {
		return CRAFTABLE.contains(pathOf(item));
	}

	private static int categoryRank(String path) {
		if (path.equals("spell_book") || path.equals("spell_orb") || path.startsWith("torn_page_")) {
			return 0;
		}
		if (MATERIALS.contains(path)) {
			return 1;
		}
		if (FRUITS.contains(path)) {
			return 2;
		}
		if (path.equals("empty_soup_bowl") || path.endsWith("_soup")) {
			return 3;
		}
		if (TOOLS.contains(path)) {
			return 4;
		}
		if (WORLD.contains(path)) {
			return 5;
		}
		if (path.startsWith("fire_ball_") || path.startsWith("bubble_")) {
			return 6;
		}
		return 7;
	}

	/** All registered {@code mage_arena} items in catalogue order (fresh list per call). */
	public static List<Item> orderedItems() {
		List<Item> items = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			Identifier id = BuiltInRegistries.ITEM.getKey(item);
			if (id != null && MageArena.MOD_ID.equals(id.getNamespace())) {
				items.add(item);
			}
		}
		items.sort(Comparator
				.comparingInt((Item item) -> categoryRank(pathOf(item)))
				.thenComparing(item -> pathOf(item).toLowerCase(Locale.ROOT)));
		return items;
	}
}
