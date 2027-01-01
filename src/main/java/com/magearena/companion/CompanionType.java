package com.magearena.companion;

/**
 * The two player-owned S16 companion archetypes (spec 08, 09, 10).
 * Neither companion spawns naturally or in dungeon {@code spawn_overrides}.
 */
public enum CompanionType {
	GOLEM("golem", "golem_companion", "golem_charm"),
	MUSHROOM_MAN("mushroom_man", "mushroom_man_companion", "mushroom_man_charm");

	private final String id;
	private final String entityPath;
	private final String charmPath;

	CompanionType(String id, String entityPath, String charmPath) {
		this.id = id;
		this.entityPath = entityPath;
		this.charmPath = charmPath;
	}

	/** Stable storage key (e.g. {@code "golem"}, {@code "mushroom_man"}). */
	public String id() {
		return id;
	}

	/** Entity registry path under {@code mage_arena:}. */
	public String entityPath() {
		return entityPath;
	}

	/** Summon/recall charm item registry path under {@code mage_arena:}. */
	public String charmPath() {
		return charmPath;
	}

	/** Translation key for the companion display name. */
	public String nameKey() {
		return "entity.mage_arena." + entityPath;
	}

	/** Returns the matching type for a persisted id, or {@code null} if unknown. */
	public static CompanionType byId(String id) {
		if (id == null) {
			return null;
		}
		for (CompanionType type : values()) {
			if (type.id.equals(id)) {
				return type;
			}
		}
		return null;
	}
}
