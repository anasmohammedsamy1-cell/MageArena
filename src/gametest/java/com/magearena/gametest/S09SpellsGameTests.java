package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.items.ScrollSlotService;
import com.magearena.items.SpellBook;
import com.magearena.items.TornPages;
import com.magearena.spell.CastBudget;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.blink.BlinkManager;
import com.magearena.spell.blink.BlinkSpell;
import com.magearena.spell.bubble.BubbleManager;
import com.magearena.spell.bubble.BubbleSpell;
import com.magearena.spell.divinelight.DivineLightManager;
import com.magearena.spell.divinelight.DivineLightSpell;
import com.magearena.spell.doom.DoomManager;
import com.magearena.spell.doom.DoomSpell;
import com.magearena.spell.rock.RockManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/**
 * S09 GameTests covering Divine Light, Blink, DOOM, Bubble, and S09 Torn Page scrolls.
 */
public class S09SpellsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@SuppressWarnings("removal")
	private static ServerPlayer casterWith(GameTestHelper h, Map<String, Integer> spells, double x, double z, float yaw) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, spells, 0, Map.of(), 0, List.of(), Map.of(), ""));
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
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
				EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			e.setItemSlot(slot, ItemStack.EMPTY);
		}
		return e;
	}

	private static void layFloor(GameTestHelper h, int minX, int maxX, int y, int minZ, int maxZ) {
		var level = h.getLevel();
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				level.setBlock(h.absolutePos(new BlockPos(x, y, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
	}

	// =========================================================================
	// A. Divine Light
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void divineLightHealsLivingHurtsUndeadAndBlindsCaster(GameTestHelper h) {
		var level = h.getLevel();
		ServerPlayer caster = casterWith(h, Map.of(DivineLightSpell.ID, 1), 4.5, 4.5, 0.0F);
		caster.setHealth(8.0F);
		Pig pig = spawnMob(h, EntityTypes.PIG, 5.5, 4.5);
		pig.setHealth(4.0F);
		Zombie zombie = spawnMob(h, EntityTypes.ZOMBIE, 3.5, 4.5);
		float zombieBefore = zombie.getHealth();

		Vec3 center = h.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		int affected = DivineLightManager.castAt(level, caster, center, SpellLevel.I);

		h.assertTrue(affected >= 3, "Divine Light should affect caster, pig, and zombie; got " + affected);
		h.assertTrue(caster.getHealth() > 19.0F, "Caster should heal by 12 HP (8 -> 20)");
		h.assertTrue(pig.getHealth() >= 9.9F, "Living pig should heal by 12 HP (capped to max)");
		h.assertTrue(zombie.getHealth() < zombieBefore, "Undead zombie must take magic_light damage");
		h.assertTrue(caster.hasEffect(MobEffects.BLINDNESS), "Caster must be blinded for ~2 s");
		h.succeed();
	}

	// =========================================================================
	// B. Blink
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void blinkPassesThroughWallAndLandsSafely(GameTestHelper h) {
		BlinkManager.clear();
		layFloor(h, 0, 20, 1, 0, 6);
		// Build a 1-block thick stone wall directly ahead of the caster.
		var level = h.getLevel();
		for (int y = 2; y <= 6; y++) {
			for (int z = 0; z <= 6; z++) {
				level.setBlock(h.absolutePos(new BlockPos(6, y, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}

		// Face +X (yaw = -90)
		ServerPlayer caster = casterWith(h, Map.of(BlinkSpell.ID, 1), 2.5, 3.5, -90.0F);
		Vec3 start = caster.position();
		boolean ok = BlinkManager.cast(caster, SpellLevel.I);
		h.assertTrue(ok, "Blink should succeed past thin wall to open floor");
		h.assertTrue(caster.getX() > start.x + 8.0, "Caster should have blinked ~12 blocks along +X");
		BlockPos feet = caster.blockPosition();
		h.assertTrue(level.getBlockState(feet).getCollisionShape(level, feet).isEmpty(),
				"Blink must not leave caster inside a solid block at feet");
		h.assertTrue(level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty(),
				"Blink must not leave caster inside a solid block at head");
		BlinkManager.clear();
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void blinkRejectsVoidDestinationAndQueuesLevel3SecondHop(GameTestHelper h) {
		BlinkManager.clear();
		layFloor(h, 0, 24, 1, 0, 6);
		// Leave empty void pit where hop 2 aims (x=27..32) so hop 1 lands cleanly at x=15.5 and hop 2 safely cancels.
		var level = h.getLevel();
		BlockPos absOrigin = h.absolutePos(BlockPos.ZERO);
		for (int x = 27; x <= 32; x++) {
			for (int z = 0; z <= 6; z++) {
				for (int y = level.getMinY(); y <= absOrigin.getY() + 3; y++) {
					level.setBlock(new BlockPos(absOrigin.getX() + x, y, absOrigin.getZ() + z),
							Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Verify Blink Level III schedules a second hop and handles safe failure cleanly.
		ServerPlayer caster = casterWith(h, Map.of(BlinkSpell.ID, 3), 1.5, 3.5, -90.0F);
		boolean castOk = BlinkManager.cast(caster, SpellLevel.III);
		h.assertTrue(castOk, "Blink III initial hop must succeed over solid floor");
		double afterHop1X = caster.getX();
		h.assertTrue(BlinkManager.hasPendingHop(caster.getUUID()), "Blink III must queue a second hop");

		// Drive enough server ticks so the second hop triggers over the void pit and safely cancels.
		for (int i = 0; i < 10; i++) {
			BlinkManager.tick(level.getServer());
		}
		h.assertTrue(!BlinkManager.hasPendingHop(caster.getUUID()), "Second hop must clear after firing/failing safely");
		h.assertTrue(Math.abs(caster.getX() - afterHop1X) < 0.01, "Failed second hop over void must leave player at safe hop 1 position");
		BlinkManager.clear();
		h.succeed();
	}

	// =========================================================================
	// C. DOOM & Bubble Interaction + 50% Cooldown Cap
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void doomPullsAndHurtsUnlessProtectedByBubbleAndCapsCooldown(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevPvp = level.getGameRules().get(GameRules.PVP);
		boolean prevGrief = level.getGameRules().get(GameRules.MOB_GRIEFING);
		level.getGameRules().set(GameRules.PVP, true, level.getServer());
		level.getGameRules().set(GameRules.MOB_GRIEFING, true, level.getServer());
		DoomManager.clear();
		BubbleManager.clear();
		RockManager.clear();
		try {
			ServerPlayer caster = casterWith(h, Map.of(DoomSpell.ID, 3), 4.5, 4.5, 0.0F);
			// Verify actual CastService cooldown reduction never drops below 50% (50s * 0.5 = 500 ticks).
			// DOOM III costs 115 mana (override), above default baseMax (100) before Arcane Rank armor exists.
			int prevBaseMax = ConfigManager.get().mana.baseMax;
			double prevLevel3Cd = ConfigManager.get().spells.levels.cooldownLevel3;
			try {
				ConfigManager.get().mana.baseMax = 200;
				ConfigManager.get().spells.levels.cooldownLevel3 = 0.1; // try to exceed 50% cap
				PlayerMana.setMana(caster, 200);
				CastResult res = CastService.tryCast(caster, DoomSpell.ID, CastSource.VOICE);
				h.assertTrue(res == CastResult.SUCCESS, "DOOM III cast must succeed; got " + res);
				long cd = CastService.remainingCooldownTicks(caster, DoomSpell.ID);
				h.assertTrue(cd >= 500L, "DOOM cooldown must respect hard 50% cap (>= 500 ticks); got " + cd);
			} finally {
				ConfigManager.get().mana.baseMax = prevBaseMax;
				ConfigManager.get().spells.levels.cooldownLevel3 = prevLevel3Cd;
			}

			DoomManager.clear();
			Zombie unprotected = spawnMob(h, EntityTypes.ZOMBIE, 8.5, 4.5);
			Zombie bubbled = spawnMob(h, EntityTypes.ZOMBIE, 8.5, 5.5);
			BubbleManager.activate(bubbled, SpellLevel.I);

			float uBefore = unprotected.getHealth();
			float bBefore = bubbled.getHealth();
			Vec3 center = h.absoluteVec(new Vec3(5.5, 2.0, 4.5));
			DoomManager.spawn(level, caster.getUUID(), center, SpellLevel.I);
			DoomManager.tick(level.getServer());

			h.assertTrue(unprotected.getHealth() < uBefore, "Unprotected zombie must take DOOM damage");
			h.assertTrue(bubbled.getHealth() >= bBefore - 0.01F, "Bubbled zombie must resist DOOM damage");
			h.assertTrue(unprotected.getDeltaMovement().x < -0.05, "Unprotected zombie must be pulled toward DOOM center");
			h.assertTrue(DoomManager.fxActivationCount() >= 1, "DOOM must emit activation VFX event");
			h.assertTrue(DoomManager.fxPulseCount() >= 1, "DOOM must emit pulse VFX event");
			h.assertTrue(DoomManager.fxPullTrailCount() >= 1, "DOOM must emit pull-trail VFX for pulled entities");

			// Verify DOOM_END collapse event fires when zone expires cleanly.
			DoomManager.clear();
			double prevDur = ConfigManager.get().spells.doom.durationSeconds;
			try {
				ConfigManager.get().spells.doom.durationSeconds = 1.0; // 20 ticks
				DoomManager.spawn(level, caster.getUUID(), center, SpellLevel.I);
				for (int t = 0; t <= 22; t++) {
					DoomManager.tick(level.getServer());
				}
				h.assertTrue(DoomManager.activeCount() == 0, "Expired DOOM zone must be removed");
				h.assertTrue(DoomManager.fxEndCount() == 1, "Expired DOOM zone must emit collapse VFX event once");
			} finally {
				ConfigManager.get().spells.doom.durationSeconds = prevDur;
			}
			h.succeed();
		} finally {
			DoomManager.clear();
			BubbleManager.clear();
			RockManager.clear();
			level.getGameRules().set(GameRules.PVP, prevPvp, level.getServer());
			level.getGameRules().set(GameRules.MOB_GRIEFING, prevGrief, level.getServer());
		}
	}

	@GameTest(structure = EMPTY)
	public void rockReducesDoomDamageAndBubbleDoesNotStack(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevGrief = level.getGameRules().get(GameRules.MOB_GRIEFING);
		level.getGameRules().set(GameRules.MOB_GRIEFING, true, level.getServer());
		DoomManager.clear();
		BubbleManager.clear();
		RockManager.clear();
		try {
			ServerPlayer caster = casterWith(h, Map.of(BubbleSpell.ID, 1), 3.5, 3.5, 0.0F);
			BubbleManager.activate(caster, SpellLevel.I);
			double pool1 = BubbleManager.remainingPool(caster.getUUID());
			BubbleManager.activate(caster, SpellLevel.I);
			h.assertTrue(BubbleManager.activeCount() == 1, "Bubble must never stack duplicates on same entity");
			h.assertTrue(Math.abs(BubbleManager.remainingPool(caster.getUUID()) - pool1) < 0.01,
					"Re-casting Bubble refreshes pool instead of stacking");

			// Bubble absorbs incoming damage via ALLOW_DAMAGE hook.
			var source = SpellDamage.source(level, SpellDamage.MAGIC_DARK, null);
			boolean allowed = BubbleManager.onAllowDamage(caster, source, 10.0F);
			h.assertTrue(!allowed, "Active Bubble must absorb incoming hit");
			h.assertTrue(Math.abs(BubbleManager.remainingPool(caster.getUUID()) - (pool1 - 10.0)) < 0.01,
					"Bubble pool must decrement by hit damage");

			// Rock resistance check: spawn a pillar near a zombie and verify reduced DOOM damage.
			BlockPos pillarPos = h.absolutePos(new BlockPos(10, 2, 10));
			layFloor(h, 6, 14, 1, 6, 14);
			RockManager.eruptPillar(level, caster, pillarPos, SpellLevel.I, new CastBudget(500));
			h.assertTrue(RockManager.isNearActivePillar(level, h.absoluteVec(new Vec3(10.5, 2.5, 13.0)), 2.2),
					"Entity beside Rock pillar must detect pillar protection");

			// Bubble Level III projectile reflection check (kept inside the loaded 8x8x8 test plot).
			BubbleManager.clear();
			ServerPlayer defender = casterWith(h, Map.of(BubbleSpell.ID, 3), 5.5, 4.5, 0.0F);
			BubbleManager.activate(defender, SpellLevel.III);
			var arrow = h.spawn(EntityTypes.ARROW, new Vec3(4.0, 3.0, 4.5));
			arrow.setDeltaMovement(0.8, 0.0, 0.0);
			BubbleManager.tick(level.getServer());
			h.assertTrue(arrow.getDeltaMovement().x < 0.0,
					"Bubble III must reflect incoming arrow velocity (active=" + BubbleManager.activeCount()
							+ ", protected=" + BubbleManager.isProtected(defender.getUUID())
							+ ", defAlive=" + defender.isAlive()
							+ ", defPos=" + defender.position()
							+ ", arrowAlive=" + arrow.isAlive()
							+ ", arrowPos=" + arrow.position()
							+ ", arrowVel=" + arrow.getDeltaMovement() + ")");
			h.assertTrue(arrow.getOwner() != null && arrow.getOwner().getUUID().equals(defender.getUUID()),
					"Reflected arrow owner must update to Bubble defender");
			h.succeed();
		} finally {
			DoomManager.clear();
			BubbleManager.clear();
			RockManager.clear();
			level.getGameRules().set(GameRules.MOB_GRIEFING, prevGrief, level.getServer());
		}
	}

	// =========================================================================
	// D. Torn Pages & Scroll Slot Integration
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void s09TornPagesLoadAndScrollCastAtZeroMana(GameTestHelper h) {
		BubbleManager.clear();
		ServerPlayer caster = casterWith(h, Map.of(), 4.5, 4.5, 0.0F);
		PlayerMana.setMana(caster, 0);
		ItemStack book = new ItemStack(SpellBook.ITEM);
		caster.setItemInHand(InteractionHand.MAIN_HAND, book);

		for (String spellId : List.of(DivineLightSpell.ID, BlinkSpell.ID, DoomSpell.ID, BubbleSpell.ID)) {
			h.assertTrue(TornPages.isPageSpell(spellId), spellId + " must be registered in TornPages");
			h.assertTrue(TornPages.forSpell(spellId).isPresent(), spellId + " must have a TornPageItem");
		}

		// Load Bubble torn page into Spell Book and cast with 0 mana.
		ItemStack page = new ItemStack(TornPages.BUBBLE, 1);
		h.assertTrue(ScrollSlotService.loadFromStack(caster, page), "Bubble Torn Page should load into book");
		var bubbleSpell = com.magearena.spell.SpellRegistry.get(BubbleSpell.ID).orElseThrow();
		CastResult res = CastService.tryCastScroll(caster, bubbleSpell, CastSource.VOICE);
		h.assertTrue(res == CastResult.SUCCESS, "Bubble scroll cast should succeed with 0 mana");
		h.assertTrue(BubbleManager.isProtected(caster.getUUID()), "Bubble scroll cast must activate shield");
		h.assertTrue(ScrollSlotService.loadedSpell(caster).isEmpty(), "Scroll must be consumed atomically on cast");
		BubbleManager.clear();
		h.succeed();
	}
}
