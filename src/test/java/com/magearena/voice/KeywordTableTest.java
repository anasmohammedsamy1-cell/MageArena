package com.magearena.voice;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeywordTableTest {

	@Test
	void bundledTableHasEveryPhraseIncludingMagicMissile() throws IOException {
		KeywordTable t = KeywordTable.loadBundled();
		Set<String> ids = t.ids();
		assertTrue(ids.contains("magic_missile"));
		assertTrue(ids.contains("worm_hole"));
		assertTrue(ids.contains("worm_hole_exit"));
		assertEquals(18, ids.size(), "17 spell/phrase ids plus the S14 mirror phrase");
	}

	@Test
	void keywordFileLinesJoinWithSlashAndCarryBoostThresholdAndId() {
		KeywordTable t = KeywordTable.parse(List.of("worm_hole\t▁W OR M", "doom\t▁DO OM"));
		String out = t.keywordString(List.of("worm_hole", "doom"), id -> 1.5, id -> 0.25);
		assertEquals("▁W OR M :1.50 #0.250 @worm_hole/▁DO OM :1.50 #0.250 @doom", out);
	}

	@Test
	void keywordStringSkipsUnknownIds() {
		KeywordTable t = KeywordTable.parse(List.of("doom\t▁DO OM"));
		assertEquals("", t.keywordString(List.of("nope"), id -> 1, id -> 0.3));
	}

	@Test
	void rejectsBadRowsAndEmptyTablesAndSupportsMultiPhraseIds() {
		assertThrows(IllegalArgumentException.class, () -> KeywordTable.parse(List.of("doom")));
		assertThrows(IllegalArgumentException.class, () -> KeywordTable.parse(List.of("Doom\t▁DO OM")));
		assertThrows(IllegalArgumentException.class, () -> KeywordTable.parse(List.of("doom\tA/B")));
		assertThrows(IllegalArgumentException.class, () -> KeywordTable.parse(List.of("# only a comment")));

		// Identical duplicate rows for the same id are deduplicated cleanly.
		KeywordTable deduped = KeywordTable.parse(List.of("doom\t▁DO OM", "doom\t▁DO OM"));
		assertEquals(List.of("▁DO OM"), deduped.allPieces("doom"));

		// Distinct phrases for the same id (e.g. "fire ball" and "fireball") are both kept and emitted.
		KeywordTable multi = KeywordTable.parse(List.of("fire_ball\t▁FI RE ▁BA LL", "fire_ball\t▁FI RE B AL L"));
		assertEquals(2, multi.allPieces("fire_ball").size());
	}

	@Test
	void commentsAndBlankLinesAreSkipped() {
		KeywordTable t = KeywordTable.parse(List.of("# header", "", "doom\t▁DO OM"));
		assertEquals(Set.of("doom"), t.ids());
		assertFalse(t.pieces("doom").isEmpty());
	}
}
