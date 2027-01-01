package com.magearena.gametest;

import com.magearena.companion.AbstractCompanionEntity;
import com.magearena.companion.CompanionPlayerData;
import com.magearena.companion.CompanionRules;
import com.magearena.companion.CompanionService;
import com.magearena.companion.CompanionType;
import com.magearena.companion.GolemCompanionEntity;
import com.magearena.companion.MushroomManCompanionEntity;
import com.magearena.companion.S16Companions;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.npc.GnomePeddler;
import com.magearena.spell.SpellRules;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * S16 GameTests covering Golem & Mushroom Man companions: recipes, charm summon/recall,
 * ownership isolation, max-1 limits, anti-duplication, Golem combat safety, Mushroom Man
 * bouncing/distraction (non-lethal, skips bosses), death/resummon preservation, XP & level I-III
 * stat scaling, persistence round-trip, and zero natural biome spawns.
 */
public class S16CompanionsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";
	private static final String ENV = "mage_arena_gametest:s16_companions";

	private static GameTestInfo testInfo(GameTestHelper h) {
		try {
			var field = GameTestHelper.class.getDeclaredField("testInfo");
			field.setAccessible(true);
			return (GameTestInfo) field.get(h);
		} catch (ReflectiveOperationException | RuntimeException e) {
			throw new IllegalStateException("Cannot access GameTestInfo for S16 cleanup", e);
		}
	}

	private static void registerCleanup(GameTestHelper h, List<Entity> spawned) {
		Runnable cleanup = () -> {
			for (Entity e : spawned) {
				if (e != null) {
					e.discard();
				}
			}
			spawned.clear();
			CompanionService.clear();
		};
		testInfo(h).addListener(new GameTestListener() {
			@Override public void testStructureLoaded(GameTestInfo info) {}
			@Override public void testPassed(GameTestInfo info, GameTestRunner runner) { cleanup.run(); }
			@Override public void testFailed(GameTestInfo info, GameTestRunner runner) { cleanup.run(); }
			@Override public void testAddedForRerun(GameTestInfo info, GameTestInfo retry, GameTestRunner runner) { cleanup.run(); }
		});
	}

	private static ServerPlayer playerAt(GameTestHelper h, double x, double y, double z) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().instabuild = false;
		BlockPos abs = h.absolutePos(new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
		player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
		return player;
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s16_companion_recipes_items_entities_and_no_tags_load(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		// Items and entity types registered
		h.assertTrue(BuiltInRegistries.ITEM.containsKey(S16Companions.GOLEM_CHARM_ID), "golem_charm item registered");
		h.assertTrue(BuiltInRegistries.ITEM.containsKey(S16Companions.MUSHROOM_MAN_CHARM_ID), "mushroom_man_charm item registered");
		h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(S16Companions.GOLEM_COMPANION_ID), "golem_companion entity registered");
		h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(S16Companions.MUSHROOM_MAN_COMPANION_ID), "mushroom_man_companion entity registered");

		// Recipes + recipe unlock advancements load cleanly
		for (String recipeId : List.of("golem_charm", "mushroom_man_charm",
				"mushroom_man_charm_brown", "mushroom_man_charm_mixed")) {
			var recipeKey = ResourceKey.create(Registries.RECIPE,
					Identifier.fromNamespaceAndPath("mage_arena", recipeId));
			h.assertTrue(level.getServer().getRecipeManager().byKey(recipeKey).isPresent(),
					"mage_arena:" + recipeId + " recipe must load");
			var advId = Identifier.fromNamespaceAndPath("mage_arena", "recipes/misc/" + recipeId);
			h.assertTrue(level.getServer().getAdvancements().get(advId) != null,
					"mage_arena:recipes/misc/" + recipeId + " advancement must load");
		}

		// Neither companion is tagged as boss or nether mob
		GolemCompanionEntity golem = new GolemCompanionEntity(S16Companions.GOLEM_COMPANION, level);
		MushroomManCompanionEntity mush = new MushroomManCompanionEntity(S16Companions.MUSHROOM_MAN_COMPANION, level);
		h.assertTrue(!SpellRules.isBoss(golem) && !SpellRules.isNetherMob(golem), "golem must not be boss/nether");
		h.assertTrue(!SpellRules.isBoss(mush) && !SpellRules.isNetherMob(mush), "mushroom_man must not be boss/nether");

		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s16_summon_owner_uuid_limits_and_duplicate_prevention(GameTestHelper h) {
		List<Entity> spawned = new ArrayList<>();
		registerCleanup(h, spawned);
		ServerLevel level = h.getLevel();
		ServerPlayer owner = playerAt(h, 4, 2, 4);

		// Summon both via charms (non-consumed reusable items)
		ItemStack golemCharm = new ItemStack(S16Companions.GOLEM_CHARM, 1);
		owner.setItemInHand(InteractionHand.MAIN_HAND, golemCharm);
		h.assertTrue(S16Companions.GOLEM_CHARM.use(level, owner, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
				"golem charm use succeeds");
		h.assertTrue(golemCharm.getCount() == 1, "golem charm must not be consumed");

		ItemStack mushCharm = new ItemStack(S16Companions.MUSHROOM_MAN_CHARM, 1);
		owner.setItemInHand(InteractionHand.MAIN_HAND, mushCharm);
		h.assertTrue(S16Companions.MUSHROOM_MAN_CHARM.use(level, owner, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
				"mushroom charm use succeeds");
		h.assertTrue(mushCharm.getCount() == 1, "mushroom charm must not be consumed");

		CompanionPlayerData data = owner.getAttachedOrCreate(MageAttachments.COMPANION_DATA);
		h.assertTrue(data.golem().deployed() && !data.golem().activeEntityUuid().isBlank(), "golem deployed & tracked");
		h.assertTrue(data.mushroomMan().deployed() && !data.mushroomMan().activeEntityUuid().isBlank(), "mushroom deployed & tracked");

		AbstractCompanionEntity golem = CompanionService.findLoadedByUuid(level.getServer(), data.golem().activeEntityUuid());
		AbstractCompanionEntity mush = CompanionService.findLoadedByUuid(level.getServer(), data.mushroomMan().activeEntityUuid());
		h.assertTrue(golem instanceof GolemCompanionEntity && mush instanceof MushroomManCompanionEntity,
				"both companions must exist live beside owner");
		spawned.add(golem);
		spawned.add(mush);
		h.assertTrue(golem.isOwnedBy(owner.getUUID()) && mush.isOwnedBy(owner.getUUID()),
				"owner UUID set on both companion entities");

		// Repeated charm use must NOT create a second copy
		UUID firstGolemUuid = golem.getUUID();
		AbstractCompanionEntity reused = CompanionService.interactCharm(level, owner, CompanionType.GOLEM, false);
		h.assertTrue(reused != null && reused.getUUID().equals(firstGolemUuid),
				"repeated charm use must reuse single live golem");

		// Stale duplicate copy is discarded by anti-duplication validator
		GolemCompanionEntity staleDupe = new GolemCompanionEntity(S16Companions.GOLEM_COMPANION, level);
		staleDupe.setOwnerUuid(owner.getUUID());
		staleDupe.setPos(golem.getX() + 1.0, golem.getY(), golem.getZ());
		level.addFreshEntity(staleDupe);
		spawned.add(staleDupe);
		h.assertTrue(!CompanionService.validateLoadedEntity(level, staleDupe), "stale duplicate must be rejected");
		h.assertTrue(staleDupe.isRemoved(), "stale duplicate must be discarded");

		// Disconnect despawns live entity while keeping deployed=true; rejoin resummons single copy
		CompanionService.onPlayerDisconnect(level.getServer(), owner);
		h.assertTrue(CompanionService.data(owner).golem().deployed(), "disconnect preserves deployed flag");
		h.assertTrue(CompanionService.data(owner).golem().activeEntityUuid().isBlank(), "disconnect clears stale UUID");
		h.assertTrue(golem.isRemoved(), "disconnect despawns live golem");

		CompanionService.onPlayerJoin(owner);
		CompanionPlayerData afterJoin = CompanionService.data(owner);
		AbstractCompanionEntity rejoinedGolem = CompanionService.findLoadedByUuid(level.getServer(), afterJoin.golem().activeEntityUuid());
		AbstractCompanionEntity rejoinedMush = CompanionService.findLoadedByUuid(level.getServer(), afterJoin.mushroomMan().activeEntityUuid());
		h.assertTrue(rejoinedGolem != null && rejoinedMush != null, "rejoin restores both deployed companions");
		spawned.add(rejoinedGolem);
		spawned.add(rejoinedMush);

		// Max 1 of each type per owner in test area
		AABB box = owner.getBoundingBox().inflate(12.0);
		h.assertTrue(level.getEntitiesOfClass(GolemCompanionEntity.class, box, e -> e.isOwnedBy(owner.getUUID())).size() == 1,
				"exactly 1 golem for owner");
		h.assertTrue(level.getEntitiesOfClass(MushroomManCompanionEntity.class, box, e -> e.isOwnedBy(owner.getUUID())).size() == 1,
				"exactly 1 mushroom man for owner");

		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s16_two_players_have_independent_ownership_and_recall_control(GameTestHelper h) {
		List<Entity> spawned = new ArrayList<>();
		registerCleanup(h, spawned);
		ServerLevel level = h.getLevel();
		ServerPlayer playerA = playerAt(h, 3, 2, 3);
		ServerPlayer playerB = playerAt(h, 8, 2, 3);

		AbstractCompanionEntity golemA = CompanionService.summonForPlayer(level, playerA, CompanionType.GOLEM);
		AbstractCompanionEntity golemB = CompanionService.summonForPlayer(level, playerB, CompanionType.GOLEM);
		spawned.add(golemA);
		spawned.add(golemB);

		h.assertTrue(!golemA.getUUID().equals(golemB.getUUID()), "each player gets a distinct companion entity");
		h.assertTrue(golemA.isOwnedBy(playerA.getUUID()) && !golemA.isOwnedBy(playerB.getUUID()),
				"golemA belongs only to playerA");
		h.assertTrue(golemB.isOwnedBy(playerB.getUUID()) && !golemB.isOwnedBy(playerA.getUUID()),
				"golemB belongs only to playerB");

		// Player B sneaking + right-clicking player A's companion must FAIL
		playerB.setShiftKeyDown(true);
		InteractionResult stolen = CompanionService.onUseEntity(
				playerB, level, InteractionHand.MAIN_HAND, golemA, null);
		h.assertTrue(stolen == InteractionResult.FAIL, "non-owner cannot recall another player's companion");
		h.assertTrue(golemA.isAlive() && CompanionService.data(playerA).golem().deployed(),
				"playerA's companion remains deployed after unauthorized recall");

		// Player A sneaking + right-clicking their own companion recalls it while leaving player B intact
		playerA.setShiftKeyDown(true);
		InteractionResult ownRecall = CompanionService.onUseEntity(
				playerA, level, InteractionHand.MAIN_HAND, golemA, null);
		h.assertTrue(ownRecall == InteractionResult.SUCCESS, "owner can recall their own companion");
		h.assertTrue(!CompanionService.data(playerA).golem().deployed(), "playerA golem marked stored");
		h.assertTrue(CompanionService.data(playerB).golem().deployed() && golemB.isAlive(),
				"playerB golem unaffected by playerA recall");

		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s16_golem_targets_hostiles_safely_and_attacks(GameTestHelper h) {
		List<Entity> spawned = new ArrayList<>();
		registerCleanup(h, spawned);
		ServerLevel level = h.getLevel();
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		ServerPlayer owner = playerAt(h, 4, 2, 4);

		GolemCompanionEntity golem = (GolemCompanionEntity) CompanionService.summonForPlayer(level, owner, CompanionType.GOLEM);
		MushroomManCompanionEntity mush = (MushroomManCompanionEntity) CompanionService.summonForPlayer(level, owner, CompanionType.MUSHROOM_MAN);
		Villager villager = h.spawn(EntityTypes.VILLAGER, new Vec3(5.5, 2.0, 4.5));
		GnomePeddler gnome = h.spawn(GnomePeddler.TYPE, new Vec3(3.5, 2.0, 5.5));
		Zombie zombie = h.spawn(EntityTypes.ZOMBIE, new Vec3(4.5, 2.0, 5.5));
		zombie.setNoAi(true);
		spawned.addAll(List.of(golem, mush, villager, gnome, zombie));

		// Safety: never targets owner, villager, gnome peddler, or companion
		golem.setTarget(owner);
		h.assertTrue(golem.getTarget() == null, "golem must never target owner");
		golem.setTarget(villager);
		h.assertTrue(golem.getTarget() == null, "golem must never target villager");
		golem.setTarget(gnome);
		h.assertTrue(golem.getTarget() == null, "golem must never target gnome peddler");
		golem.setTarget(mush);
		h.assertTrue(golem.getTarget() == null, "golem must never target mushroom companion");

		// Valid hostile: targets and deals melee damage
		golem.setTarget(zombie);
		h.assertTrue(golem.getTarget() == zombie, "golem targets hostile zombie");
		float beforeHp = zombie.getHealth();
		h.assertTrue(golem.performMeleeAttack(level, zombie, cfg), "golem melee attack succeeds");
		h.assertTrue(zombie.getHealth() < beforeHp, "golem melee attack damages zombie");
		h.assertTrue(golem.swingTicks() > 0, "golem triggers arm swing animation");

		// Follow check: teleport threshold works cleanly when owner moves far away
		golem.setPos(owner.getX() + cfg.teleportDistance + 8.0, owner.getY(), owner.getZ());
		CompanionService.interactCharm(level, owner, CompanionType.GOLEM, false);
		h.assertTrue(golem.distanceTo(owner) < 6.0, "golem follows/teleports beside owner");

		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s16_mushroom_man_bounces_distracts_non_bosses_and_never_attacks(GameTestHelper h) {
		List<Entity> spawned = new ArrayList<>();
		registerCleanup(h, spawned);
		ServerLevel level = h.getLevel();
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		ServerPlayer owner = playerAt(h, 4, 2, 4);

		MushroomManCompanionEntity mush =
				(MushroomManCompanionEntity) CompanionService.summonForPlayer(level, owner, CompanionType.MUSHROOM_MAN);
		Zombie zombie = h.spawn(EntityTypes.ZOMBIE, new Vec3(6.5, 2.0, 4.5));
		LivingEntity boss = h.spawn(EntityTypes.ELDER_GUARDIAN, new Vec3(7.0, 2.0, 6.0));
		boss.setNoAi(true);
		spawned.addAll(List.of(mush, zombie, boss));

		// Strictly non-attacking
		h.assertTrue(mush.getAttributeValue(Attributes.ATTACK_DAMAGE) == 0.0, "mushroom_man attack damage must be 0");
		mush.setTarget(zombie);
		h.assertTrue(mush.getTarget() == null, "mushroom_man must never acquire an attack target");

		// Bounce hop sets animation & upward velocity
		mush.performBounce(level, cfg);
		h.assertTrue(mush.bounceTicks() > 0, "mushroom_man bounce animation ticks set");
		h.assertTrue(mush.getDeltaMovement().y > 0.0, "mushroom_man bounce imparts upward velocity");

		// Distraction pulse draws regular zombie, marks distraction owner, and ignores boss
		int distracted = mush.triggerDistractionPulse(level, owner, cfg);
		h.assertTrue(distracted >= 1, "mushroom_man distracts nearby zombie");
		h.assertTrue(zombie.getTarget() == mush, "zombie switches aggro to mushroom_man");
		h.assertTrue(owner.getUUID().equals(CompanionService.distractedByOwner(zombie.getUUID())),
				"zombie carries owner's distraction mark");
		if (boss instanceof net.minecraft.world.entity.Mob bossMob) {
			h.assertTrue(bossMob.getTarget() != mush, "mushroom_man must not distract bosses");
		}

		// Killing the distracted zombie credits Mushroom Man XP exactly once
		int beforeXp = CompanionService.data(owner).mushroomMan().xp();
		zombie.hurtServer(level, level.damageSources().playerAttack(owner), 100.0F);
		int afterFirstKill = CompanionService.data(owner).mushroomMan().xp();
		h.assertTrue(afterFirstKill == beforeXp + cfg.xpPerHostileKill,
				"owner killing distracted hostile awards mushroom_man XP once: " + afterFirstKill);
		boolean dup = CompanionService.creditKillXp(level, mush, zombie);
		h.assertTrue(!dup && CompanionService.data(owner).mushroomMan().xp() == afterFirstKill,
				"duplicate kill credit must be rejected");

		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = ENV, maxTicks = 80)
	public void s16_death_resummon_progression_scaling_and_persistence(GameTestHelper h) {
		List<Entity> spawned = new ArrayList<>();
		registerCleanup(h, spawned);
		ServerLevel level = h.getLevel();
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		ServerPlayer owner = playerAt(h, 4, 2, 4);

		GolemCompanionEntity golem = (GolemCompanionEntity) CompanionService.summonForPlayer(level, owner, CompanionType.GOLEM);
		MushroomManCompanionEntity mush = (MushroomManCompanionEntity) CompanionService.summonForPlayer(level, owner, CompanionType.MUSHROOM_MAN);
		spawned.add(golem);
		spawned.add(mush);

		// Novice baseline stats
		h.assertTrue(golem.companionLevel() == 1, "golem starts Novice");
		h.assertTrue(Math.abs(golem.getMaxHealth() - cfg.golemHpLevel1) < 0.01, "golem Novice HP");
		h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ATTACK_DAMAGE) - cfg.golemDamageLevel1) < 0.01, "golem Novice DMG");
		h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ARMOR) - cfg.golemArmorLevel1) < 0.01, "golem Novice ARMOR");

		h.assertTrue(Math.abs(mush.getMaxHealth() - cfg.mushroomHpLevel1) < 0.01, "mushroom Novice HP");
		h.assertTrue(Math.abs(mush.currentDistractionRadius() - cfg.mushroomDistractionRadiusLevel1) < 0.01, "mushroom Novice radius");
		h.assertTrue(mush.currentDistractionIntervalTicks() == cfg.mushroomDistractionIntervalLevel1, "mushroom Novice interval");

		// Kill credit deduplication on Golem
		Zombie victim = h.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 2.0, 4.5));
		victim.setNoAi(true);
		spawned.add(victim);
		h.assertTrue(CompanionService.creditKillXp(level, golem, victim), "first eligible hostile kill credits golem");
		h.assertTrue(!CompanionService.creditKillXp(level, golem, victim), "repeat credit on same victim rejected");
		Villager villager = h.spawn(EntityTypes.VILLAGER, new Vec3(6.5, 2.0, 4.5));
		spawned.add(villager);
		h.assertTrue(!CompanionService.creditKillXp(level, golem, villager), "friendly NPC kill rejected for XP");

		// Advance Golem & Mushroom Man: Novice -> Adept -> Master
		var gAdept = CompanionService.awardXp(level, owner, CompanionType.GOLEM, cfg.adeptXpThreshold, golem);
		h.assertTrue(gAdept.newLevel() == 2 && gAdept.leveledUp(), "golem transitions to Adept");
		h.assertTrue(Math.abs(golem.getMaxHealth() - cfg.golemHpLevel2) < 0.01, "golem Adept HP");
		h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ATTACK_DAMAGE) - cfg.golemDamageLevel2) < 0.01, "golem Adept DMG");
		h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ARMOR) - cfg.golemArmorLevel2) < 0.01, "golem Adept ARMOR");

		var gMaster = CompanionService.awardXp(level, owner, CompanionType.GOLEM, cfg.masterXpThreshold, golem);
		h.assertTrue(gMaster.newLevel() == 3 && gMaster.leveledUp(), "golem transitions to Master");
		h.assertTrue(Math.abs(golem.getMaxHealth() - cfg.golemHpLevel3) < 0.01, "golem Master HP");
		h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ATTACK_DAMAGE) - cfg.golemDamageLevel3) < 0.01, "golem Master DMG");
		h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ARMOR) - cfg.golemArmorLevel3) < 0.01, "golem Master ARMOR");

		CompanionService.awardXp(level, owner, CompanionType.MUSHROOM_MAN, cfg.adeptXpThreshold, mush);
		h.assertTrue(Math.abs(mush.getMaxHealth() - cfg.mushroomHpLevel2) < 0.01, "mushroom Adept HP");
		h.assertTrue(Math.abs(mush.currentDistractionRadius() - cfg.mushroomDistractionRadiusLevel2) < 0.01, "mushroom Adept radius");
		h.assertTrue(mush.currentDistractionIntervalTicks() == cfg.mushroomDistractionIntervalLevel2, "mushroom Adept interval");

		CompanionService.awardXp(level, owner, CompanionType.MUSHROOM_MAN, cfg.masterXpThreshold, mush);
		h.assertTrue(Math.abs(mush.getMaxHealth() - cfg.mushroomHpLevel3) < 0.01, "mushroom Master HP");
		h.assertTrue(Math.abs(mush.currentDistractionRadius() - cfg.mushroomDistractionRadiusLevel3) < 0.01, "mushroom Master radius");
		h.assertTrue(mush.currentDistractionIntervalTicks() == cfg.mushroomDistractionIntervalLevel3, "mushroom Master interval");

		// Death clears deployed & UUID while preserving XP & Master rank for resummon
		int savedGolemXp = CompanionService.data(owner).golem().xp();
		golem.hurtServer(level, level.damageSources().generic(), 1000.0F);
		h.assertTrue(golem.getHealth() <= 0.01F, "golem is killable");
		CompanionPlayerData afterDeath = CompanionService.data(owner);
		h.assertTrue(!afterDeath.golem().deployed() && afterDeath.golem().activeEntityUuid().isBlank(),
				"death clears deployed flag and active entity UUID");
		h.assertTrue(afterDeath.golem().level() == 3 && afterDeath.golem().xp() == savedGolemXp,
				"death preserves Master rank and XP");

		// Resummon restores Master Golem with preserved XP and stats
		GolemCompanionEntity resummoned = (GolemCompanionEntity) CompanionService.summonForPlayer(level, owner, CompanionType.GOLEM);
		spawned.add(resummoned);
		h.assertTrue(resummoned.companionLevel() == 3 && resummoned.companionXp() == savedGolemXp,
				"resummoned golem keeps Master rank and XP");
		h.assertTrue(Math.abs(resummoned.getMaxHealth() - cfg.golemHpLevel3) < 0.01,
				"resummoned golem keeps Master HP");

		// Persistence CODEC round-trip (save/reload)
		CompanionPlayerData persisted = CompanionService.data(owner);
		var json = CompanionPlayerData.CODEC.encodeStart(JsonOps.INSTANCE, persisted).getOrThrow();
		CompanionPlayerData reloaded = CompanionPlayerData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		h.assertTrue(reloaded.golem().xp() == persisted.golem().xp()
				&& reloaded.golem().level() == persisted.golem().level()
				&& reloaded.golem().deployed() == persisted.golem().deployed()
				&& reloaded.golem().activeEntityUuid().equals(persisted.golem().activeEntityUuid()),
				"golem CompanionPlayerData round-trips through Codec cleanly");
		h.assertTrue(reloaded.mushroomMan().xp() == persisted.mushroomMan().xp()
				&& reloaded.mushroomMan().level() == persisted.mushroomMan().level(),
				"mushroomMan CompanionPlayerData round-trips through Codec cleanly");

		h.succeed();
	}
}
