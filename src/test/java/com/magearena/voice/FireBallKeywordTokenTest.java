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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Verifies the S04 voice keyword contract for Fire Ball:
 * exact phrase "fire ball" only (no aliases like "fire" or "ball"),
 * and every BPE token in keywords.tsv exists in the pinned model's tokens.txt.
 */
class FireBallKeywordTokenTest {
	private static final Path PHRASES_TSV = Path.of("tools/voice/phrases.tsv");
	private static final Path KEYWORDS_TSV = Path.of("src/main/resources/assets/mage_arena/voice/keywords.tsv");

	@Test
	void fireBallHasExactPhraseOnlyAndNoAliases() throws IOException {
		Map<String, String> phrases = loadTsv(PHRASES_TSV);
		assertEquals("fire ball", phrases.get("fire_ball"), "fire_ball phrase must be exactly 'fire ball'");
		assertFalse(phrases.values().contains("fire"), "alias 'fire' is forbidden");
		assertFalse(phrases.values().contains("ball"), "alias 'ball' is forbidden");

		MageArenaConfig.SpellKeyword kw = MageArenaConfig.defaultSpells().get("fire_ball");
		assertNotNull(kw, "defaultSpells must include fire_ball");
		assertEquals("fire ball", kw.phrase, "config default phrase for fire_ball must be 'fire ball'");

		Map<String, String> keywords = loadTsv(KEYWORDS_TSV);
		String tokens = keywords.get("fire_ball");
		assertNotNull(tokens, "keywords.tsv must contain a fire_ball row");
		assertFalse(tokens.isBlank(), "keywords.tsv row for fire_ball must not be blank");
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

		Map<String, String> keywords = loadTsv(KEYWORDS_TSV);
		assertTrue(keywords.containsKey("fire_ball"), "keywords.tsv must include fire_ball");
		for (Map.Entry<String, String> entry : keywords.entrySet()) {
			String[] pieces = entry.getValue().trim().split("\\s+");
			for (String piece : pieces) {
				assertTrue(vocab.contains(piece),
						"Token '" + piece + "' for keyword '" + entry.getKey() + "' is missing from tokens.txt");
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

	private static Map<String, String> loadTsv(Path path) throws IOException {
		Map<String, String> map = new HashMap<>();
		for (String raw : Files.readAllLines(path, StandardCharsets.UTF_8)) {
			if (raw.isBlank() || raw.startsWith("#")) {
				continue;
			}
			int tab = raw.indexOf('\t');
			if (tab > 0) {
				map.put(raw.substring(0, tab), raw.substring(tab + 1));
			}
		}
		return map;
	}
}
