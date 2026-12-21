package com.magearena.voice;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * Keyword token table, generated at build time by {@code tools/voice/generate_keywords.py} from the phrase list
 * (spec 03). Each row is a spell id and its BPE pieces. Runtime keyword strings add boost, threshold and id, using
 * the config values (sherpa-onnx format: {@code ▁L IGHT ▁UP :1.50 #0.25 @light_up}).
 *
 * <p>Pure logic: no client classes.
 */
public final class KeywordTable {
	public static final String RESOURCE = "assets/mage_arena/voice/keywords.tsv";

	private final Map<String, String> tokensById;

	private KeywordTable(Map<String, String> tokensById) {
		this.tokensById = Collections.unmodifiableMap(tokensById);
	}

	/** Parses rows of {@code <id><TAB><pieces>}. Lines starting with '#' and blank lines are skipped. */
	public static KeywordTable parse(List<String> lines) {
		Map<String, String> rows = new LinkedHashMap<>();
		for (String raw : lines) {
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			String[] cols = raw.split("\t", -1);
			if (cols.length != 2 || cols[0].isBlank() || cols[1].isBlank()) {
				throw new IllegalArgumentException("bad keyword row: " + raw);
			}
			String id = cols[0].strip();
			String pieces = cols[1].strip();
			if (!id.matches("[a-z_]{1,32}")) {
				throw new IllegalArgumentException("bad keyword id: " + id);
			}
			if (pieces.indexOf(':') >= 0 || pieces.indexOf('#') >= 0 || pieces.indexOf('@') >= 0 || pieces.indexOf('/') >= 0) {
				throw new IllegalArgumentException("keyword pieces must not contain : # @ /: " + id);
			}
			if (rows.put(id, pieces) != null) {
				throw new IllegalArgumentException("duplicate keyword id: " + id);
			}
		}
		if (rows.isEmpty()) {
			throw new IllegalArgumentException("keyword table is empty");
		}
		return new KeywordTable(rows);
	}

	/** Loads the table bundled in the mod. Throws if the resource is missing. */
	public static KeywordTable loadBundled() throws IOException {
		try (InputStream in = KeywordTable.class.getClassLoader().getResourceAsStream(RESOURCE)) {
			if (in == null) {
				throw new IOException("missing resource " + RESOURCE);
			}
			return parse(List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")));
		}
	}

	public Set<String> ids() {
		return tokensById.keySet();
	}

	public Optional<String> pieces(String id) {
		return Optional.ofNullable(tokensById.get(id));
	}

	/**
	 * sherpa-onnx keyword string for the given ids, one entry each, joined by '/'. Boost and threshold come from the
	 * supplied functions (config, times the client sensitivity). The result is passed to {@code createStream}, with an
	 * empty keywords file in the spotter config (checked in the offline harness: per-stream keywords only work then).
	 */
	public String keywordString(Collection<String> enabledIds, ToDoubleFunction<String> boostOf,
			ToDoubleFunction<String> thresholdOf) {
		List<String> entries = new ArrayList<>();
		for (String id : enabledIds) {
			String pieces = tokensById.get(id);
			if (pieces == null) {
				continue;
			}
			entries.add(String.format(Locale.ROOT, "%s :%.2f #%.3f @%s", pieces, boostOf.applyAsDouble(id),
					thresholdOf.applyAsDouble(id), id));
		}
		return String.join("/", entries);
	}
}
