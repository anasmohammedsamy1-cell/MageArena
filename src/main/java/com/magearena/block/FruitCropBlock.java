package com.magearena.block;

import com.magearena.config.ConfigManager;
import com.magearena.items.FruitSchool;
import com.magearena.items.S11Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Slow-growing farmable crop block shared by all 7 Spell Essence Fruits (S11, spec 02.3).
 *
 * <p>Growth requires Mana Dust as fertilizer for practical speed; vanilla Bone Meal is rejected
 * so players cannot bypass the Mana Dust farming loop.
 */
public class FruitCropBlock extends Block {
	public static final int MAX_AGE = 3;
	public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);

	private static final VoxelShape[] SHAPES = new VoxelShape[]{
			Block.box(4.0, 0.0, 4.0, 12.0, 5.0, 12.0),
			Block.box(3.0, 0.0, 3.0, 13.0, 9.0, 13.0),
			Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0),
			Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0)
	};

	private final FruitSchool school;

	public FruitCropBlock(FruitSchool school, BlockBehaviour.Properties properties) {
		super(properties);
		this.school = school;
		this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
	}

	public FruitSchool school() {
		return school;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AGE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[Math.max(0, Math.min(MAX_AGE, state.getValue(AGE)))];
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return below.is(Blocks.FARMLAND)
				|| below.is(Blocks.GRASS_BLOCK)
				|| below.is(Blocks.DIRT)
				|| below.is(Blocks.PODZOL)
				|| below.is(Blocks.MOSS_BLOCK)
				|| below.is(Blocks.MYCELIUM)
				|| below.is(Blocks.MUD);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(AGE) < MAX_AGE;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int age = state.getValue(AGE);
		if (age >= MAX_AGE) {
			return;
		}
		if (level.getRawBrightness(pos, 0) < 7) {
			return;
		}
		double chance = ConfigManager.get().items.fruits.cropGrowthChance;
		if (random.nextDouble() < chance) {
			level.setBlock(pos, state.setValue(AGE, age + 1), 2);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(Items.BONE_MEAL)) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				sp.sendSystemMessage(Component.translatable("mage_arena.fruit.needs_mana_dust"));
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(S11Items.MANA_DUST)) {
			int age = state.getValue(AGE);
			if (age >= MAX_AGE) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide() && level instanceof ServerLevel sl) {
				int cost = Math.max(1, ConfigManager.get().items.fruits.manaDustPerFertilize);
				if (stack.getCount() < cost) {
					if (player instanceof ServerPlayer sp) {
						sp.sendSystemMessage(Component.translatable("mage_arena.fruit.not_enough_dust", cost));
					}
					return InteractionResult.SUCCESS;
				}
				int steps = Math.max(1, ConfigManager.get().items.fruits.manaDustGrowthSteps);
				int nextAge = Math.min(MAX_AGE, age + steps);
				sl.setBlock(pos, state.setValue(AGE, nextAge), 3);
				if (!player.getAbilities().instabuild) {
					stack.shrink(cost);
				}
				sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
						pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
						6, 0.25, 0.2, 0.25, 0.02);
				sl.playSound(null, pos, unwrap(SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.BLOCKS, 0.6F, 1.3F);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** Helper for harvesting mature fruit directly via right-click without destroying the plant. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		int age = state.getValue(AGE);
		if (age < MAX_AGE) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			ItemStack drop = new ItemStack(S11Items.fruitFor(school), 1);
			if (!sp.getInventory().add(drop)) {
				Block.popResourceFromFace(sl, pos, Direction.UP, drop);
			}
			sl.setBlock(pos, state.setValue(AGE, 1), 3);
			sl.playSound(null, pos, unwrap(SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES), SoundSource.BLOCKS, 0.9F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
