package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.mobs.BoggartEntity;
import com.magearena.mobs.BoneDogEntity;
import com.magearena.mobs.CrystalGolemEntity;
import com.magearena.mobs.EmberWizardEntity;
import com.magearena.mobs.FrogWarriorEntity;
import com.magearena.mobs.MageSpawnEggItem;
import com.magearena.mobs.MobBehaviorMath;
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
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;

/** S15 GameTests covering all 10 mobs, balanced stats/hitboxes, spellcasting, movement fixes, and spawn egg pipeline. */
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

	private static ServerPlayer creativePlayer(GameTestHelper h, BlockPos rel) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().instabuild = true;
		BlockPos abs = h.absolutePos(rel);
		player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
		return player;
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s15_all_ten_mobs_have_exact_spec_hp_and_spawn_eggs(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;

		ShadowWizardEntity shadow = new ShadowWizardEntity(S15Mobs.SHADOW_WIZARD, level);
		h.assertTrue(shadow.getMaxHealth() == (float) cfg.shadowWizardHp && shadow.getMaxHealth() == 52.0F, "shadow_wizard HP");
		h.assertTrue(shadow.getAttributeValue(Attributes.ARMOR) == cfg.shadowWizardArmor, "shadow_wizard armor");

		EmberWizardEntity ember = new EmberWizardEntity(S15Mobs.EMBER_WIZARD, level);
		h.assertTrue(ember.getMaxHealth() == (float) cfg.emberWizardHp && ember.getMaxHealth() == 72.0F, "ember_wizard HP");
		h.assertTrue(ember.getAttributeValue(Attributes.ARMOR) == cfg.emberWizardArmor, "ember_wizard armor");

		SkeletonArmyEntity skel = new SkeletonArmyEntity(S15Mobs.SKELETON_ARMY, level);
		h.assertTrue(skel.getMaxHealth() == (float) cfg.skeletonArmyHp && skel.getMaxHealth() == 24.0F, "skeleton_army HP");
		h.assertTrue(skel.getAttributeValue(Attributes.ARMOR) == cfg.skeletonArmyArmor, "skeleton_army armor");

		BoneDogEntity dog = new BoneDogEntity(S15Mobs.BONE_DOG, level);
		h.assertTrue(dog.getMaxHealth() == (float) cfg.boneDogHp && dog.getMaxHealth() == 32.0F, "bone_dog HP");
		h.assertTrue(dog.getAttributeValue(Attributes.ARMOR) == cfg.boneDogArmor, "bone_dog armor");

		BoggartEntity boggart = new BoggartEntity(S15Mobs.BOGGART, level);
		h.assertTrue(boggart.getMaxHealth() == (float) cfg.boggartHp && boggart.getMaxHealth() == 38.0F, "boggart HP");
		h.assertTrue(boggart.getAttributeValue(Attributes.ARMOR) == cfg.boggartArmor, "boggart armor");

		FrogWarriorEntity frog = new FrogWarriorEntity(S15Mobs.FROG_WARRIOR, level);
		h.assertTrue(frog.getMaxHealth() == (float) cfg.frogWarriorHp && frog.getMaxHealth() == 44.0F, "frog_warrior HP");
		h.assertTrue(frog.getAttributeValue(Attributes.ARMOR) == cfg.frogWarriorArmor, "frog_warrior armor");

		ThornTreantEntity treant = new ThornTreantEntity(S15Mobs.THORN_TREANT, level);
		h.assertTrue(treant.getMaxHealth() == (float) cfg.thornTreantHp && treant.getMaxHealth() == 95.0F, "thorn_treant HP");
		h.assertTrue(treant.getAttributeValue(Attributes.ARMOR) == cfg.thornTreantArmor, "thorn_treant armor");
		h.assertTrue(Math.abs(treant.getBbHeight() - 3.25F) < 0.05F, "thorn_treant height");

		h.assertTrue(new SporelingEntity(S15Mobs.SPORELING, level).getMaxHealth() == 16.0F, "sporeling HP");

		CrystalGolemEntity golem = new CrystalGolemEntity(S15Mobs.CRYSTAL_GOLEM, level);
		h.assertTrue(golem.getMaxHealth() == (float) cfg.crystalGolemHp && golem.getMaxHealth() == 130.0F, "crystal_golem HP");
		h.assertTrue(golem.getAttributeValue(Attributes.ARMOR) == cfg.crystalGolemArmor, "crystal_golem armor");
		h.assertTrue(golem.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == cfg.crystalGolemToughness, "crystal_golem toughness");
		h.assertTrue(Math.abs(golem.getBbWidth() - 2.20F) < 0.05F, "crystal_golem width");
		h.assertTrue(Math.abs(golem.getBbHeight() - 3.75F) < 0.05F, "crystal_golem height");

		StormHawkEntity hawk = new StormHawkEntity(S15Mobs.STORM_HAWK, level);
		h.assertTrue(hawk.getMaxHealth() == (float) cfg.stormHawkHp && hawk.getMaxHealth() == 42.0F, "storm_hawk HP");
		h.assertTrue(hawk.getAttributeValue(Attributes.ARMOR) == cfg.stormHawkArmor, "storm_hawk armor");

		h.assertTrue(S15Mobs.SHADOW_WIZARD_SPAWN_EGG instanceof MageSpawnEggItem<?> e && e.entityType() == S15Mobs.SHADOW_WIZARD, "shadow egg");
		h.assertTrue(S15Mobs.STORM_HAWK_SPAWN_EGG instanceof MageSpawnEggItem<?> e && e.entityType() == S15Mobs.STORM_HAWK, "hawk egg");
		for (String mobId : MobBehaviorMath.ROSTER_IDS) {
			Item egg = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mage_arena", mobId + "_spawn_egg"));
			h.assertTrue(egg instanceof MageSpawnEggItem<?>, "registered spawn egg for " + mobId);
		}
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
		h.assertTrue(taken >= expected - 1.5, "thorn_treant must take amplified magic_fire damage, took=" + taken);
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
		golem.setHealth(30.0F);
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
		h.assertTrue(frog.tongueTicks() > 0 && frog.tongueDurationTicks() > 0, "frog tongue animation synced");
		h.assertTrue(Float.isFinite(frog.tonguePitch()), "frog tongue pitch finite");

		StormHawkEntity hawk = new StormHawkEntity(S15Mobs.STORM_HAWK, level);
		hawk.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		hawk.applyWindPush(level, player, 0.9, 0.85);
		h.assertTrue(player.getDeltaMovement().length() <= 0.86, "wind push velocity clamped");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 120)
	public void s15_rework_leap_burrow_flight_wind_and_spawn_egg_pipeline(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;

		// Deterministic floor & open air
		for (int x = 1; x <= 10; x++) {
			for (int z = 1; z <= 10; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
				for (int y = 2; y <= 7; y++) {
					h.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
				}
			}
		}

		// 1. Bone Dog ballistic leap launches visibly upward toward target and locks airborne re-leap
		BlockPos dogPos = h.absolutePos(new BlockPos(2, 2, 2));
		ServerPlayer target = survivalPlayer(h, new BlockPos(7, 2, 2));
		BoneDogEntity dog = new BoneDogEntity(S15Mobs.BONE_DOG, level);
		dog.setPos(dogPos.getX() + 0.5, dogPos.getY(), dogPos.getZ() + 0.5);
		dog.setOnGround(true);
		level.addFreshEntity(dog);
		h.assertTrue(dog.performBallisticLeap(level, target), "bone_dog leap must trigger");
		h.assertTrue(dog.isLeaping(), "bone_dog enters leaping state");
		Vec3 leapVel = dog.getDeltaMovement();
		h.assertTrue(leapVel.x > 0.25 && leapVel.y >= cfg.boneDogLeapMinLift - 0.05,
				"bone_dog leap must launch forward and upward: " + leapVel);
		h.assertTrue(!dog.performBallisticLeap(level, target), "bone_dog must not re-leap while airborne");

		// 2. Boggart explicit 5-phase cycle with zero block edits and blocked non-surfaced melee
		BlockPos bogFloorRel = new BlockPos(3, 1, 6);
		BlockPos bogPos = h.absolutePos(new BlockPos(3, 2, 6));
		BoggartEntity boggart = new BoggartEntity(S15Mobs.BOGGART, level);
		boggart.setPos(bogPos.getX() + 0.5, bogPos.getY(), bogPos.getZ() + 0.5);
		boggart.setTarget(target);
		level.addFreshEntity(boggart);
		h.assertTrue(boggart.canPerformMeleeAttack(), "surfaced boggart can melee");
		h.assertTrue(boggart.startBurrowCycle(level), "boggart enters telegraph phase");
		h.assertTrue(boggart.burrowPhase() == MobBehaviorMath.BoggartPhase.TELEGRAPHING, "starts telegraphing");
		h.assertTrue(!boggart.canPerformMeleeAttack(), "telegraphing boggart cannot melee");
		boolean sawSinking = false;
		boolean sawBurrowed = false;
		boolean sawEmerging = false;
		boolean returnedSurfaced = false;
		for (int i = 0; i < 160; i++) {
			boggart.aiStep();
			MobBehaviorMath.BoggartPhase p = boggart.burrowPhase();
			if (p == MobBehaviorMath.BoggartPhase.SINKING) {
				sawSinking = true;
			} else if (p == MobBehaviorMath.BoggartPhase.BURROWED) {
				sawBurrowed = true;
				h.assertTrue(!boggart.canPerformMeleeAttack(), "burrowed boggart cannot melee");
			} else if (p == MobBehaviorMath.BoggartPhase.EMERGING) {
				sawEmerging = true;
			} else if (sawEmerging && p == MobBehaviorMath.BoggartPhase.SURFACED) {
				returnedSurfaced = true;
				break;
			}
		}
		h.assertTrue(sawSinking && sawBurrowed && sawEmerging && returnedSurfaced,
				"boggart must complete full SINKING->BURROWED->EMERGING->SURFACED cycle");
		h.assertTrue(level.getBlockState(h.absolutePos(bogFloorRel)).is(Blocks.STONE),
				"boggart burrow must never break floor block");
		h.assertTrue(level.getBlockState(bogPos).isAir(),
				"boggart burrow must never place blocks above floor");

		// 3. Storm Hawk uses genuine 3D flying controller/navigation, dives, and delivers stronger bounded wind push
		BlockPos hawkPos = h.absolutePos(new BlockPos(5, 5, 5));
		StormHawkEntity hawk = new StormHawkEntity(S15Mobs.STORM_HAWK, level);
		hawk.setPos(hawkPos.getX() + 0.5, hawkPos.getY(), hawkPos.getZ() + 0.5);
		level.addFreshEntity(hawk);
		h.assertTrue(hawk.isNoGravity(), "storm_hawk must use gravity-free 3D flight");
		h.assertTrue(hawk.getMoveControl() instanceof FlyingMoveControl, "storm_hawk uses FlyingMoveControl");
		h.assertTrue(hawk.getNavigation() instanceof FlyingPathNavigation, "storm_hawk uses FlyingPathNavigation");
		h.assertTrue(hawk.startDive(level, target), "storm_hawk can initiate dive");
		h.assertTrue(hawk.isDiving(), "storm_hawk diving state active");
		target.setDeltaMovement(Vec3.ZERO);
		hawk.applyWindPush(level, target, cfg.stormHawkWindPushStrength, cfg.stormHawkMaxLaunchVelocity);
		Vec3 windVel = target.getDeltaMovement();
		h.assertTrue(windVel.length() > 0.75 && windVel.length() <= cfg.stormHawkMaxLaunchVelocity + 0.02,
				"default storm hawk wind push must be strong and bounded: " + windVel);
		h.assertTrue(windVel.y > 0.25, "storm hawk wind push must include vertical lift: " + windVel);

		// 4. Spawn egg vanilla-equivalent pipeline: Survival consume, Creative reuse, collision rejection
		BlockPos floorRel = new BlockPos(8, 1, 8);
		BlockPos floorAbs = h.absolutePos(floorRel);
		BlockHitResult floorHit = new BlockHitResult(Vec3.atCenterOf(floorAbs), Direction.UP, floorAbs, false);

		ServerPlayer survival = survivalPlayer(h, new BlockPos(8, 2, 7));
		ItemStack survStack = new ItemStack(S15Mobs.SPORELING_SPAWN_EGG, 2);
		survival.setItemInHand(InteractionHand.MAIN_HAND, survStack);
		InteractionResult survRes = S15Mobs.SPORELING_SPAWN_EGG.useOn(new UseOnContext(survival, InteractionHand.MAIN_HAND, floorHit));
		h.assertTrue(survRes == InteractionResult.CONSUME, "survival spawn egg must succeed on open ground");
		h.assertTrue(survStack.getCount() == 1, "survival spawn egg must decrement by 1");

		ServerPlayer creative = creativePlayer(h, new BlockPos(9, 2, 7));
		ItemStack creaStack = new ItemStack(S15Mobs.SHADOW_WIZARD_SPAWN_EGG, 1);
		creative.setItemInHand(InteractionHand.MAIN_HAND, creaStack);
		InteractionResult creaRes = S15Mobs.SHADOW_WIZARD_SPAWN_EGG.useOn(new UseOnContext(creative, InteractionHand.MAIN_HAND, floorHit));
		h.assertTrue(creaRes == InteractionResult.CONSUME, "creative spawn egg must succeed");
		h.assertTrue(creaStack.getCount() == 1, "creative spawn egg must not be consumed");

		// Collision rejection: spawning Crystal Golem inside a solid block column must fail cleanly
		BlockPos blockedRel = new BlockPos(5, 2, 8);
		h.setBlock(blockedRel, Blocks.STONE.defaultBlockState());
		MageSpawnEggItem<?> golemEgg = (MageSpawnEggItem<?>) S15Mobs.CRYSTAL_GOLEM_SPAWN_EGG;
		h.assertTrue(golemEgg.spawnEntity(level, null, h.absolutePos(blockedRel), EntitySpawnReason.DISPENSER, false) == null,
				"spawn egg must reject solid collision spawn");

		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 100)
	public void s15_powered_dispenser_spawns_mob_and_consumes_one_egg(GameTestHelper h) {
		BlockPos dispenserRel = new BlockPos(2, 2, 2);
		BlockPos frontRel = dispenserRel.east();
		h.setBlock(frontRel.below(), Blocks.STONE.defaultBlockState());
		h.setBlock(frontRel, Blocks.AIR.defaultBlockState());
		h.setBlock(dispenserRel, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
		DispenserBlockEntity dispenser = (DispenserBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(dispenserRel));
		dispenser.setItem(0, new ItemStack(S15Mobs.SPORELING_SPAWN_EGG, 2));
		h.setBlock(dispenserRel.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());

		h.succeedWhen(() -> {
			h.assertTrue(dispenser.getItem(0).getCount() == 1, "dispenser must consume exactly one egg");
			h.assertTrue(!h.getLevel().getEntitiesOfClass(SporelingEntity.class,
					new net.minecraft.world.phys.AABB(h.absolutePos(frontRel)).inflate(2.0)).isEmpty(),
					"dispenser must spawn a sporeling");
		});
	}
}
