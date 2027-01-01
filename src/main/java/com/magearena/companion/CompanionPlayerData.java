package com.magearena.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Codec-persisted per-player S16 companion ownership & progression state.
 * Stored as Fabric Data Attachment {@code mage_arena:companion_data} with {@code copyOnDeath()},
 * so XP, level, and ownership survive logout, death, resummon, chunk unload, and restarts.
 */
public record CompanionPlayerData(CompanionSlot golem, CompanionSlot mushroomMan) {
	public static final CompanionPlayerData EMPTY =
			new CompanionPlayerData(CompanionSlot.EMPTY, CompanionSlot.EMPTY);

	public static final Codec<CompanionPlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
			CompanionSlot.CODEC.optionalFieldOf("golem", CompanionSlot.EMPTY)
					.forGetter(CompanionPlayerData::golem),
			CompanionSlot.CODEC.optionalFieldOf("mushroom_man", CompanionSlot.EMPTY)
					.forGetter(CompanionPlayerData::mushroomMan)
	).apply(i, CompanionPlayerData::new));

	public CompanionPlayerData {
		golem = golem == null ? CompanionSlot.EMPTY : golem;
		mushroomMan = mushroomMan == null ? CompanionSlot.EMPTY : mushroomMan;
	}

	/** Returns the persisted state slot for the requested companion type. */
	public CompanionSlot slotFor(CompanionType type) {
		return type == CompanionType.GOLEM ? golem : mushroomMan;
	}

	/** Returns a copy with the requested companion type's slot replaced. */
	public CompanionPlayerData withSlot(CompanionType type, CompanionSlot slot) {
		CompanionSlot safe = slot == null ? CompanionSlot.EMPTY : slot;
		return type == CompanionType.GOLEM
				? new CompanionPlayerData(safe, mushroomMan)
				: new CompanionPlayerData(golem, safe);
	}

	/** Persistent state for one player-owned companion slot (strictly max 1 per player per type). */
	public record CompanionSlot(
			int xp,
			int level,
			boolean deployed,
			String activeEntityUuid,
			String dimension,
			double lastX,
			double lastY,
			double lastZ) {
		public static final CompanionSlot EMPTY =
				new CompanionSlot(0, CompanionRules.LEVEL_NOVICE, false, "", "", 0.0, 0.0, 0.0);

		public static final Codec<CompanionSlot> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("xp", 0).forGetter(CompanionSlot::xp),
				Codec.INT.optionalFieldOf("level", CompanionRules.LEVEL_NOVICE).forGetter(CompanionSlot::level),
				Codec.BOOL.optionalFieldOf("deployed", false).forGetter(CompanionSlot::deployed),
				Codec.STRING.optionalFieldOf("active_entity_uuid", "").forGetter(CompanionSlot::activeEntityUuid),
				Codec.STRING.optionalFieldOf("dimension", "").forGetter(CompanionSlot::dimension),
				Codec.DOUBLE.optionalFieldOf("last_x", 0.0).forGetter(CompanionSlot::lastX),
				Codec.DOUBLE.optionalFieldOf("last_y", 0.0).forGetter(CompanionSlot::lastY),
				Codec.DOUBLE.optionalFieldOf("last_z", 0.0).forGetter(CompanionSlot::lastZ)
		).apply(i, CompanionSlot::new));

		public CompanionSlot {
			xp = Math.max(0, xp);
			level = CompanionRules.clampLevel(level);
			activeEntityUuid = activeEntityUuid == null ? "" : activeEntityUuid;
			dimension = dimension == null ? "" : dimension;
		}

		/** Marks the companion deployed with a single authoritative live entity UUID and position. */
		public CompanionSlot withDeployed(String entityUuid, String dim, double x, double y, double z) {
			return new CompanionSlot(xp, level, true, entityUuid == null ? "" : entityUuid,
					dim == null ? "" : dim, x, y, z);
		}

		/** Marks the companion stored/recalled or dead while preserving all XP and level. */
		public CompanionSlot withStored() {
			return new CompanionSlot(xp, level, false, "", dimension, lastX, lastY, lastZ);
		}

		/** Keeps {@code deployed} flag unchanged (e.g. on logout) while clearing the live UUID pointer. */
		public CompanionSlot withClearedEntityPointer() {
			return new CompanionSlot(xp, level, deployed, "", dimension, lastX, lastY, lastZ);
		}

		/** Updates XP and level while keeping deployment state intact. */
		public CompanionSlot withProgress(int newXp, int newLevel) {
			return new CompanionSlot(newXp, newLevel, deployed, activeEntityUuid, dimension, lastX, lastY, lastZ);
		}

		/** Updates last known location while keeping ownership/progression intact. */
		public CompanionSlot withLocation(String dim, double x, double y, double z) {
			return new CompanionSlot(xp, level, deployed, activeEntityUuid,
					dim == null ? "" : dim, x, y, z);
		}
	}
}
