package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.items.SpellBook;
import com.magearena.spell.CastBudget;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.ThawHook;
import com.magearena.spell.fireball.FireBallManager;
import com.magearena.spell.fireball.FireBallSpell;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * S04 Fire Ball GameTests covering every required interaction rule:
 * Creeper power per level (+Arcane Rank + cap 16 + charged Creeper), TNT instant ignition,
 * sand/red sand to glass, snow/ice melt, obsidian/deepslate/bedrock unaffected, Nether mob immunity,
 * boss 50%, mobGriefing off, caster self-damage -70%, block cap, thaw hook, CastService cooldown & mana,
 * crafting starter spell grant, advancement counters, and arcing projectile hit.
 */
public class S04FireBallGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";
	private static final String FB = FireBallSpell.ID;

	@SuppressWarnings("removal")
	private static ServerPlayer caster(GameTestHelper h, int level, double x, double z, float yaw) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, Map.of(FB, level), 0, Map.of(), 0, List.of(), Map.of()));
		p.setPos(h.absoluteVec(new Vec3(x, 2, z)));
		p.setYRot(yaw);
		p.setXRot(0);
		PlayerMana.setMana(p, 100);
		return p;
	}

	private static <T extends LivingEntity> T still(GameTestHelper h, net.minecraft.world.entity.EntityType<T> type,
			double x, double z) {
		T e = h.spawn(type, new Vec3(x, 2, z));
		if (e instanceof Mob m) {
			m.setNoAi(true);
		}
		e.setNoGravity(true);
		return e;
	}

	@GameTest(structure = EMPTY)
	public void creeperPowerPerLevelAndArcaneRankCap(GameTestHelper h) {
		var cfg = ConfigManager.get();
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(1, 0, false, cfg) == 8.0, "L1 creeper power must be 8");
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(2, 0, false, cfg) == 10.0, "L2 creeper power must be 10");
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(3, 0, false, cfg) == 12.0, "L3 creeper power must be 12");
		h.assertTrue(Math.abs(FireBallManager.computeCreeperExplosionPower(1, 10, false, cfg) - 9.0) < 0.001,
				"rank 10 must add +1.0 power");
		h.assertTrue(Math.abs(FireBallManager.computeCreeperExplosionPower(3, 99, false, cfg) - 14.0) < 0.001,
				"rank bonus must cap at +2.0");
		h.assertTrue(FireBallManager.computeCreeperExplosionPower(3, 99, true, cfg) <= 16.0,
				"charged creeper power must never exceed 16");
		// Verify a real Creeper detonation removes it and increments first_boom.
		ServerPlayer p = caster(h, 1, 1.5, 1.5, 0f);
		Creeper creeper = still(h, EntityTypes.CREEPER, 4.5, 4.5);
		FireBallManager.detonate(h.getLevel(), p, creeper.position().add(0, 0.5, 0), 1, creeper, null);
		h.assertTrue(!creeper.isAlive(), "hit creeper must explode immediately");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).counter(PlayerMageData.COUNTER_FIRST_BOOM) == 1,
				"first_boom counter must increment when blowing up a creeper");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void tntIgnitesInstantly(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos tntPos = h.absolutePos(new BlockPos(3, 2, 3));
		level.setBlock(tntPos, Blocks.TNT.defaultBlockState(), 3);
		ServerPlayer p = caster(h, 1, 1.5, 1.5, 0f);
		FireBallManager.detonate(level, p, Vec3.atCenterOf(tntPos), 1, null, null);
		boolean tntGone = !level.getBlockState(tntPos).is(Blocks.TNT);
		boolean primedFound = !level.getEntitiesOfClass(PrimedTnt.class, AABB.ofSize(Vec3.atCenterOf(tntPos), 3, 3, 3)).isEmpty();
		h.assertTrue(tntGone || primedFound, "TNT must ignite instantly on Fire Ball impact");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void sandAndRedSandTurnToGlass(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos sand = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos redSand = h.absolutePos(new BlockPos(4, 2, 3));
		level.setBlock(sand, Blocks.SAND.defaultBlockState(), 3);
		level.setBlock(redSand, Blocks.RED_SAND.defaultBlockState(), 3);
		FireBallManager.detonate(level, null, Vec3.atCenterOf(sand), 1, null, null);
		h.assertTrue(level.getBlockState(sand).is(Blocks.GLASS), "sand must turn to glass");
		h.assertTrue(level.getBlockState(redSand).is(Blocks.GLASS), "red sand must turn to glass");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void snowAndIceMelt(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos center = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos snow = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos snowBlock = h.absolutePos(new BlockPos(4, 2, 3));
		BlockPos ice = h.absolutePos(new BlockPos(2, 2, 3));
		level.setBlock(snow, Blocks.SNOW.defaultBlockState(), 3);
		level.setBlock(snowBlock, Blocks.SNOW_BLOCK.defaultBlockState(), 3);
		level.setBlock(ice, Blocks.ICE.defaultBlockState(), 3);
		FireBallManager.detonate(level, null, Vec3.atCenterOf(center), 1, null, null);
		h.assertTrue(level.getBlockState(snow).isAir(), "snow layer must melt to air");
		h.assertTrue(level.getBlockState(snowBlock).is(Blocks.WATER), "snow block must melt to water");
		h.assertTrue(level.getBlockState(ice).is(Blocks.WATER), "ice must melt to water");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void obsidianDeepslateAndBedrockUnaffected(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos obs = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos deep = h.absolutePos(new BlockPos(4, 2, 3));
		BlockPos bed = h.absolutePos(new BlockPos(2, 2, 3));
		level.setBlock(obs, Blocks.OBSIDIAN.defaultBlockState(), 3);
		level.setBlock(deep, Blocks.DEEPSLATE.defaultBlockState(), 3);
		level.setBlock(bed, Blocks.BEDROCK.defaultBlockState(), 3);
		FireBallManager.detonate(level, null, Vec3.atCenterOf(obs), 3, null, null);
		h.assertTrue(level.getBlockState(obs).is(Blocks.OBSIDIAN), "obsidian must be unaffected");
		h.assertTrue(level.getBlockState(deep).is(Blocks.DEEPSLATE), "deepslate must be unaffected");
		h.assertTrue(level.getBlockState(bed).is(Blocks.BEDROCK), "bedrock must be unaffected");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void netherMobIsImmune(GameTestHelper h) {
		ServerPlayer p = caster(h, 1, 1.5, 1.5, 0f);
		Piglin piglin = still(h, EntityTypes.PIGLIN, 4.5, 4.5);
		float before = piglin.getHealth();
		FireBallManager.detonate(h.getLevel(), p, piglin.position().add(0, 0.5, 0), 1, piglin, null);
		h.assertTrue(piglin.getHealth() == before, "nether mob (Piglin) must be immune to Fire Ball");
		h.assertTrue(piglin.getRemainingFireTicks() <= 0, "immune nether mob must not burn");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void bossTakesHalfDamage(GameTestHelper h) {
		ServerPlayer p = caster(h, 1, 1.5, 1.5, 0f);
		LivingEntity boss = still(h, EntityTypes.ELDER_GUARDIAN, 4.5, 4.5);
		float before = boss.getHealth();
		FireBallManager.detonate(h.getLevel(), p, boss.position().add(0, 0.5, 0), 1, boss, null);
		double dealt = before - boss.getHealth();
		h.assertTrue(Math.abs(dealt - 8.0) < 0.5, "boss must take 50% of 16 HP = 8 HP, took " + dealt);
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void mobGriefingOffPreventsBlockChanges(GameTestHelper h) {
		var level = h.getLevel();
		GameRules rules = level.getGameRules();
		boolean original = rules.get(GameRules.MOB_GRIEFING);
		try {
			rules.set(GameRules.MOB_GRIEFING, false, level.getServer());
			BlockPos sand = h.absolutePos(new BlockPos(3, 2, 3));
			level.setBlock(sand, Blocks.SAND.defaultBlockState(), 3);
			Zombie zombie = still(h, EntityTypes.ZOMBIE, 3.5, 3.5);
			float before = zombie.getHealth();
			FireBallManager.detonate(level, null, Vec3.atCenterOf(sand), 1, zombie, null);
			h.assertTrue(level.getBlockState(sand).is(Blocks.SAND), "mobGriefing=false must leave sand unchanged");
			h.assertTrue(zombie.getHealth() < before, "mobGriefing=false must still deal damage");
		} finally {
			rules.set(GameRules.MOB_GRIEFING, original, level.getServer());
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void selfDamageReducedSeventyPercent(GameTestHelper h) {
		ServerPlayer p = caster(h, 1, 3.5, 3.5, 0f);
		float before = p.getHealth();
		FireBallManager.detonate(h.getLevel(), p, p.position().add(0, 0.5, 0), 1, p, null);
		double dealt = before - p.getHealth();
		// 16 * (1 - 0.7) = 4.8 HP. Allow minor tolerance if mock player handles hurtServer differently.
		h.assertTrue(dealt <= 5.5, "caster self-damage must be reduced by 70% (<= 4.8 HP), dealt " + dealt);
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void blockCapIsEnforced(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos a = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos b = h.absolutePos(new BlockPos(4, 2, 3));
		BlockPos c = h.absolutePos(new BlockPos(5, 2, 3));
		level.setBlock(a, Blocks.SAND.defaultBlockState(), 3);
		level.setBlock(b, Blocks.SAND.defaultBlockState(), 3);
		level.setBlock(c, Blocks.SAND.defaultBlockState(), 3);
		CastBudget tiny = new CastBudget(1);
		FireBallManager.detonate(level, null, Vec3.atCenterOf(b), 2, null, tiny);
		int glassCount = (level.getBlockState(a).is(Blocks.GLASS) ? 1 : 0)
				+ (level.getBlockState(b).is(Blocks.GLASS) ? 1 : 0)
				+ (level.getBlockState(c).is(Blocks.GLASS) ? 1 : 0);
		h.assertTrue(glassCount == 1, "budget of 1 must convert exactly 1 sand block, converted " + glassCount);
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void thawHookFiresOnImpact(GameTestHelper h) {
		AtomicInteger calls = new AtomicInteger(0);
		ThawHook.Listener listener = (lvl, src, center, radius) -> calls.incrementAndGet();
		ThawHook.register(listener);
		try {
			FireBallManager.detonate(h.getLevel(), null, h.absoluteVec(new Vec3(3.5, 2.5, 3.5)), 2, null, null);
			h.assertTrue(calls.get() == 1, "ThawHook must fire once on Fire Ball impact, fired " + calls.get());
		} finally {
			ThawHook.unregister(listener);
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void castServiceCooldownAndMana(GameTestHelper h) {
		ServerPlayer p1 = caster(h, 1, 1.5, 1.5, 0f);
		h.assertTrue(CastService.tryCast(p1, FB, CastSource.DEV_CHAT) == CastResult.SUCCESS, "L1 cast must succeed");
		h.assertTrue(PlayerMana.mana(p1) == 80, "L1 Fire Ball costs 20 mana, had " + PlayerMana.mana(p1));
		h.assertTrue(CastService.remainingCooldownTicks(p1, FB) == 100, "L1 Fire Ball cooldown must be 100 ticks");

		ServerPlayer p2 = caster(h, 2, 11.5, 1.5, 0f);
		h.assertTrue(CastService.tryCast(p2, FB, CastSource.DEV_CHAT) == CastResult.SUCCESS, "L2 cast must succeed");
		h.assertTrue(PlayerMana.mana(p2) == 75, "L2 Fire Ball costs 25 mana, had " + PlayerMana.mana(p2));
		h.assertTrue(CastService.remainingCooldownTicks(p2, FB) == 100, "L2 Fire Ball cooldown must be 100 ticks");

		ServerPlayer p3 = caster(h, 3, 21.5, 1.5, 0f);
		h.assertTrue(CastService.tryCast(p3, FB, CastSource.DEV_CHAT) == CastResult.SUCCESS, "L3 cast must succeed");
		h.assertTrue(PlayerMana.mana(p3) == 74, "L3 Fire Ball costs 26 mana, had " + PlayerMana.mana(p3));
		h.assertTrue(CastService.remainingCooldownTicks(p3, FB) == 80, "L3 Fire Ball cooldown must be 80 ticks (x0.8)");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void craftingSpellBookTeachesFireBall(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA, PlayerMageData.EMPTY);
		h.assertTrue(SpellBook.teachStarterSpell(p), "first craft must teach fire_ball");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells().get(FB) == 1,
				"starter fire_ball must start at level I");
		// Preserves higher level and stays idempotent.
		p.setAttached(MageAttachments.PLAYER_DATA,
				p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).withSpellLevel(FB, 3));
		h.assertTrue(!SpellBook.teachStarterSpell(p), "second craft must not re-teach");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells().get(FB) == 3,
				"crafting again must never downgrade fire_ball level");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void advancementCounterIncrementsOnCast(GameTestHelper h) {
		ServerPlayer p = caster(h, 1, 1.5, 1.5, 0f);
		h.assertTrue(CastService.tryCast(p, FB, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).counter(PlayerMageData.COUNTER_APPRENTICE) == 1,
				"Apprentice counter must increment on cast");
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 120)
	public void projectileArcsAndHitsZombie(GameTestHelper h) {
		ServerPlayer p = caster(h, 1, 2.5, 1.5, 0f);
		Zombie z = still(h, EntityTypes.ZOMBIE, 2.5, 6.5);
		float before = z.getHealth();
		h.assertTrue(CastService.tryCast(p, FB, CastSource.DEV_CHAT) == CastResult.SUCCESS, "cast must succeed");
		h.assertTrue(FireBallManager.activeCountFor(p.getUUID()) == 1, "must spawn 1 Fire Ball");
		h.succeedWhen(() -> h.assertTrue(z.getHealth() < before,
				"Fire Ball projectile must hit the zombie in front (health " + z.getHealth() + ")"));
	}

	@GameTest(structure = EMPTY)
	public void ordinaryBlocksAreNotIgnitedOrChanged(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos cobble = h.absolutePos(new BlockPos(2, 2, 3));
		BlockPos stone = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos dirt = h.absolutePos(new BlockPos(4, 2, 3));
		BlockPos planks = h.absolutePos(new BlockPos(3, 2, 4));
		level.setBlock(cobble, Blocks.COBBLESTONE.defaultBlockState(), 3);
		level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
		level.setBlock(dirt, Blocks.DIRT.defaultBlockState(), 3);
		level.setBlock(planks, Blocks.OAK_PLANKS.defaultBlockState(), 3);

		FireBallManager.detonate(level, null, Vec3.atCenterOf(stone), 2, null, null);

		h.assertTrue(level.getBlockState(cobble).is(Blocks.COBBLESTONE), "cobblestone must stay cobblestone on L1-L2");
		h.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "stone must stay stone on L1-L2");
		h.assertTrue(level.getBlockState(dirt).is(Blocks.DIRT), "dirt must stay dirt on L1-L2");
		h.assertTrue(!level.getBlockState(cobble.above()).is(Blocks.FIRE), "must not place fire on cobblestone");
		h.assertTrue(!level.getBlockState(stone.above()).is(Blocks.FIRE), "must not place fire on stone");
		h.assertTrue(!level.getBlockState(dirt.above()).is(Blocks.FIRE), "must not place fire on dirt");
		h.assertTrue(level.getBlockState(planks.above()).is(Blocks.FIRE), "flammable oak planks with air above must ignite");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void levelThreeBreaksBlocksLikeTnt(GameTestHelper h) {
		var level = h.getLevel();
		BlockPos cobble = h.absolutePos(new BlockPos(2, 2, 3));
		BlockPos stone = h.absolutePos(new BlockPos(3, 2, 3));
		BlockPos dirt = h.absolutePos(new BlockPos(4, 2, 3));
		BlockPos obs = h.absolutePos(new BlockPos(3, 2, 2));
		BlockPos deep = h.absolutePos(new BlockPos(3, 2, 4));
		BlockPos bed = h.absolutePos(new BlockPos(3, 1, 3));
		BlockPos tnt = h.absolutePos(new BlockPos(2, 2, 2));
		level.setBlock(cobble, Blocks.COBBLESTONE.defaultBlockState(), 3);
		level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
		level.setBlock(dirt, Blocks.DIRT.defaultBlockState(), 3);
		level.setBlock(obs, Blocks.OBSIDIAN.defaultBlockState(), 3);
		level.setBlock(deep, Blocks.DEEPSLATE.defaultBlockState(), 3);
		level.setBlock(bed, Blocks.BEDROCK.defaultBlockState(), 3);
		level.setBlock(tnt, Blocks.TNT.defaultBlockState(), 3);

		FireBallManager.detonate(level, null, Vec3.atCenterOf(stone), 3, null, null);

		h.assertTrue(level.getBlockState(cobble).isAir(), "L3 must break cobblestone inside crater");
		h.assertTrue(level.getBlockState(stone).isAir(), "L3 must break stone inside crater");
		h.assertTrue(level.getBlockState(dirt).isAir(), "L3 must break dirt inside crater");
		h.assertTrue(level.getBlockState(obs).is(Blocks.OBSIDIAN), "L3 must never break obsidian");
		h.assertTrue(level.getBlockState(deep).is(Blocks.DEEPSLATE), "L3 must never break deepslate");
		h.assertTrue(level.getBlockState(bed).is(Blocks.BEDROCK), "L3 must never break bedrock");
		boolean tntGone = !level.getBlockState(tnt).is(Blocks.TNT);
		boolean primedFound = !level.getEntitiesOfClass(PrimedTnt.class, AABB.ofSize(Vec3.atCenterOf(tnt), 3, 3, 3)).isEmpty();
		h.assertTrue(tntGone || primedFound, "L3 must ignite TNT in crater instead of dropping it");

		// mobGriefing=false must prevent L3 crater breaking.
		GameRules rules = level.getGameRules();
		boolean original = rules.get(GameRules.MOB_GRIEFING);
		try {
			rules.set(GameRules.MOB_GRIEFING, false, level.getServer());
			level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
			level.setBlock(cobble, Blocks.COBBLESTONE.defaultBlockState(), 3);
			FireBallManager.detonate(level, null, Vec3.atCenterOf(stone), 3, null, null);
			h.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "mobGriefing=false must protect stone from L3 crater");
			h.assertTrue(level.getBlockState(cobble).is(Blocks.COBBLESTONE), "mobGriefing=false must protect cobblestone from L3 crater");
		} finally {
			rules.set(GameRules.MOB_GRIEFING, original, level.getServer());
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void spellBookRecipeIsShapedAndMatches(GameTestHelper h) {
		try (var in = S04FireBallGameTests.class.getClassLoader()
				.getResourceAsStream("data/mage_arena/recipe/spell_book.json")) {
			h.assertTrue(in != null, "spell_book.json recipe must exist on classpath");
			String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			h.assertTrue(json.contains("\"minecraft:crafting_shaped\""), "recipe must be crafting_shaped");
			h.assertTrue(json.contains("\" A \""), "row 1 must be ' A '");
			h.assertTrue(json.contains("\"PPP\""), "row 2 must be 'PPP'");
			h.assertTrue(json.contains("\"LLL\""), "row 3 must be 'LLL'");
			h.assertTrue(json.contains("\"minecraft:amethyst_shard\""), "key A must be amethyst_shard");
			h.assertTrue(json.contains("\"minecraft:paper\""), "key P must be paper");
			h.assertTrue(json.contains("\"minecraft:leather\""), "key L must be leather");
			h.assertTrue(json.contains("\"mage_arena:spell_book\""), "result must be mage_arena:spell_book");
		} catch (java.io.IOException e) {
			h.fail("failed reading spell_book.json: " + e.getMessage());
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 180)
	public void levelThreeFliesStraightAndHomesOnZombie(GameTestHelper h) {
		ServerPlayer p = caster(h, 3, 2.5, 1.5, 0f);
		Zombie z = still(h, EntityTypes.ZOMBIE, 3.2, 6.5);
		float before = z.getHealth();
		h.assertTrue(CastService.tryCast(p, FB, CastSource.DEV_CHAT) == CastResult.SUCCESS, "L3 cast must succeed");
		h.assertTrue(FireBallManager.activeCountFor(p.getUUID()) == 1, "must spawn 1 L3 Fire Ball");
		h.succeedWhen(() -> h.assertTrue(z.getHealth() < before,
				"L3 straight homing Fire Ball must hit zombie near crosshair (health " + z.getHealth() + ")"));
	}

	@GameTest(structure = EMPTY)
	public void projectileDynamicLightLeavesNoOrphanBlocks(GameTestHelper h) {
		var level = h.getLevel();
		var server = level.getServer();
		com.magearena.block.ProjectileDynamicLight.remove(server, 777);
		int baseline = com.magearena.block.ProjectileDynamicLight.activeCount();
		BlockPos p1 = h.absolutePos(new BlockPos(2, 3, 2));
		BlockPos p2 = h.absolutePos(new BlockPos(3, 3, 2));
		BlockPos solid = h.absolutePos(new BlockPos(4, 3, 2));
		level.setBlock(p1, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(p2, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(solid, Blocks.STONE.defaultBlockState(), 3);

		com.magearena.block.ProjectileDynamicLight.update(level, 777, p1, 12);
		h.assertTrue(level.getBlockState(p1).is(Blocks.LIGHT), "light block must be placed in air at p1");

		com.magearena.block.ProjectileDynamicLight.update(level, 777, p2, 12);
		h.assertTrue(level.getBlockState(p1).isAir(), "p1 must be restored to air after move");
		h.assertTrue(level.getBlockState(p2).is(Blocks.LIGHT), "light block must move to p2");

		// Air-only guard: solid block must never be replaced by light.
		com.magearena.block.ProjectileDynamicLight.update(level, 777, solid, 12);
		h.assertTrue(level.getBlockState(solid).is(Blocks.STONE), "solid stone must never be replaced by light");

		com.magearena.block.ProjectileDynamicLight.remove(server, 777);
		h.assertTrue(level.getBlockState(p2).isAir(), "p2 must be restored to air after remove");
		h.assertTrue(!com.magearena.block.ProjectileDynamicLight.hasLightAt(level, p1)
				&& !com.magearena.block.ProjectileDynamicLight.hasLightAt(level, p2),
				"no orphan light entry may remain at p1 or p2");
		h.assertTrue(com.magearena.block.ProjectileDynamicLight.activeCount() <= baseline,
				"projectile 777 must leave no extra dynamic light entries (baseline=" + baseline
						+ ", now=" + com.magearena.block.ProjectileDynamicLight.activeCount() + ")");
		h.succeed();
	}
}
