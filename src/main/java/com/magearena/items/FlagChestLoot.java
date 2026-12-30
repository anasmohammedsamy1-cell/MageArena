package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.List;

/** Loads the per-flag S13 reward table and personalizes its compasses for the claiming player. */
public final class FlagChestLoot {
	private FlagChestLoot() {
	}

	public static List<ItemStack> generate(ServerPlayer player, int flagIndex) {
		return generate(player, flagIndex, player.level().getRandom().nextLong());
	}

	/** Deterministic-seed overload used by GameTests and data validation. */
	public static List<ItemStack> generate(ServerPlayer player, int flagIndex, long seed) {
		if (player == null || !(player.level() instanceof ServerLevel level)) {
			throw new IllegalArgumentException("Flag chest rewards require a server player and level");
		}
		if (flagIndex < 1 || flagIndex > 5) {
			throw new IllegalArgumentException("Flag index must be 1..5");
		}
		Identifier tableId = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "flag_chests/flag_" + flagIndex);
		ResourceKey<LootTable> tableKey = ResourceKey.create(Registries.LOOT_TABLE, tableId);
		LootTable table = level.getServer().reloadableRegistries().getLootTable(tableKey);
		if (table == LootTable.EMPTY) {
			throw new IllegalStateException("Missing flag chest loot table: " + tableId);
		}
		LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withParameter(LootContextParams.THIS_ENTITY, player)
				.create(LootContextParamSets.CHEST);
		List<ItemStack> rewards = new ArrayList<>(table.getRandomItems(params, seed));
		for (ItemStack stack : rewards) {
			CompassItems.refresh(stack, player);
			SpellOrbItem.decorate(stack);
		}
		// The table guarantees one Mana Dust; the existing tunable is the bonus awarded by
		// dungeon vault claims, so retain that behavior without baking the config into JSON.
		int manaDustBonus = Math.max(0, ConfigManager.get().items.materials.dungeonChestManaDust);
		if (manaDustBonus > 0) {
			rewards.add(new ItemStack(S11Items.MANA_DUST, manaDustBonus));
		}
		return List.copyOf(rewards);
	}

	public static void giveOrDrop(ServerLevel level, ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
			level.addFreshEntity(entity);
		}
	}
}
