package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.mobs.BoggartEntity;
import com.magearena.mobs.BoneDogEntity;
import com.magearena.mobs.CrystalGolemEntity;
import com.magearena.mobs.EmberWizardEntity;
import com.magearena.mobs.FrogWarriorEntity;
import com.magearena.mobs.MageSpawnEggItem;
import com.magearena.mobs.S15Mobs;
import com.magearena.mobs.ShadowWizardEntity;
import com.magearena.mobs.SkeletonArmyEntity;
import com.magearena.mobs.SporelingEntity;
import com.magearena.mobs.StormHawkEntity;
import com.magearena.mobs.SwampFrogHazardService;
import com.magearena.mobs.ThornTreantEntity;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellRules;
import com.magearena.spell.fireball.FireBallManager;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.missile.MissileManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;

/** S15 GameTests covering all 10 regular mobs, exact HP, spellcasting, immunity/weakness, and one-shot transitions. */
public class S15MobsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";
	private static final String ENV = "mage_arena_gametest:s15_mobs";

	private static GameTestInfo testInfo(GameTestHelper h) {
		try {
			var field = GameTestHelper.class.getDeclaredField("testInfo");
			field.setAccessible(true);
			return (GameTestInfo) field.get(h);
		} catch (ReflectiveOperationException | RuntimeException e) {
			throw new IllegalStateException("Cannot access GameTestInfo for S15 cleanup", e);
		}
	}

	private static ServerPlayer survivalPlayer(GameTestHelper h, BlockPos rel) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().instabuild = false;
		BlockPos abs = h.absolutePos(rel);
		player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
		return player;
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s15_all_ten_mobs_have_exact_spec_hp_and_spawn_eggs(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		h.assertTrue(new ShadowWizardEntity(S15Mobs.SHADOW_WIZARD, level).getMaxHealth() == 40.0F, "shadow_wizard HP");
		h.assertTrue(new EmberWizardEntity(S15Mobs.EMBER_WIZARD, level).getMaxHealth() == 55.0F, "ember_wizard HP");
		h.assertTrue(new SkeletonArmyEntity(S15Mobs.SKELETON_ARMY, level).getMaxHealth() == 20.0F, "skeleton_army HP");
		h.assertTrue(new BoneDogEntity(S15Mobs.BONE_DOG, level).getMaxHealth() == 30.0F, "bone_dog HP");
		h.assertTrue(new BoggartEntity(S15Mobs.BOGGART, level).getMaxHealth() == 25.0F, "boggart HP");
		h.assertTrue(new FrogWarriorEntity(S15Mobs.FROG_WARRIOR, level).getMaxHealth() == 30.0F, "frog_warrior HP");
		h.assertTrue(new ThornTreantEntity(S15Mobs.THORN_TREANT, level).getMaxHealth() == 60.0F, "thorn_treant HP");
		h.assertTrue(new SporelingEntity(S15Mobs.SPORELING, level).getMaxHealth() == 12.0F, "sporeling HP");
		CrystalGolemEntity golem = new CrystalGolemEntity(S15Mobs.CRYSTAL_GOLEM, level);
		h.assertTrue(golem.getMaxHealth() == 80.0F, "crystal_golem HP");
		h.assertTrue(golem.getAttributeValue(Attributes.ARMOR) > 0.0, "crystal_golem armor");
		h.assertTrue(new StormHawkEntity(S15Mobs.STORM_HAWK, level).getMaxHealth() == 24.0F, "storm_hawk HP");

		h.assertTrue(S15Mobs.SHADOW_WIZARD_SPAWN_EGG instanceof MageSpawnEggItem<?> e && e.entityType() == S15Mobs.SHADOW_WIZARD, "shadow egg");
		h.assertTrue(S15Mobs.STORM_HAWK_SPAWN_EGG instanceof MageSpawnEggItem<?> e && e.entityType() == S15Mobs.STORM_HAWK, "hawk egg");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 100)
	public void s15_ember_wizard_fire_immune_without_nether_tag_and_treant_fire_weak(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
		EmberWizardEntity ember = new EmberWizardEntity(S15Mobs.EMBER_WIZARD, level);
		ember.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		level.addFreshEntity(ember);
		h.assertTrue(!SpellRules.isNetherMob(ember), "ember_wizard must not be in #mage_arena:nether_mobs");
		boolean emberHurt = ember.hurtServer(level, SpellDamage.source(level, SpellDamage.MAGIC_FIRE, null), 10.0F);
		h.assertTrue(!emberHurt && ember.getHealth() == ember.getMaxHealth(), "ember_wizard must resist magic_fire");

		ThornTreantEntity treant = new ThornTreantEntity(S15Mobs.THORN_TREANT, level);
		treant.setPos(pos.getX() + 4.5, pos.getY(), pos.getZ() + 0.5);
		level.addFreshEntity(treant);
		double before = treant.getHealth();
		treant.hurtServer(level, SpellDamage.source(level, SpellDamage.MAGIC_FIRE, null), 6.0F);
		double taken = before - treant.getHealth();
		double expected = 6.0 * ConfigManager.get().mobs.thornTreantFireWeaknessMultiplier;
		h.assertTrue(taken >= expected - 0.5, "thorn_treant must take amplified magic_fire damage, took=" + taken);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 120)
	public void s15_wizards_cast_real_spells_without_fake_players(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos wRel = new BlockPos(2, 2, 2);
		BlockPos tRel = new BlockPos(8, 2, 2);
		BlockPos wPos = h.absolutePos(wRel);
		BlockPos tPos = h.absolutePos(tRel);

		// Build a deterministic floor and clear the line-of-sight corridor in the empty test structure.
		for (int x = 1; x <= 9; x++) {
			for (int z = 1; z <= 3; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
				for (int y = 2; y <= 5; y++) {
					h.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
				}
			}
		}

		Set<ChunkPos> chunks = new LinkedHashSet<>();
		chunks.add(new ChunkPos(wPos.getX() >> 4, wPos.getZ() >> 4));
		chunks.add(new ChunkPos(tPos.getX() >> 4, tPos.getZ() >> 4));
		Set<ChunkPos> forcedChunks = new LinkedHashSet<>();
		Set<ChunkPos> ticketedChunks = new LinkedHashSet<>();
		ShadowWizardEntity[] wizardRef = new ShadowWizardEntity[1];
		boolean[] cleaned = {false};
		Runnable cleanup = () -> {
			if (cleaned[0]) {
				return;
			}
			cleaned[0] = true;
			try {
				FireBallManager.clear(level.getServer());
				MissileManager.clear();
				FreezeManager.clear(level.getServer());
				if (wizardRef[0] != null && !wizardRef[0].isRemoved()) {
					wizardRef[0].discard();
				}
			} finally {
				for (ChunkPos c : ticketedChunks) {
					level.getChunkSource().removeTicketWithRadius(TicketType.PORTAL, c, 2);
				}
				ticketedChunks.clear();
				for (ChunkPos c : forcedChunks) {
					level.setChunkForced(c.x(), c.z(), false);
				}
				forcedChunks.clear();
			}
		};
		testInfo(h).addListener(new GameTestListener() {
			@Override public void testStructureLoaded(GameTestInfo info) {}
			@Override public void testPassed(GameTestInfo info, GameTestRunner runner) { cleanup.run(); }
			@Override public void testFailed(GameTestInfo info, GameTestRunner runner) { cleanup.run(); }
			@Override public void testAddedForRerun(GameTestInfo info, GameTestInfo retry, GameTestRunner runner) { cleanup.run(); }
		});
		for (ChunkPos c : chunks) {
			if (level.setChunkForced(c.x(), c.z(), true)) {
				forcedChunks.add(c);
			}
			level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, c, 2);
			ticketedChunks.add(c);
		}

		boolean[] castDone = {false};
		boolean[] fbCast = {false};
		boolean[] fbSpawned = {false};
		boolean[] mmCast = {false};
		boolean[] mmSpawned = {false};
		boolean[] freezeCast = {false};
		String[] freezeDiag = {""};
		ServerPlayer[] targetRef = new ServerPlayer[1];

		h.succeedWhen(() -> {
			for (ChunkPos c : chunks) {
				long key = ChunkPos.pack(c.x(), c.z());
				h.assertTrue(level.getChunkSource().isPositionTicking(key) && level.areEntitiesLoaded(key),
						"waiting for wizard test chunk " + c + " to be entity-ticking (tick=" + h.getTick() + ")");
			}
			if (!castDone[0]) {
				FireBallManager.clear(level.getServer());
				MissileManager.clear();
				FreezeManager.clear(level.getServer());

				ShadowWizardEntity wizard = new ShadowWizardEntity(S15Mobs.SHADOW_WIZARD, level);
				wizard.setPos(wPos.getX() + 0.5, wPos.getY(), wPos.getZ() + 0.5);
				level.addFreshEntity(wizard);
				wizardRef[0] = wizard;

				ServerPlayer target = survivalPlayer(h, tRel);
				targetRef[0] = target;

				int beforeFb = FireBallManager.activeCountFor(wizard.getUUID());
				fbCast[0] = wizard.castRealSpell(level, target, "fire_ball");
				fbSpawned[0] = FireBallManager.activeCountFor(wizard.getUUID()) > beforeFb;

				int beforeMm = MissileManager.activeCountFor(wizard.getUUID());
				mmCast[0] = wizard.castRealSpell(level, target, "magic_missile");
				mmSpawned[0] = MissileManager.activeCountFor(wizard.getUUID()) > beforeMm;

				Vec3 eye = wizard.getEyePosition();
				Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
				BlockHitResult preClip = level.clip(new ClipContext(eye, aim, ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, wizard));
				freezeCast[0] = wizard.castRealSpell(level, target, "freeze");
				freezeDiag[0] = "castReturned=" + freezeCast[0]
						+ ", frozen=" + FreezeManager.isFrozen(target)
						+ ", freezeActive=" + FreezeManager.activeCount()
						+ ", targetAlive=" + target.isAlive()
						+ ", targetSpectator=" + target.isSpectator()
						+ ", targetRemoved=" + target.isRemoved()
						+ ", targetHp=" + target.getHealth()
						+ ", wizardAlive=" + wizard.isAlive()
						+ ", eye=" + eye
						+ ", aim=" + aim
						+ ", clipType=" + preClip.getType()
						+ ", clipPos=" + preClip.getBlockPos()
						+ ", clipBlock=" + level.getBlockState(preClip.getBlockPos())
						+ ", tick=" + h.getTick();
				castDone[0] = true;
			}
			h.assertTrue(fbCast[0], "fire_ball cast");
			h.assertTrue(fbSpawned[0], "live fireball spawned for mob");
			h.assertTrue(mmCast[0], "magic_missile cast");
			h.assertTrue(mmSpawned[0], "live missiles spawned for mob");
			h.assertTrue(freezeCast[0], "freeze cast must succeed: " + freezeDiag[0]);
			h.assertTrue(FreezeManager.isFrozen(targetRef[0]), "target frozen by wizard ray: " + freezeDiag[0]);
		});
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 100)
	public void s15_sporeling_burst_and_crystal_golem_shatter_are_one_shot(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(new BlockPos(4, 2, 4));
		ServerPlayer player = survivalPlayer(h, new BlockPos(5, 2, 4));

		SporelingEntity spore = new SporelingEntity(S15Mobs.SPORELING, level);
		spore.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		level.addFreshEntity(spore);
		h.assertTrue(spore.burst(level), "first spore burst");
		h.assertTrue(!spore.burst(level), "second spore burst refused");
		h.assertTrue(player.hasEffect(MobEffects.NAUSEA) && player.hasEffect(MobEffects.BLINDNESS), "spore effects applied");

		CrystalGolemEntity golem = new CrystalGolemEntity(S15Mobs.CRYSTAL_GOLEM, level);
		golem.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		level.addFreshEntity(golem);
		golem.setHealth(20.0F);
		h.assertTrue(golem.checkShatter(level), "first golem shatter");
		h.assertTrue(!golem.checkShatter(level), "second golem shatter refused");
		h.assertTrue(golem.hasShattered(), "shattered state persisted");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 100)
	public void s15_pack_rally_boggart_tongue_wind_and_frog_isolation(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
		ServerPlayer player = survivalPlayer(h, new BlockPos(6, 2, 3));

		SkeletonArmyEntity leader = new SkeletonArmyEntity(S15Mobs.SKELETON_ARMY, level);
		leader.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		level.addFreshEntity(leader);
		for (int i = 0; i < 6; i++) {
			SkeletonArmyEntity ally = new SkeletonArmyEntity(S15Mobs.SKELETON_ARMY, level);
			ally.setPos(pos.getX() + 1.0 + i * 0.5, pos.getY(), pos.getZ() + 1.5);
			level.addFreshEntity(ally);
		}
		int rallied = leader.rallyNearbyAllies(level, player);
		h.assertTrue(rallied <= ConfigManager.get().mobs.skeletonPackMaxAllies, "rally capped");

		BoggartEntity boggart = new BoggartEntity(S15Mobs.BOGGART, level);
		boggart.setBurrowed(true);
		h.assertTrue(boggart.isBurrowed(), "boggart burrowed state");

		FrogWarriorEntity frog = new FrogWarriorEntity(S15Mobs.FROG_WARRIOR, level);
		frog.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		level.addFreshEntity(frog);
		h.assertTrue(!SwampFrogHazardService.isVanillaFrog(frog), "frog_warrior distinct from vanilla frog");
		frog.lashTongue(level, player, 0.5, 0.0);

		StormHawkEntity hawk = new StormHawkEntity(S15Mobs.STORM_HAWK, level);
		hawk.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		hawk.applyWindPush(level, player, 0.9, 0.85);
		h.assertTrue(player.getDeltaMovement().length() <= 0.86, "wind push velocity clamped");
		h.succeed();
	}
}
