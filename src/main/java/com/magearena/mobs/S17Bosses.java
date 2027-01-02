package com.magearena.mobs;

import com.magearena.MageArena;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Registers S17 Flag Dungeon 1 boss ({@code mage_arena:ancient_treant}).
 * Bosses NEVER register natural biome spawns; they are summoned by the dungeon engine.
 */
public final class S17Bosses {
	public static final Identifier ANCIENT_TREANT_ID =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "ancient_treant");

	public static final EntityType<AncientTreantEntity> ANCIENT_TREANT =
			FabricEntityType.Builder.createMob(
					AncientTreantEntity::new,
					MobCategory.MONSTER,
					mob -> mob.defaultAttributes(AncientTreantEntity::attributes))
					.sized(2.1F, 4.6F)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, ANCIENT_TREANT_ID));

	private static boolean registered;

	private S17Bosses() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		Registry.register(BuiltInRegistries.ENTITY_TYPE, ANCIENT_TREANT_ID, ANCIENT_TREANT);
	}
}
