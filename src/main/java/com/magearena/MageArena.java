package com.magearena;

import com.magearena.block.BookDynamicLight;
import com.magearena.block.ProjectileDynamicLight;
import com.magearena.block.TempBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.core.LocalizedMessages;
import com.magearena.core.MageAttachments;
import com.magearena.core.MageCommands;
import com.magearena.net.ManaSync;
import com.magearena.net.VoiceNetworking;
import com.magearena.spell.CastService;
import com.magearena.spell.SpellRegistry;
import com.magearena.spell.breath.DragonsBreathManager;
import com.magearena.spell.breath.DragonsBreathSpell;
import com.magearena.spell.fireball.FireBallManager;
import com.magearena.spell.fireball.FireBallSpell;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.freeze.FreezeSpell;
import com.magearena.spell.missile.MagicMissileSpell;
import com.magearena.spell.missile.MissileManager;
import com.magearena.spell.pixie.PixieDustManager;
import com.magearena.spell.pixie.PixieDustSpell;
import com.magearena.spell.polymorph.PolymorphManager;
import com.magearena.spell.polymorph.PolymorphSpell;
import com.magearena.spell.tongue.StickyTongueSpell;
import com.magearena.spell.ThawHook;
import com.magearena.spell.wormhole.WormHoleManager;
import com.magearena.spell.wormhole.WormHoleSpell;
import com.magearena.spell.thunderbolt.ThunderboltManager;
import com.magearena.spell.thunderbolt.ThunderboltSpell;
import com.magearena.spell.darkblast.DarkBlastSpell;
import com.magearena.spell.wisp.WispManager;
import com.magearena.spell.wisp.WispSpell;
import com.magearena.spell.rock.RockManager;
import com.magearena.spell.rock.RockSpell;
import com.magearena.spell.divinelight.DivineLightSpell;
import com.magearena.spell.blink.BlinkManager;
import com.magearena.spell.blink.BlinkSpell;
import com.magearena.spell.doom.DoomManager;
import com.magearena.spell.doom.DoomSpell;
import com.magearena.spell.bubble.BubbleManager;
import com.magearena.spell.bubble.BubbleSpell;
import com.magearena.core.PlayerMana;
import com.magearena.items.DungeonItems;
import com.magearena.items.FireBallVisualItems;
import com.magearena.items.SpellBook;
import com.magearena.items.TornPages;
import com.magearena.block.MageBlocks;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.dungeon.DungeonEngine;
import com.magearena.world.dungeon.FlagSiteGenerator;
import com.magearena.world.dungeon.TestDungeonBuilder;
import com.magearena.world.flag.FlagChainService;
import com.magearena.net.OpenBookTuningPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MageArena implements ModInitializer {
	public static final String MOD_ID = "mage_arena";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Mana regeneration and temporary block restore run once per second (20 ticks). */
	private static final int SECOND_TICKS = 20;

	@Override
	public void onInitialize() {
		ConfigManager.load();
		MageAttachments.register();
		ManaSync.register();
		com.magearena.net.BookCastSync.register();
		com.magearena.net.FxSync.register();
		VoiceNetworking.register();
		PayloadTypeRegistry.clientboundPlay().register(OpenBookTuningPayload.TYPE, OpenBookTuningPayload.CODEC);
		SpellBook.register();
		FireBallVisualItems.register();
		com.magearena.items.BubbleVisualItems.register();
		MageBlocks.register();
		DungeonItems.register();
		TornPages.register();
		com.magearena.armor.ArcaneArmorData.registerComponent();
		com.magearena.items.S11Items.register();
		com.magearena.items.CompassItems.register();
		com.magearena.npc.NpcRegistrations.register();
		com.magearena.npc.GnomePeddler.register();
		com.magearena.mobs.S15Mobs.register();
		com.magearena.mobs.S17Bosses.register();
		com.magearena.companion.S16Companions.register();
		com.magearena.world.dungeon.FlagSiteGenerator.register(
				1,
				com.magearena.world.dungeon.oak.HollowTitanOakBuilder.STRUCTURE_ID,
				com.magearena.world.dungeon.oak.HollowTitanOakBuilder.PROVIDER);
		com.magearena.core.MageArenaTriggers.register();
		com.magearena.relic.RelicItems.register();
		com.magearena.net.RelicNetworking.register();
		com.magearena.items.MageCreativeTab.register();
		registerS11WorldgenAndLoot();
		com.magearena.items.S13Loot.register();
		// Server side: a Spell Book in either hand stops any block from breaking (the rule is also checked on the client).
		// Hitting or attempting to break a Rock pillar accelerates shattering even while holding a Spell Book.
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof net.minecraft.server.level.ServerLevel sl) {
				RockManager.onBlockHit(sl, pos);
			}
			return !com.magearena.items.SpellBookRules.forbidsBlockBreak(SpellBook.held(player));
		});
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (!level.isClientSide() && level instanceof net.minecraft.server.level.ServerLevel sl) {
				RockManager.onBlockHit(sl, pos);
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(com.magearena.items.ToolManager::onAttackEntity);
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide()
					&& level instanceof net.minecraft.server.level.ServerLevel sl
					&& player instanceof net.minecraft.server.level.ServerPlayer sp
					&& com.magearena.items.SoupService.tryFrogSoupTongueStrike(sl, sp, hand)) {
				return net.minecraft.world.InteractionResult.SUCCESS;
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		SpellRegistry.register(new MagicMissileSpell());
		SpellRegistry.register(new FireBallSpell());
		SpellRegistry.register(new FreezeSpell());
		SpellRegistry.register(new WormHoleSpell());
		SpellRegistry.register(new StickyTongueSpell());
		SpellRegistry.register(new DragonsBreathSpell());
		SpellRegistry.register(new PixieDustSpell());
		SpellRegistry.register(new PolymorphSpell());
		SpellRegistry.register(new ThunderboltSpell());
		SpellRegistry.register(new DarkBlastSpell());
		SpellRegistry.register(new WispSpell());
		SpellRegistry.register(new RockSpell());
		SpellRegistry.register(new DivineLightSpell());
		SpellRegistry.register(new BlinkSpell());
		SpellRegistry.register(new DoomSpell());
		SpellRegistry.register(new BubbleSpell());
		ThawHook.register(FreezeManager::onThaw);
		MageCommands.register();

		ServerLivingEntityEvents.ALLOW_DAMAGE.register(BubbleManager::onAllowDamage);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(com.magearena.items.SoupService::onAllowDamage);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(com.magearena.relic.RelicService::onAllowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
			if (!blocked && damageTaken > 0.0F && entity.level() instanceof net.minecraft.server.level.ServerLevel sl) {
				PolymorphManager.onDamaged(entity, damageTaken, sl.getServer());
			}
			com.magearena.relic.RelicService.onAfterDamage(entity, source, baseDamageTaken, damageTaken, blocked);
			com.magearena.mobs.SwampFrogHazardService.onAfterDamage(entity, source, damageTaken, blocked);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(com.magearena.companion.CompanionService::onAfterDeath);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			MinecraftServer server = ((net.minecraft.server.level.ServerLevel) newPlayer.level()).getServer();
			PixieDustManager.endForPlayer(oldPlayer, false);
			PixieDustManager.endForPlayer(newPlayer, false);
			DragonsBreathManager.forgetPlayer(oldPlayer.getUUID());
			com.magearena.spell.tongue.StickyTongueSpell.forgetPlayer(oldPlayer.getUUID());
			com.magearena.spell.tongue.StickyTongueSpell.forgetPlayer(newPlayer.getUUID());
			BlinkManager.forgetPlayer(oldPlayer.getUUID());
			BlinkManager.forgetPlayer(newPlayer.getUUID());
			BubbleManager.forget(oldPlayer.getUUID());
			BubbleManager.forget(newPlayer.getUUID());
			com.magearena.spell.fusion.CoopFusionManager.forgetPlayer(oldPlayer.getUUID());
			com.magearena.spell.fusion.CoopFusionManager.forgetPlayer(newPlayer.getUUID());
			PolymorphManager.restoreEntity(server, oldPlayer);
			PolymorphManager.restoreEntity(server, newPlayer);
			PolymorphManager.syncAllToPlayer(newPlayer);
			com.magearena.items.SoupService.clearPlayerState(oldPlayer, true);
			com.magearena.items.SoupService.syncPlayerOnJoinOrDimension(newPlayer);
			com.magearena.items.ToolManager.clearPlayerState(oldPlayer);
			com.magearena.items.ToolManager.clearPlayerState(newPlayer);
			com.magearena.relic.RelicService.clearPlayerState(oldPlayer, false);
			com.magearena.relic.RelicService.applyPersistentModifiers(newPlayer);
			com.magearena.armor.ArcaneRankService.refresh(newPlayer);
			com.magearena.items.CompassItems.refreshPlayer(newPlayer);
			com.magearena.companion.CompanionService.onPlayerJoin(newPlayer);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			MinecraftServer server = destination.getServer();
			PixieDustManager.endForPlayer(player, false);
			DragonsBreathManager.forgetPlayer(player.getUUID());
			com.magearena.spell.tongue.StickyTongueSpell.forgetPlayer(player.getUUID());
			BlinkManager.forgetPlayer(player.getUUID());
			BubbleManager.forget(player.getUUID());
			com.magearena.spell.fusion.CoopFusionManager.forgetPlayer(player.getUUID());
			PolymorphManager.restoreEntity(server, player);
			PolymorphManager.syncAllToPlayer(player);
			com.magearena.items.SoupService.syncPlayerOnJoinOrDimension(player);
			com.magearena.items.ToolManager.clearPlayerState(player);
			com.magearena.relic.RelicService.applyPersistentModifiers(player);
			com.magearena.armor.ArcaneRankService.refresh(player);
			com.magearena.items.CompassItems.refreshPlayer(player);
			com.magearena.companion.CompanionService.onPlayerChangeLevel(player, destination);
		});
		ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register((originalEntity, newEntity, origin, destination) -> {
			MinecraftServer server = destination.getServer();
			BubbleManager.forget(originalEntity.getUUID());
			BubbleManager.forget(newEntity.getUUID());
			PolymorphManager.restoreEntity(server, originalEntity);
			PolymorphManager.restoreEntity(server, newEntity);
		});

		ServerTickEvents.START_SERVER_TICK.register(FlagSiteGenerator::onServerTickStart);
		ServerTickEvents.END_SERVER_TICK.register(MageArena::onServerTick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ManaSync.send(handler.getPlayer());
			PolymorphManager.syncAllToPlayer(handler.getPlayer());
			com.magearena.items.SoupService.syncPlayerOnJoinOrDimension(handler.getPlayer());
			com.magearena.armor.ArcaneRankService.refresh(handler.getPlayer());
			com.magearena.relic.RelicService.applyPersistentModifiers(handler.getPlayer());
			com.magearena.items.CompassItems.refreshPlayer(handler.getPlayer());
			com.magearena.core.MageArenaTriggers.reconcile(handler.getPlayer());
			com.magearena.companion.CompanionService.onPlayerJoin(handler.getPlayer());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			var player = handler.getPlayer();
			BookDynamicLight.remove(player);
			LocalizedMessages.forget(player);
			CastService.forget(player);
			VoiceNetworking.forget(player);
			DragonsBreathManager.forgetPlayer(player.getUUID());
			com.magearena.spell.tongue.StickyTongueSpell.forgetPlayer(player.getUUID());
			BlinkManager.forgetPlayer(player.getUUID());
			BubbleManager.forget(player.getUUID());
			PixieDustManager.endForPlayer(player, false);
			PolymorphManager.restoreEntity(server, player);
			com.magearena.items.SoupService.clearPlayerState(player, true);
			com.magearena.items.ToolManager.clearPlayerState(player);
			com.magearena.relic.RelicService.clearPlayerState(player, true);
			com.magearena.companion.CompanionService.onPlayerDisconnect(server, player);
			FlagSiteGenerator.onPlayerDisconnect(player.getUUID());
		});
		ServerChunkEvents.CHUNK_LOAD.register((world, chunk, generated) ->
				FlagSiteGenerator.onChunkLoad(world,
						chunk.getPos().getMinBlockX() >> 4,
						chunk.getPos().getMinBlockZ() >> 4));
		ServerChunkEvents.CHUNK_UNLOAD.register((world, chunk) ->
				ProjectileDynamicLight.onChunkUnload(world, chunk.getPos()));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			FlagChainService.ensureInitialized(server);
			FlagSiteGenerator.resumePersisted(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			BookDynamicLight.clearAll(server);
			ProjectileDynamicLight.clearAll(server);
			MissileManager.clear();
			FireBallManager.clear(server);
			FreezeManager.clear(server);
			WormHoleManager.clear(server);
			DragonsBreathManager.clear();
			PixieDustManager.clear(server);
			PolymorphManager.clear(server);
			ThunderboltManager.clear();
			com.magearena.spell.darkblast.DarkBlastManager.clear();
			com.magearena.spell.tongue.StickyTongueSpell.clear();
			WispManager.clear();
			RockManager.clear();
			BlinkManager.clear();
			DoomManager.clear();
			BubbleManager.clear();
			com.magearena.spell.fusion.CoopFusionManager.clear();
			com.magearena.items.SoupService.clearAll();
			com.magearena.items.ToolManager.clearAll(server);
			com.magearena.relic.RelicService.clearAll();
			com.magearena.mobs.SwampFrogHazardService.clear();
			com.magearena.companion.CompanionService.clear();
			PlacementScheduler.clear();
			FlagSiteGenerator.clearTransient();
			com.magearena.world.dungeon.oak.HollowTitanOakBuilder.clearTransient();
			DungeonEngine.clearTransientVisuals();
		});
		LOGGER.info("Mage Arena initialized ({} tunables registered, {} spells)",
				ConfigManager.tunables().size(), SpellRegistry.all().size());
	}

	private static void registerS11WorldgenAndLoot() {
		// Magic Ore: deepslate baseline across Overworld + biome-specific bonus tag.
		net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.placement.PlacedFeature> baseOre =
				net.minecraft.resources.ResourceKey.create(
						net.minecraft.core.registries.Registries.PLACED_FEATURE,
						net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "magic_ore"));
		net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.placement.PlacedFeature> bonusOre =
				net.minecraft.resources.ResourceKey.create(
						net.minecraft.core.registries.Registries.PLACED_FEATURE,
						net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "magic_ore_biome_bonus"));
		net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> bonusBiomes =
				net.minecraft.tags.TagKey.create(
						net.minecraft.core.registries.Registries.BIOME,
						net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "has_magic_ore_bonus"));
		net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(
				net.fabricmc.fabric.api.biome.v1.BiomeSelectors.foundInOverworld(),
				net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES,
				baseOre);
		net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(
				net.fabricmc.fabric.api.biome.v1.BiomeSelectors.tag(bonusBiomes),
				net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES,
				bonusOre);

		// Toad: single loot-table drop path from vanilla minecraft:frog (no duplicate death event drop).
		net.minecraft.resources.Identifier frogLootId =
				net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "entities/frog");
		net.fabricmc.fabric.api.loot.v3.LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			if (source.isBuiltin() && key.identifier().equals(frogLootId)) {
				float chance = (float) Math.max(0.0, Math.min(1.0,
						ConfigManager.get().items.materials.frogToadDropChance));
				if (chance > 0.0F) {
					// MC 26.3 split loot number providers: the old
					// providers.number.ConstantValue is gone; rolls are int providers
					// (providers.number.ints) passed as Holder<ContextIntProvider>.
					// ContextIntProviders.exactly(1) is that holder (vanilla uses it too).
					// LootPool.Builder.when(raw condition) is unchanged in 26.4.1.
					net.minecraft.world.level.storage.loot.LootPool.Builder pool =
							net.minecraft.world.level.storage.loot.LootPool.lootPool()
									.setRolls(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.exactly(1))
									.when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(chance))
									.add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(
											com.magearena.items.S11Items.TOAD));
					tableBuilder.withPool(pool);
				}
			}
		});
	}

	private static void onServerTick(MinecraftServer server) {
		MissileManager.tick(server);
		FireBallManager.tick(server);
		FreezeManager.tick(server);
		WormHoleManager.tick(server);
		DragonsBreathManager.tick(server);
		PixieDustManager.tick(server);
		PolymorphManager.tick(server);
		ThunderboltManager.tick(server);
		com.magearena.spell.darkblast.DarkBlastManager.tick(server);
		com.magearena.spell.tongue.StickyTongueSpell.tick(server);
		WispManager.tick(server);
		RockManager.tick(server);
		BlinkManager.tick(server);
		DoomManager.tick(server);
		BubbleManager.tick(server);
		com.magearena.spell.fusion.CoopFusionManager.tick(server);
		com.magearena.items.ToolManager.tick(server);
		com.magearena.armor.ArcaneRankService.tick(server);
		com.magearena.relic.RelicService.tick(server);
		com.magearena.mobs.SwampFrogHazardService.tick(server);
		TestDungeonBuilder.tick(server);
		com.magearena.world.dungeon.oak.HollowTitanOakBuilder.tick(server);
		PlacementScheduler.tick(server);
		DungeonEngine.tickVisuals(server);
		if (server.getTickCount() % 2 == 0) {
			BookDynamicLight.tick(server);
		}
		if (server.getTickCount() % SECOND_TICKS != 0) {
			return;
		}
		com.magearena.items.SoupService.tickOneSecond(server);
		for (var player : server.getPlayerList().getPlayers()) {
			int max = PlayerMana.maxMana(player);
			int mana = PlayerMana.mana(player);
			if (mana < max) {
				int regen = com.magearena.items.SoupService.adjustManaRegen(player, ConfigManager.get().mana.regenPerSecond);
				regen = com.magearena.relic.RelicService.adjustManaRegen(player, regen);
				PlayerMana.setMana(player, com.magearena.spell.ManaMath.regenOneSecond(mana, max, regen));
			}
		}
		TempBlocks.tick(server);
		DungeonEngine.tick(server);
	}
}
