package com.magearena.items;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Torn Page scroll item corresponding to exactly one page spell (S08, spec 02.4).
 *
 * <ul>
 *   <li>Right-clicking while holding a Spell Book loads 1 page into the book's scroll slot.</li>
 *   <li>Can also be cast directly by voice while held opposite the Spell Book.</li>
 *   <li>Three pages of the same spell can be permanently bound via {@code BindingService}.</li>
 * </ul>
 */
public final class TornPageItem extends Item {
	private final String spellId;

	public TornPageItem(String spellId, Properties properties) {
		super(properties);
		this.spellId = spellId;
	}

	public String spellId() {
		return spellId;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = serverPlayer.getItemInHand(hand);
		if (SpellBook.held(serverPlayer)) {
			if (ScrollSlotService.loadFromStack(serverPlayer, held)) {
				return InteractionResult.SUCCESS;
			}
		}
		serverPlayer.sendSystemMessage(Component.translatable("mage_arena.scroll.hold_book_hint",
				Component.translatable("mage_arena.spell." + spellId + ".name")));
		return InteractionResult.PASS;
	}
}
