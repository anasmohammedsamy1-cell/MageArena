package com.magearena.relic;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Exact 8 Relics from spec 08 (S12). Pure, Minecraft-independent enum.
 */
public enum RelicType {
	HEARTWOOD_ACORN("heartwood_acorn"),
	TOAD_KINGS_TONGUE_STONE("toad_kings_tongue_stone"),
	PRISM_CORE("prism_core"),
	EMBER_HEART("ember_heart"),
	LICHS_PHYLACTERY("lichs_phylactery"),
	SPORECAP_PENDANT("sporecap_pendant"),
	STORM_FEATHER("storm_feather"),
	GHAST_HEART("ghast_heart");

	private final String id;

	RelicType(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "item.mage_arena." + id;
	}

	public String effectKey() {
		return "mage_arena.relic." + id + ".effect";
	}

	public static Optional<RelicType> byId(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		for (RelicType type : values()) {
			if (type.id.equals(id)) {
				return Optional.of(type);
			}
		}
		return Optional.empty();
	}

	public static List<String> allIds() {
		return Arrays.stream(values()).map(RelicType::id).toList();
	}
}
