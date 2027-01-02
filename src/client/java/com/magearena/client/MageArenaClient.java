package com.magearena.client;

import com.magearena.MageArena;
import com.magearena.client.book.BookTuningScreen;
import com.magearena.net.ManaSyncPayload;
import com.magearena.net.OpenBookTuningPayload;
import com.magearena.net.OpenVoiceOptionsPayload;
import com.magearena.voice.ConsentScreen;
import com.magearena.voice.VoiceController;
import com.magearena.voice.VoiceHud;
import com.magearena.voice.VoiceOptionsScreen;
import com.magearena.voice.VoiceSettings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public final class MageArenaClient implements ClientModInitializer {
	private static final Identifier MANA_HUD_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "mana_bar");
	private static final Identifier VOICE_HUD_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "voice_mic");
	private static final Identifier BOOK_DIAG_HUD_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "book_diagnostics");
	private static final Identifier FX_BUDGET_HUD_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fx_budget");

	@Override
	public void onInitializeClient() {
		com.magearena.client.npc.GnomePeddlerClient.register();
		com.magearena.client.mobs.S15MobsClient.register();
		com.magearena.client.mobs.S17BossesClient.register();
		com.magearena.client.companion.CompanionsClient.register();
		ClientPlayNetworking.registerGlobalReceiver(ManaSyncPayload.TYPE,
				(payload, context) -> {
					ClientMana.set(payload.mana(), payload.max());
					context.client().execute(() -> com.magearena.client.fx.SoupAuraClient.onManaSync(payload.mana()));
				});
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.BookCastPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					com.magearena.client.book.BookCastState.onCast(
							payload.casterEntityId(), payload.spellId(), payload.level(),
							payload.fizzle(), payload.cooldownTicks());
					com.magearena.client.fx.SoupAuraClient.onBookCast(payload.casterEntityId());
				}));
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.SoupVisualPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.magearena.client.fx.SoupAuraClient.handle(payload)));
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.FxEventPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.magearena.client.fx.ClientFxEngine.handle(payload)));
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.ExplosionShakePayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.magearena.client.fx.ScreenShakeService.triggerExplosion(
								context.client().player, payload.power(), payload.x(), payload.y(), payload.z(),
								com.magearena.config.ConfigManager.get().fx.explosionShakeMaxDistance)));
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.FireBallVisualPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.magearena.client.fx.FireBallVisualClient.handle(payload)));
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.PolymorphSyncPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.magearena.client.polymorph.ClientPolymorphState.set(payload.entityId(), payload.active())));
		ClientPlayNetworking.registerGlobalReceiver(OpenVoiceOptionsPayload.TYPE, (payload, context) ->
				context.client().setScreenAndShow(new VoiceOptionsScreen(context.client().gui.screen())));
		ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.RelicSocketSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					var current = context.client().gui.screen();
					if (current instanceof com.magearena.client.relic.RelicSocketScreen rs) {
						rs.updateState(payload);
					} else if (payload.openScreen()) {
						context.client().setScreenAndShow(new com.magearena.client.relic.RelicSocketScreen(current, payload));
					}
				}));

		if (com.magearena.core.DevBuildFlags.DEV_TOOLS) {
			ClientPlayNetworking.registerGlobalReceiver(OpenBookTuningPayload.TYPE, (payload, context) ->
					context.client().setScreenAndShow(new BookTuningScreen(context.client().gui.screen())));
			ClientPlayNetworking.registerGlobalReceiver(com.magearena.net.FxPreviewPayload.TYPE, (payload, context) ->
					context.client().execute(() -> {
						if (payload.stop()) {
							com.magearena.client.fx.FxPreviewController.stop();
						} else {
							com.magearena.client.fx.FxPreviewController.start(
									payload.spellId(), payload.level(), payload.slowMotion(), payload.loop());
						}
					}));
		}

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			VoiceSettings.load();
			VoiceController.get().onJoin();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientMana.reset();
			com.magearena.client.book.BookCastState.clear();
			com.magearena.client.fx.ClientFxEngine.reset();
			com.magearena.client.fx.FireBallVisualClient.clear();
			com.magearena.client.polymorph.ClientPolymorphState.clear();
			com.magearena.client.polymorph.PolymorphSheepRenderer.resetCache();
			com.magearena.client.fx.FxPreviewController.stop();
			com.magearena.client.fx.SoupAuraClient.clearAll();
			com.magearena.client.fx.ScreenShakeService.reset(client.player);
			VoiceController.get().onDisconnect();
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			VoiceController.get().setWindowFocused(client.isWindowActive());
			if (com.magearena.core.DevBuildFlags.DEV_TOOLS) {
				com.magearena.client.fx.FxPreviewController.tick(client);
			}
			com.magearena.client.fx.FireBallVisualClient.tick(client);
			com.magearena.client.fx.SoupAuraClient.tick(client);
			if (client.level != null && client.player != null) {
				long now = System.nanoTime();
				if (!com.magearena.items.SpellBook.held(client.player)) {
					com.magearena.client.fx.ScreenShakeService.applyFrame(client.player, now);
				}
				boolean reduceMotion = com.magearena.config.ConfigManager.get().accessibility.reduceMotion;
				for (var other : client.level.players()) {
					if (other == client.player) {
						continue;
					}
					if (com.magearena.items.SpellBook.held(other) && other.distanceToSqr(client.player) <= 32.0 * 32.0) {
						String sid = com.magearena.client.book.BookCastState.activeSpellId(other.getId());
						com.magearena.client.book.SpellBookFx.tickAmbient(
								other.getId(), com.magearena.client.book.SpellBookFx.bookWorldPos(other),
								sid, now, reduceMotion);
					}
				}
			}
			// First-run consent: asked once, when the player first reaches a world with no answer yet.
			if (client.player != null && client.gui.screen() == null
					&& VoiceSettings.consent() == VoiceSettings.Consent.UNSET) {
				client.setScreenAndShow(new ConsentScreen(null));
			}
		});

		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, MANA_HUD_ID, new ManaHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, VOICE_HUD_ID, new VoiceHud());
		if (com.magearena.core.DevBuildFlags.DEV_TOOLS) {
			HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, BOOK_DIAG_HUD_ID, com.magearena.client.book.BookDiagnostics.HUD);
			HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, FX_BUDGET_HUD_ID, com.magearena.client.fx.FxPreviewController.BUDGET_HUD);
		}
		// Third-person floating Spell Book layer (F5 and other players' view, S03b).
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register(
				(entityType, entityRenderer, registrationHelper, context) -> {
					if (entityRenderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatarRenderer) {
						registrationHelper.register(new com.magearena.client.book.ThirdPersonBookLayer(
								avatarRenderer, context.getModelSet()));
					}
				});
		// Survival "Mage Items" catalogue button via Fabric ScreenEvents (no mixin, S11 feedback pass).
		com.magearena.client.catalogue.MageCatalogueButton.register();
		// Universal "mini-wiki" tooltips for every registered Mage Arena item (S11 feedback pass).
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			net.minecraft.resources.Identifier id =
					net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
			if (id != null && MageArena.MOD_ID.equals(id.getNamespace())) {
				com.magearena.client.catalogue.MageItemInfo.appendLines(stack, lines);
				com.magearena.relic.RelicItems.typeOf(stack.getItem()).ifPresent(rt ->
						lines.add(net.minecraft.network.chat.Component.translatable(rt.effectKey())
								.withStyle(net.minecraft.ChatFormatting.AQUA)));
			}
			int arcaneTier = com.magearena.armor.ArcaneArmorData.tierOf(stack);
			if (arcaneTier > 0) {
				lines.add(net.minecraft.network.chat.Component.translatable(
						"mage_arena.armor.tooltip_tier",
						com.magearena.armor.ArcaneArmorData.romanTier(arcaneTier),
						arcaneTier)
						.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
			}
		});
		// Client side: no break starts, so no damage, crack texture or swing starts from the client either.
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				com.magearena.items.SpellBookRules.forbidsBlockBreak(com.magearena.items.SpellBook.held(player))
						? net.minecraft.world.InteractionResult.FAIL
						: net.minecraft.world.InteractionResult.PASS);
		MageArena.LOGGER.info("Mage Arena client initialized");
	}
}
