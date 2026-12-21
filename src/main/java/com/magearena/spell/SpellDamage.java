package com.magearena.spell;

import com.magearena.MageArena;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

/** Custom spell damage types (spec 06). Data-driven types live in data/mage_arena/damage_type. */
public final class SpellDamage {
	public static final String MAGIC_FIRE = "magic_fire";
	public static final String MAGIC_FROST = "magic_frost";
	public static final String MAGIC_DARK = "magic_dark";
	public static final String MAGIC_LIGHT = "magic_light";
	public static final String MAGIC_LIGHTNING = "magic_lightning";

	private SpellDamage() {
	}

	/** Builds a damage source of one of the mod's damage types, attributed to the caster. */
	public static DamageSource source(ServerLevel level, String typeId, Entity attacker) {
		ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE,
				Identifier.fromNamespaceAndPath(MageArena.MOD_ID, typeId));
		Holder<DamageType> type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key);
		return new DamageSource(type, attacker);
	}
}
