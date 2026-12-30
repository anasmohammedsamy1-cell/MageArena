package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** S13 Flag Compass and Nether Flag Compass registration and stack helpers. */
public final class CompassItems {
	public static final Identifier FLAG_COMPASS_ID = id("flag_compass");
	public static final Identifier NETHER_FLAG_COMPASS_ID = id("nether_flag_compass");

	public static final MageCompassItem FLAG_COMPASS = compass(FLAG_COMPASS_ID, false);
	public static final MageCompassItem NETHER_FLAG_COMPASS = compass(NETHER_FLAG_COMPASS_ID, true);

	private CompassItems() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static MageCompassItem compass(Identifier itemId, boolean netherOnly) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
		return new MageCompassItem(new Item.Properties().setId(key).stacksTo(1), netherOnly);
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, FLAG_COMPASS_ID, FLAG_COMPASS);
		Registry.register(BuiltInRegistries.ITEM, NETHER_FLAG_COMPASS_ID, NETHER_FLAG_COMPASS);
	}

	public static ItemStack flagCompass() {
		return new ItemStack(FLAG_COMPASS);
	}

	public static ItemStack netherFlagCompass() {
		return new ItemStack(NETHER_FLAG_COMPASS);
	}

	/** Prepares a compass for its new owner before it enters an inventory or drops as loot. */
	public static void refresh(ItemStack stack, ServerPlayer player) {
		if (stack != null && stack.getItem() instanceof MageCompassItem compass) {
			compass.refresh(stack, player);
		}
	}

	/** Refreshes carried compasses after a progress or dimension change without a world scan. */
	public static void refreshPlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			refresh(player.getInventory().getItem(slot), player);
		}
	}
}
