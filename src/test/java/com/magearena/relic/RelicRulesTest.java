package com.magearena.relic;

import com.magearena.relic.RelicRules.SocketResult;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelicRulesTest {
	@Test
	void exactlyEightRelicsExistWithExpectedIds() {
		assertEquals(8, RelicType.values().length);
		assertEquals(List.of(
				"heartwood_acorn",
				"toad_kings_tongue_stone",
				"prism_core",
				"ember_heart",
				"lichs_phylactery",
				"sporecap_pendant",
				"storm_feather",
				"ghast_heart"
		), RelicType.allIds());
	}

	@Test
	void secondSocketLockedUntilFlag3AndDuplicatesRejected() {
		assertEquals(1, RelicRules.unlockedSocketCount(false));
		assertEquals(2, RelicRules.unlockedSocketCount(true));

		assertEquals(SocketResult.SUCCESS,
				RelicRules.validateEquip(List.of(), 0, "heartwood_acorn", false));
		assertEquals(SocketResult.SOCKET_LOCKED,
				RelicRules.validateEquip(List.of("heartwood_acorn"), 1, "prism_core", false));
		assertEquals(SocketResult.DUPLICATE_RELIC,
				RelicRules.validateEquip(List.of("heartwood_acorn"), 1, "heartwood_acorn", true));
		assertEquals(SocketResult.SUCCESS,
				RelicRules.validateEquip(List.of("heartwood_acorn"), 1, "prism_core", true));
		assertEquals(SocketResult.INVALID_SLOT,
				RelicRules.validateEquip(List.of(), 2, "prism_core", true));
		assertEquals(SocketResult.INVALID_RELIC,
				RelicRules.validateEquip(List.of(), 0, "unknown_relic", true));
	}

	@Test
	void normalizeAndHasActiveRelicEnforceFlag3AndUniqueness() {
		List<String> normalized = RelicRules.normalizeSockets(
				Arrays.asList("prism_core", "prism_core", "ember_heart"));
		assertEquals(List.of("prism_core"), normalized);

		List<String> two = List.of("heartwood_acorn", "storm_feather");
		assertTrue(RelicRules.hasActiveRelic(two, false, RelicType.HEARTWOOD_ACORN));
		assertFalse(RelicRules.hasActiveRelic(two, false, RelicType.STORM_FEATHER));
		assertTrue(RelicRules.hasActiveRelic(two, true, RelicType.STORM_FEATHER));
	}

	@Test
	void relicMathRespectsGlobalCapsAndCooldownFloor() {
		// Heartwood Acorn +25% regen
		assertEquals(4, RelicRules.applyHeartwoodRegen(4, false, 0.25));
		assertEquals(5, RelicRules.applyHeartwoodRegen(4, true, 0.25));
		assertEquals(3, RelicRules.applyHeartwoodRegen(2, true, 0.25));

		// Cooldown reductions respect global x0.5 floor
		assertEquals(0.70, RelicRules.applyCooldownReduction(1.0, 0.30, 0.5), 1e-9);
		assertEquals(0.50, RelicRules.applyCooldownReduction(0.65, 0.30, 0.5), 1e-9);
		assertEquals(140L, RelicRules.applyCooldownTicks(200L, 10.0, 0.30, 0.5));
		assertEquals(100L, RelicRules.applyCooldownTicks(120L, 10.0, 0.30, 0.5));

		// Ember Heart +15% Fire Ball damage capped at x4.0
		assertEquals(1.15, RelicRules.applyEmberHeartDamageMultiplier(1.0, true, 0.15, 4.0), 1e-9);
		assertEquals(4.0, RelicRules.applyEmberHeartDamageMultiplier(3.8, true, 0.15, 4.0), 1e-9);
		assertEquals(1.0, RelicRules.applyEmberHeartDamageMultiplier(1.0, false, 0.15, 4.0), 1e-9);

		// Cooldown tick conversion & readiness
		assertEquals(24000L, RelicRules.secondsToTicks(1200.0));
		assertEquals(1800L, RelicRules.secondsToTicks(90.0));
		assertEquals(1200L, RelicRules.secondsToTicks(60.0));
		assertFalse(RelicRules.isCooldownReady(50L, 100L));
		assertTrue(RelicRules.isCooldownReady(100L, 100L));
	}
}
