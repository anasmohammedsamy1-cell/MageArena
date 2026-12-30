package com.magearena.items;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellRules;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Custom item implementations for the 10 S11 crafted tools (spec 08).
 * Kept strictly balanced below vanilla diamond gear and server-authoritative.
 */
public final class S11ToolItems {
	private S11ToolItems() {
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}

	private static EquipmentSlot slotFor(InteractionHand hand) {
		return hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
	}

	/** Excalibur: strong non-diamond relic blade with bonus damage against undead (handled in ToolManager.onAttackEntity). */
	public static final class ExcaliburItem extends Item {
		public ExcaliburItem(Properties properties) {
			super(properties);
		}
	}

	/** Walking Stick & Fungal Walking Stick: passive held movement speed + mild melee hit (handled in ToolManager). */
	public static final class WalkingStickItem extends Item {
		private final boolean fungal;

		public WalkingStickItem(boolean fungal, Properties properties) {
			super(properties);
			this.fungal = fungal;
		}

		public boolean isFungal() {
			return fungal;
		}
	}

	/** Boinger: bounces targets back and up on hit (handled in ToolManager.onAttackEntity). */
	public static final class BoingerItem extends Item {
		public BoingerItem(Properties properties) {
			super(properties);
		}
	}

	/** Ray of Shrink: reversible bounded scale reduction. */
	public static final class RayOfShrinkItem extends Item {
		public RayOfShrinkItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
				return InteractionResult.SUCCESS;
			}
			ItemStack stack = sp.getItemInHand(hand);
			if (sp.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
			double range = ToolRules.clampRange(cfg.rayOfShrinkRange, 3.0, 24.0);
			LivingEntity target = ToolManager.findTargetAlongRay(sl, sp, range);
			if (target == null) {
				sp.sendSystemMessage(Component.translatable("mage_arena.tool.no_target"));
				return InteractionResult.PASS;
			}
			if (SpellRules.isBoss(target)) {
				ToolManager.notifyBossImmune(sp, target);
				return InteractionResult.FAIL;
			}
			if (!SpellRules.mayDamage(sl, target)) {
				return InteractionResult.FAIL;
			}
			if (ToolManager.applyShrink(sl, target, cfg.rayOfShrinkScale, cfg.rayOfShrinkDurationSeconds)) {
				sp.getCooldowns().addCooldown(stack, ToolRules.secondsToTicks(cfg.rayOfShrinkCooldownSeconds));
				stack.hurtAndBreak(1, sp, slotFor(hand));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.FAIL;
		}
	}

	/** Levitator: range-capped temporary levitation beam. */
	public static final class LevitatorItem extends Item {
		public LevitatorItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
				return InteractionResult.SUCCESS;
			}
			ItemStack stack = sp.getItemInHand(hand);
			if (sp.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
			double range = ToolRules.clampRange(cfg.levitatorRange, 3.0, 24.0);
			LivingEntity target = ToolManager.findTargetAlongRay(sl, sp, range);
			if (target == null) {
				sp.sendSystemMessage(Component.translatable("mage_arena.tool.no_target"));
				return InteractionResult.PASS;
			}
			if (SpellRules.isBoss(target)) {
				ToolManager.notifyBossImmune(sp, target);
				return InteractionResult.FAIL;
			}
			if (!SpellRules.mayDamage(sl, target)) {
				return InteractionResult.FAIL;
			}
			int ticks = Math.max(20, ToolRules.secondsToTicks(cfg.levitatorDurationSeconds));
			target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, ticks, Math.max(0, cfg.levitatorAmplifier)));
			sl.playSound(null, target.blockPosition(), unwrap(SoundEvents.AMETHYST_BLOCK_RESONATE),
					SoundSource.PLAYERS, 0.85F, 1.4F);
			sp.getCooldowns().addCooldown(stack, ToolRules.secondsToTicks(cfg.levitatorCooldownSeconds));
			stack.hurtAndBreak(1, sp, slotFor(hand));
			return InteractionResult.SUCCESS;
		}
	}

	/** Throwing Stone: projectile that intercepts eligible Magic Missiles only. */
	public static final class ThrowingStoneItem extends Item {
		public ThrowingStoneItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
				return InteractionResult.SUCCESS;
			}
			ItemStack stack = sp.getItemInHand(hand);
			if (sp.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
			ToolManager.launchThrowingStone(sl, sp, sp.getEyePosition(), sp.getLookAngle());
			sp.getCooldowns().addCooldown(stack, ToolRules.secondsToTicks(cfg.throwingStoneCooldownSeconds));
			if (!sp.getAbilities().instabuild) {
				stack.shrink(1);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Bramble Spikes: deployable ~2 min hazard zone. */
	public static final class BrambleSpikesItem extends Item {
		public BrambleSpikesItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult useOn(UseOnContext context) {
			Level level = context.getLevel();
			Player player = context.getPlayer();
			if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.SUCCESS;
			}
			Vec3 center = Vec3.atBottomCenterOf(context.getClickedPos().above());
			if (ToolManager.deployBrambleSpikes(sl, sp, center)) {
				if (!sp.getAbilities().instabuild) {
					context.getItemInHand().shrink(1);
				}
				sp.sendSystemMessage(Component.translatable("mage_arena.tool.bramble_deployed"));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.FAIL;
		}
	}

	/** Spore Frog: bounded smoke bomb applying Blindness + Nausea. */
	public static final class SporeFrogItem extends Item {
		public SporeFrogItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
				return InteractionResult.SUCCESS;
			}
			ItemStack stack = sp.getItemInHand(hand);
			Vec3 target = sp.getEyePosition().add(sp.getLookAngle().normalize().scale(3.0));
			ToolManager.spawnSporeCloud(sl, sp, target);
			if (!sp.getAbilities().instabuild) {
				stack.shrink(1);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Frog Balloon: safe capped upward launch + Slow Falling glide (no infinite flight exploit). */
	public static final class FrogBalloonItem extends Item {
		public FrogBalloonItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
				return InteractionResult.SUCCESS;
			}
			ItemStack stack = sp.getItemInHand(hand);
			if (sp.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
			double up = ToolRules.clampFrogBalloonVelocity(cfg.frogBalloonUpwardVelocity);
			Vec3 vel = sp.getDeltaMovement();
			sp.setDeltaMovement(vel.x, Math.max(vel.y, up), vel.z);
			sp.syncVelocity = true;
			sp.resetFallDistance();
			int glideTicks = Math.max(20, ToolRules.secondsToTicks(cfg.frogBalloonSlowFallSeconds));
			sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, glideTicks, 0));
			sl.playSound(null, sp.blockPosition(), unwrap(SoundEvents.SLIME_JUMP),
					SoundSource.PLAYERS, 0.85F, 1.35F);
			sp.getCooldowns().addCooldown(stack, ToolRules.secondsToTicks(cfg.frogBalloonCooldownSeconds));
			stack.hurtAndBreak(1, sp, slotFor(hand));
			return InteractionResult.SUCCESS;
		}
	}
}
