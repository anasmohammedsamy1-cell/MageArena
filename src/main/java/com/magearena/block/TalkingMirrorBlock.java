package com.magearena.block;

import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;

/**
 * Talking Mirror dungeon gate prop (spec 09).
 * Static interaction in S05; voice-phrase gate integration arrives in S14/S15.
 */
public class TalkingMirrorBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	public TalkingMirrorBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.7F, 1.0F);
		if (level.getServer() != null) {
			String dimId = level.dimension().identifier().toString();
			Optional<DungeonState> opt = MageArenaWorldData.get(level.getServer()).findDungeonByMirrorPos(dimId, pos);
			if (opt.isPresent()) {
				DungeonState d = opt.get();
				if (d.cleared() || FlagProgress.canEnter(serverPlayer, d.flagIndex())) {
					serverPlayer.sendSystemMessage(Component.translatable("mage_arena.mirror.open"));
				} else {
					Component prevName = Component.translatable(FlagDefinition.byIndex(d.flagIndex() - 1).nameKey());
					serverPlayer.sendSystemMessage(Component.translatable("mage_arena.mirror.locked", prevName));
				}
				return InteractionResult.SUCCESS;
			}
		}
		serverPlayer.sendSystemMessage(Component.translatable("mage_arena.mirror.static"));
		return InteractionResult.SUCCESS;
	}
}
