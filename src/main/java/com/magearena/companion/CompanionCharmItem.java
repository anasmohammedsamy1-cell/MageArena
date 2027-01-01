package com.magearena.companion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Reusable summon/teleport/recall charm item for S16 player-owned companions.
 *
 * <ul>
 *   <li>Right-click: deploys/summons the companion (or teleports the live one beside the owner).</li>
 *   <li>Sneak + right-click: recalls/stores the companion while preserving all XP and level.</li>
 * </ul>
 * The charm is never consumed, preventing accidental permanent loss or duplication loops.
 */
public class CompanionCharmItem extends Item {
	private final CompanionType companionType;

	public CompanionCharmItem(CompanionType companionType, Properties properties) {
		super(properties);
		this.companionType = companionType;
	}

	public CompanionType companionType() {
		return companionType;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		boolean recall = sp.isShiftKeyDown();
		if (recall) {
			CompanionService.interactCharm(sl, sp, this.companionType, true);
			sp.getCooldowns().addCooldown(sp.getItemInHand(hand), 10);
			return InteractionResult.SUCCESS;
		}
		AbstractCompanionEntity result = CompanionService.interactCharm(sl, sp, this.companionType, false);
		if (result == null) {
			return InteractionResult.FAIL;
		}
		sp.getCooldowns().addCooldown(sp.getItemInHand(hand), 10);
		return InteractionResult.SUCCESS;
	}
}
