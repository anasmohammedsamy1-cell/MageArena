package com.magearena.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Map;

/**
 * Persistent per-player mage data (spec 01). Cooldown timers are NOT stored here; they are runtime only.
 *
 * @param mana            current mana, clamped to the mana cap at use time
 * @param learnedSpells   spell id to spell level (I = 1, II = 2, III = 3)
 * @param armorRankCache  cached armor tier rank (refreshed from equipped armor)
 * @param flagProgress    flag id to progress stage
 * @param wizardRank           wizard rank (quests, spec 12)
 * @param relicSockets         relic ids in sockets, in socket order
 * @param advancementCounters  persistent progress counters for future advancements (tab arrives in S25)
 */
public record PlayerMageData(
		int mana,
		Map<String, Integer> learnedSpells,
		int armorRankCache,
		Map<String, Integer> flagProgress,
		int wizardRank,
		List<String> relicSockets,
		Map<String, Integer> advancementCounters,
		String scrollSlotSpell) {

	/** Advancement counter: cast Fire Ball 10 times ("Apprentice"). */
	public static final String COUNTER_APPRENTICE = "apprentice";
	public static final int APPRENTICE_TARGET = 10;
	/** Advancement counter: blow up a Creeper with Fire Ball ("First Boom"). */
	public static final String COUNTER_FIRST_BOOM = "first_boom";

	public static final PlayerMageData EMPTY = new PlayerMageData(0, Map.of(), 0, Map.of(), 0, List.of(), Map.of(), "");

	public static final Codec<PlayerMageData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("mana", 0).forGetter(PlayerMageData::mana),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("learned_spells", Map.of()).forGetter(PlayerMageData::learnedSpells),
			Codec.INT.optionalFieldOf("armor_rank_cache", 0).forGetter(PlayerMageData::armorRankCache),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("flag_progress", Map.of()).forGetter(PlayerMageData::flagProgress),
			Codec.INT.optionalFieldOf("wizard_rank", 0).forGetter(PlayerMageData::wizardRank),
			Codec.STRING.listOf().optionalFieldOf("relic_sockets", List.of()).forGetter(PlayerMageData::relicSockets),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("advancement_counters", Map.of()).forGetter(PlayerMageData::advancementCounters),
			Codec.STRING.optionalFieldOf("scroll_slot", "").forGetter(PlayerMageData::scrollSlotSpell)
	).apply(i, PlayerMageData::new));

	/** Backward-compatible 6-argument constructor (empty advancement counters and scroll slot). */
	public PlayerMageData(
			int mana,
			Map<String, Integer> learnedSpells,
			int armorRankCache,
			Map<String, Integer> flagProgress,
			int wizardRank,
			List<String> relicSockets) {
		this(mana, learnedSpells, armorRankCache, flagProgress, wizardRank, relicSockets, Map.of(), "");
	}

	/** Backward-compatible 7-argument constructor (empty scroll slot). */
	public PlayerMageData(
			int mana,
			Map<String, Integer> learnedSpells,
			int armorRankCache,
			Map<String, Integer> flagProgress,
			int wizardRank,
			List<String> relicSockets,
			Map<String, Integer> advancementCounters) {
		this(mana, learnedSpells, armorRankCache, flagProgress, wizardRank, relicSockets, advancementCounters, "");
	}

	/** Copy with a new mana value. */
	public PlayerMageData withMana(int newMana) {
		return new PlayerMageData(newMana, learnedSpells, armorRankCache, flagProgress, wizardRank, relicSockets, advancementCounters, scrollSlotSpell);
	}

	/** Copy with one spell learned or set to a level (I = 1, II = 2, III = 3). */
	public PlayerMageData withSpellLevel(String spellId, int level) {
		var spells = new java.util.HashMap<>(learnedSpells);
		spells.put(spellId, level);
		return new PlayerMageData(mana, spells, armorRankCache, flagProgress, wizardRank, relicSockets, advancementCounters, scrollSlotSpell);
	}

	/** Copy with the Spell Book scroll slot set (empty string clears it). */
	public PlayerMageData withScrollSlot(String spellId) {
		return new PlayerMageData(mana, learnedSpells, armorRankCache, flagProgress, wizardRank, relicSockets, advancementCounters,
				spellId == null ? "" : spellId);
	}

	/** Returns the stored value for an advancement counter (0 if absent). */
	public int counter(String key) {
		return advancementCounters.getOrDefault(key, 0);
	}

	/** Copy with one advancement counter set to {@code value}. */
	public PlayerMageData withCounter(String key, int value) {
		var next = new java.util.HashMap<>(advancementCounters);
		next.put(key, Math.max(0, value));
		return new PlayerMageData(mana, learnedSpells, armorRankCache, flagProgress, wizardRank, relicSockets, next, scrollSlotSpell);
	}

	/** Copy with one advancement counter incremented by 1. */
	public PlayerMageData incrementCounter(String key) {
		return withCounter(key, counter(key) + 1);
	}

	/** Copy with one flag progress entry updated. */
	public PlayerMageData withFlagProgress(String flagKey, int stage) {
		var next = new java.util.HashMap<>(flagProgress);
		next.put(flagKey, Math.max(0, stage));
		return new PlayerMageData(mana, learnedSpells, armorRankCache, next, wizardRank, relicSockets, advancementCounters, scrollSlotSpell);
	}

	/** Copy with all flag progress cleared (dev reset command). */
	public PlayerMageData withoutFlags() {
		return new PlayerMageData(mana, learnedSpells, armorRankCache, Map.of(), wizardRank, relicSockets, advancementCounters, scrollSlotSpell);
	}

	/** Copy with an updated cached Arcane Armor rank (0..20). */
	public PlayerMageData withArmorRankCache(int rank) {
		return new PlayerMageData(mana, learnedSpells, Math.max(0, rank), flagProgress, wizardRank, relicSockets, advancementCounters, scrollSlotSpell);
	}

	/** Copy with updated equipped relic socket IDs (in socket order). */
	public PlayerMageData withRelicSockets(List<String> sockets) {
		return new PlayerMageData(mana, learnedSpells, armorRankCache, flagProgress, wizardRank,
				sockets == null ? List.of() : List.copyOf(sockets), advancementCounters, scrollSlotSpell);
	}

	public PlayerMageData {
		learnedSpells = Map.copyOf(learnedSpells);
		flagProgress = Map.copyOf(flagProgress);
		relicSockets = List.copyOf(relicSockets);
		advancementCounters = Map.copyOf(advancementCounters);
		scrollSlotSpell = scrollSlotSpell == null ? "" : scrollSlotSpell;
	}
}
