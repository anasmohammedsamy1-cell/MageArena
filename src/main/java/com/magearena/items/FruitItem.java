package com.magearena.items;

import com.magearena.block.FruitCropBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Spell Essence Fruit item (S11, spec 02.3).
 *
 * <ul>
 *   <li>Right-click (standing): eats exact required count (3 for I-&gt;II, 6 for II-&gt;III) to upgrade
 *       one learned spell of this fruit's school. Never exceeds III, never consumes excess fruit,
 *       and consumes 0 fruit if no eligible spell can be upgraded.</li>
 *   <li>Shift + right-click on valid soil: plants this fruit's slow-growing crop block.</li>
 * </ul>
 */
public final class FruitItem extends Item {
	private final FruitSchool school;

	public FruitItem(FruitSchool school, Properties properties) {
		super(properties);
		this.school = school;
	}

	public FruitSchool school() {
		return school;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		Level level = context.getLevel();
		BlockPos targetPos = context.getClickedPos().above();
		BlockState cropState = MageBlocks.fruitCropFor(school).defaultBlockState().setValue(FruitCropBlock.AGE, 0);
		if (!level.getBlockState(targetPos).canBeReplaced() || !cropState.canSurvive(level, targetPos)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			level.setBlock(targetPos, cropState, 3);
			if (!player.getAbilities().instabuild) {
				context.getItemInHand().shrink(1);
			}
			level.playSound(null, targetPos, unwrap(SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES),
					SoundSource.BLOCKS, 0.7F, 0.85F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
			return InteractionResult.SUCCESS;
		}
		if (sp.getCooldowns().isOnCooldown(sp.getItemInHand(hand))) {
			return InteractionResult.FAIL;
		}
		return tryConsumeUpgrade(sl, sp, this) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
	}

	/** Server-authoritative upgrade execution shared by player interaction and GameTests. */
	public static boolean tryConsumeUpgrade(ServerLevel level, ServerPlayer player, FruitItem fruitItem) {
		if (level == null || player == null || fruitItem == null) {
			return false;
		}
		var cfg = ConfigManager.get().items.fruits;
		FruitSchool school = fruitItem.school();
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		int count = countInInventory(player, fruitItem);
		FruitSchool.UpgradeDecision decision = school.evaluateUpgrade(
				data.learnedSpells(), count, cfg.costLevel2, cfg.costLevel3);
		Component fruitName = Component.translatable("item.mage_arena." + school.id());
		switch (decision.status()) {
			case NO_LEARNED_SPELL -> {
				player.sendSystemMessage(Component.translatable("mage_arena.fruit.no_spell", fruitName));
				return false;
			}
			case ALL_MAX_LEVEL -> {
				player.sendSystemMessage(Component.translatable("mage_arena.fruit.all_max", fruitName));
				return false;
			}
			case INSUFFICIENT_FRUIT -> {
				player.sendSystemMessage(Component.translatable("mage_arena.fruit.not_enough",
						decision.cost(), fruitName, count));
				return false;
			}
			case UPGRADE -> {
				if (!consumeExact(player, fruitItem, decision.cost())) {
					return false;
				}
				player.setAttached(MageAttachments.PLAYER_DATA,
						data.withSpellLevel(decision.spellId(), decision.toLevel()));
				int cd = Math.max(0, cfg.eatCooldownTicks);
				if (cd > 0) {
					player.getCooldowns().addCooldown(new ItemStack(fruitItem), cd);
				}
				Component spellName = Component.translatable("mage_arena.spell." + decision.spellId() + ".name");
				Component levelName = Component.translatable("mage_arena.spell.level." + decision.toLevel());
				player.sendSystemMessage(Component.translatable("mage_arena.fruit.upgraded",
						spellName, levelName, decision.cost(), fruitName));
				level.playSound(null, player.blockPosition(),
						unwrap(SoundEvents.PLAYER_LEVELUP), SoundSource.PLAYERS, 0.7F, 1.25F);
				return true;
			}
		}
		return false;
	}

	private static int countInInventory(ServerPlayer player, Item item) {
		Inventory inv = player.getInventory();
		int total = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static boolean consumeExact(ServerPlayer player, Item item, int amount) {
		if (countInInventory(player, item) < amount) {
			return false;
		}
		Inventory inv = player.getInventory();
		int remaining = amount;
		for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				int take = Math.min(remaining, stack.getCount());
				stack.shrink(take);
				remaining -= take;
			}
		}
		return remaining == 0;
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
