package com.magearena.mobs;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Data-driven dispenser behavior for S15 {@link MageSpawnEggItem} eggs ({@code mage_arena:spawn_egg}).
 *
 * <p>Reuses {@link MageSpawnEggItem#spawnFromDispenser(BlockSource, ItemStack)} so world-border and
 * collision checks stay identical to manual egg use. On failed spawn, the egg is kept and the
 * dispenser failure sound plays.
 */
public final class MageSpawnEggDispenseBehavior implements DispenseBehavior {
	public static final MageSpawnEggDispenseBehavior INSTANCE = new MageSpawnEggDispenseBehavior();
	public static final MapCodec<MageSpawnEggDispenseBehavior> MAP_CODEC = MapCodec.unit(INSTANCE);

	private MageSpawnEggDispenseBehavior() {
	}

	@Override
	public DispenseResult execute(BlockSource source, ItemStack stack) {
		if (!(stack.getItem() instanceof MageSpawnEggItem<?> egg)) {
			playFail(source);
			return DispenseResult.FAIL;
		}
		if (egg.spawnFromDispenser(source, stack)) {
			source.level().playSound(null, source.pos(), MobSounds.dispenserDispense(),
					SoundSource.BLOCKS, 1.0F, 1.0F);
			return DispenseResult.SUCCESS;
		}
		playFail(source);
		return DispenseResult.FAIL;
	}

	private static void playFail(BlockSource source) {
		source.level().playSound(null, source.pos(), MobSounds.dispenserFail(),
				SoundSource.BLOCKS, 1.0F, 1.2F);
	}

	@Override
	public MapCodec<? extends DispenseBehavior> codec() {
		return MAP_CODEC;
	}
}
