package com.magearena.npc;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.NpcPlayerData;
import com.magearena.core.PlayerMageData;
import com.magearena.items.CompassItems;
import com.magearena.items.S11Items;
import com.magearena.items.TornPages;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Server-authoritative Gnome random trades, pity, cooldown, and replacement compasses. */
public final class GnomeTradeService {
	private static final List<Item> RESOURCES = List.of(
			Items.OAK_LOG, Items.COBBLESTONE, S11Items.TOAD, Items.AMETHYST_SHARD, Items.RED_MUSHROOM);

	private GnomeTradeService() {
	}

	public static void interact(ServerLevel level, ServerPlayer player, GnomePeddler gnome, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		MageArenaConfig.Npcs cfg = ConfigManager.get().items.npcs;
		if (player.isShiftKeyDown() && held.is(Items.EMERALD)) {
			buyCompass(level, player, cfg);
			return;
		}
		if (!isEligible(held, level)) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.ineligible"));
			return;
		}
		randomTrade(level, player, held, cfg);
	}

	public static boolean isEligible(ItemStack stack, ServerLevel level) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		if (stack.is(S11Items.EMPTY_SOUP_BOWL)) {
			return true;
		}
		return !CraftableItemIndex.isCraftable(level, stack.getItem());
	}

	private static void randomTrade(ServerLevel level, ServerPlayer player, ItemStack held,
			MageArenaConfig.Npcs cfg) {
		long now = level.getServer().overworld().getGameTime();
		NpcPlayerData data = player.getAttachedOrCreate(MageAttachments.NPC_DATA);
		long remaining = Math.max(0L, data.gnomeCooldownUntilGameTick() - now);
		if (remaining > 0L) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.cooldown",
					Math.max(1L, (remaining + 19L) / 20L)));
			return;
		}

		Set<String> known = knownPages(player, data);
		List<String> candidates = new ArrayList<>();
		for (String spellId : TornPages.registeredSpellIds()) {
			// Spec 02.5 reserves DOOM for the final-flag Lich drop.
			if (!"doom".equals(spellId)) {
				candidates.add(spellId);
			}
		}

		String rolledPage = null;
		if (!candidates.isEmpty() && level.getRandom().nextDouble() < cfg.gnomePageChance) {
			rolledPage = candidates.get(level.getRandom().nextInt(candidates.size()));
		}
		boolean rolledNewPage = rolledPage != null && !known.contains(rolledPage);
		boolean pityBoundary = !rolledNewPage
				&& data.gnomeUnsuccessfulTrades() + 1 >= cfg.gnomePityTrades;
		String pityPage = pityBoundary ? NpcTradeRules.pityPage(candidates, known) : null;
		boolean pityAwarded = pityPage != null;
		String selectedPage = pityAwarded ? pityPage : rolledPage;
		ItemStack reward = ItemStack.EMPTY;
		if (selectedPage != null) {
			reward = TornPages.forSpell(selectedPage).map(ItemStack::new).orElse(ItemStack.EMPTY);
		} else {
			Item resource = RESOURCES.get(level.getRandom().nextInt(RESOURCES.size()));
			reward = new ItemStack(resource);
		}
		if (reward.isEmpty()) {
			return;
		}

		// The complete reward is valid before the one-item cost is consumed.
		if (!player.getAbilities().instabuild) {
			held.shrink(1);
		}
		NpcPlayerData next = data.afterGnomeTrade(now, cfg.gnomeCooldownSeconds, cfg.gnomePityTrades,
				rolledNewPage, pityAwarded);
		if (selectedPage != null) {
			next = next.withKnownPage(selectedPage);
		}
		player.setAttached(MageAttachments.NPC_DATA, next);
		NpcInventory.give(level, player, reward);
		if (pityAwarded) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.pity",
					Component.translatable("mage_arena.spell." + pityPage + ".name")));
		} else if (selectedPage != null) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.page",
					Component.translatable("mage_arena.spell." + selectedPage + ".name")));
		} else {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.resource", reward.getHoverName()));
		}
	}

	private static void buyCompass(ServerLevel level, ServerPlayer player, MageArenaConfig.Npcs cfg) {
		if (!NpcInventory.has(player, Items.EMERALD, cfg.flagCompassEmeralds)) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.need_emeralds", cfg.flagCompassEmeralds));
			return;
		}
		if (!NpcInventory.consume(player, Items.EMERALD, cfg.flagCompassEmeralds)) {
			return;
		}
		ItemStack compass = CompassItems.flagCompass();
		CompassItems.refresh(compass, player);
		NpcInventory.give(level, player, compass);
		player.sendSystemMessage(Component.translatable("mage_arena.npc.gnome.compass", cfg.flagCompassEmeralds));
	}

	private static Set<String> knownPages(ServerPlayer player, NpcPlayerData data) {
		Set<String> known = new HashSet<>(data.knownPageIds());
		PlayerMageData mageData = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		known.addAll(mageData.learnedSpells().keySet());
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			TornPages.spellIdOf(player.getInventory().getItem(slot)).ifPresent(known::add);
		}
		return known;
	}
}
