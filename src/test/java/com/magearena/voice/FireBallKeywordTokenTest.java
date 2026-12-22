package com.magearena.voice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.magearena.config.MageArenaConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Verifies the S04 voice keyword contract for Fire Ball:
 * both "fire ball" and compound "fireball" phrases are registered (NO "fire", "ball", or "fire bowl"),
 * KeywordTable emits every variant for the same spell id, and every BPE token in keywords.tsv exists
 * in the pinned model's tokens.txt when fetched by CI.
 */
class FireBallKeywordTokenTest {
	private static final Path PHRASES_TSV = Path.of("tools/voice/phrases.tsv");
	private static final Path KEYWORDS_TSV = Path.of("src/main/resources/assets/mage_arena/voice/keywords.tsv");

	@Test
	void fireBallHasBothCompoundAndSpacedPhrasesAndNoForbiddenAliases() throws IOException {
		Map<String, List<String>> phrases = loadMultiTsv(PHRASES_TSV);
		List<String> fbPhrases = phrases.getOrDefault("fire_ball", List.of());
		assertTrue(fbPhrases.contains("fire ball"), "fire_ball must include 'fire ball'");
		assertTrue(fbPhrases.contains("fireball"), "fire_ball must include compound 'fireball'");
		assertEquals(2, fbPhrases.size(), "fire_ball must have exactly 'fire ball' and 'fireball'");

		Set<String> allPhrases = new HashSet<>();
		phrases.values().forEach(allPhrases::addAll);
		assertFalse(allPhrases.contains("fire"), "alias 'fire' is forbidden");
		assertFalse(allPhrases.contains("ball"), "alias 'ball' is forbidden");
		assertFalse(allPhrases.contains("fire bowl"), "alias 'fire bowl' is forbidden");

		MageArenaConfig.SpellKeyword kw = MageArenaConfig.defaultSpells().get("fire_ball");
		assertNotNull(kw, "defaultSpells must include fire_ball");
		assertEquals("fire ball", kw.phrase, "config default phrase for fire_ball must be 'fire ball'");
		assertEquals(0.18, kw.threshold, 1e-6);
		assertEquals(3.0, kw.boost, 1e-6);

		Map<String, List<String>> keywords = loadMultiTsv(KEYWORDS_TSV);
		List<String> fbTokens = keywords.getOrDefault("fire_ball", List.of());
		assertFalse(fbTokens.isEmpty(), "keywords.tsv must contain fire_ball token row(s)");

		// Verify KeywordTable accepts multiple rows for the same spell id and emits both entries.
		KeywordTable parsed = KeywordTable.parse(List.of(
				"fire_ball\t▁FIRE ▁BALL",
				"fire_ball\t▁FIRE BALL"));
		assertEquals(2, parsed.allPieces("fire_ball").size());
		String kwStr = parsed.keywordString(List.of("fire_ball"), id -> 3.0, id -> 0.18);
		assertTrue(kwStr.contains("▁FIRE ▁BALL :3.00 #0.180 @fire_ball"));
		assertTrue(kwStr.contains("▁FIRE BALL :3.00 #0.180 @fire_ball"));
	}

	@Test
	void everyFireBallAndKeywordTokenExistsInTokensTxt() throws IOException {
		Path tokensFile = findTokensTxt();
		assumeTrue(tokensFile != null && Files.exists(tokensFile),
				"tokens.txt not present locally (fetched by Gradle fetchVoiceAssets in CI)");

		Set<String> vocab = new HashSet<>();
		for (String line : Files.readAllLines(tokensFile, StandardCharsets.UTF_8)) {
			String trimmed = line.trim();
			if (!trimmed.isEmpty()) {
				vocab.add(trimmed.split("\\s+")[0]);
			}
		}
		assertFalse(vocab.isEmpty(), "tokens.txt vocabulary must not be empty");

		Map<String, List<String>> keywords = loadMultiTsv(KEYWORDS_TSV);
		assertTrue(keywords.containsKey("fire_ball"), "keywords.tsv must include fire_ball");
		assertEquals(2, keywords.get("fire_ball").size(),
				"CI-regenerated keywords.tsv must include both 'fire ball' and 'fireball' rows");
		for (Map.Entry<String, List<String>> entry : keywords.entrySet()) {
			for (String rowTokens : entry.getValue()) {
				for (String piece : rowTokens.trim().split("\\s+")) {
					assertTrue(vocab.contains(piece),
							"Token '" + piece + "' for keyword '" + entry.getKey() + "' is missing from tokens.txt");
				}
			}
		}
	}

	private static Path findTokensTxt() {
		String cache = System.getProperty("magearena.voice.cache");
		if (cache != null && !cache.isBlank()) {
			Path candidate = Path.of(cache, "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01", "tokens.txt");
			if (Files.exists(candidate)) {
				return candidate;
			}
		}
		Path generated = Path.of("build/generated/voice/resources/assets/mage_arena/voice/models/tokens.txt");
		return Files.exists(generated) ? generated : null;
	}

	private static Map<String, List<String>> loadMultiTsv(Path path) throws IOException {
		Map<String, List<String>> map = new HashMap<>();
		for (String raw : Files.readAllLines(path, StandardCharsets.UTF_8)) {
			if (raw.isBlank() || raw.startsWith("#")) {
				continue;
			}
			int tab = raw.indexOf('\t');
			if (tab > 0) {
				map.computeIfAbsent(raw.substring(0, tab), k -> new ArrayList<>()).add(raw.substring(tab + 1));
			}
		}
		return map;
	}
}
