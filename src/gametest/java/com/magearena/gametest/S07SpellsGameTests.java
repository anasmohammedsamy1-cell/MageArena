package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.items.SpellBook;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.breath.DragonsBreathManager;
import com.magearena.spell.breath.DragonsBreathSpell;
import com.magearena.spell.pixie.PixieDustManager;
import com.magearena.spell.pixie.PixieDustMath;
import com.magearena.spell.pixie.PixieDustSpell;
import com.magearena.spell.polymorph.PolymorphManager;
import com.magearena.spell.polymorph.PolymorphSpell;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/**
 * S07 GameTests for Dragon's Breath, Pixie Dust, and Polymorph (spec 05 / 06).
 */
public class S07SpellsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@SuppressWarnings("removal")
	private static ServerPlayer casterWith(GameTestHelper h, Map<String, Integer> spells, double x, double z, float yaw) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, spells, 0, Map.of(), 0, List.of(), Map.of()));
		p.setPos(h.absoluteVec(new Vec3(x, 2, z)));
		p.setYRot(yaw);
		p.setXRot(0);
		PlayerMana.setMana(p, 200);
		return p;
	}

	private static <T extends LivingEntity> T spawnMob(GameTestHelper h, net.minecraft.world.entity.EntityType<T> type,
			double x, double z) {
		T e = h.spawn(type, new Vec3(x, 2, z));
		e.setNoGravity(true);
		return e;
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s07_dragons_breath_distributes_damage_respects_pvp_and_leaves_pool", maxTicks = 120)
	public void dragonsBreathDistributesDamageRespectsPvpAndLeavesPool(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevPvp = level.getGameRules().get(GameRules.PVP);
		level.getGameRules().set(GameRules.PVP, false, level.getServer());
		DragonsBreathManager.clear();

		// yaw -90 faces +X.
		ServerPlayer caster = casterWith(h, Map.of(DragonsBreathSpell.ID, 3), 2.5, 2.5, -90.0F);
		Zombie target = spawnMob(h, EntityTypes.ZOMBIE, 6.5, 2.5);
		LivingEntity boss = spawnMob(h, EntityTypes.ELDER_GUARDIAN, 7.5, 2.5);
		ServerPlayer otherPlayer = casterWith(h, Map.of(), 6.5, 2.5, 0.0F);

		float targetHpBefore = target.getHealth();
		float bossHpBefore = boss.getHealth();
		float otherHpBefore = otherPlayer.getHealth();

		// Guard against the documented tick-0 entity-visibility race (same pattern as S06SpellsGameTests):
		// freshly spawned mobs may not yet be returned by getEntitiesOfClass on tick 0.
		boolean[] castDone = { false };
		boolean[] poolTicked = { false };
		Zombie[] poolVictimRef = { null };
		float[] poolHpBefore = { 0.0F };

		AABB streamBox = AABB.ofSize(h.absoluteVec(new Vec3(5.5, 2.5, 2.5)), 16.0, 8.0, 12.0);
		AABB poolBox = AABB.ofSize(h.absoluteVec(new Vec3(8.5, 2.5, 2.5)), 10.0, 6.0, 10.0);

		h.succeedWhen(() -> {
			if (!castDone[0]) {
				List<LivingEntity> inStream = level.getEntitiesOfClass(LivingEntity.class, streamBox);
				if (!inStream.contains(target) || !inStream.contains(boss) || !inStream.contains(otherPlayer)) {
					throw new AssertionError("waiting for breath stream targets to be queryable");
				}
				castDone[0] = true;
				DragonsBreathManager.startBreath(caster, SpellLevel.III);
				h.assertTrue(DragonsBreathManager.activeStreamCount() == 1, "Active breath stream must be tracked");
				h.assertTrue(target.getHealth() < targetHpBefore, "Opening pulse must damage zombie inside cone");
				h.assertTrue(targetHpBefore - target.getHealth() < 8.0F,
						"Dragon's Breath must distribute damage over pulses instead of applying full damage at once");
				h.assertTrue(boss.getHealth() < bossHpBefore, "Bosses take normal damage from Dragon's Breath");
				h.assertTrue(otherPlayer.getHealth() == otherHpBefore, "PvP=false must protect players from Dragon's Breath");

				// Advance past Level III 4 s (80 ticks) duration to create the active lingering damage pool.
				for (int i = 0; i < 82; i++) {
					DragonsBreathManager.tick(level.getServer());
				}
				h.assertTrue(DragonsBreathManager.activeStreamCount() == 0, "Stream must end after duration");
				h.assertTrue(DragonsBreathManager.activeCloudCount() == 1, "Lingering cloud must spawn at end of stream");
				h.assertTrue(DragonsBreathManager.coneFxEventCount() >= 30,
						"Level III 4s breath stream must emit continuous BREATH_CONE FX events every 2 ticks");

				// Spawn a fresh zombie inside the lingering pool and wait until it is queryable.
				Zombie victim = spawnMob(h, EntityTypes.ZOMBIE, 8.5, 2.5);
				h.assertTrue(DragonsBreathManager.firstCloudContains(victim.getX(), victim.getY(), victim.getZ()),
						"Pool victim must lie inside active Level III lingering cloud volume ("
								+ DragonsBreathManager.firstCloudDebugInfo() + " victim=" + victim.position() + ")");
				poolVictimRef[0] = victim;
				poolHpBefore[0] = victim.getHealth();
			}

			Zombie poolVictim = poolVictimRef[0];
			if (!poolTicked[0]) {
				List<LivingEntity> inPool = level.getEntitiesOfClass(LivingEntity.class, poolBox);
				if (!inPool.contains(poolVictim)) {
					throw new AssertionError("waiting for lingering pool victim to be queryable");
				}
				poolTicked[0] = true;
				for (int i = 0; i < 20; i++) {
					DragonsBreathManager.tick(level.getServer());
				}
			}

			h.assertTrue(poolVictim.getHealth() < poolHpBefore[0],
					"Level III lingering pool must damage mobs inside it (hp " + poolVictim.getHealth()
							+ "/" + poolHpBefore[0] + " pos=" + poolVictim.position()
							+ " clouds=" + DragonsBreathManager.activeCloudCount()
							+ " cloud=" + DragonsBreathManager.firstCloudDebugInfo() + ")");
			level.getGameRules().set(GameRules.PVP, prevPvp, level.getServer());
			DragonsBreathManager.clear();
		});
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s07_dragons_breath_level3_pool_damages_over_multiple_ticks", maxTicks = 140)
	public void dragonsBreathLevel3PoolDamagesOverMultipleTicks(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevPvp = level.getGameRules().get(GameRules.PVP);
		level.getGameRules().set(GameRules.PVP, false, level.getServer());
		DragonsBreathManager.clear();

		ServerPlayer caster = casterWith(h, Map.of(DragonsBreathSpell.ID, 3), 2.5, 2.5, -90.0F);
		ServerPlayer protectedPlayer = casterWith(h, Map.of(), 8.5, 2.5, 0.0F);
		float protectedHp = protectedPlayer.getHealth();

		// Start Level III stream and advance directly to spawn its lingering damage pool.
		DragonsBreathManager.startBreath(caster, SpellLevel.III);
		for (int i = 0; i < 80; i++) {
			DragonsBreathManager.tick(level.getServer());
		}
		h.assertTrue(DragonsBreathManager.activeCloudCount() == 1, "Lingering Level III cloud must be active");

		// Spawn a fresh victim after the stream ends so no residual hurt immunity carries over from the cone.
		Zombie poolVictim = spawnMob(h, EntityTypes.ZOMBIE, 8.5, 2.5);
		h.assertTrue(DragonsBreathManager.firstCloudContains(poolVictim.getX(), poolVictim.getY(), poolVictim.getZ()),
				"Multi-tick pool victim must lie inside active cloud (" + DragonsBreathManager.firstCloudDebugInfo()
						+ " victim=" + poolVictim.position() + ")");
		h.assertTrue(DragonsBreathManager.firstCloudContains(protectedPlayer.getX(), protectedPlayer.getY(), protectedPlayer.getZ()),
				"Protected player must lie inside active cloud (" + DragonsBreathManager.firstCloudDebugInfo()
						+ " player=" + protectedPlayer.position() + ")");
		float initialHp = poolVictim.getHealth();
		float[] firstHitHp = { Float.NaN };
		AABB poolBox = AABB.ofSize(h.absoluteVec(new Vec3(8.5, 2.5, 2.5)), 10.0, 6.0, 10.0);

		h.succeedWhen(() -> {
			List<LivingEntity> inPool = level.getEntitiesOfClass(LivingEntity.class, poolBox);
			if (!inPool.contains(poolVictim)) {
				throw new AssertionError("waiting for multi-tick pool victim to be queryable");
			}
			float hp = poolVictim.getHealth();
			if (Float.isNaN(firstHitHp[0])) {
				if (hp < initialHp) {
					firstHitHp[0] = hp;
				}
				throw new AssertionError("waiting for first lingering-pool damage tick (hp=" + hp
						+ "/" + initialHp + " victim=" + poolVictim.position()
						+ " clouds=" + DragonsBreathManager.activeCloudCount()
						+ " cloud=" + DragonsBreathManager.firstCloudDebugInfo() + ")");
			}
			h.assertTrue(protectedPlayer.getHealth() == protectedHp,
					"PvP=false must continue protecting players inside the Level III pool");
			h.assertTrue(hp < firstHitHp[0],
					"Level III lingering pool must deal repeated damage over multiple ticks (first="
							+ firstHitHp[0] + " current=" + hp
							+ " clouds=" + DragonsBreathManager.activeCloudCount()
							+ " cloud=" + DragonsBreathManager.firstCloudDebugInfo() + ")");
			level.getGameRules().set(GameRules.PVP, prevPvp, level.getServer());
			DragonsBreathManager.clear();
		});
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s07_pixie_dust_buffs_blinds_heals_allies_and_restores_hover_gravity")
	public void pixieDustBuffsBlindsHealsAlliesAndRestoresHoverGravity(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevPvp = level.getGameRules().get(GameRules.PVP);
		level.getGameRules().set(GameRules.PVP, false, level.getServer());
		PixieDustManager.clear(level.getServer());
		try {
			ServerPlayer caster = casterWith(h, Map.of(PixieDustSpell.ID, 1), 3.5, 3.5, 0.0F);
			Zombie hostile = spawnMob(h, EntityTypes.ZOMBIE, 5.5, 3.5);

			PixieDustManager.cast(caster, SpellLevel.I);
			h.assertTrue(caster.hasEffect(MobEffects.SPEED), "Pixie Dust I must grant Speed");
			h.assertTrue(caster.hasEffect(MobEffects.SLOW_FALLING), "Pixie Dust I must grant Slow Falling");
			h.assertTrue(hostile.hasEffect(MobEffects.BLINDNESS), "Pixie Dust must blind nearby hostile mobs");
			h.assertTrue(!PixieDustManager.isHovering(caster.getUUID()), "Level I must not grant hover");

			// Level II+: healing trail heals nearby allied player (when PvP is off).
			ServerPlayer ally = casterWith(h, Map.of(), 4.0, 3.5, 0.0F);
			ally.setHealth(10.0F);
			PixieDustManager.cast(caster, SpellLevel.II);
			h.assertTrue(PixieDustManager.activeTrailCount() >= 1, "Level II must activate healing trail");
			int interval = Math.max(1, ConfigManager.get().spells.pixieDust.trailIntervalTicks);
			for (int i = 0; i < interval + 2; i++) {
				PixieDustManager.tick(level.getServer());
			}
			h.assertTrue(ally.getHealth() > 10.0F, "Level II healing trail must heal nearby ally");

			// Level III: 10 s (200 tick) dual-mode mobility (0.5x airborne directional flight, 3.0x grounded speed).
			var moveAttr = caster.getAttribute(Attributes.MOVEMENT_SPEED);
			double baseSpeed = moveAttr != null ? moveAttr.getBaseValue() : 0.1;
			double expectedFlight = PixieDustMath.flightSpeedBlocksPerTick(
					baseSpeed, ConfigManager.get().spells.pixieDust.flightSpeedMultiplier);
			int mobilityTicks = PixieDustMath.mobilityDurationTicks(ConfigManager.get().spells.pixieDust);
			h.assertTrue(mobilityTicks == 200, "Default Level III mobility duration must be 200 ticks (10 s)");

			// Start airborne: disables gravity, sets normalized 3D flight velocity along pitch.
			caster.setNoGravity(false);
			caster.setOnGround(false);
			caster.setXRot(-90.0F); // looking straight up
			PixieDustManager.cast(caster, SpellLevel.III);
			h.assertTrue(PixieDustManager.isMobilityActive(caster.getUUID()), "Mobility state must be active");
			h.assertTrue(PixieDustManager.isFlying(caster.getUUID()), "Airborne caster must be in flight mode");
			h.assertTrue(caster.isNoGravity(), "Level III flight must disable gravity while airborne");
			h.assertTrue(caster.getDeltaMovement().y > expectedFlight * 0.9,
					"Looking up while airborne must fly upward at ~0.5x vanilla baseline");
			h.assertTrue(moveAttr == null || moveAttr.getModifier(PixieDustManager.GROUND_SPEED_MODIFIER_ID) == null,
					"Grounded speed modifier must NOT be active while airborne");

			// Change pitch down: flight velocity must immediately follow downward look vector.
			caster.setXRot(90.0F);
			PixieDustManager.tick(level.getServer());
			h.assertTrue(caster.getDeltaMovement().y < -expectedFlight * 0.9,
					"Looking down while airborne must immediately fly downward");

			// Land on ground: seamlessly switches to normal gravity + exact 3.0x speed (Speed I accounted for).
			caster.setOnGround(true);
			PixieDustManager.tick(level.getServer());
			h.assertTrue(!PixieDustManager.isFlying(caster.getUUID()), "Grounded caster must switch out of flight mode");
			h.assertTrue(!caster.isNoGravity(), "Gravity must be restored while grounded");
			h.assertTrue(moveAttr != null && Math.abs(moveAttr.getValue() - (baseSpeed * 3.0)) < 1e-3,
					"Grounded movement speed must equal 3.0x vanilla baseline (Speed I must not stack on top)");

			// Walk off ledge / jump again: seamlessly re-enters flight and removes ground modifier.
			caster.setOnGround(false);
			caster.setXRot(0.0F);
			caster.setYRot(-90.0F); // +X
			PixieDustManager.tick(level.getServer());
			h.assertTrue(PixieDustManager.isFlying(caster.getUUID()), "Leaving ground must resume flight mode");
			h.assertTrue(caster.isNoGravity(), "Gravity must disable again when resuming flight");
			h.assertTrue(caster.getDeltaMovement().x > expectedFlight * 0.9,
					"Horizontal flight must follow look direction at ~0.5x vanilla baseline");
			h.assertTrue(moveAttr == null || moveAttr.getModifier(PixieDustManager.GROUND_SPEED_MODIFIER_ID) == null,
					"Grounded speed modifier must be removed when re-entering flight");

			// Recast mid-flight must NOT capture true as the original gravity flag, and refreshes to 200 ticks.
			PixieDustManager.cast(caster, SpellLevel.III);
			h.assertTrue(PixieDustManager.remainingMobilityTicks(caster.getUUID()) == mobilityTicks,
					"Recasting must refresh mobility duration to full 200 ticks");
			for (int i = 0; i < mobilityTicks - 1; i++) {
				PixieDustManager.tick(level.getServer());
			}
			h.assertTrue(PixieDustManager.isMobilityActive(caster.getUUID()),
					"Mobility must still be active on tick 199");
			PixieDustManager.tick(level.getServer());
			h.assertTrue(!PixieDustManager.isMobilityActive(caster.getUUID()),
					"Mobility must expire cleanly after exactly 200 ticks");
			h.assertTrue(!caster.isNoGravity(), "Gravity must be restored after expiry (even after recast)");
			h.assertTrue(moveAttr == null || moveAttr.getModifier(PixieDustManager.GROUND_SPEED_MODIFIER_ID) == null,
					"Speed modifier must be removed after expiry");

			// Explicit cleanup (logout / respawn / dim change / server stop) must restore both gravity and speed.
			caster.setOnGround(true);
			PixieDustManager.cast(caster, SpellLevel.III);
			h.assertTrue(moveAttr != null && moveAttr.getModifier(PixieDustManager.GROUND_SPEED_MODIFIER_ID) != null,
					"Ground speed modifier active before cleanup");
			PixieDustManager.endForPlayer(caster, true);
			h.assertTrue(!caster.isNoGravity(), "endForPlayer must restore gravity immediately");
			h.assertTrue(moveAttr == null || moveAttr.getModifier(PixieDustManager.GROUND_SPEED_MODIFIER_ID) == null,
					"endForPlayer must remove ground speed modifier immediately");
		} finally {
			level.getGameRules().set(GameRules.PVP, prevPvp, level.getServer());
			PixieDustManager.clear(level.getServer());
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s07_polymorph_transforms_friends_and_mobs_ignores_bosses_and_keeps_book_usable")
	public void polymorphTransformsFriendsAndMobsIgnoresBossesAndKeepsBookUsable(GameTestHelper h) {
		var level = h.getLevel();
		PolymorphManager.clear(level.getServer());
		try {
			ServerPlayer caster = casterWith(h, Map.of(PolymorphSpell.ID, 1), 4.5, 4.5, 0.0F);
			ServerPlayer friend = casterWith(h, Map.of(PixieDustSpell.ID, 1), 6.0, 4.5, 0.0F);
			Zombie zombie = spawnMob(h, EntityTypes.ZOMBIE, 6.5, 5.0);
			LivingEntity boss = spawnMob(h, EntityTypes.ELDER_GUARDIAN, 6.5, 4.0);
			AABB friendBoxBefore = friend.getBoundingBox();

			PolymorphManager.cast(caster, SpellLevel.I);
			h.assertTrue(!PolymorphManager.isPolymorphed(caster), "Caster is excluded from self-polymorph");
			h.assertTrue(PolymorphManager.isPolymorphed(friend), "Friends inside radius must be polymorphed");
			h.assertTrue(PolymorphManager.isPolymorphed(zombie), "Eligible mobs inside radius must be polymorphed");
			h.assertTrue(!PolymorphManager.isPolymorphed(boss), "Bosses must remain immune to Polymorph");
			h.assertTrue(Math.abs(friend.getBoundingBox().getYsize() - friendBoxBefore.getYsize()) < 1e-4,
					"Polymorph must preserve the original player hitbox");

			// Transformed player must still be able to re-select/hold the Spell Book and cast spells.
			friend.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpellBook.ITEM));
			CastResult castWhileSheep = CastService.tryCast(friend, PixieDustSpell.ID, CastSource.VOICE);
			h.assertTrue(castWhileSheep == CastResult.SUCCESS,
					"Polymorphed player must still be able to cast spells with the Spell Book");

			// Level I damage break is immediate.
			PolymorphManager.onDamaged(zombie, 1.0F, level.getServer());
			h.assertTrue(!PolymorphManager.isPolymorphed(zombie), "Level I Polymorph must break immediately on damage");

			// Entity removed mid-effect cleans up cleanly.
			zombie.discard();
			PolymorphManager.applyPolymorph(level, friend, SpellLevel.III, 240);
			PolymorphManager.onDamaged(friend, 2.0F, level.getServer());
			h.assertTrue(PolymorphManager.isPolymorphed(friend),
					"Level III Polymorph must delay damage break by 1 s (20 ticks)");
			h.assertTrue(PolymorphManager.isBreakPending(friend.getUUID()), "Level III break must be marked pending");
			for (int i = 0; i < 22; i++) {
				PolymorphManager.tick(level.getServer());
			}
			h.assertTrue(!PolymorphManager.isPolymorphed(friend),
					"Level III Polymorph must end once the 1 s break delay elapses");

			// clear(server) removes all active entries cleanly.
			PolymorphManager.applyPolymorph(level, friend, SpellLevel.II, 200);
			PolymorphManager.clear(level.getServer());
			h.assertTrue(PolymorphManager.activeCount() == 0, "clear(server) must remove all active polymorphs");
		} finally {
			PolymorphManager.clear(level.getServer());
		}
		h.succeed();
	}
}
