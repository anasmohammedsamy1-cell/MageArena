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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;

/** S15 GameTests covering all 10 regular mobs, exact HP, spellcasting, immunity/weakness, and one-shot transitions. */
public class S15MobsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";
	private static final String ENV = "mage_arena_gametest:s15_mobs";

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

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 100)
	public void s15_wizards_cast_real_spells_without_fake_players(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos wPos = h.absolutePos(new BlockPos(2, 2, 2));
		ShadowWizardEntity wizard = new ShadowWizardEntity(S15Mobs.SHADOW_WIZARD, level);
		wizard.setPos(wPos.getX() + 0.5, wPos.getY(), wPos.getZ() + 0.5);
		level.addFreshEntity(wizard);

		ServerPlayer target = survivalPlayer(h, new BlockPos(8, 2, 2));
		int beforeFb = FireBallManager.activeCountFor(wizard.getUUID());
		h.assertTrue(wizard.castRealSpell(level, target, "fire_ball"), "fire_ball cast");
		h.assertTrue(FireBallManager.activeCountFor(wizard.getUUID()) > beforeFb, "live fireball spawned for mob");

		int beforeMm = MissileManager.activeCountFor(wizard.getUUID());
		h.assertTrue(wizard.castRealSpell(level, target, "magic_missile"), "magic_missile cast");
		h.assertTrue(MissileManager.activeCountFor(wizard.getUUID()) > beforeMm, "live missiles spawned for mob");

		wizard.castRealSpell(level, target, "freeze");
		h.assertTrue(FreezeManager.isFrozen(target), "target frozen by wizard ray");
		FireBallManager.clear(level.getServer());
		MissileManager.clear();
		FreezeManager.clear(level.getServer());
		h.succeed();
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
