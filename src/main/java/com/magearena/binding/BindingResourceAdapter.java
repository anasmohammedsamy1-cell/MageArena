package com.magearena.binding;

import com.magearena.MageArena;
import com.magearena.items.TornPageItem;
import com.magearena.items.TornPages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

/**
 * Abstraction for counting, consuming, and refunding Binding Service ingredients (S08).
 *
 * <p>S11 will register {@code mage_arena:mana_dust} and {@code mage_arena:arcane_core};
 * {@link #defaultInventoryAdapter(ServerPlayer)} resolves them dynamically so S08 compiles cleanly
 * without fabricating placeholder items or silently skipping upgrade costs.
 */
public interface BindingResourceAdapter {
	Identifier MANA_DUST_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "mana_dust");
	Identifier ARCANE_CORE_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "arcane_core");

	int countPages(String spellId);

	boolean consumePages(String spellId, int amount);

	void refundPages(String spellId, int amount);

	boolean isManaDustAvailable();

	int countManaDust();

	boolean consumeManaDust(int amount);

	void refundManaDust(int amount);

	boolean isArcaneCoreAvailable();

	int countArcaneCores();

	boolean consumeArcaneCores(int amount);

	void refundArcaneCores(int amount);

	/** Default player-inventory adapter that dynamically discovers S11 items when registered. */
	static BindingResourceAdapter defaultInventoryAdapter(ServerPlayer player) {
		return new InventoryAdapter(player);
	}

	final class InventoryAdapter implements BindingResourceAdapter {
		private final ServerPlayer player;

		private InventoryAdapter(ServerPlayer player) {
			this.player = player;
		}

		private Optional<Item> resolveOptionalItem(Identifier id) {
			return BuiltInRegistries.ITEM.getOptional(id).filter(item -> item != Items.AIR);
		}

		private int countItem(Item item) {
			if (item == null || player == null) {
				return 0;
			}
			Inventory inv = player.getInventory();
			int total = 0;
			int size = inv.getContainerSize();
			for (int i = 0; i < size; i++) {
				ItemStack stack = inv.getItem(i);
				if (!stack.isEmpty() && stack.is(item)) {
					total += stack.getCount();
				}
			}
			return total;
		}

		private boolean consumeItem(Item item, int amount) {
			if (amount <= 0) {
				return true;
			}
			if (item == null || countItem(item) < amount) {
				return false;
			}
			Inventory inv = player.getInventory();
			int remaining = amount;
			int size = inv.getContainerSize();
			for (int i = 0; i < size && remaining > 0; i++) {
				ItemStack stack = inv.getItem(i);
				if (!stack.isEmpty() && stack.is(item)) {
					int take = Math.min(remaining, stack.getCount());
					stack.shrink(take);
					remaining -= take;
				}
			}
			if (remaining > 0) {
				refundItem(item, amount - remaining);
				return false;
			}
			return true;
		}

		private void refundItem(Item item, int amount) {
			if (item == null || amount <= 0 || player == null) {
				return;
			}
			int maxStack = Math.max(1, item.getDefaultMaxStackSize());
			ServerLevel level = (ServerLevel) player.level();
			int left = amount;
			while (left > 0) {
				int batch = Math.min(left, maxStack);
				ItemStack stack = new ItemStack(item, batch);
				if (!player.getInventory().add(stack)) {
					ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
					level.addFreshEntity(entity);
				}
				left -= batch;
			}
		}

		@Override
		public int countPages(String spellId) {
			return TornPages.forSpell(spellId).map(this::countItem).orElse(0);
		}

		@Override
		public boolean consumePages(String spellId, int amount) {
			Optional<TornPageItem> item = TornPages.forSpell(spellId);
			return item.isPresent() && consumeItem(item.get(), amount);
		}

		@Override
		public void refundPages(String spellId, int amount) {
			TornPages.forSpell(spellId).ifPresent(item -> refundItem(item, amount));
		}

		@Override
		public boolean isManaDustAvailable() {
			return resolveOptionalItem(MANA_DUST_ID).isPresent();
		}

		@Override
		public int countManaDust() {
			return resolveOptionalItem(MANA_DUST_ID).map(this::countItem).orElse(0);
		}

		@Override
		public boolean consumeManaDust(int amount) {
			if (amount <= 0) {
				return true;
			}
			Optional<Item> item = resolveOptionalItem(MANA_DUST_ID);
			return item.isPresent() && consumeItem(item.get(), amount);
		}

		@Override
		public void refundManaDust(int amount) {
			resolveOptionalItem(MANA_DUST_ID).ifPresent(item -> refundItem(item, amount));
		}

		@Override
		public boolean isArcaneCoreAvailable() {
			return resolveOptionalItem(ARCANE_CORE_ID).isPresent();
		}

		@Override
		public int countArcaneCores() {
			return resolveOptionalItem(ARCANE_CORE_ID).map(this::countItem).orElse(0);
		}

		@Override
		public boolean consumeArcaneCores(int amount) {
			if (amount <= 0) {
				return true;
			}
			Optional<Item> item = resolveOptionalItem(ARCANE_CORE_ID);
			return item.isPresent() && consumeItem(item.get(), amount);
		}

		@Override
		public void refundArcaneCores(int amount) {
			resolveOptionalItem(ARCANE_CORE_ID).ifPresent(item -> refundItem(item, amount));
		}
	}
}
