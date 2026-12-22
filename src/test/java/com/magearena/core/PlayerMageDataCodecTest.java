package com.magearena.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlayerMageDataCodecTest {
	@Test
	void roundTripsThroughJson() {
		PlayerMageData data = new PlayerMageData(42, Map.of("fire_ball", 2), 3, Map.of("flag1", 1), 5, List.of("ruby"),
				Map.of(PlayerMageData.COUNTER_APPRENTICE, 7, PlayerMageData.COUNTER_FIRST_BOOM, 1));
		var json = PlayerMageData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
		PlayerMageData back = PlayerMageData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(data, back);
		assertEquals(7, back.counter(PlayerMageData.COUNTER_APPRENTICE));
		assertEquals(1, back.counter(PlayerMageData.COUNTER_FIRST_BOOM));
	}

	@Test
	void emptyDataIsTheDefault() {
		assertEquals(PlayerMageData.EMPTY, PlayerMageData.CODEC.parse(JsonOps.INSTANCE,
				PlayerMageData.CODEC.encodeStart(JsonOps.INSTANCE, PlayerMageData.EMPTY).getOrThrow()).getOrThrow());
	}

	@Test
	void legacyJsonWithoutAdvancementCountersLoadsEmptyCounters() {
		var legacy = JsonParser.parseString("{\"mana\":15,\"learned_spells\":{\"magic_missile\":1}}");
		PlayerMageData back = PlayerMageData.CODEC.parse(JsonOps.INSTANCE, legacy).getOrThrow();
		assertEquals(15, back.mana());
		assertEquals(Map.of(), back.advancementCounters());
		assertEquals(1, back.incrementCounter(PlayerMageData.COUNTER_APPRENTICE).counter(PlayerMageData.COUNTER_APPRENTICE));
	}
}
