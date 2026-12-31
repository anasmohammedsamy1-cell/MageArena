package com.magearena.block;

import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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

/** Talking Mirror dungeon gate prop with right-click and optional voice interactions. */
public class TalkingMirrorBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final double VOICE_RANGE = 6.0;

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
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		respond(serverPlayer, serverLevel, pos);
		return InteractionResult.SUCCESS;
	}

	/** Finds the closest real mirror within voice range, without changing gate state. */
	public static Optional<BlockPos> findNearbyMirror(ServerPlayer player, ServerLevel level) {
		BlockPos center = player.blockPosition();
		int radius = (int) Math.ceil(VOICE_RANGE);
		BlockPos nearest = null;
		double nearestDistance = VOICE_RANGE * VOICE_RANGE;
		for (int x = -radius; x <= radius; x++) {
			for (int y = -radius; y <= radius; y++) {
				for (int z = -radius; z <= radius; z++) {
					BlockPos pos = center.offset(x, y, z);
					if (!(level.getBlockState(pos).getBlock() instanceof TalkingMirrorBlock)) {
						continue;
					}
					double distance = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
					if (distance <= nearestDistance) {
						nearestDistance = distance;
						nearest = pos;
					}
				}
			}
		}
		return Optional.ofNullable(nearest);
	}

	/** Handles the optional non-spell voice phrase only for a real nearby mirror. */
	public static boolean handleVoice(ServerPlayer player, ServerLevel level) {
		Optional<BlockPos> mirror = findNearbyMirror(player, level);
		if (mirror.isEmpty()) {
			return false;
		}
		respond(player, level, mirror.get());
		return true;
	}

	/** Shared gate/lore response; no progress or unlock is granted by this method. */
	public static void respond(ServerPlayer player, ServerLevel level, BlockPos pos) {
		level.playSound(null, pos, unwrap(SoundEvents.AMETHYST_BLOCK_RESONATE), SoundSource.BLOCKS, 0.7F, 1.0F);
		String dimId = level.dimension().identifier().toString();
		Optional<DungeonState> opt = MageArenaWorldData.get(level.getServer()).findDungeonByMirrorPos(dimId, pos);
		if (opt.isPresent()) {
			DungeonState d = opt.get();
			if (d.cleared() || FlagProgress.canEnter(player, d.flagIndex())) {
				player.sendSystemMessage(Component.translatable("mage_arena.mirror.open"));
			} else {
				Component prevName = Component.translatable(FlagDefinition.byIndex(d.flagIndex() - 1).nameKey());
				player.sendSystemMessage(Component.translatable("mage_arena.mirror.locked", prevName));
			}
			return;
		}
		player.sendSystemMessage(Component.translatable("mage_arena.mirror.lore"));
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
