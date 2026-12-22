package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.fireball.FireBallSpell;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Spell Book item (spec 04). Holding it in either hand makes the book active: that is the state
 * voice casting listens for (replaces the S02 "no GUI screen open" placeholder).
 * Crafting the Spell Book teaches the starter spell Fire Ball (S04).
 */
public final class SpellBook {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "spell_book");
	public static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, ID);
	public static final Item ITEM = new SpellBookItem(new Item.Properties().setId(KEY).stacksTo(1));

	private SpellBook() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, ID, ITEM);
	}

	/**
	 * Teaches the starter spell (Fire Ball, level I) when a player crafts the Spell Book.
	 * Preserves any existing higher level and stays idempotent if already learned.
	 */
	public static boolean teachStarterSpell(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		if (data.learnedSpells().containsKey(FireBallSpell.ID)) {
			return false;
		}
		player.setAttached(MageAttachments.PLAYER_DATA, data.withSpellLevel(FireBallSpell.ID, SpellLevel.I.number()));
		player.sendSystemMessage(Component.translatable("mage_arena.command.learn.done",
				Component.translatable("mage_arena.spell." + FireBallSpell.ID + ".name")));
		return true;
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
