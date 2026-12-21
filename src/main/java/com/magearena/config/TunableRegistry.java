package com.magearena.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Registry of every tunable, so tooling (later {@code /mage balance_report}) can print
 * the default and the effective value of each one. Values are read through suppliers so
 * they always reflect the config currently loaded.
 */
public final class TunableRegistry {
	public record Tunable(String key, String description, Object defaultValue, Supplier<?> current) {
		public Object currentValue() {
			return current.get();
		}
	}

	private final Map<String, Tunable> entries = new LinkedHashMap<>();

	public synchronized void register(String key, String description, Object defaultValue, Supplier<?> current) {
		if (entries.containsKey(key)) {
			throw new IllegalStateException("Tunable already registered: " + key);
		}
		entries.put(key, new Tunable(key, description, defaultValue, current));
	}

	public synchronized Optional<Tunable> find(String key) {
		return Optional.ofNullable(entries.get(key));
	}

	public synchronized List<Tunable> all() {
		return List.copyOf(entries.values());
	}

	public synchronized int size() {
		return entries.size();
	}

	public synchronized Map<String, Tunable> asMap() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(entries));
	}
}
