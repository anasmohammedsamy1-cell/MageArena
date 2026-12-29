package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.blink.BlinkSpell;
import com.magearena.spell.bubble.BubbleSpell;
import com.magearena.spell.fireball.FireBallManager;
import com.magearena.spell.fireball.FireBallSpell;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.freeze.FreezeSpell;
import com.magearena.spell.fusion.CoopFusionManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/**
 * S10 GameTests covering Co-op Fusion (same-spell merging I-VI, mana/CD paid by both, no free casts,
 * 3-player deterministic pairing, different-spell orbiting with x1.5 area, utility spell exclusion,
 * disconnect cleanup, and max-level fused Fire Ball explosion cap & cleanup).
 */
public class S10CoopFusionGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	private static void clearState(GameTestHelper h) {
		CoopFusionManager.clear();
		FireBallManager.clear(h.getLevel().getServer());
		FreezeManager.clear(h.getLevel().getServer());
	}

	@SuppressWarnings("removal")
	private static ServerPlayer casterWith(GameTestHelper h, Map<String, Integer> spells, double x, double z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, spells, 0, Map.of(), 0, List.of(), Map.of(), ""));
		p.setPos(h.absoluteVec(new Vec3(x, 2.0, z)));
		p.setYRot(0.0F);
		p.setXRot(0.0F);
		PlayerMana.setMana(p, 100);
		return p;
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s10_same_spell")
	public void sameSpellFusionCombinesLevelsAndBothPayFullManaAndCooldown(GameTestHelper h) {
		clearState(h);
		ServerPlayer p1 = casterWith(h, Map.of(FireBallSpell.ID, 1), 3.0, 3.0);
		ServerPlayer p2 = casterWith(h, Map.of(FireBallSpell.ID, 3), 4.5, 3.0); // 1.5 blocks <= 2.0

		h.assertTrue(CastService.tryCast(p1, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS,
				"first caster must succeed");
		h.assertTrue(CoopFusionManager.pendingCount() == 1,
				"first cast with partner in range must queue pending, got " + CoopFusionManager.pendingCount());
		h.assertTrue(FireBallManager.activeCount() == 0,
				"first cast must wait briefly inside pairing window before spawning");

		h.assertTrue(CastService.tryCast(p2, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS,
				"second caster must succeed");
		h.assertTrue(CoopFusionManager.pendingCount() == 0, "pending queue must clear after pairing");
		h.assertTrue(CoopFusionManager.sameSpellFusionCount() == 1,
				"expected 1 same-spell fusion, got " + CoopFusionManager.sameSpellFusionCount());
		h.assertTrue(CoopFusionManager.lastEffectiveLevel() == 4,
				"Fire Ball L1 + L3 must fuse to effective level 4, got " + CoopFusionManager.lastEffectiveLevel());
		h.assertTrue(FireBallManager.activeCount() == 1,
				"same-spell fusion must spawn exactly ONE fused Fire Ball, got " + FireBallManager.activeCount());

		// Both casters pay full mana and start normal cooldown (no free casts).
		h.assertTrue(PlayerMana.mana(p1) == 80, "L1 caster must pay 20 mana, had " + PlayerMana.mana(p1));
		h.assertTrue(PlayerMana.mana(p2) == 74, "L3 caster must pay 26 mana, had " + PlayerMana.mana(p2));
		h.assertTrue(CastService.remainingCooldownTicks(p1, FireBallSpell.ID) == 100L,
				"L1 caster cooldown must be 100 ticks");
		h.assertTrue(CastService.remainingCooldownTicks(p2, FireBallSpell.ID) == 80L,
				"L3 caster cooldown must be 80 ticks");

		clearState(h);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s10_three_players")
	public void threePlayersCastingPairOnlyTwoAndLeaveThirdQueued(GameTestHelper h) {
		clearState(h);
		ServerPlayer p1 = casterWith(h, Map.of(FireBallSpell.ID, 1), 3.0, 3.0);
		ServerPlayer p2 = casterWith(h, Map.of(FireBallSpell.ID, 2), 4.0, 3.0);
		ServerPlayer p3 = casterWith(h, Map.of(FireBallSpell.ID, 3), 3.5, 4.0);

		h.assertTrue(CastService.tryCast(p1, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p1 ok");
		h.assertTrue(CastService.tryCast(p2, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p2 ok");
		h.assertTrue(CastService.tryCast(p3, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p3 ok");

		h.assertTrue(CoopFusionManager.sameSpellFusionCount() == 1,
				"3 simultaneous casts must produce only 1 fusion pair");
		h.assertTrue(CoopFusionManager.lastEffectiveLevel() == 3,
				"earliest two (L1+L2) must pair to level 3, got " + CoopFusionManager.lastEffectiveLevel());
		h.assertTrue(CoopFusionManager.pendingCount() == 1,
				"unmatched 3rd caster must stay queued in pending window");

		CoopFusionManager.forgetPlayer(p3.getUUID());
		h.assertTrue(CoopFusionManager.pendingCount() == 0, "forgetting unmatched 3rd caster must clear queue");

		clearState(h);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s10_orbit")
	public void differentSpellOrbitKeepsSeparateSpellsAndScalesArea(GameTestHelper h) {
		clearState(h);
		ServerPlayer p1 = casterWith(h, Map.of(FireBallSpell.ID, 1), 3.0, 3.0);
		ServerPlayer p2 = casterWith(h, Map.of(FreezeSpell.ID, 1), 4.5, 3.0);

		h.assertTrue(CastService.tryCast(p1, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p1 ok");
		h.assertTrue(CastService.tryCast(p2, FreezeSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p2 ok");

		h.assertTrue(CoopFusionManager.sameSpellFusionCount() == 0,
				"different spells must NEVER merge into same-spell fusion");
		h.assertTrue(CoopFusionManager.orbitCount() == 1,
				"expected 1 orbit pair, got " + CoopFusionManager.orbitCount());
		h.assertTrue(Math.abs(CoopFusionManager.lastOrbitAreaMultiplier() - 1.5) < 1e-6,
				"orbit area multiplier must be 1.5, got " + CoopFusionManager.lastOrbitAreaMultiplier());
		h.assertTrue(CoopFusionManager.activeOrbitCount() == 1, "active orbit FX tracker must hold 1 entry");
		h.assertTrue(FireBallManager.activeCount() == 1,
				"orbiting Fire Ball must still spawn independently");
		h.assertTrue(PlayerMana.mana(p1) == 80, "Fire Ball caster must pay full L1 mana (20)");
		h.assertTrue(CastService.remainingCooldownTicks(p1, FireBallSpell.ID) == 100L,
				"Fire Ball caster must start full L1 cooldown");
		h.assertTrue(CastService.remainingCooldownTicks(p2, FreezeSpell.ID) > 0L,
				"Freeze caster must start full L1 cooldown");

		clearState(h);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s10_utility")
	public void utilitySpellsNeverFuseOrOrbit(GameTestHelper h) {
		clearState(h);
		ServerPlayer p1 = casterWith(h, Map.of(BlinkSpell.ID, 1, BubbleSpell.ID, 1), 3.0, 3.0);
		ServerPlayer p2 = casterWith(h, Map.of(BlinkSpell.ID, 1, FireBallSpell.ID, 1), 4.0, 3.0);

		CastService.tryCast(p1, BubbleSpell.ID, CastSource.DEV_CHAT);
		h.assertTrue(CoopFusionManager.pendingCount() == 0, "Bubble must never enter fusion queue");
		CastService.tryCast(p2, FireBallSpell.ID, CastSource.DEV_CHAT);
		h.assertTrue(CoopFusionManager.orbitCount() == 0, "Bubble must never orbit with Fire Ball");
		h.assertTrue(CoopFusionManager.sameSpellFusionCount() == 0, "utility spells must never fuse");

		// Reset and verify Blink does not queue either.
		clearState(h);
		CastService.tryCast(p1, BlinkSpell.ID, CastSource.DEV_CHAT);
		h.assertTrue(CoopFusionManager.pendingCount() == 0, "Blink must never enter fusion queue");

		clearState(h);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s10_disconnect")
	public void disconnectBeforePartnerRemovesPendingCast(GameTestHelper h) {
		clearState(h);
		ServerPlayer p1 = casterWith(h, Map.of(FireBallSpell.ID, 1), 3.0, 3.0);
		ServerPlayer p2 = casterWith(h, Map.of(FireBallSpell.ID, 2), 4.5, 3.0);

		h.assertTrue(CastService.tryCast(p1, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p1 ok");
		h.assertTrue(CoopFusionManager.pendingCount() == 1, "p1 cast must be queued");

		// Simulate p1 disconnect / death / dimension change before p2 casts.
		CoopFusionManager.forgetPlayer(p1.getUUID());
		h.assertTrue(CoopFusionManager.pendingCount() == 0, "pending cast must be dropped on disconnect");

		h.assertTrue(CastService.tryCast(p2, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS, "p2 ok");
		h.assertTrue(CoopFusionManager.sameSpellFusionCount() == 0,
				"p2 must not fuse with a disconnected partner");

		clearState(h);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s10_perf_caps")
	public void maxLevelFusedFireBallDetonationStaysBoundedAndFast(GameTestHelper h) {
		clearState(h);
		MageArenaConfig cfg = ConfigManager.get();
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(4, 0, false, cfg) == 14.0,
				"fused L4 creeper explosion power must be 14");
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(5, 0, false, cfg) == 16.0,
				"fused L5 creeper explosion power must be 16");
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(6, 99, true, cfg) <= 16.0,
				"fused L6 creeper explosion power must never exceed hard cap 16");

		ServerPlayer caster = casterWith(h, Map.of(FireBallSpell.ID, 3), 3.0, 3.0);
		Vec3 impact = h.absoluteVec(new Vec3(5.5, 2.5, 5.5));
		FireBallManager.detonate(h.getLevel(), caster, impact, 6, null, null, 1.0);

		long nanos = FireBallManager.lastDetonationNanos();
		h.assertTrue(nanos > 0L && nanos < 2_000_000_000L,
				"max-level fused Fire Ball detonation must complete cleanly and quickly, took " + nanos + " ns");
		h.assertTrue(FireBallManager.activeCount() == 0, "no stray active projectiles after detonation");

		clearState(h);
		h.succeed();
	}
}
