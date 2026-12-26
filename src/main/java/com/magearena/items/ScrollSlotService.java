package com.magearena.items;

import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Optional;

/**
 * Server-authoritative Spell Book scroll-slot service (S08, spec 02.4).
 *
 * <p>A player can hold a single Torn Page either:
 * <ol>
 *   <li>Loaded into the Spell Book's persistent scroll slot ({@link PlayerMageData#scrollSlotSpell()}), or</li>
 *   <li>Held directly in the opposite hand while holding the Spell Book.</li>
 * </ol>
 *
 * <p>Loading/ejecting/consuming is synchronized per class so duplicate voice packets or double clicks
 * can never duplicate or double-consume a page. Held Spell Book stacks receive a lore line showing the
 * currently loaded scroll identity.
 */
public final class ScrollSlotService {
	private ScrollSlotService() {
	}

	/** Returns the spell id loaded in the player's Spell Book scroll slot, if any. */
	public static Optional<String> loadedSpell(ServerPlayer player) {
		if (player == null) {
			return Optional.empty();
		}
		String id = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).scrollSlotSpell();
		return (id == null || id.isEmpty()) ? Optional.empty() : Optional.of(id);
	}

	/**
	 * Loads 1 page from {@code pageStack} into the Spell Book scroll slot.
	 * If another page was already loaded, it is safely returned to the player's inventory first.
	 */
	public static synchronized boolean loadFromStack(ServerPlayer player, ItemStack pageStack) {
		if (player == null || pageStack == null || pageStack.isEmpty()) {
			return false;
		}
		Optional<String> spellOpt = TornPages.spellIdOf(pageStack);
		if (spellOpt.isEmpty()) {
			return false;
		}
		String spellId = spellOpt.get();
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		String previous = data.scrollSlotSpell();
		if (spellId.equals(previous)) {
			return false;
		}
		// Atomically decrement incoming page stack by exactly 1.
		pageStack.shrink(1);
		// Return any previously slotted page cleanly to the player so zero pages are lost.
		if (previous != null && !previous.isEmpty()) {
			returnPageItem(player, previous);
		}
		player.setAttached(MageAttachments.PLAYER_DATA, data.withScrollSlot(spellId));
		refreshBookLore(player, spellId);
		player.sendSystemMessage(Component.translatable("mage_arena.scroll.loaded",
				Component.translatable("mage_arena.spell." + spellId + ".name")));
		return true;
	}

	/** Ejects the currently loaded scroll back into the player's inventory as a real Torn Page item. */
	public static synchronized boolean eject(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		String current = data.scrollSlotSpell();
		if (current == null || current.isEmpty()) {
			return false;
		}
		player.setAttached(MageAttachments.PLAYER_DATA, data.withScrollSlot(""));
		refreshBookLore(player, "");
		returnPageItem(player, current);
		player.sendSystemMessage(Component.translatable("mage_arena.scroll.ejected",
				Component.translatable("mage_arena.spell." + current + ".name")));
		return true;
	}

	/** True when {@code player} has a usable single-use scroll for {@code spellId} (slotted OR opposite hand). */
	public static synchronized boolean hasScrollAvailable(ServerPlayer player, String spellId) {
		if (player == null || !TornPages.isPageSpell(spellId)) {
			return false;
		}
		if (spellId.equals(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).scrollSlotSpell())) {
			return true;
		}
		return isHoldingOppositePage(player, spellId);
	}

	/**
	 * Atomically consumes exactly 1 Torn Page for {@code spellId} (scroll slot first, then opposite hand).
	 * Returns false if no matching scroll was available.
	 */
	public static synchronized boolean consumeScroll(ServerPlayer player, String spellId) {
		if (player == null || !TornPages.isPageSpell(spellId)) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		if (spellId.equals(data.scrollSlotSpell())) {
			player.setAttached(MageAttachments.PLAYER_DATA, data.withScrollSlot(""));
			refreshBookLore(player, "");
			return true;
		}
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		if (SpellBook.is(main) && matchesPage(off, spellId)) {
			off.shrink(1);
			return true;
		}
		if (SpellBook.is(off) && matchesPage(main, spellId)) {
			main.shrink(1);
			return true;
		}
		return false;
	}

	/** Updates lore on any Spell Book held by {@code player} so the scroll slot visibly displays its spell identity. */
	public static void refreshBookLore(ServerPlayer player, String spellId) {
		ItemLore lore = (spellId == null || spellId.isEmpty())
				? new ItemLore(List.of(Component.translatable("mage_arena.scroll.slot_empty")))
				: new ItemLore(List.of(Component.translatable("mage_arena.scroll.slot_loaded",
						Component.translatable("mage_arena.spell." + spellId + ".name"))));
		if (SpellBook.is(player.getMainHandItem())) {
			player.getMainHandItem().set(DataComponents.LORE, lore);
		}
		if (SpellBook.is(player.getOffhandItem())) {
			player.getOffhandItem().set(DataComponents.LORE, lore);
		}
	}

	private static boolean isHoldingOppositePage(ServerPlayer player, String spellId) {
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		return (SpellBook.is(main) && matchesPage(off, spellId))
				|| (SpellBook.is(off) && matchesPage(main, spellId));
	}

	private static boolean matchesPage(ItemStack stack, String spellId) {
		return TornPages.spellIdOf(stack).map(spellId::equals).orElse(false);
	}

	private static void returnPageItem(ServerPlayer player, String spellId) {
		TornPages.forSpell(spellId).ifPresent(item -> {
			ItemStack returned = new ItemStack(item, 1);
			if (!player.getInventory().add(returned)) {
				ServerLevel level = (ServerLevel) player.level();
				ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), returned);
				level.addFreshEntity(entity);
			}
		});
	}
}
