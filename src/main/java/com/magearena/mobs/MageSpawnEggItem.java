package com.magearena.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Custom spawn egg item for S15 regular mobs matching the vanilla MC 26.4.1 spawn egg pipeline:
 * ground placement, fluid/water surface placement, world-border and collision checks,
 * {@link Mob#finalizeSpawn} with {@link EntitySpawnReason}, {@link GameEvent#ENTITY_PLACE},
 * {@link Stats#ITEM_USED}, dispenser support, Survival consumption, and Creative reuse.
 */
public class MageSpawnEggItem<T extends Mob> extends Item {
	private final Supplier<EntityType<T>> entityTypeSupplier;
	private final BiFunction<EntityType<T>, Level, T> factory;

	public MageSpawnEggItem(Supplier<EntityType<T>> entityTypeSupplier,
			BiFunction<EntityType<T>, Level, T> factory, Properties properties) {
		super(properties);
		this.entityTypeSupplier = entityTypeSupplier;
		this.factory = factory;
	}

	public EntityType<T> entityType() {
		return entityTypeSupplier.get();
	}

	/** Spawns the egg's mob using the full vanilla-equivalent initialization sequence. */
	public T spawnEntity(ServerLevel sl, Player player, BlockPos spawnPos,
			EntitySpawnReason reason, boolean alignYawToPlayer) {
		if (!sl.getWorldBorder().isWithinBounds(spawnPos)) {
			return null;
		}
		T mob = factory.apply(entityType(), sl);
		double x = spawnPos.getX() + 0.5;
		double y = spawnPos.getY();
		double z = spawnPos.getZ() + 0.5;
		mob.setPos(x, y, z);
		if (!sl.noCollision(mob)) {
			return null;
		}
		float yaw = (alignYawToPlayer && player != null)
				? player.getYRot() + 180.0F
				: sl.getRandom().nextFloat() * 360.0F;
		mob.setYRot(yaw);
		mob.yHeadRot = yaw;
		mob.yBodyRot = yaw;
		mob.finalizeSpawn(sl, sl.getCurrentDifficultyAt(spawnPos), reason, null);
		if (!sl.addFreshEntity(mob)) {
			return null;
		}
		sl.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		return mob;
	}

	/** Used by {@link MageSpawnEggDispenseBehavior}. Consumes one egg only when the mob really spawned. */
	public boolean spawnFromDispenser(BlockSource source, ItemStack stack) {
		Direction direction = source.state().getValue(DispenserBlock.FACING);
		BlockPos spawnPos = source.pos().relative(direction);
		T spawned = spawnEntity(source.level(), null, spawnPos, EntitySpawnReason.DISPENSER, false);
		if (spawned != null) {
			stack.shrink(1);
		}
		return spawned != null;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (!(level instanceof ServerLevel sl)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos clicked = context.getClickedPos();
		Direction face = context.getClickedFace();
		BlockState clickedState = sl.getBlockState(clicked);
		BlockPos spawnPos = clickedState.getCollisionShape(sl, clicked).isEmpty() ? clicked : clicked.relative(face);

		Player player = context.getPlayer();
		if (player != null && !sl.mayInteract(player, spawnPos)) {
			return InteractionResult.FAIL;
		}

		T spawned = spawnEntity(sl, player, spawnPos, EntitySpawnReason.SPAWN_ITEM_USE, true);
		if (spawned == null) {
			return InteractionResult.FAIL;
		}
		if (player != null) {
			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.getAbilities().instabuild) {
				context.getItemInHand().shrink(1);
			}
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel sl)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = hit.getBlockPos();
		if (sl.getBlockState(pos).getFluidState().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!sl.mayInteract(player, pos)) {
			return InteractionResult.FAIL;
		}
		T spawned = spawnEntity(sl, player, pos, EntitySpawnReason.SPAWN_ITEM_USE, true);
		if (spawned == null) {
			return InteractionResult.FAIL;
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		return InteractionResult.CONSUME;
	}
}
