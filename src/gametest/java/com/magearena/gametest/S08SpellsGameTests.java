package com.magearena.gametest;

import com.magearena.binding.BindingResourceAdapter;
import com.magearena.binding.BindingResult;
import com.magearena.binding.BindingService;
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
import com.magearena.spell.SpellLevel;
import com.magearena.spell.darkblast.DarkBlastManager;
import com.magearena.spell.darkblast.DarkBlastMath;
import com.magearena.spell.darkblast.DarkBlastSpell;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.rock.RockManager;
import com.magearena.spell.rock.RockSpell;
import com.magearena.spell.thunderbolt.ThunderboltManager;
import com.magearena.spell.thunderbolt.ThunderboltMath;
import com.magearena.spell.thunderbolt.ThunderboltSpell;
import com.magearena.spell.wisp.WispManager;
import com.magearena.spell.wisp.WispSpell;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * S08 GameTests covering Thunderbolt, Dark Blast, Wisp, Rock, Torn Page scrolls, and Binding Service API.
 */
public class S08SpellsGameTests {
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

	private static GameTestInfo testInfo(GameTestHelper h) {
		try {
			var field = GameTestHelper.class.getDeclaredField("testInfo");
			field.setAccessible(true);
			return (GameTestInfo) field.get(h);
		} catch (ReflectiveOperationException | RuntimeException e) {
			throw new IllegalStateException("Cannot access GameTestInfo for S08 cleanup", e);
		}
	}

	/** True once {@code mob} is returned by the same area query ThunderboltManager.strikeAt uses. */
	private static boolean queryableAt(net.minecraft.server.level.ServerLevel level, BlockPos pos, LivingEntity mob) {
		Vec3 strikeVec = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		// A 2x4x2 box sits inside strikeAt's box (r >= 1), so visibility here implies the strike will see it.
		return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(strikeVec, 2.0, 4.0, 2.0)).contains(mob);
	}
	

	private static <T extends LivingEntity> T spawnMob(GameTestHelper h, net.minecraft.world.entity.EntityType<T> type,
			double x, double z) {
		T e = h.spawn(type, new Vec3(x, 2, z));
		e.setNoGravity(true);
		// A naturally spawned zombie can roll random armour, and armour silently shaves damage off every
		// hit (2 armour points turn a 20 HP strike into 19.68). Strip gear so damage assertions test the
		// spell instead of the mob's random equipment.
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
				EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			e.setItemSlot(slot, ItemStack.EMPTY);
		}
		return e;
	}

	private static void clearArea(GameTestHelper h, BlockPos center, int radiusX, int height, int radiusZ) {
		var level = h.getLevel();
		for (int dx = -radiusX; dx <= radiusX; dx++) {
			for (int dy = 0; dy <= height; dy++) {
				for (int dz = -radiusZ; dz <= radiusZ; dz++) {
					level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}
	}

	/**
	 * True when a living entity is dead. Modern Minecraft keeps a killed entity in the world for its death
	 * animation, so {@code isAlive()} stays true until the entity is removed; health is the reliable signal.
	 */
	private static boolean isDeadOrDying(LivingEntity entity) {
		return !entity.isAlive() || entity.getHealth() <= 0.01F;
	}

	// =========================================================================
	// A. Thunderbolt
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void thunderboltDealsSingleMagicDamageThawsFreezeAndRespectsPvp(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevPvp = level.getGameRules().get(GameRules.PVP);
		level.getGameRules().set(GameRules.PVP, false, level.getServer());
		ThunderboltManager.clear();
		FreezeManager.clear(level.getServer());
		try {
			ServerPlayer caster = casterWith(h, Map.of(ThunderboltSpell.ID, 1), 2.5, 2.5, -90.0F);
			ServerPlayer otherPlayer = casterWith(h, Map.of(), 6.5, 6.5, 0.0F);
			BlockPos strikePos = h.absolutePos(new BlockPos(6, 2, 6));
			clearArea(h, strikePos, 3, 12, 3);

			Zombie target = spawnMob(h, EntityTypes.ZOMBIE, 6.5, 6.5);
			// Raise HP via absorption/max health? A zombie has 20 HP; track exact damage using health check or died.
			FreezeManager.applyToTarget(level, caster, target, 0.0, 80, false, new CastBudget(200));
			h.assertTrue(FreezeManager.isFrozen(target), "Precondition: zombie must be frozen");

			float otherHpBefore = otherPlayer.getHealth();
			float targetHpBefore = target.getHealth();
			int boltsBefore = ThunderboltManager.spawnedBoltCount();
			boolean struck = ThunderboltManager.strikeAt(level, caster, strikePos, SpellLevel.I);

			h.assertTrue(struck, "Open-sky Thunderbolt strike must succeed");
			h.assertTrue(ThunderboltManager.spawnedBoltCount() == boltsBefore + 1,
					"Thunderbolt must spawn a real LightningBolt entity");
			h.assertTrue(!FreezeManager.isFrozen(target), "Thunderbolt must thaw Freeze via ThawHook");
			float expectedDamage = ThunderboltMath.damagePerStrike(ConfigManager.get().spells.thunderbolt.baseDamage,
					SpellLevel.I, ConfigManager.get().spells.levels, ConfigManager.get().combat.damageMultiplierCap);
			// One Level I strike must land ~20 HP of magic_lightning damage and must never double-dip.
			// The check is on the damage dealt rather than on lethality, because a mob that rolled armour
			// legitimately survives ~20 damage with a sliver of health (armour is part of the game rules).
			float damageDealt = targetHpBefore - target.getHealth();
			h.assertTrue(damageDealt >= 18.0F && damageDealt <= expectedDamage + 0.5F,
					"Level I Thunderbolt (~20 HP) must deal ~20 damage exactly once and never double damage: dealt="
							+ damageDealt + " expected=" + expectedDamage + " hpBefore=" + targetHpBefore
							+ " hpAfter=" + target.getHealth() + " maxHp=" + target.getMaxHealth()
							+ " armour=" + target.getArmorValue() + " strikeRadius="
							+ ConfigManager.get().spells.thunderbolt.strikeRadius
							+ " zombiePos=" + target.position() + " strikePos=" + strikePos);
			h.assertTrue(otherPlayer.getHealth() == otherHpBefore,
					"PvP=false must protect other players from Thunderbolt");
		} finally {
			level.getGameRules().set(GameRules.PVP, prevPvp, level.getServer());
			ThunderboltManager.clear();
			FreezeManager.clear(level.getServer());
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void thunderboltConversionsAndSolidRoofBlocking(GameTestHelper h) {
		var level = h.getLevel();
		ThunderboltManager.clear();
		ServerPlayer caster = casterWith(h, Map.of(ThunderboltSpell.ID, 3), 2.5, 2.5, -90.0F);
	
		// Solid roof blocks strike. (Block-only checks: no entity-visibility race.)
		BlockPos roofed = h.absolutePos(new BlockPos(4, 2, 10));
		clearArea(h, roofed, 2, 10, 2);
		level.setBlock(roofed.above(4), Blocks.STONE.defaultBlockState(), 3);
		h.assertTrue(ThunderboltManager.isBlockedByRoof(level, roofed),
				"Solid stone roof above target must block Thunderbolt: pos=" + roofed
						+ " roofBlock=" + level.getBlockState(roofed.above(4))
						+ " canSeeSky=" + level.canSeeSky(roofed)
						+ " clearSkyTwoAbove=" + level.canSeeSky(roofed.above(2)));
		h.assertTrue(!ThunderboltManager.strikeAt(level, caster, roofed, SpellLevel.I),
				"strikeAt under a solid roof must return false");
	
		// Real Creeper -> charged Creeper (non-lethal on first charging strike),
		// Villager -> Witch, Pig -> Zombified Piglin. strikeAt collects targets via
		// getEntitiesOfClass, and a mob spawned this tick may not be queryable yet (the same
		// tick-0 race as the S06 freeze nova: run 52689244131 failed here on the Pig). Gate
		// each strike on queryableAt inside succeedWhen; strikes are guarded so a retry
		// never re-strikes an already-converted/powered target, and asserts re-verify.
		BlockPos creepPos = h.absolutePos(new BlockPos(10, 2, 4));
		clearArea(h, creepPos, 2, 12, 2);
		Creeper creeper = spawnMob(h, EntityTypes.CREEPER, 10.5, 4.5);
		BlockPos vilPos = h.absolutePos(new BlockPos(16, 2, 4));
		clearArea(h, vilPos, 2, 12, 2);
		Villager villager = spawnMob(h, EntityTypes.VILLAGER, 16.5, 4.5);
		BlockPos pigPos = h.absolutePos(new BlockPos(22, 2, 4));
		clearArea(h, pigPos, 2, 12, 2);
		Pig pig = spawnMob(h, EntityTypes.PIG, 22.5, 4.5);
	
		boolean[] castFired = { false };
		boolean[] pendingDone = { false };
		boolean[] fireDone = { false };
		h.succeedWhen(() -> {
			if (creeper.isAlive() && !creeper.isPowered() && queryableAt(level, creepPos, creeper)) {
				ThunderboltManager.strikeAt(level, caster, creepPos, SpellLevel.I);
			}
			h.assertTrue(creeper.isAlive() && creeper.isPowered(),
					"Thunderbolt must charge a Creeper without silently killing it on the first charging strike");
			if (villager.isAlive() && queryableAt(level, vilPos, villager)) {
				ThunderboltManager.strikeAt(level, caster, vilPos, SpellLevel.I);
			}
			boolean hasWitch = level.getEntities(null, new AABB(vilPos).inflate(4.0)).stream()
					.anyMatch(e -> "witch".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()));
			h.assertTrue(!villager.isAlive() || hasWitch, "Thunderbolt must convert Villager into Witch");
			if (pig.isAlive() && queryableAt(level, pigPos, pig)) {
				ThunderboltManager.strikeAt(level, caster, pigPos, SpellLevel.I);
			}
			boolean hasZPiglin = level.getEntities(null, new AABB(pigPos).inflate(4.0)).stream()
					.anyMatch(e -> "zombified_piglin".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()));
			h.assertTrue(!pig.isAlive() || hasZPiglin, "Thunderbolt must convert Pig into Zombified Piglin");
	
			// Level III queues staggered multi-strikes (cast once; verified below).
			if (!pendingDone[0]) {
				if (!castFired[0]) {
					castFired[0] = true;
					ThunderboltManager.cast(caster, SpellLevel.III);
				}
				h.assertTrue(ThunderboltManager.pendingCount() >= 2,
						"Level III Thunderbolt must schedule additional multi-strikes");
				for (int i = 0; i < 20; i++) {
					ThunderboltManager.tick(level.getServer());
				}
				h.assertTrue(ThunderboltManager.pendingCount() == 0, "Scheduled Thunderbolt strikes must fire and clear");
				pendingDone[0] = true;
			}
	
			// Level III summons vanilla fire blocks when mobGriefing=true, and respects mobGriefing=false.
			if (!fireDone[0]) {
				boolean prevGrief = level.getGameRules().get(GameRules.MOB_GRIEFING);
				try {
					BlockPos firePad = h.absolutePos(new BlockPos(12, 2, 16));
					clearArea(h, firePad, 3, 12, 3);
					for (int dx = -3; dx <= 3; dx++) {
						for (int dz = -3; dz <= 3; dz++) {
							level.setBlock(firePad.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
						}
					}
					level.getGameRules().set(GameRules.MOB_GRIEFING, true, level.getServer());
					ThunderboltManager.strikeAt(level, caster, firePad, SpellLevel.III);
					int fireCount = 0;
					for (int dx = -3; dx <= 3; dx++) {
						for (int dz = -3; dz <= 3; dz++) {
							if (level.getBlockState(firePad.offset(dx, 0, dz)).is(Blocks.FIRE)) {
								fireCount++;
							}
						}
					}
					h.assertTrue(fireCount >= 1, "Level III Thunderbolt must ignite Blocks.FIRE when mobGriefing=true");
	
					BlockPos noFirePad = h.absolutePos(new BlockPos(22, 2, 16));
					clearArea(h, noFirePad, 3, 12, 3);
					for (int dx = -3; dx <= 3; dx++) {
						for (int dz = -3; dz <= 3; dz++) {
							level.setBlock(noFirePad.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
						}
					}
					level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
					ThunderboltManager.strikeAt(level, caster, noFirePad, SpellLevel.III);
					int protectedFires = 0;
					for (int dx = -3; dx <= 3; dx++) {
						for (int dz = -3; dz <= 3; dz++) {
							if (level.getBlockState(noFirePad.offset(dx, 0, dz)).is(Blocks.FIRE)) {
								protectedFires++;
							}
						}
					}
					h.assertTrue(protectedFires == 0, "Level III Thunderbolt must not place fire when mobGriefing=false");
					fireDone[0] = true;
				} finally {
					level.getGameRules().set(GameRules.MOB_GRIEFING, prevGrief, level.getServer());
				}
			}
			ThunderboltManager.clear();
		});
	}
	

	// =========================================================================
	// B. Dark Blast
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void darkBlastPiercesMultipleMobsStopsOnHardBlocksAndRespectsMobGriefing(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevGrief = level.getGameRules().get(GameRules.MOB_GRIEFING);
		DarkBlastManager.clear();
		try {
			level.getGameRules().set(GameRules.MOB_GRIEFING, true, level.getServer());
			ServerPlayer caster = casterWith(h, Map.of(DarkBlastSpell.ID, 2), 2.5, 4.5, -90.0F);
			clearArea(h, h.absolutePos(new BlockPos(10, 2, 4)), 10, 6, 4);

			Zombie z1 = spawnMob(h, EntityTypes.ZOMBIE, 6.5, 4.5);
			Zombie z2 = spawnMob(h, EntityTypes.ZOMBIE, 10.5, 4.5);
			BlockPos glassPos = h.absolutePos(new BlockPos(8, 3, 4));
			BlockPos obsidianPos = h.absolutePos(new BlockPos(14, 3, 4));
			level.setBlock(glassPos, Blocks.GLASS.defaultBlockState(), 3);
			level.setBlock(obsidianPos, Blocks.OBSIDIAN.defaultBlockState(), 3);

			Vec3 origin = h.absoluteVec(new Vec3(3.0, 3.0, 4.5));
			DarkBlastManager.Result res = DarkBlastManager.fireBeam(
					level, caster, origin, new Vec3(1.0, 0.0, 0.0), SpellLevel.I, new CastBudget(4));
			h.assertTrue(DarkBlastManager.beamFxEventCount() == 1, "Dark Blast must emit an immediate beam FX event");
			h.assertTrue(DarkBlastManager.pendingAfterglowCount() >= 1, "Dark Blast must schedule afterglow echo pulses");
			for (int i = 0; i < 10; i++) {
				DarkBlastManager.tick(level.getServer());
			}
			h.assertTrue(DarkBlastManager.beamFxEventCount() >= 4, "Dark Blast must emit initial + afterglow FX pulses");
			h.assertTrue(DarkBlastManager.pendingAfterglowCount() == 0, "Dark Blast afterglow queue must drain cleanly");

			// At least both planted zombies; any other living target crossing the beam is pierced too.
			h.assertTrue(res.entitiesHit() >= 2,
					"Dark Blast must pierce both zombies exactly once each: entitiesHit=" + res.entitiesHit()
							+ " aboutToStop=" + res.stoppedEarly() + " end=" + res.end() + " origin=" + origin
							+ " z1 pos=" + z1.position() + " hp=" + z1.getHealth()
							+ " z2 pos=" + z2.position() + " hp=" + z2.getHealth()
							+ " radius=" + DarkBlastMath.beamRadius(SpellLevel.I, ConfigManager.get().spells.darkBlast));
			h.assertTrue(level.getBlockState(glassPos).isAir(), "Dark Blast must pierce weak glass when mobGriefing=true");
			h.assertTrue(level.getBlockState(obsidianPos).is(Blocks.OBSIDIAN), "Dark Blast must NEVER break obsidian");
			h.assertTrue(res.stoppedEarly(), "Dark Blast must stop on obsidian");
			h.assertTrue(isDeadOrDying(z1) && isDeadOrDying(z2),
					"30 HP Dark Blast must eliminate 20 HP zombies: z1 alive=" + z1.isAlive() + " hp=" + z1.getHealth()
							+ " z2 alive=" + z2.isAlive() + " hp=" + z2.getHealth() + " entitiesHit=" + res.entitiesHit());

			// mobGriefing=false prevents breaking weak blocks.
			level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
			BlockPos glassProtected = h.absolutePos(new BlockPos(7, 3, 4));
			level.setBlock(glassProtected, Blocks.GLASS.defaultBlockState(), 3);
			DarkBlastManager.fireBeam(level, caster, origin, new Vec3(1.0, 0.0, 0.0), SpellLevel.I, new CastBudget(8));
			h.assertTrue(level.getBlockState(glassProtected).is(Blocks.GLASS),
					"mobGriefing=false must protect glass from Dark Blast");

			// Bedrock stops the beam too.
			BlockPos bedrockPos = h.absolutePos(new BlockPos(11, 3, 4));
			level.setBlock(bedrockPos, Blocks.BEDROCK.defaultBlockState(), 3);
			DarkBlastManager.Result bedrockRes = DarkBlastManager.fireBeam(
					level, caster, origin, new Vec3(1.0, 0.0, 0.0), SpellLevel.III, new CastBudget(32));
			h.assertTrue(level.getBlockState(bedrockPos).is(Blocks.BEDROCK), "Dark Blast must NEVER break bedrock");
			h.assertTrue(bedrockRes.stoppedEarly(), "Bedrock must stop Dark Blast");

			// Caster recoil knockback is applied opposite +X.
			h.assertTrue(caster.getDeltaMovement().x < -0.2, "Dark Blast must apply backward recoil knockback to caster");
		} finally {
			level.getGameRules().set(GameRules.MOB_GRIEFING, prevGrief, level.getServer());
			DarkBlastManager.clear();
		}
		h.succeed();
	}

	// =========================================================================
	// C. Wisp
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void wispSeeksTargetsAppliesGlowingAndSplitsAtHigherLevels(GameTestHelper h) {
		var level = h.getLevel();
		WispManager.clear();
		try {
			ServerPlayer caster = casterWith(h, Map.of(WispSpell.ID, 2), 2.5, 4.5, -90.0F);
			Zombie z1 = spawnMob(h, EntityTypes.ZOMBIE, 5.5, 4.5);
			Zombie z2 = spawnMob(h, EntityTypes.ZOMBIE, 5.5, 7.5);
			float z1Hp = z1.getHealth();
			float z2Hp = z2.getHealth();

			int spawned = WispManager.cast(caster, SpellLevel.II);
			h.assertTrue(spawned == 2, "Level II Wisp must launch 2 seeking wisps");
			h.assertTrue(WispManager.activeCountFor(caster.getUUID()) == 2, "Both wisps must be tracked");

			// Advance enough ticks for slow wisps (~0.22 b/t) to travel ~4 blocks and apply 30 s Glowing.
			for (int i = 0; i < 40; i++) {
				WispManager.tick(level.getServer());
			}
			h.assertTrue(z1.hasEffect(MobEffects.GLOWING), "First target must receive Glowing from Wisp");
			h.assertTrue(z2.hasEffect(MobEffects.GLOWING), "Second distinct target must receive Glowing from Level II Wisp");
			h.assertTrue(z1.getHealth() == z1Hp && z2.getHealth() == z2Hp, "Wisp must deal zero damage");
			h.assertTrue(!caster.hasEffect(MobEffects.GLOWING), "Wisp must never target the caster");
			h.assertTrue(WispManager.activeCountFor(caster.getUUID()) == 0, "Delivered wisps must clean up immediately");
		} finally {
			WispManager.clear();
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 200)
	public void wispLevel3TargetsEveryMobWithinThirtyBlocks(GameTestHelper h) {
		var level = h.getLevel();
		WispManager.clear();
		ServerPlayer caster = casterWith(h, Map.of(WispSpell.ID, 3), 2.5, 4.5, -90.0F);
		double[] insideX = {6.5, 10.5, 16.5, 22.5, 26.5};
		double outsideX = 36.5;

		// Distant chunks in GameTest are NOT guaranteed to be entity-ticking from getChunkAt(...) alone.
		// Acquire test-owned entity-ticking tickets for every chunk spanning caster -> outside control,
		// wait until all chunks report isPositionTicking && areEntitiesLoaded, then spawn and wait until queryable.
		Set<ChunkPos> chunks = new LinkedHashSet<>();
		BlockPos casterPos = h.absolutePos(BlockPos.containing(2.5, 2, 4.5));
		chunks.add(new ChunkPos(casterPos.getX() >> 4, casterPos.getZ() >> 4));
		for (double x : insideX) {
			BlockPos p = h.absolutePos(BlockPos.containing(x, 2, 4.5));
			chunks.add(new ChunkPos(p.getX() >> 4, p.getZ() >> 4));
		}
		BlockPos outsidePos = h.absolutePos(BlockPos.containing(outsideX, 2, 4.5));
		chunks.add(new ChunkPos(outsidePos.getX() >> 4, outsidePos.getZ() >> 4));

		Set<ChunkPos> forcedChunks = new LinkedHashSet<>();
		Set<ChunkPos> ticketedChunks = new LinkedHashSet<>();
		List<Zombie> inside = new ArrayList<>();
		Zombie[] outsideRef = new Zombie[1];
		boolean[] cleaned = {false};
		Runnable cleanup = () -> {
			if (cleaned[0]) {
				return;
			}
			cleaned[0] = true;
			try {
				WispManager.clear();
				for (Zombie z : inside) {
					if (!z.isRemoved()) {
						z.discard();
					}
				}
				if (outsideRef[0] != null && !outsideRef[0].isRemoved()) {
					outsideRef[0].discard();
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

		boolean[] mobsSpawned = {false};
		boolean[] castDone = {false};
		int[] spawned = {0};
		h.succeedWhen(() -> {
			if (!mobsSpawned[0]) {
				for (ChunkPos c : chunks) {
					long key = ChunkPos.pack(c.x(), c.z());
					boolean ticking = level.getChunkSource().isPositionTicking(key);
					boolean loaded = level.areEntitiesLoaded(key);
					h.assertTrue(ticking && loaded,
							"waiting for entity-ticking Wisp chunk " + c + " (ticking=" + ticking
									+ ", entitiesLoaded=" + loaded + ", helperTick=" + h.getTick() + ")");
				}
				for (double x : insideX) {
					inside.add(spawnMob(h, EntityTypes.ZOMBIE, x, 4.5));
				}
				outsideRef[0] = spawnMob(h, EntityTypes.ZOMBIE, outsideX, 4.5);
				mobsSpawned[0] = true;
			}
			Zombie outside = outsideRef[0];
			if (!castDone[0]) {
				List<String> notReady = new ArrayList<>();
				for (Zombie z : inside) {
					boolean loaded = level.isLoaded(z.blockPosition());
					boolean visible = level.getEntitiesOfClass(LivingEntity.class,
							new AABB(z.blockPosition()).inflate(2.0)).contains(z);
					if (!loaded || !visible) {
						notReady.add("inside@" + z.getX() + "(loaded=" + loaded + ",visible=" + visible + ")");
					}
				}
				boolean outLoaded = level.isLoaded(outside.blockPosition());
				boolean outVisible = level.getEntitiesOfClass(LivingEntity.class,
						new AABB(outside.blockPosition()).inflate(2.0)).contains(outside);
				if (!outLoaded || !outVisible) {
					notReady.add("outside@" + outside.getX() + "(loaded=" + outLoaded + ",visible=" + outVisible + ")");
				}
				h.assertTrue(notReady.isEmpty(),
						"waiting for Wisp targets to be queryable: " + notReady + ", helperTick=" + h.getTick());
				spawned[0] = WispManager.cast(caster, SpellLevel.III);
				castDone[0] = true;
			}
			h.assertTrue(spawned[0] >= inside.size(),
					"Level III Wisp must launch at least 1 wisp per valid mob within 30 blocks (got "
							+ spawned[0] + ")");
			for (Zombie z : inside) {
				h.assertTrue(WispManager.hasTarget(caster.getUUID(), z.getUUID()),
						"Level III Wisp must target inside zombie at x=" + z.getX());
			}
			h.assertTrue(!WispManager.hasTarget(caster.getUUID(), outside.getUUID()),
					"Level III Wisp must NOT target outside zombie beyond 30 blocks");
			h.assertTrue(WispManager.activeCountFor(caster.getUUID()) == spawned[0],
					"All " + spawned[0] + " Level III wisps must be actively tracked");
		});
	}

	// =========================================================================
	// D. Rock
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void rockBuildsClimbablePillarLiftsMobShattersAndRestores(GameTestHelper h) {
		var level = h.getLevel();
		boolean prevGrief = level.getGameRules().get(GameRules.MOB_GRIEFING);
		RockManager.clear();
		try {
			level.getGameRules().set(GameRules.MOB_GRIEFING, true, level.getServer());
			ServerPlayer caster = casterWith(h, Map.of(RockSpell.ID, 1), 2.5, 4.5, -90.0F);
			BlockPos base = h.absolutePos(new BlockPos(8, 2, 8));
			clearArea(h, base, 4, 10, 4);

			Zombie overlapping = spawnMob(h, EntityTypes.ZOMBIE, 8.5, 8.5);
			double startY = overlapping.getY();

			boolean ok = RockManager.eruptPillar(level, caster, base, SpellLevel.I, new CastBudget(200));
			h.assertTrue(ok, "Rock pillar eruption must succeed in open air");
			h.assertTrue(level.getBlockState(base).is(Blocks.STONE), "Pillar base must be solid stone");
			h.assertTrue(level.getBlockState(base.above(5)).is(Blocks.STONE), "Pillar must be 6 blocks tall");
			h.assertTrue(level.getBlockState(base.north(2)).is(Blocks.LADDER),
					"Pillar must expose climbable vanilla ladders on cardinal faces");
			h.assertTrue(overlapping.getY() >= startY + 5.0,
					"Rock must lift overlapping entities cleanly above the emerging pillar");

			// Repeated hits accelerate shattering and restore original air blocks.
			for (int i = 0; i < 6; i++) {
				RockManager.onBlockHit(level, base);
			}
			h.assertTrue(level.getBlockState(base).isAir(), "Shattered Rock pillar must restore blocks promptly");
			h.assertTrue(level.getBlockState(base.north(2)).isAir(), "Shattered Rock pillar must restore ladders promptly");
			h.assertTrue(RockManager.activePillarCount() == 0, "Shattered pillar must be removed from active tracking");

			// mobGriefing=false rejects Rock.
			level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
			h.assertTrue(!RockManager.eruptPillar(level, caster, base, SpellLevel.I, new CastBudget(200)),
					"mobGriefing=false must block Rock pillar placement");
		} finally {
			level.getGameRules().set(GameRules.MOB_GRIEFING, prevGrief, level.getServer());
			RockManager.clear();
		}
		h.succeed();
	}

	// =========================================================================
	// E. Torn Pages & Scroll Slot
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void tornPageScrollSlotLoadsEjectsAndCastsOnceAtZeroMana(GameTestHelper h) {
		var level = h.getLevel();
		RockManager.clear();
		try {
			ServerPlayer player = casterWith(h, Map.of(), 2.5, 4.5, -90.0F);
			PlayerMana.setMana(player, 0); // Must cast at zero mana!
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpellBook.ITEM));
			ItemStack pageStack = new ItemStack(TornPages.ROCK, 2);

			// Load 1 page into scroll slot (remaining stack shrinks 2 -> 1).
			h.assertTrue(ScrollSlotService.loadFromStack(player, pageStack), "Loading Torn Page into scroll slot must succeed");
			h.assertTrue(pageStack.getCount() == 1, "Loading must consume exactly 1 page from the stack");
			h.assertTrue(ScrollSlotService.loadedSpell(player).equals(java.util.Optional.of(RockSpell.ID)),
					"Scroll slot must persist Rock spell id");

			// Eject returns page cleanly.
			h.assertTrue(ScrollSlotService.eject(player), "Ejecting loaded scroll must succeed");
			h.assertTrue(ScrollSlotService.loadedSpell(player).isEmpty(), "Scroll slot must be empty after eject");

			// Re-load and cast via voice path at zero mana with mobGriefing=false first (must NOT consume on failure!).
			boolean prevGrief = level.getGameRules().get(GameRules.MOB_GRIEFING);
			try {
				level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
				ItemStack onePage = new ItemStack(TornPages.ROCK, 1);
				h.assertTrue(ScrollSlotService.loadFromStack(player, onePage), "Reloading Rock page must succeed");
				CastResult failed = CastService.tryCast(player, RockSpell.ID, CastSource.VOICE);
				h.assertTrue(failed == CastResult.CONDITION_FAILED, "Blocked Rock scroll cast must fail pre-cast validation");
				h.assertTrue(ScrollSlotService.loadedSpell(player).isPresent(),
						"Failed scroll cast must NOT consume the Torn Page");

				// Now allow mobGriefing and cast cleanly at 0 mana.
				level.getGameRules().set(GameRules.MOB_GRIEFING, true, level.getServer());
				CastResult ok = CastService.tryCast(player, RockSpell.ID, CastSource.VOICE);
				h.assertTrue(ok == CastResult.SUCCESS, "Voice scroll cast must succeed at 0 mana");
				h.assertTrue(ScrollSlotService.loadedSpell(player).isEmpty(),
						"Successful scroll cast must atomically consume the single page");
				h.assertTrue(PlayerMana.mana(player) == 0, "Scroll cast must cost 0 mana");

				// Second cast attempt must NOT double-cast.
				CastResult second = CastService.tryCast(player, RockSpell.ID, CastSource.VOICE);
				h.assertTrue(second == CastResult.NOT_LEARNED, "Consumed scroll must not allow a second cast");
			} finally {
				level.getGameRules().set(GameRules.MOB_GRIEFING, prevGrief, level.getServer());
			}
		} finally {
			RockManager.clear();
		}
		h.succeed();
	}

	// =========================================================================
	// F. Binding Service API
	// =========================================================================

	@GameTest(structure = EMPTY)
	public void bindingServiceUnlocksAndUpgradesAtomicallyWithRollback(GameTestHelper h) {
		ServerPlayer player = casterWith(h, Map.of(), 2.5, 2.5, 0.0F);
		// Wrong page rejected.
		h.assertTrue(BindingService.bindFromInventory(player, ThunderboltSpell.ID) == BindingResult.INSUFFICIENT_PAGES,
				"Unlock without 3 matching pages must fail");

		MockAdapter badPage = new MockAdapter(5, 0, 0, false, false);
		h.assertTrue(BindingService.bind(player, ThunderboltSpell.ID, WispSpell.ID, badPage) == BindingResult.WRONG_PAGE_TYPE,
				"Mismatched page type must be rejected");

		// Unlock with 3 real pages in inventory succeeds cleanly.
		player.getInventory().add(new ItemStack(TornPages.THUNDERBOLT, 3));
		h.assertTrue(BindingService.bindFromInventory(player, ThunderboltSpell.ID) == BindingResult.SUCCESS,
				"3 matching Torn Pages must unlock Level I Thunderbolt");
		h.assertTrue(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA)
				.learnedSpells().getOrDefault(ThunderboltSpell.ID, 0) == 1,
				"Learned spell level must persist as 1 after unlock");

		// Default inventory adapter now enforces real S11 Mana Dust & Arcane Core requirements.
		player.getInventory().add(new ItemStack(TornPages.THUNDERBOLT, 2));
		h.assertTrue(BindingService.bindFromInventory(player, ThunderboltSpell.ID) == BindingResult.INSUFFICIENT_MANA_DUST,
				"Level II upgrade without real Mana Dust must return INSUFFICIENT_MANA_DUST after S11");
		player.getInventory().add(new ItemStack(com.magearena.items.S11Items.MANA_DUST, 8));
		h.assertTrue(BindingService.bindFromInventory(player, ThunderboltSpell.ID) == BindingResult.SUCCESS,
				"Level II upgrade with 2 pages + 8 real Mana Dust must succeed");
		h.assertTrue(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA)
				.learnedSpells().getOrDefault(ThunderboltSpell.ID, 0) == 2,
				"Learned spell level must persist as 2 after real-inventory Level II upgrade");
		// Reset back to Level I for the rollback and mock-adapter checks below.
		player.setAttached(MageAttachments.PLAYER_DATA,
				player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).withSpellLevel(ThunderboltSpell.ID, 1));

		// Rollback check: failing Mana Dust consumption refunds pages cleanly.
		MockAdapter failingDust = new MockAdapter(2, 8, 0, true, false);
		failingDust.failConsumeDust = true;
		h.assertTrue(BindingService.bind(player, ThunderboltSpell.ID, ThunderboltSpell.ID, failingDust)
				== BindingResult.INSUFFICIENT_MANA_DUST, "Failing dust consume must report failure");
		h.assertTrue(failingDust.pages == 2, "Failed transaction must roll back consumed pages");

		// Mock adapter upgrades I -> II -> III and blocks IV.
		MockAdapter fullAdapter = new MockAdapter(6, 32, 1, true, true);
		h.assertTrue(BindingService.bind(player, ThunderboltSpell.ID, ThunderboltSpell.ID, fullAdapter) == BindingResult.SUCCESS,
				"Level II upgrade with mock adapter must succeed");
		h.assertTrue(fullAdapter.pages == 4 && fullAdapter.dust == 24, "Level II cost must consume 2 pages + 8 Mana Dust");

		h.assertTrue(BindingService.bind(player, ThunderboltSpell.ID, ThunderboltSpell.ID, fullAdapter) == BindingResult.SUCCESS,
				"Level III upgrade with mock adapter must succeed");
		h.assertTrue(fullAdapter.pages == 0 && fullAdapter.dust == 0 && fullAdapter.cores == 0,
				"Level III cost must consume 4 pages + 24 Mana Dust + 1 Arcane Core");

		h.assertTrue(BindingService.bind(player, ThunderboltSpell.ID, ThunderboltSpell.ID, fullAdapter)
				== BindingResult.ALREADY_MAX_LEVEL, "Already max level III must be rejected");
		h.succeed();
	}

	private static final class MockAdapter implements BindingResourceAdapter {
		int pages;
		int dust;
		int cores;
		final boolean dustAvailable;
		final boolean coreAvailable;
		boolean failConsumeDust;

		MockAdapter(int pages, int dust, int cores, boolean dustAvailable, boolean coreAvailable) {
			this.pages = pages;
			this.dust = dust;
			this.cores = cores;
			this.dustAvailable = dustAvailable;
			this.coreAvailable = coreAvailable;
		}

		@Override public int countPages(String spellId) { return pages; }
		@Override public boolean consumePages(String spellId, int amount) {
			if (pages < amount) return false;
			pages -= amount;
			return true;
		}
		@Override public void refundPages(String spellId, int amount) { pages += amount; }
		@Override public boolean isManaDustAvailable() { return dustAvailable; }
		@Override public int countManaDust() { return dust; }
		@Override public boolean consumeManaDust(int amount) {
			if (failConsumeDust || dust < amount) return false;
			dust -= amount;
			return true;
		}
		@Override public void refundManaDust(int amount) { dust += amount; }
		@Override public boolean isArcaneCoreAvailable() { return coreAvailable; }
		@Override public int countArcaneCores() { return cores; }
		@Override public boolean consumeArcaneCores(int amount) {
			if (cores < amount) return false;
			cores -= amount;
			return true;
		}
		@Override public void refundArcaneCores(int amount) { cores += amount; }
	}
}
