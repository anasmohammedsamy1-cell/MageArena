package com.magearena.items;

import com.magearena.world.flag.CompassTargetService;
import com.magearena.world.flag.FlagChainMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A player-specific Mage Arena compass. The target is deliberately stored in the vanilla
 * {@link DataComponents#LODESTONE_TRACKER} component so the vanilla 32-frame compass item
 * model can animate it without a custom client renderer.
 *
 * <p>{@code tracked} is false: these are flag sites, not lodestone POIs, and vanilla must not
 * clear a target merely because no lodestone exists at its coordinates.</p>
 */
public final class MageCompassItem extends Item {
	private final boolean netherOnly;

	public MageCompassItem(Properties properties, boolean netherOnly) {
		super(properties);
		this.netherOnly = netherOnly;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		if (!(owner instanceof ServerPlayer player)) {
			return;
		}
		// Refresh immediately for a newly picked-up/created stack, then at most once per second
		// for the existing stack. No chunk, entity, or flag-site scan is performed here.
		if (!stack.has(DataComponents.LODESTONE_TRACKER) || level.getGameTime() % 20L == 0L) {
			refresh(stack, player);
		}
	}

	/** Updates both the renderer target and the player-facing hint from this player's progress. */
	public void refresh(ItemStack stack, ServerPlayer player) {
		if (stack == null || stack.isEmpty() || stack.getItem() != this || player == null) {
			return;
		}
		FlagChainMath.CompassResolution resolution = netherOnly
				? CompassTargetService.resolveNetherFlagCompass(player)
				: CompassTargetService.resolveFlagCompass(player);
		LodestoneTracker tracker = trackerFor(resolution);
		if (!Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), tracker)) {
			stack.set(DataComponents.LODESTONE_TRACKER, tracker);
		}
		ItemLore lore = loreFor(resolution);
		if (!Objects.equals(stack.get(DataComponents.LORE), lore)) {
			stack.set(DataComponents.LORE, lore);
		}
	}

	private static LodestoneTracker trackerFor(FlagChainMath.CompassResolution resolution) {
		if (resolution.status() == FlagChainMath.CompassResolution.Status.TRACKING
				|| resolution.status() == FlagChainMath.CompassResolution.Status.BEYOND_PORTAL) {
			ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION,
					Identifier.parse(resolution.targetDimensionId()));
			GlobalPos target = GlobalPos.of(dimension, new BlockPos(resolution.x(), resolution.y(), resolution.z()));
			return new LodestoneTracker(Optional.of(target), false);
		}
		// A present but empty tracker makes the vanilla model spin for unavailable, wrong-
		// dimension, and completed states instead of silently pointing at world spawn.
		return new LodestoneTracker(Optional.empty(), false);
	}

	private static ItemLore loreFor(FlagChainMath.CompassResolution resolution) {
		return switch (resolution.status()) {
			case TRACKING -> new ItemLore(List.of(Component.translatable(
					"mage_arena.compass.tracking", resolution.flagIndex(), resolution.x(), resolution.y(), resolution.z())));
			case BEYOND_PORTAL -> new ItemLore(List.of(
					Component.translatable("mage_arena.compass.beyond_portal"),
					Component.translatable("mage_arena.compass.tracking", resolution.flagIndex(),
							resolution.x(), resolution.y(), resolution.z())));
			case REQUIRES_NETHER -> new ItemLore(List.of(
					Component.translatable("mage_arena.compass.requires_nether")));
			case ALL_CAPTURED -> new ItemLore(List.of(
					Component.translatable("mage_arena.compass.all_captured")));
			case UNAVAILABLE -> new ItemLore(List.of(
					Component.translatable("mage_arena.compass.unavailable")));
		};
	}
}
