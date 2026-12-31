package com.magearena.npc;

import com.magearena.items.MageItemCatalogue;
import net.fabricmc.fabric.api.recipe.v1.FabricRecipeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.HashSet;
import java.util.Set;

/** Cached craftable-result index, rebuilt only when the server recipe manager changes. */
public final class CraftableItemIndex {
	private static RecipeManager cachedManager;
	private static Set<Item> cachedItems = Set.of();

	private CraftableItemIndex() {
	}

	public static boolean isCraftable(ServerLevel level, Item item) {
		RecipeManager manager = level.recipeAccess();
		if (manager != cachedManager) {
			rebuild(manager);
		}
		return cachedItems.contains(item) || MageItemCatalogue.isCraftable(item);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static void rebuild(RecipeManager manager) {
		cachedManager = manager;
		Set<Item> results = new HashSet<>();
		if (manager instanceof FabricRecipeManager fabricManager) {
			for (RecipeType<?> type : new RecipeType<?>[] {RecipeType.CRAFTING, RecipeType.SMITHING}) {
				for (RecipeHolder<?> holder : (Iterable<RecipeHolder<?>>) (Iterable) fabricManager.getAllOfType((RecipeType) type)) {
					try {
						Recipe recipe = holder.value();
						ItemStack result = recipe.assemble(new SingleRecipeInput(ItemStack.EMPTY));
						if (!result.isEmpty()) {
							results.add(result.getItem());
						}
					} catch (RuntimeException ignored) {
						// Special recipes without a static result are not useful as a blacklist entry.
					}
				}
			}
		}
		cachedItems = Set.copyOf(results);
	}
}
