package com.magearena.gametest;

import com.magearena.block.TempBlocks;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.spell.CastBudget;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.SpellRules;
import com.magearena.spell.missile.MissileManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** S01 gameplay rules: mana, cooldowns, levels, fizzle, Magic Missile, pvp and boss rules, temporary blocks. */
public class S01SpellGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";
	private static final String MM = "magic_missile";

	/**
	 * Mock ServerPlayer (the spell code needs one). makeMockPlayer returns a plain Player and fails the check, so the
	 * deprecated factory is used on purpose. If 26.x removes it, a real ServerPlayer is needed from another source.
	 */
	@SuppressWarnings("removal")
	private static ServerPlayer serverPlayer(GameTestHelper helper) {
		return helper.makeMockServerPlayerInLevel();
	}

	/** A mock player with a fresh save, learned Magic Missile at the given level. */
	private static ServerPlayer learnedPlayer(GameTestHelper helper, int level) {
		ServerPlayer p = serverPlayer(helper);
		Map<String, Integer> spells = new HashMap<>();
		spells.put(MM, level);
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, spells, 0, Map.of(), 0, java.util.List.of()));
		return p;
	}

	@GameTest(structure = EMPTY)
	public void manaIsClampedToMax(GameTestHelper helper) {
		ServerPlayer p = learnedPlayer(helper, 1);
		int max = PlayerMana.maxMana(p);
		PlayerMana.setMana(p, max + 999);
		helper.assertTrue(PlayerMana.mana(p) == max, "mana must clamp to max " + max + ", got " + PlayerMana.mana(p));
		PlayerMana.setMana(p, -50);
		helper.assertTrue(PlayerMana.mana(p) == 0, "mana must clamp to 0");
		helper.succeed();
	}

	@GameTest(structure = EMPTY)
	public void notLearnedSpellIsRefused(GameTestHelper helper) {
		ServerPlayer p = serverPlayer(helper);
		PlayerMana.setMana(p, 100);
		CastResult r = CastService.tryCast(p, MM, CastSource.VOICE);
		helper.assertTrue(r == CastResult.NOT_LEARNED, "expected NOT_LEARNED, got " + r);
		helper.assertTrue(PlayerMana.mana(p) == 100, "a refused cast must not spend mana");
		helper.succeed();
	}

	/** Spec 02 2.1: a fizzle costs no mana and starts no cooldown, so the next cast with enough mana succeeds. */
	@GameTest(structure = EMPTY)
	public void fizzleAtLowManaConsumesNoCooldown(GameTestHelper helper) {
		ServerPlayer p = learnedPlayer(helper, 1);
		PlayerMana.setMana(p, 0);
		CastResult fizzle = CastService.tryCast(p, MM, CastSource.VOICE);
		helper.assertTrue(fizzle == CastResult.FIZZLE_NOT_ENOUGH_MANA, "expected fizzle, got " + fizzle);
		helper.assertTrue(CastService.remainingCooldownTicks(p, MM) == 0, "fizzle must not start a cooldown");
		PlayerMana.setMana(p, 15);
		CastResult ok = CastService.tryCast(p, MM, CastSource.VOICE);
		helper.assertTrue(ok == CastResult.SUCCESS, "cast after a fizzle must succeed, got " + ok);
		helper.succeed();
	}

	@GameTest(structure = EMPTY)
	public void successfulCastSpendsManaAndStartsCooldown(GameTestHelper helper) {
		ServerPlayer p = learnedPlayer(helper, 1);
		PlayerMana.setMana(p, 100);
		helper.assertTrue(CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "first cast must succeed");
		helper.assertTrue(PlayerMana.mana(p) == 85, "level I Magic Missile costs 15, mana was " + PlayerMana.mana(p));
		CastResult again = CastService.tryCast(p, MM, CastSource.DEV_CHAT);
		helper.assertTrue(again == CastResult.ON_COOLDOWN, "second cast must be on cooldown, got " + again);
		helper.assertTrue(PlayerMana.mana(p) == 85, "a cooldown refusal must not spend mana");
		helper.succeed();
	}

	/** Spec 05 and 02 2.3: level III costs x1.5 (15 becomes 23) and cooldown x0.8 (6 s becomes 4.8 s = 96 ticks). */
	@GameTest(structure = EMPTY)
	public void levelThreeChangesCostAndCooldown(GameTestHelper helper) {
		ServerPlayer p = learnedPlayer(helper, 3);
		PlayerMana.setMana(p, 100);
		helper.assertTrue(CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "level III cast must succeed");
		helper.assertTrue(PlayerMana.mana(p) == 77, "level III costs 23, mana was " + PlayerMana.mana(p));
		long left = CastService.remainingCooldownTicks(p, MM);
		helper.assertTrue(left == 96, "level III cooldown must be 96 ticks, was " + left);
		helper.succeed();
	}

	@GameTest(structure = EMPTY)
	public void magicMissileSpawnsOneMissilePerLevelSlot(GameTestHelper helper) {
		// Count by caster only: no global clear(), because other tests in this batch cast at the same time.
		ServerPlayer p2 = learnedPlayer(helper, 2);
		p2.setPos(helper.absoluteVec(new Vec3(1.5, 2.0, 1.5)));
		PlayerMana.setMana(p2, 100);
		helper.assertTrue(CastService.tryCast(p2, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "level II cast must succeed");
		helper.assertTrue(MissileManager.activeCountFor(p2.getUUID()) == 5, "level II must launch 5 missiles, had "
				+ MissileManager.activeCountFor(p2.getUUID()));

		ServerPlayer p3 = learnedPlayer(helper, 3);
		p3.setPos(helper.absoluteVec(new Vec3(11.5, 2.0, 1.5)));
		PlayerMana.setMana(p3, 100);
		helper.assertTrue(CastService.tryCast(p3, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "level III cast must succeed");
		helper.assertTrue(MissileManager.activeCountFor(p3.getUUID()) == 7, "level III must launch 7 missiles, had "
				+ MissileManager.activeCountFor(p3.getUUID()));
		helper.succeed();
	}

	/** Magic Missile auto-targets a zombie in front of the caster and damages it (no aiming needed). */
	@GameTest(structure = EMPTY, maxTicks = 200)
	public void magicMissileHitsZombieInFront(GameTestHelper helper) {
		ServerPlayer p = learnedPlayer(helper, 1);
		p.setPos(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
		p.setYRot(0); // yaw 0 looks along +Z
		p.setXRot(0);
		PlayerMana.setMana(p, 100);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(2.5, 2, 6.5));
		zombie.setNoAi(true);
		zombie.setNoGravity(true);
		float before = zombie.getHealth();
		helper.assertTrue(CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		// Separate the two ways this can fail: no missile was launched at all, or launched but never hit.
		int level1 = com.magearena.config.ConfigManager.get().spells.magicMissile.missilesLevel1;
		helper.assertTrue(MissileManager.activeCountFor(p.getUUID()) == level1,
				"level I must launch " + level1 + " missiles for this caster, had " + MissileManager.activeCountFor(p.getUUID()));
		helper.succeedWhen(() -> helper.assertTrue(zombie.getHealth() < before,
				"zombie was not hit by Magic Missile (health " + zombie.getHealth() + ")"));
	}

	/** Spec 06: players are only damaged when the pvp game rule is on. */
	@GameTest(structure = EMPTY)
	public void pvpRuleProtectsPlayers(GameTestHelper helper) {
		var level = helper.getLevel();
		ServerPlayer target = serverPlayer(helper);
		GameRules rules = level.getGameRules();
		boolean original = rules.get(GameRules.PVP);
		try {
			rules.set(GameRules.PVP, false, level.getServer());
			helper.assertTrue(!SpellRules.mayDamage(level, target), "pvp off must block damage to players");
			rules.set(GameRules.PVP, true, level.getServer());
			helper.assertTrue(SpellRules.mayDamage(level, target), "pvp on must allow damage to players");
		} finally {
			rules.set(GameRules.PVP, original, level.getServer());
		}
		helper.succeed();
	}

	/** Spec 06 boss and nether tags: a Skeleton is an overworld mob even in the Nether, and an Elder Guardian is a boss. */
	@GameTest(structure = EMPTY)
	public void bossAndNetherTagsFollowSpec(GameTestHelper helper) {
		helper.assertTrue(SpellRules.isNetherMob(helper.spawn(EntityTypes.PIGLIN, new Vec3(1.5, 2, 1.5))),
				"piglin must be a nether mob");
		helper.assertTrue(!SpellRules.isNetherMob(helper.spawn(EntityTypes.SKELETON, new Vec3(3.5, 2, 1.5))),
				"skeleton must not be a nether mob (spec 06)");
		helper.assertTrue(SpellRules.isBoss(helper.spawn(EntityTypes.ELDER_GUARDIAN, new Vec3(1.5, 2, 3.5))),
				"elder guardian must be a boss");
		helper.assertTrue(!SpellRules.isBoss(helper.spawn(EntityTypes.ZOMBIE, new Vec3(3.5, 2, 3.5))),
				"zombie must not be a boss");
		helper.succeed();
	}

	/** Temporary blocks: placed on replaceable air, restored when expired, and the save is empty afterwards. */
	@GameTest(structure = EMPTY)
	public void tempBlockIsRestoredWhenExpired(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		BlockPos solid = helper.absolutePos(new BlockPos(3, 2, 2));
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(solid, Blocks.STONE.defaultBlockState(), 3);
		int pendingBefore = TempBlocks.pendingCount(level.getServer());
		helper.assertTrue(!TempBlocks.place(level, null, solid, Blocks.GLASS.defaultBlockState(), 0, null),
				"stone is not replaceable, so a temp block must not replace it");
		helper.assertTrue(level.getBlockState(solid).is(Blocks.STONE), "stone must be untouched");
		helper.assertTrue(TempBlocks.place(level, null, pos, Blocks.GLASS.defaultBlockState(), 0, null),
				"temp block placement must succeed");
		helper.assertTrue(level.getBlockState(pos).is(Blocks.GLASS), "temp block must be placed");
		helper.assertTrue(TempBlocks.pendingCount(level.getServer()) == pendingBefore + 1, "placed change must be saved");
		TempBlocks.tick(level.getServer());
		helper.assertTrue(level.getBlockState(pos).isAir(), "expired temp block must restore the original air");
		helper.assertTrue(TempBlocks.pendingCount(level.getServer()) == pendingBefore, "restored entry must leave the save");
		helper.succeed();
	}

	/** Spec 06: temporary block changes are bounded per cast. */
	@GameTest(structure = EMPTY)
	public void tempBlockBudgetIsEnforced(GameTestHelper helper) {
		var level = helper.getLevel();
		CastBudget budget = new CastBudget(1);
		BlockPos a = helper.absolutePos(new BlockPos(3, 2, 3));
		BlockPos b = helper.absolutePos(new BlockPos(4, 2, 3));
		level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
		helper.assertTrue(TempBlocks.place(level, null, a, Blocks.ICE.defaultBlockState(), 0, budget), "first block fits the budget");
		helper.assertTrue(!TempBlocks.place(level, null, b, Blocks.ICE.defaultBlockState(), 0, budget), "second block must exceed the budget");
		helper.assertTrue(level.getBlockState(b).isAir(), "over-budget block must not be placed");
		TempBlocks.tick(level.getServer());
		helper.succeed();
	}
}
