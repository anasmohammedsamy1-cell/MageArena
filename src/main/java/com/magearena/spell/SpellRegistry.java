package com.magearena.spell;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registry of spell ids to spells. Registration happens once at mod init. */
public final class SpellRegistry {
	private static final Map<String, Spell> SPELLS = new LinkedHashMap<>();

	private SpellRegistry() {
	}

	public static synchronized void register(Spell spell) {
		if (SPELLS.putIfAbsent(spell.id(), spell) != null) {
			throw new IllegalStateException("Duplicate spell id " + spell.id());
		}
	}

	public static synchronized Optional<Spell> get(String id) {
		return Optional.ofNullable(SPELLS.get(id));
	}

	public static synchronized Collection<Spell> all() {
		return java.util.List.copyOf(SPELLS.values());
	}
}
