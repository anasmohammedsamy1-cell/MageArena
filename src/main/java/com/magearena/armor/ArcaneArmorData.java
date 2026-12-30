package com.magearena.armor;

import com.magearena.MageArena;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Custom {@link DataComponentType} storing the Arcane Armor upgrade tier (0..5) on any armor piece (S12, spec 08).
 * Mirrors {@link com.magearena.items.SpellOrbItem}'s component registration pattern.
 */
public final class ArcaneArmorData {
	public static final Identifier TIER_COMPONENT_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "arcane_tier");
	public static final DataComponentType<Integer> ARCANE_TIER = DataComponentType.<Integer>builder()
			.persistent(Codec.INT)
			.networkSynchronized(ByteBufCodecs.VAR_INT)
			.build();

	private ArcaneArmorData() {
	}

	public static void registerComponent() {
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, TIER_COMPONENT_ID, ARCANE_TIER);
	}

	public static int tierOf(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}
		Integer value = stack.get(ARCANE_TIER);
		return value == null ? 0 : ArcaneArmorRules.clampTier(value);
	}

	/** Sets the Arcane tier on {@code stack} and enables the visible enchantment glint when tier &gt; 0. */
	public static void setTier(ItemStack stack, int tier) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		int clamped = ArcaneArmorRules.clampTier(tier);
		if (clamped <= 0) {
			stack.remove(ARCANE_TIER);
			stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
			return;
		}
		stack.set(ARCANE_TIER, clamped);
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
	}

	/** Classifies {@code stack} into its base vanilla armor tier via registry path. */
	public static ArcaneArmorRules.BaseArmorTier baseArmorOf(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return ArcaneArmorRules.BaseArmorTier.NONE;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id == null
				? ArcaneArmorRules.BaseArmorTier.NONE
				: ArcaneArmorRules.classifyArmorItemPath(id.getPath());
	}

	public static String romanTier(int tier) {
		return switch (ArcaneArmorRules.clampTier(tier)) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> "0";
		};
	}
}
