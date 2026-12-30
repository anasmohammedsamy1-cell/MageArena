package com.magearena.items;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MageCatalogueModelTest {
	@Test
	void masterListIsUniqueAndExcludesInternalVisualItems() {
		List<MageCatalogueModel.CatalogueEntry> all = MageCatalogueModel.allEntries();
		assertEquals(52, all.size(), "Expected 52 player-facing Mage Arena catalogue entries");
		assertTrue(MageCatalogueModel.hasUniqueIds(all), "Catalogue ids must be unique");

		for (MageCatalogueModel.CatalogueEntry entry : all) {
			assertFalse(MageCatalogueModel.isExcludedVisualItem(entry.id()),
					"Internal visual item leaked into catalogue: " + entry.id());
		}
		assertTrue(MageCatalogueModel.isExcludedVisualItem("fire_ball_orb"));
		assertTrue(MageCatalogueModel.isExcludedVisualItem("bubble_shield"));
	}

	@Test
	void categoryGroupingPreservesOrderAndContainsAllSpellOrbsAndPages() {
		Map<MageCatalogueModel.Category, List<MageCatalogueModel.CatalogueEntry>> grouped =
				MageCatalogueModel.groupByCategory(MageCatalogueModel.allEntries());
		assertEquals(List.of(MageCatalogueModel.Category.values()), List.copyOf(grouped.keySet()));
		assertEquals(1, grouped.get(MageCatalogueModel.Category.CORE_SPELLS).size());
		assertEquals(8, grouped.get(MageCatalogueModel.Category.SPELL_ORBS).size());
		assertEquals(8, grouped.get(MageCatalogueModel.Category.TORN_PAGES).size());
		assertEquals(7, grouped.get(MageCatalogueModel.Category.MATERIALS).size());
		assertEquals(7, grouped.get(MageCatalogueModel.Category.FRUITS).size());
		assertEquals(5, grouped.get(MageCatalogueModel.Category.SOUPS).size());
		assertEquals(10, grouped.get(MageCatalogueModel.Category.TOOLS).size());
		assertEquals(6, grouped.get(MageCatalogueModel.Category.DUNGEON).size());

		List<String> orbSpells = grouped.get(MageCatalogueModel.Category.SPELL_ORBS).stream()
				.map(MageCatalogueModel.CatalogueEntry::spellId)
				.toList();
		assertEquals(SpellOrbRules.BOOK_SPELLS_ORDERED, orbSpells);
	}

	@Test
	void filterMatchesNameCategoryIdAndDescriptionCaseInsensitively() {
		List<MageCatalogueModel.CatalogueEntry> all = MageCatalogueModel.allEntries();
		List<MageCatalogueModel.CatalogueEntry> byName = MageCatalogueModel.filter(
				all,
				"excalibur",
				null,
				e -> e.id().replace('_', ' '),
				e -> e.category().id(),
				e -> "desc " + e.id());
		assertEquals(3, byName.size(), "Should match hilt, blade, and Excalibur");

		List<MageCatalogueModel.CatalogueEntry> scoped = MageCatalogueModel.filter(
				all,
				"soup",
				MageCatalogueModel.Category.SOUPS,
				e -> e.id(),
				e -> e.category().id(),
				e -> "consumable brew");
		assertEquals(5, scoped.size());

		List<MageCatalogueModel.CatalogueEntry> byDesc = MageCatalogueModel.filter(
				all,
				"consumable brew",
				null,
				e -> e.id(),
				e -> e.category().id(),
				e -> e.category() == MageCatalogueModel.Category.SOUPS ? "consumable brew" : "other");
		assertEquals(5, byDesc.size());
	}

	@Test
	void gridRowsAndScrollMathStayClampedAndDraggable() {
		List<MageCatalogueModel.GridRow> rows = MageCatalogueModel.computeGridRows(
				MageCatalogueModel.allEntries(), 9);
		assertTrue(rows.get(0) instanceof MageCatalogueModel.GridRow.Header h
				&& h.category() == MageCatalogueModel.Category.CORE_SPELLS);
		assertEquals(17, rows.size(), "8 category headers + 9 slot rows for 52 items across 9 columns");

		assertEquals(0, MageCatalogueModel.maxScrollRow(5, 8));
		assertEquals(9, MageCatalogueModel.maxScrollRow(17, 8));
		assertEquals(0, MageCatalogueModel.clampScrollRow(-4, 17, 8));
		assertEquals(9, MageCatalogueModel.clampScrollRow(99, 17, 8));

		var fullThumb = MageCatalogueModel.thumbMetrics(100, 8, 5, 0);
		assertEquals(0, fullThumb.offsetY());
		assertEquals(100, fullThumb.height());

		var top = MageCatalogueModel.thumbMetrics(100, 8, 17, 0);
		var bottom = MageCatalogueModel.thumbMetrics(100, 8, 17, 9);
		assertEquals(0, top.offsetY());
		assertEquals(100 - bottom.height(), bottom.offsetY());
		assertEquals(0, MageCatalogueModel.scrollRowFromThumbOffset(-5, 100, bottom.height(), 9));
		assertEquals(9, MageCatalogueModel.scrollRowFromThumbOffset(200, 100, bottom.height(), 9));

		double[] rem = new double[1];
		assertEquals(0, MageCatalogueModel.consumeWheelRows(0.4, rem));
		assertEquals(0.4, rem[0], 1e-6);
		assertEquals(-1, MageCatalogueModel.consumeWheelRows(rem[0] + 0.8, rem));
		assertEquals(0.2, rem[0], 1e-6);
	}
}
