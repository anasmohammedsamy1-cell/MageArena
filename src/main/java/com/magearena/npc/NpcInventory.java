package com.magearena.npc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Server-thread inventory helpers shared by S14 station and NPC transactions. */
public final class NpcInventory {
	private NpcInventory() {
	}

	public static int count(ServerPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		int total = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	public static boolean has(ServerPlayer player, Item item, int amount) {
		return amount >= 0 && count(player, item) >= amount;
	}

	public static int countMatching(ServerPlayer player, Predicate<ItemStack> predicate) {
		Inventory inventory = player.getInventory();
		int total = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && predicate.test(stack)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	public static boolean consumeMatching(ServerPlayer player, Predicate<ItemStack> predicate, int amount) {
		if (amount < 0 || countMatching(player, predicate) < amount) {
			return false;
		}
		if (amount == 0) {
			return true;
		}
		Inventory inventory = player.getInventory();
		int remaining = amount;
		for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && predicate.test(stack)) {
				int taken = Math.min(remaining, stack.getCount());
				stack.shrink(taken);
				remaining -= taken;
			}
		}
		return remaining == 0;
	}

	/** Consumes exactly the requested amount, or returns false without changing the inventory. */
	public static boolean consume(ServerPlayer player, Item item, int amount) {
		if (amount < 0 || !has(player, item, amount)) {
			return false;
		}
		if (amount == 0) {
			return true;
		}
		Inventory inventory = player.getInventory();
		int remaining = amount;
		for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.is(item)) {
				int taken = Math.min(remaining, stack.getCount());
				stack.shrink(taken);
				remaining -= taken;
			}
		}
		return remaining == 0;
	}

	/** Consumes a validated multi-item cost and refunds every consumed cost if a later step fails. */
	public static boolean consumeAll(ServerLevel level, ServerPlayer player, List<Cost> costs) {
		Map<Item, Integer> required = new HashMap<>();
		for (Cost cost : costs) {
			if (cost == null || cost.item() == null || cost.amount() < 0) {
				return false;
			}
			required.merge(cost.item(), cost.amount(), Integer::sum);
		}
		for (Map.Entry<Item, Integer> entry : required.entrySet()) {
			if (!has(player, entry.getKey(), entry.getValue())) {
				return false;
			}
		}
		if (player.getAbilities().instabuild) {
			return true;
		}
		List<Cost> consumed = new ArrayList<>();
		for (Cost cost : costs) {
			if (cost.amount() == 0) {
				continue;
			}
			if (!consume(player, cost.item(), cost.amount())) {
				for (int i = consumed.size() - 1; i >= 0; i--) {
					Cost previous = consumed.get(i);
					give(level, player, previous.item(), previous.amount());
				}
				return false;
			}
			consumed.add(cost);
		}
		return true;
	}

	/** Adds the whole stack when possible and drops only the actual remainder. */
	public static void give(ServerLevel level, ServerPlayer player, Item item, int amount) {
		if (amount <= 0) {
			return;
		}
		ItemStack stack = new ItemStack(item, amount);
		player.getInventory().add(stack);
		if (!stack.isEmpty()) {
			ItemStack remainder = stack.copy();
			level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), remainder));
		}
	}

	public static void give(ServerLevel level, ServerPlayer player, ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		ItemStack remainder = stack.copy();
		player.getInventory().add(remainder);
		if (!remainder.isEmpty()) {
			level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), remainder));
		}
	}

	public record Cost(Item item, int amount) {
	}
}
