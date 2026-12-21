package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Spell Book item (spec 04). Holding it in either hand makes the book active: that is the state
 * voice casting listens for (replaces the S02 "no GUI screen open" placeholder).
 */
public final class SpellBook {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "spell_book");
	public static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, ID);
	public static final Item ITEM = new Item(new Item.Properties().setId(KEY).stacksTo(1));

	private SpellBook() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, ID, ITEM);
	}

	/** True when the stack is a Spell Book. */
	public static boolean is(ItemStack stack) {
		return !stack.isEmpty() && stack.is(ITEM);
	}

	/** True when the player holds a Spell Book in the main hand or the off hand. */
	public static boolean held(Player player) {
		return player != null && (is(player.getMainHandItem()) || is(player.getOffhandItem()));
	}
}
