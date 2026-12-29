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
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
			if (!blocked && damageTaken > 0.0F && entity.level() instanceof net.minecraft.server.level.ServerLevel sl) {
				PolymorphManager.onDamaged(entity, damageTaken, sl.getServer());
			}
		});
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
		});
		ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register((originalEntity, newEntity, origin, destination) -> {
			MinecraftServer server = destination.getServer();
			BubbleManager.forget(originalEntity.getUUID());
			BubbleManager.forget(newEntity.getUUID());
			PolymorphManager.restoreEntity(server, originalEntity);
			PolymorphManager.restoreEntity(server, newEntity);
		});

		ServerTickEvents.END_SERVER_TICK.register(MageArena::onServerTick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ManaSync.send(handler.getPlayer());
			PolymorphManager.syncAllToPlayer(handler.getPlayer());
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
		});
		ServerChunkEvents.CHUNK_LOAD.register((world, chunk, generated) ->
				FlagSiteGenerator.onChunkLoad(world,
						chunk.getPos().getMinBlockX() >> 4,
						chunk.getPos().getMinBlockZ() >> 4));
		ServerChunkEvents.CHUNK_UNLOAD.register((world, chunk) ->
				ProjectileDynamicLight.onChunkUnload(world, chunk.getPos()));
		ServerLifecycleEvents.SERVER_STARTED.register(FlagChainService::ensureInitialized);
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
			PlacementScheduler.clear();
			FlagSiteGenerator.clearTransient();
			DungeonEngine.clearTransientVisuals();
		});
		LOGGER.info("Mage Arena initialized ({} tunables registered, {} spells)",
				ConfigManager.tunables().size(), SpellRegistry.all().size());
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
		PlacementScheduler.tick(server);
		DungeonEngine.tickVisuals(server);
		if (server.getTickCount() % 2 == 0) {
			BookDynamicLight.tick(server);
		}
		if (server.getTickCount() % SECOND_TICKS != 0) {
			return;
		}
		for (var player : server.getPlayerList().getPlayers()) {
			int max = PlayerMana.maxMana(player);
			int mana = PlayerMana.mana(player);
			if (mana < max) {
				int regen = ConfigManager.get().mana.regenPerSecond;
				PlayerMana.setMana(player, com.magearena.spell.ManaMath.regenOneSecond(mana, max, regen));
			}
		}
		TempBlocks.tick(server);
		DungeonEngine.tick(server);
	}
}
