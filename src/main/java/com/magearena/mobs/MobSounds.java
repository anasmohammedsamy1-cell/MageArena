package com.magearena.mobs;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Vanilla block sounds for mobs. MC 26.4 removed the generated block-sound constants from {@code SoundEvents},
 * so they are resolved by registry id (same pattern as {@code ToolManager.vanillaSound}).
 */
final class MobSounds {
	private MobSounds() {
	}

	/** {@code minecraft:block.stone.hit}; falls back to an unregistered event with the same id. */
	static SoundEvent stoneHit() {
		Identifier id = Identifier.fromNamespaceAndPath("minecraft", "block.stone.hit");
		return BuiltInRegistries.SOUND_EVENT.getOptional(id)
				.orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
	}
}
