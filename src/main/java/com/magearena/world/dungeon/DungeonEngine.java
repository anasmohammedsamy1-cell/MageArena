package com.magearena.world.dungeon;

import com.magearena.MageArena;
import com.magearena.block.DungeonChestBlock;
import com.magearena.block.FlagAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.mixin.DisplayInvoker;
import com.magearena.mixin.ItemDisplayInvoker;
import com.magearena.mobs.AncientTreantEntity;
import com.magearena.mobs.S15Mobs;
import com.magearena.mobs.S17Bosses;
import com.magearena.mobs.ShadowWizardEntity;
import com.magearena.mobs.SkeletonArmyEntity;
import com.magearena.mobs.ThornTreantEntity;
import com.magearena.npc.ArchmagusAnnouncer;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagProgress;
import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative Dungeon Engine (S05 vertical slice, spec 11.2):
 * <ul>
 *   <li>Runs once per second (20 ticks) over persisted dungeon records — zero world scans.</li>
 *   <li>Handles entrance gating, Seal Spawner waves, action-bar seal counters ({@code Seals X/Y}),</li>
 *   <li>placeholder vanilla boss spawn/death, Flag Altar rising banner animation,</li>
 *   <li>Goblin Archmagus announcement hook, chest unlock, 20-minute empty reset rule, and cleared persistence.</li>
 * </ul>
 */
public final class DungeonEngine {
	private static final class RiseVisual {
		final Identifier dimId;
		final BlockPos altarPos;
		final Display.ItemDisplay display;
		int elapsedTicks;
		final int totalTicks;

		RiseVisual(Identifier dimId, BlockPos altarPos, Display.ItemDisplay display, int totalTicks) {
			this.dimId = dimId;
			this.altarPos = altarPos;
			this.display = display;
			this.totalTicks = totalTicks;
		}
	}

	private static final Map<Integer, RiseVisual> ACTIVE_RISES = new HashMap<>();
	private static final Map<UUID, Long> GATE_WARN_COOLDOWN = new HashMap<>();
	private static final Map<Integer, List<String>> ACTIVE_NEST_MOBS = new HashMap<>();
	private static final Map<String, Long> NEST_COOLDOWNS = new HashMap<>();
	private static final Map<Integer, Long> AMBIENT_COOLDOWNS = new HashMap<>();

	private DungeonEngine() {
	}

	/** Ticks smooth rising display animations (call every server tick when active). */
	public static void tickVisuals(MinecraftServer server) {
		if (ACTIVE_RISES.isEmpty()) {
			return;
		}
		var it = ACTIVE_RISES.entrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			RiseVisual rv = entry.getValue();
			rv.elapsedTicks++;
			double t = Math.min(1.0, (double) rv.elapsedTicks / Math.max(1, rv.totalTicks));
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, rv.dimId));
			if (level == null || rv.display == null || rv.display.isRemoved()) {
				it.remove();
				continue;
			}
			double y = rv.altarPos.getY() + 1.1 + t * 2.2;
			rv.display.setPos(rv.altarPos.getX() + 0.5, y, rv.altarPos.getZ() + 0.5);
			DisplayInvoker inv = (DisplayInvoker) (Object) rv.display;
			inv.magearena$setTransformationInterpolationDelay(0);
			float s = (float) (1.35 + 0.65 * t);
			inv.magearena$setTransformation(new Transformation(
					new Vector3f(0.0F, 0.0F, 0.0F),
					new Quaternionf().rotationY((float) (rv.elapsedTicks * 0.10F)),
					new Vector3f(s, s, s),
					new Quaternionf()));

			int stage = DungeonRules.riseStageForTicks(rv.elapsedTicks, rv.totalTicks);
			if (level.isLoaded(rv.altarPos)) {
				BlockState bs = level.getBlockState(rv.altarPos);
				if (bs.is(MageBlocks.FLAG_ALTAR) && bs.getValue(FlagAltarBlock.RISE_STAGE) != stage) {
					level.setBlock(rv.altarPos, bs.setValue(FlagAltarBlock.ACTIVE, true)
							.setValue(FlagAltarBlock.RISE_STAGE, stage), Block.UPDATE_ALL);
				}
			}
			if (rv.elapsedTicks >= rv.totalTicks) {
				int flagIdx = entry.getKey();
				it.remove();
				completePendingRiseIfNeeded(server, flagIdx);
			}
		}
	}

	private static void completePendingRiseIfNeeded(MinecraftServer server, int flagIndex) {
		MageArenaWorldData data = MageArenaWorldData.get(server);
		for (DungeonState state : data.dungeons()) {
			if (state.flagIndex() != flagIndex || !state.unlockPending() || state.cleared()) {
				continue;
			}
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, parseId(state.dimensionId())));
			if (level == null) {
				continue;
			}
			List<ServerPlayer> inside = playersInside(level, state);
			DungeonState done = completeFlagRise(server, level, data, state, inside);
			data.putDungeon(done);
		}
	}

	/** Clears transient display entities cleanly on server shutdown. */
	public static void clearTransientVisuals() {
		for (RiseVisual rv : ACTIVE_RISES.values()) {
			if (rv.display != null && !rv.display.isRemoved()) {
				rv.display.discard();
			}
		}
		ACTIVE_RISES.clear();
		GATE_WARN_COOLDOWN.clear();
		ACTIVE_NEST_MOBS.clear();
		NEST_COOLDOWNS.clear();
		AMBIENT_COOLDOWNS.clear();
	}

	/** Main dungeon engine tick — call every 20 ticks (1 s) from {@code MageArena.onServerTick}. */
	public static void tick(MinecraftServer server) {
		MageArenaWorldData worldData = MageArenaWorldData.get(server);
		List<DungeonState> snapshot = worldData.dungeons();
		if (snapshot.isEmpty()) {
			return;
		}
		int resetMinutes = ConfigManager.get().world.dungeonResetMinutes;
		for (DungeonState state : snapshot) {
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, parseId(state.dimensionId())));
			if (level == null) {
				continue;
			}
			DungeonState updated = tickOne(server, level, worldData, state, resetMinutes);
			if (!updated.equals(state)) {
				worldData.putDungeon(updated);
			}
		}
	}

	private static DungeonState tickOne(MinecraftServer server, ServerLevel level,
			MageArenaWorldData worldData, DungeonState state, int resetMinutes) {
		if (state.flagIndex() < 1 || state.flagIndex() > FlagDefinition.ALL.size()) {
			return state;
		}
		long now = level.getGameTime();
		List<ServerPlayer> inside = playersInside(level, state);
		boolean anyInside = !inside.isEmpty();

		if (anyInside) {
			state = state.withLastPlayerSeen(now);
		}

		// 1. Cleared dungeon: boss never respawns; ensure exit open & chest/altar remain unlocked.
		if (state.cleared()) {
			if (level.isLoaded(state.positions().altarPos())) {
				ensureBlockVisualsCleared(level, state);
			}
			return state;
		}

		// 1b. S17 flag-rise completion gating: finish unlock if rise animation ended or server restarted mid-rise.
		if (state.unlockPending()) {
			if (!ACTIVE_RISES.containsKey(state.flagIndex())) {
				return completeFlagRise(server, level, worldData, state, inside);
			}
			if (anyInside) {
				Component rising = Component.translatable("mage_arena.dungeon.oak.flag_rising");
				ClientboundSetActionBarTextPacket packet = new ClientboundSetActionBarTextPacket(rising);
				for (ServerPlayer p : inside) {
					p.connection.send(packet);
				}
			}
			return state;
		}

		// 2. Spec 11.2 empty reset rule (20 minutes default without completion).
		boolean hasProgress = DungeonRules.hasUnfinishedProgress(state);
		if (DungeonRules.shouldResetEmpty(false, hasProgress, anyInside, now, state.lastPlayerSeenGameTime(), resetMinutes)) {
			MageArena.LOGGER.info("Resetting empty non-cleared dungeon for flag {} after {} min",
					state.flagIndex(), resetMinutes);
			cleanupDungeonEntities(level, state);
			state = state.resetIncomplete(now);
			if (level.isLoaded(state.positions().gateCenter())) {
				setGateBars(level, state.positions().gateCenter(), state.gateOpen());
				setGateBars(level, state.positions().exitGateCenter(), false);
				resetAltarAndChestBlocks(level, state);
			}
			return state;
		}

		if (!level.isLoaded(state.origin())) {
			return state;
		}

		// 3. Entrance gate check (flag N requires flag N-1 progress; flag 1 always open).
		if (!state.gateOpen()) {
			boolean anyAllowed = false;
			for (ServerPlayer p : inside) {
				if (FlagProgress.canEnter(p, state.flagIndex())) {
					anyAllowed = true;
					break;
				}
			}
			if (anyAllowed) {
				state = state.withGateOpen(true).withActive(true, now);
				setGateBars(level, state.positions().gateCenter(), true);
				level.playSound(null, state.positions().gateCenter(), unwrap(SoundEvents.BEACON_ACTIVATE), SoundSource.BLOCKS, 0.7F, 1.3F);
				for (ServerPlayer p : inside) {
					p.sendSystemMessage(Component.translatable("mage_arena.dungeon.gate_open",
							Component.translatable(FlagDefinition.byIndex(state.flagIndex()).nameKey())));
				}
			} else if (anyInside) {
				warnLockedPlayers(inside, state.flagIndex(), now);
				return state;
			} else {
				return state;
			}
		}

		// 3b. Hollow Titan Oak ambient forest audio & particles (respects reduceMotion).
		if (anyInside && state.isHollowTitanOak()) {
			tickHollowOakAmbience(level, state, inside, now);
			tickNestSpawners(level, state, inside, now);
		}

		// 4. Advance seal chambers & waves while players are inside (or waves already spawned).
		if (anyInside || state.active()) {
			state = advanceChambers(level, state, anyInside);
		}

		// 5. Once all seals clear, spawn dungeon boss once (Ancient Treant for Hollow Titan Oak).
		if (DungeonRules.isSealCountComplete(state.clearedSealCount(), state.totalSealCount())) {
			if (!state.bossSpawned()) {
				String bossUuid = state.isHollowTitanOak()
						? spawnAncientTreantBoss(level, state)
						: spawnPlaceholderBoss(level, state);
				state = state.withBossSpawned(bossUuid);
				for (ServerPlayer p : inside) {
					p.sendSystemMessage(Component.translatable(state.isHollowTitanOak()
							? "mage_arena.dungeon.oak.boss_awakened"
							: "mage_arena.dungeon.boss_spawned"));
				}
			} else if (!state.bossDefeated()) {
				Entity boss = findEntity(level, state.activeBossUuid());
				if (boss == null || !boss.isAlive()) {
					state = onBossDefeated(server, level, worldData, state, inside);
				}
			}
		}

		// 6. Send seal counter on the action bar to every player inside.
		if (anyInside && !state.cleared() && !state.unlockPending()) {
			Component bar = Component.translatable("mage_arena.dungeon.seals",
					state.clearedSealCount(), state.totalSealCount());
			ClientboundSetActionBarTextPacket packet = new ClientboundSetActionBarTextPacket(bar);
			for (ServerPlayer p : inside) {
				p.connection.send(packet);
			}
		}
		return state;
	}

	private static DungeonState advanceChambers(ServerLevel level, DungeonState state, boolean anyInside) {
		for (DungeonState.ChamberState ch : state.chambers()) {
			if (ch.cleared()) {
				continue;
			}
			// Only start wave 1 when a player is present inside the dungeon.
			if (ch.currentWave() == 0) {
				if (!anyInside) {
					return state;
				}
				List<String> spawned = state.isHollowTitanOak()
						? spawnHollowOakWave(level, ch, 1)
						: spawnChamberWave(level, ch, 1);
				return state.withChamber(ch.withWave(1, spawned));
			}

			// Prune dead/missing tracked mobs.
			List<String> alive = new ArrayList<>();
			for (String id : ch.aliveMobUuids()) {
				Entity e = findEntity(level, id);
				if (e != null && e.isAlive()) {
					alive.add(id);
				}
			}
			if (alive.isEmpty()) {
				if (ch.currentWave() < ch.totalWaves()) {
					int nextWave = ch.currentWave() + 1;
					List<String> spawned = state.isHollowTitanOak()
							? spawnHollowOakWave(level, ch, nextWave)
							: spawnChamberWave(level, ch, nextWave);
					return state.withChamber(ch.withWave(nextWave, spawned));
				} else {
					level.playSound(null, ch.center(), unwrap(SoundEvents.EXPERIENCE_ORB_PICKUP), SoundSource.BLOCKS, 1.0F, 1.1F);
					return state.withChamber(ch.withCleared());
				}
			}
			if (alive.size() != ch.aliveMobUuids().size()) {
				return state.withChamber(ch.withWave(ch.currentWave(), alive));
			}
			// Work on one active chamber at a time so pacing feels deliberate.
			return state;
		}
		return state;
	}

	private static List<String> spawnChamberWave(ServerLevel level, DungeonState.ChamberState ch, int wave) {
		int count = 1 + wave; // 2 mobs on wave 1, 3 mobs on wave 2
		List<String> ids = new ArrayList<>(count);
		boolean useSkeletons = (ch.index() % 2 == 0);
		for (int i = 0; i < count; i++) {
			double ox = (i - (count - 1) / 2.0) * 1.8;
			BlockPos p = ch.center();
			if (useSkeletons) {
				Skeleton sk = new Skeleton(EntityTypes.SKELETON, level);
				sk.setPos(p.getX() + 0.5 + ox, p.getY(), p.getZ() + 0.5);
				sk.setPersistenceRequired();
				sk.addTag("mage_arena_dungeon_mob");
				level.addFreshEntity(sk);
				ids.add(sk.getUUID().toString());
			} else {
				Zombie z = new Zombie(EntityTypes.ZOMBIE, level);
				z.setPos(p.getX() + 0.5 + ox, p.getY(), p.getZ() + 0.5);
				z.setPersistenceRequired();
				z.addTag("mage_arena_dungeon_mob");
				level.addFreshEntity(z);
				ids.add(z.getUUID().toString());
			}
		}
		return ids;
	}

	private static String spawnPlaceholderBoss(ServerLevel level, DungeonState state) {
		BlockPos p = state.positions().bossSpawnPos();
		Zombie boss = new Zombie(EntityTypes.ZOMBIE, level);
		boss.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		double hpMult = Math.max(0.25, ConfigManager.get().world.bossDefaultHpMultiplier);
		double maxHp = Math.round(80.0 * hpMult);
		var attr = boss.getAttribute(Attributes.MAX_HEALTH);
		if (attr != null) {
			attr.setBaseValue(maxHp);
		}
		boss.setHealth((float) maxHp);
		boss.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		boss.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		boss.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		boss.setCustomName(Component.translatable("mage_arena.boss.placeholder"));
		boss.setCustomNameVisible(true);
		boss.setPersistenceRequired();
		boss.addTag("mage_arena_boss");
		level.addFreshEntity(boss);
		return boss.getUUID().toString();
	}

	private static String spawnAncientTreantBoss(ServerLevel level, DungeonState state) {
		BlockPos p = state.positions().bossSpawnPos();
		AncientTreantEntity boss = new AncientTreantEntity(S17Bosses.ANCIENT_TREANT, level);
		boss.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		boss.applyConfiguredStats();
		boss.setPersistenceRequired();
		boss.addTag("mage_arena_boss");
		boss.addTag("mage_arena_dungeon_mob");
		level.addFreshEntity(boss);
		level.playSound(null, p, unwrap(SoundEvents.BEACON_ACTIVATE), SoundSource.HOSTILE, 1.4F, 0.55F);
		return boss.getUUID().toString();
	}

	private static List<String> spawnHollowOakWave(ServerLevel level, DungeonState.ChamberState ch, int wave) {
		String[] types = switch (ch.index()) {
			case 1 -> wave == 1
					? new String[]{"thorn_treant", "skeleton"}
					: new String[]{"thorn_treant", "thorn_treant", "skeleton_army"};
			case 2 -> wave == 1
					? new String[]{"thorn_treant", "skeleton_army"}
					: new String[]{"shadow_wizard", "thorn_treant", "skeleton"};
			case 3 -> wave == 1
					? new String[]{"shadow_wizard", "skeleton", "skeleton"}
					: new String[]{"thorn_treant", "thorn_treant", "shadow_wizard"};
			case 4 -> wave == 1
					? new String[]{"thorn_treant", "shadow_wizard", "skeleton_army"}
					: new String[]{"shadow_wizard", "shadow_wizard", "thorn_treant"};
			default -> wave == 1
					? new String[]{"thorn_treant", "thorn_treant", "shadow_wizard"}
					: new String[]{"shadow_wizard", "skeleton_army", "thorn_treant", "thorn_treant"};
		};
		List<String> ids = new ArrayList<>(types.length);
		BlockPos c = ch.center();
		for (int i = 0; i < types.length; i++) {
			double angle = (Math.PI * 2.0 * i) / Math.max(1, types.length);
			double sx = c.getX() + 0.5 + Math.cos(angle) * 3.0;
			double sz = c.getZ() + 0.5 + Math.sin(angle) * 3.0;
			Mob mob = switch (types[i]) {
				case "thorn_treant" -> new ThornTreantEntity(S15Mobs.THORN_TREANT, level);
				case "shadow_wizard" -> new ShadowWizardEntity(S15Mobs.SHADOW_WIZARD, level);
				case "skeleton_army" -> new SkeletonArmyEntity(S15Mobs.SKELETON_ARMY, level);
				default -> new Skeleton(EntityTypes.SKELETON, level);
			};
			mob.setPos(sx, c.getY(), sz);
			mob.setPersistenceRequired();
			mob.addTag("mage_arena_dungeon_mob");
			level.addFreshEntity(mob);
			ids.add(mob.getUUID().toString());
		}
		return ids;
	}

	private static void tickNestSpawners(ServerLevel level, DungeonState state, List<ServerPlayer> inside, long now) {
		if (state.nestSpawners().isEmpty()) {
			return;
		}
		var cfg = ConfigManager.get().world.hollowTitanOak;
		int maxActive = Math.max(1, cfg.nestMaxActiveMobs);
		int cooldown = Math.max(40, cfg.nestSpawnCooldownTicks);
		double rangeSq = cfg.nestTriggerRange * cfg.nestTriggerRange;

		List<String> tracked = ACTIVE_NEST_MOBS.computeIfAbsent(state.flagIndex(), k -> new ArrayList<>());
		tracked.removeIf(uuid -> {
			Entity e = findEntity(level, uuid);
			return e == null || !e.isAlive();
		});
		if (tracked.size() >= maxActive) {
			return;
		}
		for (int i = 0; i < state.nestSpawners().size(); i++) {
			if (tracked.size() >= maxActive) {
				break;
			}
			BlockPos anchor = state.nestSpawners().get(i);
			if (!level.isLoaded(anchor)) {
				continue;
			}
			boolean near = false;
			for (ServerPlayer p : inside) {
				if (p.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) <= rangeSq) {
					near = true;
					break;
				}
			}
			if (!near) {
				continue;
			}
			String key = state.flagIndex() + ":" + i;
			long nextAllowed = NEST_COOLDOWNS.getOrDefault(key, 0L);
			if (now < nextAllowed) {
				continue;
			}
			String mobId = (i % 2 == 0) ? "spider" : "cave_spider";
			var typeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.fromNamespaceAndPath("minecraft", mobId));
			if (typeOpt.isEmpty()) {
				continue;
			}
			Entity created = typeOpt.get().create(level, EntitySpawnReason.STRUCTURE);
			if (created instanceof Mob mob) {
				mob.setPos(anchor.getX() + 0.5, anchor.getY() + 0.2, anchor.getZ() + 0.5);
				mob.setPersistenceRequired();
				mob.addTag("mage_arena_dungeon_mob");
				mob.addTag("mage_arena_nest_mob");
				level.addFreshEntity(mob);
				tracked.add(mob.getUUID().toString());
				NEST_COOLDOWNS.put(key, now + cooldown);
				level.playSound(null, anchor, unwrap(SoundEvents.SPIDER_AMBIENT), SoundSource.HOSTILE, 0.8F, 0.9F);
				for (ServerPlayer p : inside) {
					if (p.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) <= rangeSq) {
						p.sendSystemMessage(Component.translatable("mage_arena.dungeon.oak.nest_warning"));
					}
				}
			}
		}
	}

	private static void tickHollowOakAmbience(ServerLevel level, DungeonState state, List<ServerPlayer> inside, long now) {
		var cfg = ConfigManager.get().world.hollowTitanOak;
		long interval = Math.max(40, cfg.ambientSoundIntervalTicks);
		long last = AMBIENT_COOLDOWNS.getOrDefault(state.flagIndex(), -1000L);
		if (now - last < interval) {
			return;
		}
		AMBIENT_COOLDOWNS.put(state.flagIndex(), now);
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		int particleBudget = reduceMotion ? 0 : Math.max(0, cfg.ambientParticleCap);
		ServerPlayer anchorPlayer = inside.get(0);
		BlockPos sp = anchorPlayer.blockPosition();
		SoundEvent ambient = BuiltInRegistries.SOUND_EVENT
				.getOptional(Identifier.fromNamespaceAndPath("minecraft", "block.wood.break"))
				.orElse(unwrap(SoundEvents.AMETHYST_BLOCK_CHIME));
		level.playSound(null, sp, ambient, SoundSource.AMBIENT, 0.18F, 0.55F);
		if (particleBudget > 0) {
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR,
					anchorPlayer.getX(), anchorPlayer.getY() + 2.5, anchorPlayer.getZ(),
					Math.min(12, particleBudget), 4.0, 2.0, 4.0, 0.01);
		}
	}

	private static DungeonState onBossDefeated(MinecraftServer server, ServerLevel level,
			MageArenaWorldData worldData, DungeonState state, List<ServerPlayer> inside) {
		cleanupNestMobs(level, state.flagIndex());
		if (state.isHollowTitanOak()) {
			// S17 completion sequence: Flag rises FIRST; chest & exit stay locked until rise completes!
			DungeonState pending = state.withBossDefeatedPendingRise();
			if (level.isLoaded(pending.positions().chestPos())) {
				level.setBlock(pending.positions().chestPos(),
						MageBlocks.DUNGEON_CHEST.defaultBlockState().setValue(DungeonChestBlock.UNLOCKED, false),
						Block.UPDATE_ALL);
			}
			if (level.isLoaded(pending.positions().altarPos())) {
				level.setBlock(pending.positions().altarPos(),
						MageBlocks.FLAG_ALTAR.defaultBlockState()
								.setValue(FlagAltarBlock.ACTIVE, true)
								.setValue(FlagAltarBlock.RISE_STAGE, 1),
						Block.UPDATE_ALL);
				startFlagRiseVisual(level, pending.flagIndex(), pending.positions().altarPos());
			}
			level.playSound(null, pending.positions().altarPos(), unwrap(SoundEvents.BEACON_ACTIVATE), SoundSource.BLOCKS, 1.2F, 0.9F);
			for (ServerPlayer p : inside) {
				p.sendSystemMessage(Component.translatable("mage_arena.dungeon.oak.flag_rising"));
			}
			return pending;
		}

		// Legacy S05 TestDungeonBuilder path: unlock immediately.
		return completeFlagRise(server, level, worldData, state.withBossDefeated(), inside);
	}

	private static DungeonState completeFlagRise(MinecraftServer server, ServerLevel level,
			MageArenaWorldData worldData, DungeonState state, List<ServerPlayer> inside) {
		cleanupNestMobs(level, state.flagIndex());
		DungeonState cleared = state.isHollowTitanOak() ? state.withFlagRiseCompleted() : state.withBossDefeated();
		// Open exit & unlock chest + altar.
		if (level.isLoaded(cleared.positions().exitGateCenter())) {
			setGateBars(level, cleared.positions().exitGateCenter(), true);
		}
		if (level.isLoaded(cleared.positions().chestPos())) {
			level.setBlock(cleared.positions().chestPos(),
					MageBlocks.DUNGEON_CHEST.defaultBlockState().setValue(DungeonChestBlock.UNLOCKED, true),
					Block.UPDATE_ALL);
		}
		if (level.isLoaded(cleared.positions().altarPos())) {
			level.setBlock(cleared.positions().altarPos(),
					MageBlocks.FLAG_ALTAR.defaultBlockState()
							.setValue(FlagAltarBlock.ACTIVE, true)
							.setValue(FlagAltarBlock.RISE_STAGE, state.isHollowTitanOak() ? 3 : 1),
					Block.UPDATE_ALL);
			if (!state.isHollowTitanOak()) {
				startFlagRiseVisual(level, cleared.flagIndex(), cleared.positions().altarPos());
			}
		}

		// Mark flag site cleared once (server-wide flag site status).
		worldData.findFlagSite(cleared.flagIndex()).ifPresent(site ->
				worldData.updateFlagSite(site.withClearedOnce(true)));

		// Grant per-player flag progress to everyone inside.
		ServerPlayer captor = null;
		for (ServerPlayer p : inside) {
			boolean granted = FlagProgress.grantFlag(p, cleared.flagIndex());
			if (captor == null && granted) {
				captor = p;
			}
		}
		if (captor == null && !inside.isEmpty()) {
			captor = inside.get(0);
		}
		ArchmagusAnnouncer.announceFlagCaptured(server, captor, cleared.flagIndex());
		if (state.isHollowTitanOak()) {
			for (ServerPlayer p : inside) {
				p.sendSystemMessage(Component.translatable("mage_arena.dungeon.oak.exit_open"));
			}
			level.playSound(null, cleared.positions().exitGateCenter(), unwrap(SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.BLOCKS, 1.2F, 1.15F);
		}
		return cleared;
	}

	private static void cleanupNestMobs(ServerLevel level, int flagIndex) {
		List<String> tracked = ACTIVE_NEST_MOBS.remove(flagIndex);
		if (tracked == null) {
			return;
		}
		for (String id : tracked) {
			Entity e = findEntity(level, id);
			if (e != null) {
				e.discard();
			}
		}
	}

	private static void startFlagRiseVisual(ServerLevel level, int flagIndex, BlockPos altarPos) {
		RiseVisual old = ACTIVE_RISES.remove(flagIndex);
		if (old != null && old.display != null && !old.display.isRemoved()) {
			old.display.discard();
		}
		try {
			Display.ItemDisplay display = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
			display.setPos(altarPos.getX() + 0.5, altarPos.getY() + 1.1, altarPos.getZ() + 0.5);
			display.setNoGravity(true);
			display.addTag("mage_arena_flag_banner");
			ItemDisplayInvoker itemInv = (ItemDisplayInvoker) (Object) display;
			itemInv.magearena$setItemStack(new ItemStack(bannerForFlag(flagIndex)));
			itemInv.magearena$setItemTransform(ItemDisplayContext.FIXED);
			DisplayInvoker dispInv = (DisplayInvoker) (Object) display;
			dispInv.magearena$setBillboardConstraints(Display.BillboardConstraints.FIXED);
			dispInv.magearena$setBrightnessOverride(Brightness.FULL_BRIGHT);
			dispInv.magearena$setPosRotInterpolationDuration(1);
			dispInv.magearena$setTransformationInterpolationDuration(1);
			dispInv.magearena$setTransformationInterpolationDelay(0);
			dispInv.magearena$setTransformation(new Transformation(
					new Vector3f(0.0F, 0.0F, 0.0F), new Quaternionf(),
					new Vector3f(1.35F, 1.35F, 1.35F), new Quaternionf()));
			level.addFreshEntity(display);
			int ticks = Math.max(10, ConfigManager.get().world.flagRiseTicks);
			ACTIVE_RISES.put(flagIndex, new RiseVisual(level.dimension().identifier(), altarPos.immutable(), display, ticks));
		} catch (RuntimeException ex) {
			MageArena.LOGGER.debug("Skipping ItemDisplay flag rise visual: {}", ex.getMessage());
		}
	}

	private static void ensureBlockVisualsCleared(ServerLevel level, DungeonState state) {
		BlockPos chest = state.positions().chestPos();
		if (level.isLoaded(chest)) {
			BlockState bs = level.getBlockState(chest);
			if (bs.is(MageBlocks.DUNGEON_CHEST) && !bs.getValue(DungeonChestBlock.UNLOCKED)) {
				level.setBlock(chest, bs.setValue(DungeonChestBlock.UNLOCKED, true), Block.UPDATE_ALL);
			}
		}
		BlockPos altar = state.positions().altarPos();
		if (level.isLoaded(altar)) {
			BlockState bs = level.getBlockState(altar);
			if (bs.is(MageBlocks.FLAG_ALTAR) && !bs.getValue(FlagAltarBlock.ACTIVE)) {
				level.setBlock(altar, bs.setValue(FlagAltarBlock.ACTIVE, true)
						.setValue(FlagAltarBlock.RISE_STAGE, 3), Block.UPDATE_ALL);
			}
		}
	}

	private static void resetAltarAndChestBlocks(ServerLevel level, DungeonState state) {
		if (level.isLoaded(state.positions().altarPos())) {
			level.setBlock(state.positions().altarPos(),
					MageBlocks.FLAG_ALTAR.defaultBlockState()
							.setValue(FlagAltarBlock.ACTIVE, false)
							.setValue(FlagAltarBlock.RISE_STAGE, 0),
					Block.UPDATE_ALL);
		}
		if (level.isLoaded(state.positions().chestPos())) {
			level.setBlock(state.positions().chestPos(),
					MageBlocks.DUNGEON_CHEST.defaultBlockState().setValue(DungeonChestBlock.UNLOCKED, false),
					Block.UPDATE_ALL);
		}
	}

	private static void setGateBars(ServerLevel level, BlockPos center, boolean open) {
		BlockState target = open ? Blocks.AIR.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				BlockPos p = center.offset(dx, dy, 0);
				if (level.isLoaded(p)) {
					level.setBlock(p, target, Block.UPDATE_ALL);
				}
			}
		}
	}

	private static void cleanupDungeonEntities(ServerLevel level, DungeonState state) {
		cleanupNestMobs(level, state.flagIndex());
		for (DungeonState.ChamberState ch : state.chambers()) {
			for (String id : ch.aliveMobUuids()) {
				Entity e = findEntity(level, id);
				if (e != null) {
					e.discard();
				}
			}
		}
		Entity boss = findEntity(level, state.activeBossUuid());
		if (boss != null) {
			boss.discard();
		}
	}

	private static List<ServerPlayer> playersInside(ServerLevel level, DungeonState state) {
		List<ServerPlayer> out = new ArrayList<>();
		double rSq = (double) state.detectRadius() * state.detectRadius();
		BlockPos c = state.origin();
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) {
				continue;
			}
			double dx = p.getX() - c.getX();
			double dy = p.getY() - c.getY();
			double dz = p.getZ() - c.getZ();
			if (dx * dx + dy * dy + dz * dz <= rSq) {
				out.add(p);
			}
		}
		return out;
	}

	private static void warnLockedPlayers(List<ServerPlayer> inside, int flagIndex, long now) {
		if (flagIndex <= 1) {
			return;
		}
		Component prevName = Component.translatable(FlagDefinition.byIndex(flagIndex - 1).nameKey());
		for (ServerPlayer p : inside) {
			long last = GATE_WARN_COOLDOWN.getOrDefault(p.getUUID(), -1000L);
			if (now - last >= 100L) {
				GATE_WARN_COOLDOWN.put(p.getUUID(), now);
				p.sendSystemMessage(Component.translatable("mage_arena.dungeon.gate_locked", prevName));
			}
		}
	}

	private static Entity findEntity(ServerLevel level, String uuidStr) {
		if (uuidStr == null || uuidStr.isEmpty()) {
			return null;
		}
		try {
			return level.getEntity(UUID.fromString(uuidStr));
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static Identifier parseId(String raw) {
		int colon = raw.indexOf(':');
		if (colon < 0) {
			return Identifier.fromNamespaceAndPath("minecraft", raw);
		}
		return Identifier.fromNamespaceAndPath(raw.substring(0, colon), raw.substring(colon + 1));
	}

	public static Item bannerForFlag(int flagIndex) {
		String path = switch (flagIndex) {
			case 1 -> "green_banner";
			case 2 -> "cyan_banner";
			case 3 -> "purple_banner";
			case 4 -> "red_banner";
			case 5 -> "black_banner";
			default -> "white_banner";
		};
		return BuiltInRegistries.ITEM
				.getOptional(Identifier.fromNamespaceAndPath("minecraft", path))
				.orElse(Items.NETHER_STAR);
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
