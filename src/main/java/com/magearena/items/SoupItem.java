package com.magearena.items;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Consumable Soup item (S11, spec 08). Works even at full hunger, stacks up to 3,
 * refreshes duration on re-drink, and returns an Empty Soup Bowl.
 */
public final class SoupItem extends Item {
	private final SoupRules.SoupType soupType;

	public SoupItem(SoupRules.SoupType soupType, Properties properties) {
		super(properties);
		this.soupType = soupType;
	}

	public SoupRules.SoupType soupType() {
		return soupType;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = sp.getItemInHand(hand);
		if (SoupService.drink(sl, sp, soupType)) {
			if (!sp.getAbilities().instabuild) {
				held.shrink(1);
				SoupService.giveEmptyBowl(sl, sp);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.FAIL;
	}
}
