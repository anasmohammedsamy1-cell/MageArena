package com.magearena.npc;

import com.magearena.items.S11Items;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Predicate;

/** Server-authoritative Soup Sweetie/Soup Pot resource + Empty Soup Bowl transaction. */
public final class SoupCraftingService {
	private SoupCraftingService() {
	}

	public record Recipe(NpcTradeRules.Soup soup, Predicate<ItemStack> ingredient) {
	}

	public static Recipe recipeFor(ItemStack held) {
		if (held == null || held.isEmpty()) {
			return null;
		}
		if (held.is(ItemTags.LOGS)) {
			return new Recipe(NpcTradeRules.Soup.LOG, stack -> stack.is(ItemTags.LOGS));
		}
		if (held.is(Items.COBBLESTONE)) {
			return new Recipe(NpcTradeRules.Soup.ROCK, stack -> stack.is(Items.COBBLESTONE));
		}
		if (held.is(Items.AMETHYST_SHARD)) {
			return new Recipe(NpcTradeRules.Soup.CRYSTAL, stack -> stack.is(Items.AMETHYST_SHARD));
		}
		if (held.is(Items.RED_MUSHROOM) || held.is(Items.BROWN_MUSHROOM)) {
			return new Recipe(NpcTradeRules.Soup.MUSHROOM,
					stack -> stack.is(Items.RED_MUSHROOM) || stack.is(Items.BROWN_MUSHROOM));
		}
		if (held.is(S11Items.TOAD)) {
			return new Recipe(NpcTradeRules.Soup.FROG, stack -> stack.is(S11Items.TOAD));
		}
		return null;
	}

	public static boolean tryCraft(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack held) {
		Recipe recipe = recipeFor(held);
		if (recipe == null) {
			player.sendSystemMessage(Component.translatable("mage_arena.soup.invalid_ingredient"));
			return false;
		}
		if (!NpcInventory.has(player, S11Items.EMPTY_SOUP_BOWL, 1)
				|| NpcInventory.countMatching(player, recipe.ingredient()) < 1) {
			player.sendSystemMessage(Component.translatable("mage_arena.soup.missing_ingredient"));
			return false;
		}
		if (!player.getAbilities().instabuild) {
			// Consume the single-item cost first so a failed second cost can be refunded exactly.
			boolean bowlConsumed = NpcInventory.consume(player, S11Items.EMPTY_SOUP_BOWL, 1);
			if (!bowlConsumed || !NpcInventory.consumeMatching(player, recipe.ingredient(), 1)) {
				if (bowlConsumed) {
					NpcInventory.give(level, player, S11Items.EMPTY_SOUP_BOWL, 1);
				}
				player.sendSystemMessage(Component.translatable("mage_arena.soup.missing_ingredient"));
				return false;
			}
		}
		NpcInventory.give(level, player, soupItem(recipe.soup()), 1);
		player.sendSystemMessage(Component.translatable("mage_arena.soup.crafted", new ItemStack(soupItem(recipe.soup())).getHoverName()));
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.2F);
		return true;
	}

	public static Item soupItem(NpcTradeRules.Soup soup) {
		return switch (soup) {
			case LOG -> S11Items.LOG_SOUP;
			case ROCK -> S11Items.ROCK_SOUP;
			case CRYSTAL -> S11Items.CRYSTAL_SOUP;
			case MUSHROOM -> S11Items.MUSHROOM_SOUP;
			case FROG -> S11Items.FROG_SOUP;
		};
	}

	public static int price(NpcTradeRules.Soup soup, com.magearena.config.MageArenaConfig.Npcs cfg) {
		return switch (soup) {
			case LOG -> cfg.logSoupEmeralds;
			case ROCK -> cfg.rockSoupEmeralds;
			case CRYSTAL -> cfg.crystalSoupEmeralds;
			case MUSHROOM -> cfg.mushroomSoupEmeralds;
			case FROG -> cfg.frogSoupEmeralds;
		};
	}
}
