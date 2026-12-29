package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.core.DevBuildFlags;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.SpellBalance;
import com.magearena.spell.missile.MissileManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/**
 * Magic Missile behaviour for fix pass 2: auto-targeting without aim, retargeting, no block damage, no blast,
 * the level III unified bolt and its split, expiry, target filters, and chat cast for non-OP players in dev builds.
 *
 * <p>Coordinates are relative to the test structure (8x8x8). The caster stands at y=2. Each test clears the
 * missile list first, so missiles left over from an earlier test cannot hit mobs here.
 */
public class S01MissileGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";
	private static final String MM = "magic_missile";
	/** Level III damage per missile from SpellBalance (default: 2.0 x 1.25 = 2.5 HP, balance v1). */
	private static double levelThreeMissileDamage() {
		var cfg = ConfigManager.get();
		return cfg.spells.magicMissile.missileDamage * SpellBalance.effectiveDamageMultiplier(MM, 3, cfg);
	}

	@SuppressWarnings("removal")
	private static ServerPlayer caster(GameTestHelper h, int level, double x, double z, float yaw) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, Map.of(MM, level), 0, Map.of(), 0, List.of()));
		p.setPos(h.absoluteVec(new Vec3(x, 2, z)));
		p.setYRot(yaw);
		p.setXRot(0);
		PlayerMana.setMana(p, 100);
		return p;
	}

	/** A mob that stays where it is, so the test only measures missile behaviour. */
	private static <T extends LivingEntity> T still(GameTestHelper h, net.minecraft.world.entity.EntityType<T> type,
			double x, double z) {
		T e = h.spawn(type, new Vec3(x, 2, z));
		if (e instanceof Mob m) {
			m.setNoAi(true);
		}
		e.setNoGravity(true); // no fall damage in the open test plot
		return e;
	}

	private static void expect(GameTestHelper h, boolean condition, String message) {
		h.assertTrue(condition, message);
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_auto_targets_without_aiming", maxTicks = 200)
	public void autoTargetsWithoutAiming(GameTestHelper h) {
		MissileManager.clear();
		ServerPlayer p = caster(h, 1, 2.5, 2.5, 180f); // the player looks toward -Z
		Zombie behind = still(h, EntityTypes.ZOMBIE, 2.5, 7.5); // 6 blocks behind the player's view
		float before = behind.getHealth();
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		h.succeedWhen(() -> h.assertTrue(behind.getHealth() < before,
				"missile must auto-target the mob behind the player (health " + behind.getHealth() + ")"));
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_retargets_at_once_when_target_dies", maxTicks = 200)
	public void retargetsAtOnceWhenTargetDies(GameTestHelper h) {
		MissileManager.clear();
		ServerPlayer p = caster(h, 1, 2.5, 2.5, 0f);
		Zombie near = still(h, EntityTypes.ZOMBIE, 2.5, 4.5);
		Zombie far = still(h, EntityTypes.ZOMBIE, 2.5, 7.5);
		float before = far.getHealth();
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		// The locked target dies before the missiles fly. They must pick the next valid mob, not expire.
		near.remove(Entity.RemovalReason.DISCARDED);
		h.succeedWhen(() -> h.assertTrue(far.getHealth() < before,
				"after the locked target died, missiles must retarget the next mob (health " + far.getHealth() + ")"));
	}

	/**
	 * Level III hit next to glass, stone and a passive cow: no block changes, no blast damage to the cow.
	 * The big target is a Ravager, not an Elder Guardian: a water animal suffocates on land and loses HP by itself.
	 */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_no_block_damage_and_no_blast_at_level_three", maxTicks = 200)
	public void noBlockDamageAndNoBlastAtLevelThree(GameTestHelper h) {
		MissileManager.clear();
		var level = h.getLevel();
		ServerPlayer p = caster(h, 3, 2.5, 2.5, 0f);
		LivingEntity ravager = still(h, EntityTypes.RAVAGER, 2.5, 6.5);
		LivingEntity cow = still(h, EntityTypes.COW, 5.5, 6.5); // 3 blocks sideways of the hit
		BlockPos glassPos = h.absolutePos(new BlockPos(0, 2, 4));
		BlockPos stonePos = h.absolutePos(new BlockPos(6, 2, 3));
		level.setBlock(glassPos, Blocks.GLASS.defaultBlockState(), 3);
		level.setBlock(stonePos, Blocks.STONE.defaultBlockState(), 3);
		float ravagerBefore = ravager.getHealth();
		float cowBefore = cow.getHealth();
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "level III cast must succeed");
		h.succeedWhen(() -> {
			h.assertTrue(ravager.getHealth() < ravagerBefore, "the level III bolt must hit the ravager");
			h.assertTrue(cow.getHealth() == cowBefore, "a passive bystander next to the hit must take no blast damage");
			h.assertTrue(level.getBlockState(glassPos).is(Blocks.GLASS), "glass must not be damaged by a missile");
			h.assertTrue(level.getBlockState(stonePos).is(Blocks.STONE), "stone must not be damaged by a missile");
		});
	}

	/** Level III: seven missiles, one bolt, each missile is its own hit (default: 7 x 2.5 HP = 17.5 HP). */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_level_three_is_one_unified_bolt_with_seven_hits", maxTicks = 200)
	public void levelThreeIsOneUnifiedBoltWithSevenHits(GameTestHelper h) {
		MissileManager.clear();
		ServerPlayer p = caster(h, 3, 2.5, 2.5, 0f);
		LivingEntity ravager = still(h, EntityTypes.RAVAGER, 2.5, 6.5);
		float before = ravager.getHealth();
		double perMissile = levelThreeMissileDamage();
		double expectedTotal = 7 * perMissile;
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "level III cast must succeed");
		expect(h, MissileManager.activeBoltCount() == 1, "level III must start as one bolt, got "
				+ MissileManager.activeBoltCount());
		expect(h, MissileManager.activeCount() == 7, "level III must have 7 missiles, got " + MissileManager.activeCount());
		h.succeedWhen(() -> {
			h.assertTrue(MissileManager.activeCount() == 0, "all 7 missiles must resolve, still " + MissileManager.activeCount());
			double dealt = before - ravager.getHealth();
			h.assertTrue(Math.abs(dealt - expectedTotal) < 0.01,
					"7 missiles x " + perMissile + " must deal " + expectedTotal + ", dealt " + dealt);
		});
	}

	/**
	 * Level III splits once after splitDistance: the nearest of two targets gets 4 missiles, the other 3.
	 * Hoglins (40 HP, land hostile) are used so neither target dies before all hits resolve. The near target is
	 * the nearest from the eye and from the split point; the far target is placed so that it is not nearer to the eye.
	 */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_level_three_splits_across_two_targets", maxTicks = 200)
	public void levelThreeSplitsAcrossTwoTargets(GameTestHelper h) {
		MissileManager.clear();
		ServerPlayer p = caster(h, 3, 4.5, 0.5, 0f);
		LivingEntity near = still(h, EntityTypes.HOGLIN, 4.5, 7.0);
		LivingEntity far = still(h, EntityTypes.HOGLIN, 6.5, 7.0);
		float nearBefore = near.getHealth();
		float farBefore = far.getHealth();
		double perMissile = levelThreeMissileDamage();
		double expectedNear = 4 * perMissile;
		double expectedFar = 3 * perMissile;
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "level III cast must succeed");
		expect(h, MissileManager.activeBoltCount() == 1, "one bolt at launch");
		h.succeedWhen(() -> {
			h.assertTrue(MissileManager.activeCount() == 0, "all missiles must resolve, still " + MissileManager.activeCount());
			double nearDealt = nearBefore - near.getHealth();
			double farDealt = farBefore - far.getHealth();
			h.assertTrue(Math.abs(nearDealt - expectedNear) < 0.01,
					"nearest target must take 4 missiles = " + expectedNear + ", took " + nearDealt);
			h.assertTrue(Math.abs(farDealt - expectedFar) < 0.01,
					"second target must take 3 missiles = " + expectedFar + ", took " + farDealt);
		});
	}

	/** No valid target: the missiles fly straight along the look direction and expire at the lifetime cap. */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_no_target_flies_forward_and_expires", maxTicks = 200)
	public void noTargetFliesForwardAndExpires(GameTestHelper h) {
		MissileManager.clear();
		ServerPlayer p = caster(h, 1, 2.5, 2.5, 0f);
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		expect(h, MissileManager.activeCount() == 3, "level I launches 3 missiles");
		h.succeedWhen(() -> h.assertTrue(MissileManager.activeCount() == 0,
				"missiles without a target must expire at the lifetime cap, still " + MissileManager.activeCount()));
	}

	/** Default filters: a passive cow and a villager are never hit. */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_passive_mobs_and_villagers_are_not_targets", maxTicks = 200)
	public void passiveMobsAndVillagersAreNotTargets(GameTestHelper h) {
		MissileManager.clear();
		ServerPlayer p = caster(h, 1, 2.5, 2.5, 0f);
		LivingEntity cow = still(h, EntityTypes.COW, 2.5, 6.5);
		LivingEntity villager = still(h, EntityTypes.VILLAGER, 4.5, 6.5);
		float cowBefore = cow.getHealth();
		float villagerBefore = villager.getHealth();
		expect(h, CastService.tryCast(p, MM, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		h.runAfterDelay(60, () -> {
			h.assertTrue(cow.getHealth() == cowBefore, "a passive cow must not be a missile target");
			h.assertTrue(villager.getHealth() == villagerBefore, "a villager must not be a missile target");
			h.succeed();
		});
	}

	/** Dev build: /mage cast works for a player without OP (spec 03, human decision for fix pass 2). */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_chat_cast_works_for_non_op_player_in_dev_build", maxTicks = 200)
	public void chatCastWorksForNonOpPlayerInDevBuild(GameTestHelper h) {
		h.assertTrue(DevBuildFlags.CHAT_CAST, "this test runs in a dev build, where CHAT_CAST must be true");
		MissileManager.clear();
		ServerPlayer p = caster(h, 1, 2.5, 2.5, 0f);
		MinecraftServer server = h.getLevel().getServer();
		CommandSourceStack notOp = p.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
		server.getCommands().performPrefixedCommand(notOp, "mage cast magic_missile");
		h.assertTrue(PlayerMana.mana(p) == 85, "a non-OP /mage cast must spend 15 mana, mana is " + PlayerMana.mana(p));
		h.succeed();
	}

	/** The debug commands stay OP-only: a non-OP /mage learn must not learn the spell. */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s01_debug_commands_stay_op_only", maxTicks = 200)
	public void debugCommandsStayOpOnly(GameTestHelper h) {
		ServerPlayer p = caster(h, 1, 2.5, 2.5, 0f);
		p.setAttached(MageAttachments.PLAYER_DATA, new PlayerMageData(0, Map.of(), 0, Map.of(), 0, List.of()));
		MinecraftServer server = h.getLevel().getServer();
		CommandSourceStack notOp = p.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
		server.getCommands().performPrefixedCommand(notOp, "mage learn magic_missile");
		h.assertTrue(!p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells().containsKey(MM),
				"a non-OP player must not run /mage learn");
		h.succeed();
	}
}
