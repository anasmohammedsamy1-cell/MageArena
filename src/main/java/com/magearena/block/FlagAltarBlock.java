package com.magearena.block;

import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.flag.FlagDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;

/**
 * Dungeon Flag Altar block. Transitions through {@code RISE_STAGE} 0..3 and {@code ACTIVE=true}
 * when the dungeon boss is defeated and the flag rises.
 */
public class FlagAltarBlock extends Block {
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
	public static final IntegerProperty RISE_STAGE = IntegerProperty.create("rise_stage", 0, 3);

	public FlagAltarBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(ACTIVE, false)
				.setValue(RISE_STAGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ACTIVE, RISE_STAGE);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		String dimId = serverLevel.dimension().identifier().toString();
		Optional<DungeonState> opt = MageArenaWorldData.get(serverLevel.getServer()).findDungeonByAltarPos(dimId, pos);
		if (opt.isPresent()) {
			DungeonState d = opt.get();
			Component flagName = Component.translatable(FlagDefinition.byIndex(d.flagIndex()).nameKey());
			if (d.cleared()) {
				serverPlayer.sendSystemMessage(Component.translatable("mage_arena.altar.captured", flagName));
			} else {
				serverPlayer.sendSystemMessage(Component.translatable("mage_arena.altar.sealed",
						flagName, d.clearedSealCount(), d.totalSealCount()));
			}
		} else {
			serverPlayer.sendSystemMessage(Component.translatable(
					state.getValue(ACTIVE) ? "mage_arena.altar.dormant_active" : "mage_arena.altar.dormant"));
		}
		return InteractionResult.SUCCESS;
	}
}
