package com.magearena.spell;

import com.magearena.MageArena;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.gamerules.GameRules;

/** Interaction helpers from spec 06. Pure checks against tags and game rules. */
public final class SpellRules {
	public static final TagKey<EntityType<?>> NETHER_MOBS = tag("nether_mobs");
	public static final TagKey<EntityType<?>> BOSSES = tag("bosses");
	public static final TagKey<EntityType<?>> UNDEAD = TagKey.create(Registries.ENTITY_TYPE,
			Identifier.fromNamespaceAndPath("minecraft", "undead"));

	private SpellRules() {
	}

	private static TagKey<EntityType<?>> tag(String path) {
		return TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path));
	}

	/** Nether-native mobs from #mage_arena:nether_mobs (spec 06). Used for Fire Ball immunity later. */
	public static boolean isNetherMob(Entity entity) {
		return entity.getType().builtInRegistryHolder().is(NETHER_MOBS);
	}

	/** Bosses from #mage_arena:bosses (spec 06). */
	public static boolean isBoss(Entity entity) {
		return entity.getType().builtInRegistryHolder().is(BOSSES);
	}

	/** Undead mobs from vanilla #minecraft:undead (used by Divine Light). */
	public static boolean isUndead(Entity entity) {
		return entity.getType().builtInRegistryHolder().is(UNDEAD);
	}

	/**
	 * Whether a spell may damage this entity. Players are only damaged when the pvp game rule is on (spec 05).
	 * Other living entities are always valid targets here; boss and nether rules are per spell.
	 */
	public static boolean mayDamage(ServerLevel level, Entity target) {
		if (target instanceof ServerPlayer) {
			return level.getGameRules().get(GameRules.PVP);
		}
		return true;
	}
}
