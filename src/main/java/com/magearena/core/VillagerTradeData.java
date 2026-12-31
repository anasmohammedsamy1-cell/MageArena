package com.magearena.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Persistent per-villager daily shop state (S14). */
public record VillagerTradeData(long day, int manaDustUses) {
	public static final VillagerTradeData EMPTY = new VillagerTradeData(-1L, 0);
	public static final Codec<VillagerTradeData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("day", -1L).forGetter(VillagerTradeData::day),
			Codec.INT.optionalFieldOf("mana_dust_uses", 0).forGetter(VillagerTradeData::manaDustUses)
	).apply(i, VillagerTradeData::new));

	public VillagerTradeData {
		manaDustUses = Math.max(0, manaDustUses);
	}

	public VillagerTradeData forDay(long newDay, int stock) {
		return day == newDay ? this : new VillagerTradeData(newDay, 0);
	}

	public VillagerTradeData withManaDustUse(long newDay, int stock) {
		VillagerTradeData current = forDay(newDay, stock);
		return new VillagerTradeData(newDay, Math.min(stock, current.manaDustUses + 1));
	}
}
