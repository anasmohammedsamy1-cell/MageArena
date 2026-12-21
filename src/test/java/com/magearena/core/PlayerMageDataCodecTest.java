package com.magearena.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlayerMageDataCodecTest {
	@Test
	void roundTripsThroughJson() {
		PlayerMageData data = new PlayerMageData(42, Map.of("fire_ball", 2), 3, Map.of("flag1", 1), 5, List.of("ruby"));
		var json = PlayerMageData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
		PlayerMageData back = PlayerMageData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(data, back);
	}

	@Test
	void emptyDataIsTheDefault() {
		assertEquals(PlayerMageData.EMPTY, PlayerMageData.CODEC.parse(JsonOps.INSTANCE,
				PlayerMageData.CODEC.encodeStart(JsonOps.INSTANCE, PlayerMageData.EMPTY).getOrThrow()).getOrThrow());
	}
}
