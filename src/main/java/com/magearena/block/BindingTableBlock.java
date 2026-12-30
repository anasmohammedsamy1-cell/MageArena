package com.magearena.block;

import com.magearena.binding.BindingResult;
import com.magearena.binding.BindingService;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.items.TornPages;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;

/**
 * Binding Table block (S12, spec 02.3 / 02.4 / 08).
 *
 * <p>Wraps the existing {@link BindingService} directly (no duplicated transaction logic):
 * right-clicking while holding a Torn Page permanently binds that spell (3 pages) or upgrades
 * it (II = 2 pages + 8 Mana Dust, III = 4 pages + 24 Mana Dust + 1 Arcane Core).
 */
public class BindingTableBlock extends Block {
	public BindingTableBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		Optional<String> spellIdOpt = TornPages.spellIdOf(held);
		if (spellIdOpt.isPresent()) {
			bindWithFeedback(sl, sp, pos, spellIdOpt.get());
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		MageArenaConfig.Binding cfg = ConfigManager.get().binding;
		sp.sendSystemMessage(Component.translatable("mage_arena.binding_table.hint",
				cfg.initialPages, cfg.level2Pages, cfg.level2ManaDust,
				cfg.level3Pages, cfg.level3ManaDust, cfg.level3ArcaneCores));
		return InteractionResult.SUCCESS;
	}

	/** Delegates atomically to {@link BindingService#bindFromInventory} and sends translated feedback. */
	public static BindingResult bindWithFeedback(ServerLevel level, ServerPlayer player, BlockPos pos, String spellId) {
		BindingResult result = BindingService.bindFromInventory(player, spellId);
		if (result != BindingResult.SUCCESS) {
			Component spellName = Component.translatable("mage_arena.spell." + spellId + ".name");
			MageArenaConfig.Binding cfg = ConfigManager.get().binding;
			switch (result) {
				case ALREADY_MAX_LEVEL -> player.sendSystemMessage(
						Component.translatable("mage_arena.binding.already_max", spellName));
				case INSUFFICIENT_PAGES -> player.sendSystemMessage(
						Component.translatable("mage_arena.binding.need_pages", spellName, cfg.initialPages, cfg.level2Pages, cfg.level3Pages));
				case INSUFFICIENT_MANA_DUST -> player.sendSystemMessage(
						Component.translatable("mage_arena.binding.need_dust", spellName));
				case INSUFFICIENT_ARCANE_CORE -> player.sendSystemMessage(
						Component.translatable("mage_arena.binding.need_core", spellName));
				case NOT_PAGE_SPELL, PAGE_TYPE_MISMATCH, INVALID_SPELL -> player.sendSystemMessage(
						Component.translatable("mage_arena.binding.invalid_page"));
				case CONCURRENT_TRANSACTION -> player.sendSystemMessage(
						Component.translatable("mage_arena.binding.busy"));
				default -> player.sendSystemMessage(Component.translatable("mage_arena.binding.unavailable"));
			}
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 0.85F);
		}
		return result;
	}
}
