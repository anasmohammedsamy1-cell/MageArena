package com.magearena.mobs;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Safe sound lookup helpers for Minecraft 26.4.1, where constants such as
 * {@code SoundEvents.STONE_HIT} were removed or renamed.
 */
public final class MobSounds {
	private static final Identifier STONE_HIT_ID = Identifier.fromNamespaceAndPath("minecraft", "block.stone.hit");
	private static final Identifier DISPENSER_DISPENSE_ID = Identifier.fromNamespaceAndPath("minecraft", "block.dispenser.dispense");
	private static final Identifier DISPENSER_FAIL_ID = Identifier.fromNamespaceAndPath("minecraft", "block.dispenser.fail");

	private MobSounds() {
	}

	/** Resolves {@code minecraft:block.stone.hit} with a safe fallback. */
	public static SoundEvent stoneHit() {
		return resolve(STONE_HIT_ID);
	}

	/** Resolves {@code minecraft:block.dispenser.dispense} with a safe fallback. */
	public static SoundEvent dispenserDispense() {
		return resolve(DISPENSER_DISPENSE_ID);
	}

	/** Resolves {@code minecraft:block.dispenser.fail} with a safe fallback. */
	public static SoundEvent dispenserFail() {
		return resolve(DISPENSER_FAIL_ID);
	}

	private static SoundEvent resolve(Identifier id) {
		return BuiltInRegistries.SOUND_EVENT.getOptional(id)
				.orElseGet(() -> unwrap(SoundEvents.AMETHYST_BLOCK_CHIME));
	}

	private static SoundEvent unwrap(SoundEvent sound) {
		return sound;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
