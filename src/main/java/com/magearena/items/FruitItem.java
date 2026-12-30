package com.magearena.items;

import com.magearena.block.FruitCropBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spell Essence Fruit item (S11, spec 02.3; real eat animation added in the S11 feedback pass).
 *
 * <ul>
 *   <li>Right-click (standing): plays the vanilla eat animation. Consumption and the spell
 *       upgrade happen atomically in {@link #finishUsingItem} only if the use completes —
 *       releasing early, switching items, dying, disconnecting, or changing dimension consumes
 *       nothing. On completion exactly the required count (3 for I-&gt;II, 6 for II-&gt;III) is
 *       consumed across stacks and exactly one spell upgrades. Never exceeds III, never
 *       consumes excess fruit, and consumes 0 fruit if no eligible spell can be upgraded.
 *       Validation (eligible spell + sufficient fruit) runs BEFORE the animation starts, so a
 *       failed attempt shows an accurate translated message and never starts eating.</li>
 *   <li>Shift + right-click on valid soil: plants this fruit's slow-growing crop block.
 *       Shift-clicking never starts eating.</li>
 * </ul>
 *
 * <p>The {@code CONSUMABLE} component drives the vanilla use animation/duration. We deliberately
 * do NOT call {@code super.finishUsingItem}: the component's default implementation shrinks the
 * held stack by 1, which is wrong here — multi-stack exact consumption is applied instead, and
 * creative players consume nothing while still receiving the upgrade feedback.
 */
public final class FruitItem extends Item {
	/** Guards against duplicate/spurious completion callbacks for the same player in one tick. */
	private static final Map<UUID, Long> LAST_FINISH_TICK = new ConcurrentHashMap<>();

	private final FruitSchool school;

	public FruitItem(FruitSchool school, Properties properties) {
		super(properties.component(DataComponents.CONSUMABLE, Consumable.builder()
				.consumeSeconds(1.6F)
				.animation(ItemUseAnimation.EAT)
				.sound(SoundEvents.GENERIC_EAT)
				.build()));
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
		// Shift + right-click is planting (useOn); it must never start eating.
		if (player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		ItemStack held = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(held)) {
			return InteractionResult.FAIL;
		}
		if (level.isClientSide()) {
			// Client prediction: spell eligibility is server-only data (attachments are not
			// synced), so the client can only gate on the visible fruit count. The server
			// remains authoritative and sends the accurate failure message.
			if (!player.getAbilities().instabuild && countInInventory(player, this) < cheapestCost()) {
				return InteractionResult.FAIL;
			}
			return super.use(level, player, hand);
		}
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.FAIL;
		}
		// Server pre-validation BEFORE the animation starts: nothing is consumed and no
		// animation plays when the upgrade cannot be afforded or no spell is eligible.
		FruitSchool.UpgradeDecision decision = evaluate(sp, this);
		if (decision.status() == FruitSchool.UpgradeDecision.Status.UPGRADE) {
			return super.use(level, player, hand); // start eating; finishUsingItem applies atomically
		}
		sendFailureMessage(sp, this, decision);
		return InteractionResult.FAIL;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		// Live config value (the component carries the 1.6 s default used to start the use).
		float seconds = ConfigManager.get().items.fruits.eatConsumeSeconds;
		return Math.max(1, (int) (seconds * 20.0F));
	}

	/**
	 * Completion hook: runs ONLY when the eat animation finishes uninterrupted. Cancellation,
	 * item switch, death, disconnect, and dimension change route through releaseUsing instead,
	 * so nothing is ever consumed for an unfinished eat.
	 */
	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer sp)) {
			return stack;
		}
		long now = sl.getGameTime();
		Long last = LAST_FINISH_TICK.get(sp.getUUID());
		if (last != null && last.longValue() == now) {
			return stack; // duplicate callback in the same tick: already applied
		}
		LAST_FINISH_TICK.put(sp.getUUID(), now);
		// Re-validate at completion: fruit/spells may have changed during the eat. The held
		// stack is intentionally NOT shrunk by the component default (no super call); exact
		// multi-stack consumption happens inside applyUpgrade (creative consumes nothing).
		applyUpgradeNow(sl, sp, this);
		return stack;
	}

	/** Server-authoritative upgrade execution shared by eat completion and GameTests. */
	public static boolean tryConsumeUpgrade(ServerLevel level, ServerPlayer player, FruitItem fruitItem) {
		if (level == null || player == null || fruitItem == null) {
			return false;
		}
		return applyUpgradeNow(level, player, fruitItem);
	}

	private static boolean applyUpgradeNow(ServerLevel level, ServerPlayer player, FruitItem fruitItem) {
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
				boolean creative = player.getAbilities().instabuild;
				if (!creative && !consumeExact(player, fruitItem, decision.cost())) {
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
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
						player.getX(), player.getY() + 1.1, player.getZ(),
						14, 0.45, 0.45, 0.45, 0.05);
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
						player.getX(), player.getY() + 1.0, player.getZ(),
						8, 0.3, 0.4, 0.3, 0.04);
				return true;
			}
		}
		return false;
	}

	/** Pure pre-validation used before the eat animation starts (no messages, no consumption). */
	private static FruitSchool.UpgradeDecision evaluate(ServerPlayer player, FruitItem fruitItem) {
		var cfg = ConfigManager.get().items.fruits;
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		int count = countInInventory(player, fruitItem);
		return fruitItem.school().evaluateUpgrade(data.learnedSpells(), count, cfg.costLevel2, cfg.costLevel3);
	}

	private static void sendFailureMessage(ServerPlayer player, FruitItem fruitItem,
			FruitSchool.UpgradeDecision decision) {
		Component fruitName = Component.translatable("item.mage_arena." + fruitItem.school().id());
		switch (decision.status()) {
			case NO_LEARNED_SPELL ->
					player.sendSystemMessage(Component.translatable("mage_arena.fruit.no_spell", fruitName));
			case ALL_MAX_LEVEL ->
					player.sendSystemMessage(Component.translatable("mage_arena.fruit.all_max", fruitName));
			case INSUFFICIENT_FRUIT ->
					player.sendSystemMessage(Component.translatable("mage_arena.fruit.not_enough",
							decision.cost(), fruitName, countInInventory(player, fruitItem)));
			case UPGRADE -> {
				// Unreachable: callers only message on non-UPGRADE decisions.
			}
		}
	}

	private static int cheapestCost() {
		var cfg = ConfigManager.get().items.fruits;
		return Math.min(Math.max(0, cfg.costLevel2), Math.max(0, cfg.costLevel3));
	}

	private static int countInInventory(Player player, Item item) {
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
