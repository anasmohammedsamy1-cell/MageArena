package com.magearena.items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Pure, Minecraft-independent catalogue model defining the single ordered grouping of every
 * player-facing Mage Arena item for both the Creative Mode Tab and the browse-only Survival
 * Catalogue screen (S11 UI pass).
 *
 * <p>Internal visual-only display items ({@code fire_ball_orb}, {@code fire_ball_ring},
 * {@code bubble_shield}, {@code bubble_ring}) are intentionally excluded.
 */
public final class MageCatalogueModel {
	public enum Category {
		CORE_SPELLS("core", "mage_arena.catalogue.category.core", "mage_arena.catalogue.tab.core"),
		SPELL_ORBS("orbs", "mage_arena.catalogue.category.orbs", "mage_arena.catalogue.tab.orbs"),
		TORN_PAGES("pages", "mage_arena.catalogue.category.pages", "mage_arena.catalogue.tab.pages"),
		MATERIALS("materials", "mage_arena.catalogue.category.materials", "mage_arena.catalogue.tab.materials"),
		FRUITS("fruits", "mage_arena.catalogue.category.fruits", "mage_arena.catalogue.tab.fruits"),
		SOUPS("soups", "mage_arena.catalogue.category.soups", "mage_arena.catalogue.tab.soups"),
		TOOLS("tools", "mage_arena.catalogue.category.tools", "mage_arena.catalogue.tab.tools"),
		DUNGEON("dungeon", "mage_arena.catalogue.category.dungeon", "mage_arena.catalogue.tab.dungeon");

		private final String id;
		private final String titleKey;
		private final String shortTitleKey;

		Category(String id, String titleKey, String shortTitleKey) {
			this.id = id;
			this.titleKey = titleKey;
			this.shortTitleKey = shortTitleKey;
		}

		public String id() {
			return id;
		}

		public String titleKey() {
			return titleKey;
		}

		public String shortTitleKey() {
			return shortTitleKey;
		}
	}

	/** Single unique player-facing item entry with mini-Wiki translation keys. */
	public record CatalogueEntry(
			String id,
			Category category,
			String spellId,
			String nameKey,
			String descKey,
			String sourceKey) {
		public CatalogueEntry {
			if (id == null || id.isBlank()) {
				throw new IllegalArgumentException("Catalogue entry id must be non-blank");
			}
			if (category == null) {
				throw new IllegalArgumentException("Catalogue entry category must be non-null");
			}
			spellId = spellId == null ? "" : spellId;
			if (nameKey == null || nameKey.isBlank()) {
				throw new IllegalArgumentException("Catalogue entry nameKey must be non-blank");
			}
			if (descKey == null || descKey.isBlank()) {
				throw new IllegalArgumentException("Catalogue entry descKey must be non-blank");
			}
			sourceKey = sourceKey == null ? "" : sourceKey;
		}

		public boolean isSpellOrb() {
			return category == Category.SPELL_ORBS && !spellId.isEmpty();
		}
	}

	/** Visual row inside the scrollable native slot grid. */
	public sealed interface GridRow permits GridRow.Header, GridRow.Slots {
		record Header(Category category) implements GridRow {
		}

		record Slots(List<CatalogueEntry> entries) implements GridRow {
			public Slots {
				entries = List.copyOf(entries);
			}
		}
	}

	/** Pixel bounds of the draggable scrollbar thumb relative to the track top. */
	public record ThumbMetrics(int offsetY, int height) {
	}

	public static final List<String> TORN_PAGE_SPELLS_ORDERED = List.of(
			"thunderbolt",
			"dark_blast",
			"wisp",
			"rock",
			"divine_light",
			"blink",
			"doom",
			"bubble");

	public static final Set<String> EXCLUDED_VISUAL_ITEMS = Set.of(
			"fire_ball_orb",
			"fire_ball_ring",
			"fire_ball_orb_violet",
			"fire_ball_ring_violet",
			"bubble_shield",
			"bubble_ring");

	private static final int MIN_THUMB_HEIGHT = 15;

	private static final List<CatalogueEntry> ALL_ENTRIES = buildEntries();

	private MageCatalogueModel() {
	}

	private static List<CatalogueEntry> buildEntries() {
		List<CatalogueEntry> list = new ArrayList<>(56);

		// 1. Core & Spell Book
		list.add(item("spell_book", Category.CORE_SPELLS, "item.mage_arena.spell_book"));

		// 2. Spell Orbs (all 8 Book spells in SpellOrbRules order)
		for (String spellId : SpellOrbRules.BOOK_SPELLS_ORDERED) {
			list.add(new CatalogueEntry(
					"spell_orb:" + spellId,
					Category.SPELL_ORBS,
					spellId,
					"mage_arena.spell." + spellId + ".name",
					"mage_arena.catalogue.desc.spell_orb",
					"mage_arena.catalogue.source.spell_orb"));
		}

		// 3. Torn Pages (all 8 page spells in registration order)
		for (String spellId : TORN_PAGE_SPELLS_ORDERED) {
			String itemId = "torn_page_" + spellId;
			list.add(new CatalogueEntry(
					itemId,
					Category.TORN_PAGES,
					spellId,
					"item.mage_arena." + itemId,
					"mage_arena.catalogue.desc." + itemId,
					"mage_arena.catalogue.source.torn_page"));
		}

		// 4. Materials & Ore
		list.add(block("magic_ore", Category.MATERIALS));
		list.add(item("mana_dust", Category.MATERIALS, "item.mage_arena.mana_dust"));
		list.add(item("arcane_core", Category.MATERIALS, "item.mage_arena.arcane_core"));
		list.add(item("toad", Category.MATERIALS, "item.mage_arena.toad"));
		list.add(item("empty_soup_bowl", Category.MATERIALS, "item.mage_arena.empty_soup_bowl"));
		list.add(item("excalibur_broken_hilt", Category.MATERIALS, "item.mage_arena.excalibur_broken_hilt"));
		list.add(item("excalibur_blade", Category.MATERIALS, "item.mage_arena.excalibur_blade"));

		// 5. Spell Essence Fruits (7)
		for (FruitSchool school : FruitSchool.values()) {
			String fruitId = school.id();
			list.add(item(fruitId, Category.FRUITS, "item.mage_arena." + fruitId));
		}

		// 6. Soups (5)
		list.add(item("log_soup", Category.SOUPS, "item.mage_arena.log_soup"));
		list.add(item("rock_soup", Category.SOUPS, "item.mage_arena.rock_soup"));
		list.add(item("crystal_soup", Category.SOUPS, "item.mage_arena.crystal_soup"));
		list.add(item("mushroom_soup", Category.SOUPS, "item.mage_arena.mushroom_soup"));
		list.add(item("frog_soup", Category.SOUPS, "item.mage_arena.frog_soup"));

		// 7. Crafted Tools (10)
		list.add(item("excalibur", Category.TOOLS, "item.mage_arena.excalibur"));
		list.add(item("walking_stick", Category.TOOLS, "item.mage_arena.walking_stick"));
		list.add(item("fungal_walking_stick", Category.TOOLS, "item.mage_arena.fungal_walking_stick"));
		list.add(item("boinger", Category.TOOLS, "item.mage_arena.boinger"));
		list.add(item("ray_of_shrink", Category.TOOLS, "item.mage_arena.ray_of_shrink"));
		list.add(item("levitator", Category.TOOLS, "item.mage_arena.levitator"));
		list.add(item("throwing_stone", Category.TOOLS, "item.mage_arena.throwing_stone"));
		list.add(item("bramble_spikes", Category.TOOLS, "item.mage_arena.bramble_spikes"));
		list.add(item("spore_frog", Category.TOOLS, "item.mage_arena.spore_frog"));
		list.add(item("frog_balloon", Category.TOOLS, "item.mage_arena.frog_balloon"));

		// 8. Dungeon Blocks, Compasses & Notes (6)
		list.add(block("flag_altar", Category.DUNGEON));
		list.add(block("dungeon_chest", Category.DUNGEON));
		list.add(block("talking_mirror", Category.DUNGEON));
		list.add(item("flag_compass", Category.DUNGEON, "item.mage_arena.flag_compass"));
		list.add(item("nether_flag_compass", Category.DUNGEON, "item.mage_arena.nether_flag_compass"));
		list.add(item("dungeon_note", Category.DUNGEON, "item.mage_arena.dungeon_note"));

		return Collections.unmodifiableList(list);
	}

	private static CatalogueEntry item(String id, Category category, String nameKey) {
		return new CatalogueEntry(
				id,
				category,
				"",
				nameKey,
				"mage_arena.catalogue.desc." + id,
				"mage_arena.catalogue.source." + id);
	}

	private static CatalogueEntry block(String id, Category category) {
		return new CatalogueEntry(
				id,
				category,
				"",
				"block.mage_arena." + id,
				"mage_arena.catalogue.desc." + id,
				"mage_arena.catalogue.source." + id);
	}

	/** Ordered, duplicate-free master list of all player-facing Mage Arena items. */
	public static List<CatalogueEntry> allEntries() {
		return ALL_ENTRIES;
	}

	/** Verifies every entry in {@code entries} has a unique logical id. */
	public static boolean hasUniqueIds(List<CatalogueEntry> entries) {
		Set<String> seen = new LinkedHashSet<>();
		for (CatalogueEntry entry : entries) {
			if (entry == null || !seen.add(entry.id())) {
				return false;
			}
		}
		return true;
	}

	/** Returns true when a registry item path is an excluded internal visual display item. */
	public static boolean isExcludedVisualItem(String path) {
		return path != null && EXCLUDED_VISUAL_ITEMS.contains(path);
	}

	/**
	 * Filters entries by optional category and case-insensitive substring query matching display
	 * name, category name, raw id, spell id, or mini-Wiki description.
	 */
	public static List<CatalogueEntry> filter(
			List<CatalogueEntry> entries,
			String rawQuery,
			Category categoryFilter,
			Function<CatalogueEntry, String> displayNameLookup,
			Function<CatalogueEntry, String> categoryNameLookup,
			Function<CatalogueEntry, String> descriptionLookup) {
		String needle = normalizeQuery(rawQuery);
		List<CatalogueEntry> result = new ArrayList<>();
		for (CatalogueEntry entry : entries) {
			if (categoryFilter != null && entry.category() != categoryFilter) {
				continue;
			}
			if (needle.isEmpty()) {
				result.add(entry);
				continue;
			}
			String name = safeLower(displayNameLookup.apply(entry));
			String category = safeLower(categoryNameLookup.apply(entry));
			String desc = safeLower(descriptionLookup.apply(entry));
			String id = safeLower(entry.id());
			String spell = safeLower(entry.spellId());
			if (name.contains(needle)
					|| category.contains(needle)
					|| desc.contains(needle)
					|| id.contains(needle)
					|| (!spell.isEmpty() && spell.contains(needle))) {
				result.add(entry);
			}
		}
		return result;
	}

	public static String normalizeQuery(String rawQuery) {
		return rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
	}

	private static String safeLower(String text) {
		return text == null ? "" : text.toLowerCase(Locale.ROOT);
	}

	/** Groups entries by category in enum order, omitting empty categories. */
	public static Map<Category, List<CatalogueEntry>> groupByCategory(List<CatalogueEntry> entries) {
		Map<Category, List<CatalogueEntry>> grouped = new LinkedHashMap<>();
		for (Category category : Category.values()) {
			grouped.put(category, new ArrayList<>());
		}
		for (CatalogueEntry entry : entries) {
			grouped.get(entry.category()).add(entry);
		}
		grouped.entrySet().removeIf(e -> e.getValue().isEmpty());
		return grouped;
	}

	/**
	 * Builds scrollable grid rows with category headers followed by chunks of up to
	 * {@code columns} item slots.
	 */
	public static List<GridRow> computeGridRows(List<CatalogueEntry> entries, int columns) {
		int cols = Math.max(1, columns);
		List<GridRow> rows = new ArrayList<>();
		Map<Category, List<CatalogueEntry>> grouped = groupByCategory(entries);
		for (Map.Entry<Category, List<CatalogueEntry>> group : grouped.entrySet()) {
			rows.add(new GridRow.Header(group.getKey()));
			List<CatalogueEntry> items = group.getValue();
			for (int i = 0; i < items.size(); i += cols) {
				int end = Math.min(items.size(), i + cols);
				rows.add(new GridRow.Slots(items.subList(i, end)));
			}
		}
		return rows;
	}

	public static int maxScrollRow(int totalRows, int visibleRows) {
		return Math.max(0, totalRows - Math.max(1, visibleRows));
	}

	public static int clampScrollRow(int row, int totalRows, int visibleRows) {
		int max = maxScrollRow(totalRows, visibleRows);
		if (row < 0) {
			return 0;
		}
		return Math.min(row, max);
	}

	/** Computes native scrollbar thumb offset and height, keeping the thumb comfortably draggable. */
	public static ThumbMetrics thumbMetrics(int trackHeight, int visibleRows, int totalRows, int scrollRow) {
		int safeTrack = Math.max(1, trackHeight);
		int safeVisible = Math.max(1, visibleRows);
		if (totalRows <= safeVisible) {
			return new ThumbMetrics(0, safeTrack);
		}
		int rawHeight = (int) Math.round((double) safeTrack * safeVisible / totalRows);
		int thumbHeight = Math.max(Math.min(MIN_THUMB_HEIGHT, safeTrack), Math.min(safeTrack, rawHeight));
		int travel = Math.max(0, safeTrack - thumbHeight);
		int maxRow = maxScrollRow(totalRows, safeVisible);
		int clamped = Math.max(0, Math.min(scrollRow, maxRow));
		int offsetY = maxRow == 0 ? 0 : (int) Math.round((double) travel * clamped / maxRow);
		return new ThumbMetrics(offsetY, thumbHeight);
	}

	/** Converts a mouse position inside the scrollbar track into a clamped scroll row. */
	public static int scrollRowFromThumbOffset(double localY, int trackHeight, int thumbHeight, int maxScrollRow) {
		if (maxScrollRow <= 0) {
			return 0;
		}
		int travel = Math.max(1, trackHeight - thumbHeight);
		double ratio = Math.max(0.0, Math.min(1.0, localY / travel));
		return Math.max(0, Math.min(maxScrollRow, (int) Math.round(ratio * maxScrollRow)));
	}

	/**
	 * Converts an SDL3 mouse wheel vertical delta into integer row steps, preserving fractional
	 * trackpad momentum via the returned remainder.
	 */
	public static int consumeWheelRows(double accumulatedDelta, double[] outRemainder) {
		int rows = (int) accumulatedDelta;
		if (outRemainder != null && outRemainder.length > 0) {
			outRemainder[0] = accumulatedDelta - rows;
		}
		return -rows;
	}
}
