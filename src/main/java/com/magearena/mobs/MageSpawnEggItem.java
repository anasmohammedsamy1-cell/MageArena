package com.magearena.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Custom spawn egg item for S15 regular mobs. Uses a direct factory instead of version-sensitive
 * vanilla SpawnEggItem constructors while spawning the exact registered EntityType cleanly.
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

		T mob = factory.apply(entityType(), sl);
		mob.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
		Player player = context.getPlayer();
		if (player != null) {
			mob.setYRot(player.getYRot() + 180.0F);
		}
		if (!sl.addFreshEntity(mob)) {
			return InteractionResult.FAIL;
		}
		if (player != null && !player.getAbilities().instabuild) {
			context.getItemInHand().shrink(1);
		}
		return InteractionResult.CONSUME;
	}
}
