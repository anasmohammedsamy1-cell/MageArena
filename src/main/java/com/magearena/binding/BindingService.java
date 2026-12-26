package com.magearena.binding;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.items.TornPages;
import com.magearena.spell.SpellRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative Binding Service API (S08, spec 02.3 &amp; 02.4).
 *
 * <p>No Binding Table block or GUI exists yet (S12). This service provides atomic unlock (0 -&gt; I)
 * and upgrade (I -&gt; II, II -&gt; III) transactions with per-player concurrency protection and rollback
 * on any consumption or persistence failure.
 */
public final class BindingService {
	private static final Set<UUID> IN_FLIGHT = Collections.synchronizedSet(new HashSet<>());

	private BindingService() {
	}

	/** Unlocks or upgrades {@code spellId} using the player's inventory and dynamically resolved S11 items. */
	public static BindingResult bindFromInventory(ServerPlayer player, String spellId) {
		return bind(player, spellId, spellId, BindingResourceAdapter.defaultInventoryAdapter(player));
	}

	/**
	 * Attempts an atomic unlock or upgrade of {@code spellId} using pages of type {@code pageSpellId}
	 * and the supplied {@link BindingResourceAdapter}.
	 */
	public static BindingResult bind(
			ServerPlayer player,
			String spellId,
			String pageSpellId,
			BindingResourceAdapter adapter) {
		if (player == null || adapter == null || spellId == null || spellId.isBlank()) {
			return BindingResult.INVALID_SPELL;
		}
		UUID playerId = player.getUUID();
		if (!IN_FLIGHT.add(playerId)) {
			return BindingResult.CONCURRENT_TRANSACTION;
		}
		try {
			boolean spellExists = SpellRegistry.get(spellId).isPresent();
			boolean isPageSpell = TornPages.isPageSpell(spellId);
			boolean pageMatches = spellId.equals(pageSpellId) && TornPages.isPageSpell(pageSpellId);

			PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
			int currentLevel = data.learnedSpells().getOrDefault(spellId, 0);
			MageArenaConfig.Binding cfg = ConfigManager.get().binding;
			BindingCost cost = BindingRules.costForUpgrade(
					currentLevel,
					cfg.initialPages,
					cfg.level2Pages,
					cfg.level2ManaDust,
					cfg.level3Pages,
					cfg.level3ManaDust,
					cfg.level3ArcaneCores);

			BindingResult validation = BindingRules.validate(
					spellExists,
					isPageSpell,
					pageMatches,
					currentLevel,
					cost,
					pageMatches ? adapter.countPages(pageSpellId) : 0,
					adapter.isManaDustAvailable(),
					adapter.countManaDust(),
					adapter.isArcaneCoreAvailable(),
					adapter.countArcaneCores());
			if (validation != BindingResult.SUCCESS) {
				return validation;
			}

			int pagesTaken = 0;
			int dustTaken = 0;
			int coresTaken = 0;
			try {
				if (cost.pages() > 0) {
					if (!adapter.consumePages(pageSpellId, cost.pages())) {
						return BindingResult.INSUFFICIENT_PAGES;
					}
					pagesTaken = cost.pages();
				}
				if (cost.manaDust() > 0) {
					if (!adapter.consumeManaDust(cost.manaDust())) {
						rollback(adapter, pageSpellId, pagesTaken, dustTaken, coresTaken);
						return BindingResult.INSUFFICIENT_MANA_DUST;
					}
					dustTaken = cost.manaDust();
				}
				if (cost.arcaneCores() > 0) {
					if (!adapter.consumeArcaneCores(cost.arcaneCores())) {
						rollback(adapter, pageSpellId, pagesTaken, dustTaken, coresTaken);
						return BindingResult.INSUFFICIENT_ARCANE_CORE;
					}
					coresTaken = cost.arcaneCores();
				}

				int nextLevel = BindingRules.nextLevel(currentLevel);
				player.setAttached(MageAttachments.PLAYER_DATA, data.withSpellLevel(spellId, nextLevel));
				Component name = Component.translatable("mage_arena.spell." + spellId + ".name");
				if (currentLevel == 0) {
					player.sendSystemMessage(Component.translatable("mage_arena.binding.unlocked", name));
				} else {
					player.sendSystemMessage(Component.translatable("mage_arena.binding.upgraded",
							name, Component.translatable("mage_arena.spell.level." + nextLevel)));
				}
				return BindingResult.SUCCESS;
			} catch (RuntimeException ex) {
				rollback(adapter, pageSpellId, pagesTaken, dustTaken, coresTaken);
				MageArena.LOGGER.error("Binding transaction failed for player {} spell {}", playerId, spellId, ex);
				throw ex;
			}
		} finally {
			IN_FLIGHT.remove(playerId);
		}
	}

	private static void rollback(
			BindingResourceAdapter adapter,
			String pageSpellId,
			int pagesTaken,
			int dustTaken,
			int coresTaken) {
		if (coresTaken > 0) {
			adapter.refundArcaneCores(coresTaken);
		}
		if (dustTaken > 0) {
			adapter.refundManaDust(dustTaken);
		}
		if (pagesTaken > 0) {
			adapter.refundPages(pageSpellId, pagesTaken);
		}
	}
}
