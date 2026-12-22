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

	private final Map<String, List<String>> tokensById;

	private KeywordTable(Map<String, List<String>> tokensById) {
		Map<String, List<String>> copy = new LinkedHashMap<>();
		for (Map.Entry<String, List<String>> e : tokensById.entrySet()) {
			copy.put(e.getKey(), Collections.unmodifiableList(new ArrayList<>(e.getValue())));
		}
		this.tokensById = Collections.unmodifiableMap(copy);
	}

	/**
	 * Parses rows of {@code <id><TAB><pieces>}. Multiple rows with the same id are supported (e.g.
	 * {@code fire_ball} matching both {@code "fire ball"} and {@code "fireball"}). Lines starting
	 * with '#' and blank lines are skipped.
	 */
	public static KeywordTable parse(List<String> lines) {
		Map<String, List<String>> rows = new LinkedHashMap<>();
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
			List<String> variants = rows.computeIfAbsent(id, k -> new ArrayList<>());
			if (!variants.contains(pieces)) {
				variants.add(pieces);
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
		List<String> list = tokensById.get(id);
		return (list == null || list.isEmpty()) ? Optional.empty() : Optional.of(list.get(0));
	}

	/** Returns all BPE piece variants registered for {@code id}. */
	public List<String> allPieces(String id) {
		List<String> list = tokensById.get(id);
		return list == null ? List.of() : list;
	}

	/**
	 * sherpa-onnx keyword string for the given ids, emitting one entry per phrase variant, joined by '/'.
	 * Boost and threshold come from the supplied functions (config, times the client sensitivity). The result
	 * is passed to {@code createStream}, with an empty keywords file in the spotter config (checked in the offline
	 * harness: per-stream keywords only work then).
	 */
	public String keywordString(Collection<String> enabledIds, ToDoubleFunction<String> boostOf,
			ToDoubleFunction<String> thresholdOf) {
		List<String> entries = new ArrayList<>();
		for (String id : enabledIds) {
			List<String> variants = tokensById.get(id);
			if (variants == null || variants.isEmpty()) {
				continue;
			}
			double boost = boostOf.applyAsDouble(id);
			double threshold = thresholdOf.applyAsDouble(id);
			for (String pieces : variants) {
				entries.add(String.format(Locale.ROOT, "%s :%.2f #%.3f @%s", pieces, boost, threshold, id));
			}
		}
		return String.join("/", entries);
	}
}
