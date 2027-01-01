package com.magearena.mobs;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.world.item.ItemStack;

/**
 * Dispenser behavior shared by all S15 spawn eggs. MC 26.4 dispenser behaviors are data-driven: this type is
 * registered in {@code dispense_behavior_type}, listed in
 * {@code data/mage_arena/dispense_behavior/spawn_egg.json}, and selected by each egg item through
 * {@code Item.Properties#dispensed}.
 */
public final class MageSpawnEggDispenseBehavior implements DispenseBehavior {
	public static final MageSpawnEggDispenseBehavior INSTANCE = new MageSpawnEggDispenseBehavior();
	public static final MapCodec<MageSpawnEggDispenseBehavior> MAP_CODEC = MapCodec.unit(INSTANCE);

	private MageSpawnEggDispenseBehavior() {
	}

	@Override
	public DispenseResult execute(BlockSource source, ItemStack stack) {
		if (stack.getItem() instanceof MageSpawnEggItem<?> egg && egg.spawnFromDispenser(source, stack)) {
			return DispenseResult.success(stack);
		}
		return DispenseResult.failure();
	}

	@Override
	public MapCodec<MageSpawnEggDispenseBehavior> codec() {
		return MAP_CODEC;
	}
}
