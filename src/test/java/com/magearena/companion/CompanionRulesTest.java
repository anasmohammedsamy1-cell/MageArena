package com.magearena.companion;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure JUnit tests for S16 Companion progression, scaling, ownership, and anti-duplication rules. */
class CompanionRulesTest {

	@Test
	void levelThresholdsAndRankKeysWork() {
		assertEquals(1, CompanionRules.levelForXp(-10, 8, 24));
		assertEquals(1, CompanionRules.levelForXp(0, 8, 24));
		assertEquals(1, CompanionRules.levelForXp(7, 8, 24));
		assertEquals(2, CompanionRules.levelForXp(8, 8, 24));
		assertEquals(2, CompanionRules.levelForXp(23, 8, 24));
		assertEquals(3, CompanionRules.levelForXp(24, 8, 24));
		assertEquals(3, CompanionRules.levelForXp(999, 8, 24));

		assertEquals("mage_arena.companion.rank.novice", CompanionRules.rankKey(0));
		assertEquals("mage_arena.companion.rank.novice", CompanionRules.rankKey(1));
		assertEquals("mage_arena.companion.rank.adept", CompanionRules.rankKey(2));
		assertEquals("mage_arena.companion.rank.master", CompanionRules.rankKey(3));
		assertEquals("mage_arena.companion.rank.master", CompanionRules.rankKey(9));

		assertEquals("I", CompanionRules.romanLevel(1));
		assertEquals("II", CompanionRules.romanLevel(2));
		assertEquals("III", CompanionRules.romanLevel(3));
	}

	@Test
	void xpToNextLevelAndAwardXpClampProperly() {
		assertEquals(8, CompanionRules.xpToNextLevel(0, 8, 24));
		assertEquals(3, CompanionRules.xpToNextLevel(5, 8, 24));
		assertEquals(16, CompanionRules.xpToNextLevel(8, 8, 24));
		assertEquals(1, CompanionRules.xpToNextLevel(23, 8, 24));
		assertEquals(0, CompanionRules.xpToNextLevel(24, 8, 24));
		assertEquals(0, CompanionRules.xpToNextLevel(100, 8, 24));

		CompanionRules.XpAwardResult toAdept = CompanionRules.awardXp(6, 3, 1000, 8, 24);
		assertEquals(9, toAdept.newXp());
		assertEquals(1, toAdept.oldLevel());
		assertEquals(2, toAdept.newLevel());
		assertTrue(toAdept.leveledUp());
		assertEquals(3, toAdept.gainedXp());

		CompanionRules.XpAwardResult toMaster = CompanionRules.awardXp(22, 10, 1000, 8, 24);
		assertEquals(32, toMaster.newXp());
		assertEquals(2, toMaster.oldLevel());
		assertEquals(3, toMaster.newLevel());
		assertTrue(toMaster.leveledUp());

		CompanionRules.XpAwardResult capped = CompanionRules.awardXp(995, 50, 1000, 8, 24);
		assertEquals(1000, capped.newXp());
		assertEquals(5, capped.gainedXp());
		assertFalse(capped.leveledUp());

		CompanionRules.XpAwardResult negative = CompanionRules.awardXp(5, -3, 1000, 8, 24);
		assertEquals(5, negative.newXp());
		assertEquals(0, negative.gainedXp());
		assertFalse(negative.leveledUp());
	}

	@Test
	void golemAndMushroomManStatsScaleByLevel() {
		assertEquals(42.0, CompanionRules.golemMaxHp(1, 42.0, 62.0, 88.0));
		assertEquals(62.0, CompanionRules.golemMaxHp(2, 42.0, 62.0, 88.0));
		assertEquals(88.0, CompanionRules.golemMaxHp(3, 42.0, 62.0, 88.0));

		assertEquals(6.0, CompanionRules.golemAttackDamage(1, 6.0, 9.0, 13.0));
		assertEquals(9.0, CompanionRules.golemAttackDamage(2, 6.0, 9.0, 13.0));
		assertEquals(13.0, CompanionRules.golemAttackDamage(3, 6.0, 9.0, 13.0));

		assertEquals(6.0, CompanionRules.golemArmor(1, 6.0, 10.0, 14.0));
		assertEquals(10.0, CompanionRules.golemArmor(2, 6.0, 10.0, 14.0));
		assertEquals(14.0, CompanionRules.golemArmor(3, 6.0, 10.0, 14.0));

		assertEquals(26.0, CompanionRules.mushroomMaxHp(1, 26.0, 38.0, 52.0));
		assertEquals(38.0, CompanionRules.mushroomMaxHp(2, 26.0, 38.0, 52.0));
		assertEquals(52.0, CompanionRules.mushroomMaxHp(3, 26.0, 38.0, 52.0));

		assertEquals(7.0, CompanionRules.mushroomDistractionRadius(1, 7.0, 9.5, 12.0));
		assertEquals(9.5, CompanionRules.mushroomDistractionRadius(2, 7.0, 9.5, 12.0));
		assertEquals(12.0, CompanionRules.mushroomDistractionRadius(3, 7.0, 9.5, 12.0));

		assertEquals(50, CompanionRules.mushroomDistractionIntervalTicks(1, 50, 38, 28));
		assertEquals(38, CompanionRules.mushroomDistractionIntervalTicks(2, 50, 38, 28));
		assertEquals(28, CompanionRules.mushroomDistractionIntervalTicks(3, 50, 38, 28));
		assertEquals(10, CompanionRules.mushroomDistractionIntervalTicks(3, 50, 38, 2));
	}

	@Test
	void ownershipAndAntiDuplicationChecksAreStrict() {
		UUID owner = UUID.randomUUID();
		UUID stranger = UUID.randomUUID();
		assertTrue(CompanionRules.canControl(owner, owner));
		assertFalse(CompanionRules.canControl(owner, stranger));
		assertFalse(CompanionRules.canControl(null, owner));
		assertFalse(CompanionRules.canControl(owner, null));

		String auth = UUID.randomUUID().toString();
		String duplicate = UUID.randomUUID().toString();
		assertTrue(CompanionRules.isAuthoritativeEntity(true, auth, auth));
		assertFalse(CompanionRules.isAuthoritativeEntity(false, auth, auth));
		assertFalse(CompanionRules.isAuthoritativeEntity(true, auth, duplicate));
		assertFalse(CompanionRules.isAuthoritativeEntity(true, "", auth));
		assertFalse(CompanionRules.isAuthoritativeEntity(true, null, auth));
	}

	@Test
	void killXpAndTargetSafetyRejectNonHostilesAndDuplicates() {
		assertTrue(CompanionRules.isEligibleKillForXp(true, true, false, false, false, false));
		assertFalse(CompanionRules.isEligibleKillForXp(false, true, false, false, false, false));
		assertFalse(CompanionRules.isEligibleKillForXp(true, false, false, false, false, false));
		assertFalse(CompanionRules.isEligibleKillForXp(true, true, true, false, false, false));
		assertFalse(CompanionRules.isEligibleKillForXp(true, true, false, true, false, false));
		assertFalse(CompanionRules.isEligibleKillForXp(true, true, false, false, true, false));
		assertFalse(CompanionRules.isEligibleKillForXp(true, true, false, false, false, true));

		assertTrue(CompanionRules.isValidCombatTarget(true, true, false, false, false, false));
		assertFalse(CompanionRules.isValidCombatTarget(false, true, false, false, false, false));
		assertFalse(CompanionRules.isValidCombatTarget(true, false, false, false, false, false));
		assertFalse(CompanionRules.isValidCombatTarget(true, true, true, false, false, false));
		assertFalse(CompanionRules.isValidCombatTarget(true, true, false, true, false, false));
		assertFalse(CompanionRules.isValidCombatTarget(true, true, false, false, true, false));
		assertFalse(CompanionRules.isValidCombatTarget(true, true, false, false, false, true));
	}

	@Test
	void followAndTeleportThresholdsAndRecordHelpersWork() {
		assertFalse(CompanionRules.shouldFollowOwner(9.0, 3.5));
		assertTrue(CompanionRules.shouldFollowOwner(16.0, 3.5));
		assertFalse(CompanionRules.shouldTeleportToOwner(100.0, 18.0));
		assertTrue(CompanionRules.shouldTeleportToOwner(400.0, 18.0));

		assertEquals(CompanionType.GOLEM, CompanionType.byId("golem"));
		assertEquals(CompanionType.MUSHROOM_MAN, CompanionType.byId("mushroom_man"));
		assertNull(CompanionType.byId("unknown"));
		assertNull(CompanionType.byId(null));

		CompanionPlayerData data = CompanionPlayerData.EMPTY;
		CompanionPlayerData.CompanionSlot deployed = data.slotFor(CompanionType.GOLEM)
				.withProgress(12, 2)
				.withDeployed("entity-1", "minecraft:overworld", 1.0, 64.0, 2.0);
		data = data.withSlot(CompanionType.GOLEM, deployed);
		assertEquals(12, data.golem().xp());
		assertEquals(2, data.golem().level());
		assertTrue(data.golem().deployed());
		assertEquals("entity-1", data.golem().activeEntityUuid());
		assertEquals(0, data.mushroomMan().xp());

		CompanionPlayerData.CompanionSlot stored = data.golem().withStored();
		assertFalse(stored.deployed());
		assertEquals("", stored.activeEntityUuid());
		assertEquals(12, stored.xp());
		assertEquals(2, stored.level());

		CompanionPlayerData.CompanionSlot disconnected = deployed.withClearedEntityPointer();
		assertTrue(disconnected.deployed());
		assertEquals("", disconnected.activeEntityUuid());
		assertEquals(12, disconnected.xp());
	}
}
