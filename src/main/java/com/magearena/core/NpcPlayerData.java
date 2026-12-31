package com.magearena.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Persistent, player-specific S14 NPC trade state. No static authoritative map is used. */
public record NpcPlayerData(
		long gnomeCooldownUntilGameTick,
		int gnomeUnsuccessfulTrades,
		List<String> knownPageIds) {
	public static final NpcPlayerData EMPTY = new NpcPlayerData(0L, 0, List.of());

	public static final Codec<NpcPlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("gnome_cooldown_until_game_tick", 0L)
					.forGetter(NpcPlayerData::gnomeCooldownUntilGameTick),
			Codec.INT.optionalFieldOf("gnome_unsuccessful_trades", 0)
					.forGetter(NpcPlayerData::gnomeUnsuccessfulTrades),
			Codec.STRING.listOf().optionalFieldOf("known_page_ids", List.of())
					.forGetter(NpcPlayerData::knownPageIds)
	).apply(i, NpcPlayerData::new));

	public NpcPlayerData {
		gnomeCooldownUntilGameTick = Math.max(0L, gnomeCooldownUntilGameTick);
		gnomeUnsuccessfulTrades = Math.max(0, gnomeUnsuccessfulTrades);
		knownPageIds = List.copyOf(new LinkedHashSet<>(knownPageIds == null ? List.of() : knownPageIds));
	}

	public boolean knowsPage(String spellId) {
		return spellId != null && knownPageIds.contains(spellId);
	}

	public NpcPlayerData withKnownPage(String spellId) {
		if (spellId == null || spellId.isBlank() || knowsPage(spellId)) {
			return this;
		}
		List<String> next = new ArrayList<>(knownPageIds);
		next.add(spellId);
		return new NpcPlayerData(gnomeCooldownUntilGameTick, gnomeUnsuccessfulTrades, next);
	}

	/**
	 * Records a completed random trade. The sixth unsuccessful attempt is a pity boundary;
	 * a new page or an actual pity award resets the counter.
	 */
	public NpcPlayerData afterGnomeTrade(long gameTime, int cooldownSeconds, int pityTrades,
			boolean newPageType, boolean pityAwarded) {
		long readyAt = Math.max(gnomeCooldownUntilGameTick, gameTime + Math.max(0, cooldownSeconds) * 20L);
		int unsuccessful = newPageType || pityAwarded || gnomeUnsuccessfulTrades + 1 >= Math.max(1, pityTrades)
				? 0 : gnomeUnsuccessfulTrades + 1;
		return new NpcPlayerData(readyAt, unsuccessful, knownPageIds);
	}

	public Set<String> knownPageSet() {
		return Set.copyOf(knownPageIds);
	}
}
