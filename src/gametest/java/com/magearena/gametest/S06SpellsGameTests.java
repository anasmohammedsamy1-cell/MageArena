package com.magearena.gametest;

import com.magearena.block.TempBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.spell.CastBudget;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.ThawHook;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.freeze.FreezeSpell;
import com.magearena.spell.tongue.StickyTongueSpell;
import com.magearena.spell.wormhole.WormHoleManager;
import com.magearena.spell.wormhole.WormHoleMath;
import com.magearena.spell.wormhole.WormHoleSpell;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonState;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/**
 * S06 GameTests for Freeze, Worm Hole, and Sticky Tongue (spec 05 / 06).
 */
public class S06SpellsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@SuppressWarnings("removal")
	private static ServerPlayer casterWith(GameTestHelper h, String spellId, int level, double x, double z, float yaw) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, Map.of(spellId, level), 0, Map.of(), 0, List.of(), Map.of()));
		p.setPos(h.absoluteVec(new Vec3(x, 2, z)));
		p.setYRot(yaw);
		p.setXRot(0);
		PlayerMana.setMana(p, 150);
		return p;
	}

	private static <T extends LivingEntity> T spawnMob(GameTestHelper h, net.minecraft.world.entity.EntityType<T> type,
			double x, double z) {
		T e = h.spawn(type, new Vec3(x, 2, z));
		e.setNoGravity(true);
		return e;
	}

	@GameTest(structure = EMPTY)
	public void freezeDisablesAiBuildsAirOnlyCageAndFreezesAdjacentWater(GameTestHelper h) {
		var level = h.getLevel();
		ServerPlayer p = casterWith(h, FreezeSpell.ID, 1, 1.5, 1.5, 0f);
		Zombie z = spawnMob(h, EntityTypes.ZOMBIE, 5.5, 5.5);
		BlockPos waterPos = z.blockPosition().offset(1, -1, 0);
		BlockPos solidPos = z.blockPosition().offset(1, 0, 0);
		level.setBlock(waterPos, Blocks.WATER.defaultBlockState(), 3);
		level.setBlock(solidPos, Blocks.STONE.defaultBlockState(), 3);

		float hpBefore = z.getHealth();
		boolean applied = FreezeManager.applyToTarget(level, p, z, 4.0, 80, true, new CastBudget(500));
		h.assertTrue(applied, "Freeze must apply to zombie");
		h.assertTrue(z.getHealth() < hpBefore, "Freeze must deal frost damage");
		h.assertTrue(z.isNoAi(), "Freeze must disable mob AI");
		h.assertTrue(FreezeManager.isFrozen(z), "Zombie must be tracked as frozen");
		h.assertTrue(level.getBlockState(solidPos).is(Blocks.STONE), "Ice cage must not replace solid blocks");
		h.assertTrue(level.getBlockState(waterPos).is(Blocks.FROSTED_ICE), "Adjacent water must freeze to frosted ice");
		h.assertTrue(level.getBlockState(z.blockPosition().offset(-1, 0, 0)).is(Blocks.ICE),
				"Air block beside target must become temporary ice");

		ThawHook.trigger(level, p, z.blockPosition(), 3.0);
		h.assertTrue(!FreezeManager.isFrozen(z), "ThawHook must thaw frozen target immediately");
		h.assertTrue(!z.isNoAi(), "ThawHook must restore mob AI");
		h.assertTrue(level.getBlockState(waterPos).is(Blocks.WATER), "ThawHook must restore frosted ice to water");
		h.assertTrue(level.getBlockState(z.blockPosition().offset(-1, 0, 0)).isAir(),
				"ThawHook must restore cage ice to air with no drops");
		FreezeManager.clear(level.getServer());
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void freezeWorksOnRaidersAndIgnoresBosses(GameTestHelper h) {
		var level = h.getLevel();
		ServerPlayer p = casterWith(h, FreezeSpell.ID, 1, 1.5, 1.5, 0f);
		LivingEntity ravager = spawnMob(h, EntityTypes.RAVAGER, 5.5, 5.5);
		LivingEntity boss = spawnMob(h, EntityTypes.ELDER_GUARDIAN, 10.5, 5.5);

		float bossHpBefore = boss.getHealth();
		h.assertTrue(FreezeManager.applyToTarget(level, p, ravager, 4.0, 80, true, new CastBudget(500)),
				"Freeze must work on Raiders (Ravager)");
		h.assertTrue(FreezeManager.isFrozen(ravager), "Ravager must be frozen");

		h.assertTrue(!FreezeManager.applyToTarget(level, p, boss, 4.0, 80, true, new CastBudget(500)),
				"Freeze must have zero effect on bosses");
		h.assertTrue(!FreezeManager.isFrozen(boss), "Boss must never be marked frozen");
		h.assertTrue(boss.getHealth() == bossHpBefore, "Boss must take zero damage from Freeze");
		FreezeManager.clear(level.getServer());
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void freezeRespectsMobGriefingOffAndLevelThreeNova(GameTestHelper h) {
		var level = h.getLevel();
		boolean prev = level.getGameRules().get(GameRules.MOB_GRIEFING);
		level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
		ServerPlayer p = casterWith(h, FreezeSpell.ID, 3, 1.5, 1.5, 0f);
		Zombie z1 = spawnMob(h, EntityTypes.ZOMBIE, 5.5, 5.5);
		Zombie z2 = spawnMob(h, EntityTypes.ZOMBIE, 9.5, 5.5); // ~4 blocks away, inside L3 nova r=6
		int pendingBefore = TempBlocks.pendingCount(level.getServer());
		Vec3 impact = z1.position().add(0, 0.5, 0);
		// Same tick-0 entity-visibility race as the documented zombie flake: a freshly spawned
		// mob may not yet be returned by getEntitiesOfClass. Wait until the nova's own area
		// query sees both zombies, then cast inside the same succeedWhen tick (observed green
		// on rerun of 52688436265 with identical code; this makes the pass deterministic).
		boolean[] castDone = { false };
		h.succeedWhen(() -> {
			if (!castDone[0]) {
				Vec3 c1 = z1.position().add(0, z1.getBbHeight() * 0.5, 0);
				Vec3 c2 = z2.position().add(0, z2.getBbHeight() * 0.5, 0);
				List<LivingEntity> inBox = level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(impact, 13, 13, 13));
				boolean bothVisible = inBox.contains(z1) && inBox.contains(z2)
						&& c1.distanceToSqr(impact) <= 36.25 && c2.distanceToSqr(impact) <= 36.25;
				if (!bothVisible) {
					throw new AssertionError("waiting for nova targets to be queryable");
				}
				castDone[0] = true;
				FreezeManager.castAt(level, p, impact, 3, z1, new CastBudget(500));
			}
			// Re-verified on every tick until they pass (or the test times out): a genuine
			// failure after the cast is reported, not masked by the castDone guard.
			h.assertTrue(FreezeManager.isFrozen(z1) && FreezeManager.isFrozen(z2),
					"Level III frost nova must freeze both targets inside r=6");
			h.assertTrue(TempBlocks.pendingCount(level.getServer()) == pendingBefore,
					"mobGriefing=false must prevent Freeze from placing ice or ground frost blocks");
			level.getGameRules().set(GameRules.MOB_GRIEFING, prev, level.getServer());
			FreezeManager.clear(level.getServer());
		});
		
	}

	@GameTest(structure = EMPTY)
	public void wormHoleTransportsMobsBlocksBossesAndClosesOnFreeze(GameTestHelper h) {
		var level = h.getLevel();
		WormHoleManager.clear(level.getServer());
		ServerPlayer p = casterWith(h, WormHoleSpell.ID, 3, 2.5, 2.5, 0f);
		Vec3 ent = h.absoluteVec(new Vec3(3.5, 2.0, 3.5));
		Vec3 exit = h.absoluteVec(new Vec3(18.5, 2.0, 3.5));

		h.assertTrue(WormHoleManager.openPair(level, p, ent, exit, 3), "Worm Hole pair should open");
		Zombie z = spawnMob(h, EntityTypes.ZOMBIE, 3.5, 3.5);
		LivingEntity boss = spawnMob(h, EntityTypes.ELDER_GUARDIAN, 3.5, 3.5);
		Vec3 bossStart = boss.position();
		// Keep the caster clear of the entrance so the mob/boss checks are not affected by his own teleport
		// (and so he does not enter the portal cooldown that the pass-through check below relies on).
		p.setPos(ent.x + 6.0, ent.y, ent.z + 6.0);

		WormHoleManager.tick(level.getServer());
		h.assertTrue(z.position().distanceTo(exit) < 3.0, "Non-boss mob must pass through Worm Hole");
		h.assertTrue(boss.position().distanceTo(bossStart) < 1.0, "Boss must NOT pass through Worm Hole");

		// Player passing through Level III portal receives Speed.
		p.setPos(ent.x, ent.y, ent.z);
		WormHoleManager.tick(level.getServer());
		h.assertTrue(p.position().distanceTo(exit) < 3.0,
				"Player must teleport through Worm Hole: pos=" + p.position() + " entrance=" + ent
						+ " exit=" + exit + " distance=" + p.position().distanceTo(exit));
		h.assertTrue(p.hasEffect(MobEffects.SPEED), "Level III Worm Hole must grant Speed to exiting player");

		// Freeze closes the portal and immediately starts the post-closure cooldown.
		int closed = WormHoleManager.freezeCloseNear(level, exit, 2.5);
		h.assertTrue(closed == 1, "Freeze near portal must close it");
		h.assertTrue(!WormHoleManager.hasActivePortal(p.getUUID()), "Portal must be removed after Freeze closure");
		h.assertTrue(CastService.remainingCooldownTicks(p, WormHoleSpell.ID) > 0,
				"Cooldown must start immediately when portal is closed by Freeze");
		WormHoleManager.clear(level.getServer());
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void wormHoleProjectileGatingAndForbiddenDungeonCheck(GameTestHelper h) {
		var level = h.getLevel();
		WormHoleManager.clear(level.getServer());
		ServerPlayer p = casterWith(h, WormHoleSpell.ID, 1, 2.5, 2.5, 0f);
		Vec3 ent = h.absoluteVec(new Vec3(3.5, 2.0, 3.5));
		Vec3 exit = h.absoluteVec(new Vec3(14.5, 2.0, 3.5));

		// Level I blocks projectiles.
		h.assertTrue(WormHoleManager.openPair(level, p, ent, exit, 1), "Level I portal should open");
		var arrow1 = h.spawn(EntityTypes.ARROW, new Vec3(3.5, 2.0, 3.5));
		WormHoleManager.tick(level.getServer());
		h.assertTrue(arrow1.position().distanceTo(ent) < 2.0,
				"Level I Worm Hole must not transport projectiles: pos=" + arrow1.position() + " entrance=" + ent
						+ " exit=" + exit + " distance=" + arrow1.position().distanceTo(ent)
						+ " allowsProjectiles=" + WormHoleMath.allowsProjectiles(1));
		WormHoleManager.clear(level.getServer());

		// Level II allows projectiles.
		h.assertTrue(WormHoleManager.openPair(level, p, ent, exit, 2), "Level II portal should open");
		var arrow2 = h.spawn(EntityTypes.ARROW, new Vec3(3.5, 2.0, 3.5));
		WormHoleManager.tick(level.getServer());
		h.assertTrue(arrow2.position().distanceTo(exit) < 3.0,
				"Level II Worm Hole must transport projectiles: pos=" + arrow2.position() + " exit=" + exit
						+ " distance=" + arrow2.position().distanceTo(exit));
		WormHoleManager.clear(level.getServer());

		// Forbidden inside flag dungeon bounds (returns CONDITION_FAILED, no mana spent).
		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		MageArenaWorldData data = MageArenaWorldData.get(level.getServer());
		DungeonState dummy = new DungeonState(
				99, level.dimension().identifier().toString(), origin, 32,
				false, false, false, false, false, false, 0, 0L, "", List.of(),
				new DungeonState.LayoutPositions(origin, origin, origin, origin, origin, origin));
		data.putDungeon(dummy);
		try {
			int manaBefore = PlayerMana.mana(p);
			CastResult res = CastService.tryCast(p, WormHoleSpell.ID, CastSource.VOICE);
			h.assertTrue(res == CastResult.CONDITION_FAILED, "Worm Hole cast inside dungeon must fail");
			h.assertTrue(PlayerMana.mana(p) == manaBefore, "Failed forbidden cast must not spend mana");
			h.assertTrue(!WormHoleManager.openPair(level, p, ent, exit, 1), "openPair must reject forbidden structure");
		} finally {
			data.removeDungeon(99, origin);
			WormHoleManager.clear(level.getServer());
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void stickyTonguePullsTargetsAndFrozenMobsBlocksBossesDisarmsAndGrapples(GameTestHelper h) {
		var level = h.getLevel();
		ServerPlayer p = casterWith(h, StickyTongueSpell.ID, 3, 2.5, 2.5, 0f);
		Zombie z = spawnMob(h, EntityTypes.ZOMBIE, 10.5, 2.5);
		z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		LivingEntity boss = spawnMob(h, EntityTypes.ELDER_GUARDIAN, 10.5, 6.5);

		// Boss must NOT be pulled.
		h.assertTrue(!StickyTongueSpell.pullLivingTarget(level, p, boss, 3),
				"Sticky Tongue must not pull bosses");

		// Frozen mob CAN be pulled and Level II+ disarms its held item.
		FreezeManager.applyToTarget(level, p, z, 0.0, 80, false, new CastBudget(100));
		h.assertTrue(StickyTongueSpell.pullLivingTarget(level, p, z, 2),
				"Sticky Tongue must pull frozen non-boss mob");
		h.assertTrue(z.getDeltaMovement().x < -0.1, "Pulled zombie must gain velocity toward caster");
		h.assertTrue(z.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(),
				"Level II+ Sticky Tongue must disarm mob main-hand item");

		// Level II+ pulls dropped ItemEntity along ray.
		ItemEntity drop = new ItemEntity(level, h.absoluteVec(new Vec3(8.5, 2.5, 2.5)).x,
				h.absoluteVec(new Vec3(8.5, 2.5, 2.5)).y,
				h.absoluteVec(new Vec3(8.5, 2.5, 2.5)).z,
				new ItemStack(Items.DIAMOND));
		level.addFreshEntity(drop);
		int pulled = StickyTongueSpell.pullItemsAlongRay(level, p,
				h.absoluteVec(new Vec3(2.5, 2.5, 2.5)),
				h.absoluteVec(new Vec3(14.5, 2.5, 2.5)),
				2.5, ConfigManager.get().spells.stickyTongue.pullSpeed,
				ConfigManager.get().spells.stickyTongue.pullLift);
		h.assertTrue(pulled >= 1, "Level II+ Sticky Tongue must pull dropped items in ray corridor");
		h.assertTrue(drop.getDeltaMovement().x < -0.1, "Pulled item must move toward caster");

		// Level III block grapple resets fall distance, swings caster toward anchor, and sustains a tether.
		StickyTongueSpell.clear();
		try {
			p.fallDistance = 12.0;
			StickyTongueSpell.grappleToPoint(level, p, h.absoluteVec(new Vec3(16.5, 6.0, 2.5)));
			h.assertTrue(p.fallDistance == 0.0, "Grapple must reset caster fall distance");
			h.assertTrue(p.getDeltaMovement().x > 0.1, "Grapple must accelerate caster toward anchor block");
			h.assertTrue(StickyTongueSpell.activeTetherCount() == 1,
					"Level III Sticky Tongue grapple must keep a sustained tether active");
			StickyTongueSpell.tick(level.getServer());
			StickyTongueSpell.tick(level.getServer());
			h.assertTrue(StickyTongueSpell.activeTetherCount() == 1,
					"Level III Sticky Tongue tether must persist beyond initial cast ticks");
			for (int i = 0; i < 30; i++) {
				StickyTongueSpell.tick(level.getServer());
			}
			h.assertTrue(StickyTongueSpell.activeTetherCount() == 0,
					"Level III Sticky Tongue tether must expire and clean up cleanly");
		} finally {
			StickyTongueSpell.clear();
		}
		FreezeManager.clear(level.getServer());
		h.succeed();
	}
}
