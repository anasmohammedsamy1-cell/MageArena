package com.magearena.companion;

import com.magearena.MageArena;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

/**
 * Central registry for S16 player-owned companions and their summon/recall charms.
 *
 * <p>Intentionally registers <b>zero</b> natural biome spawns and zero dungeon
 * {@code spawn_overrides} (companions are player-crafted and player-owned only).
 */
public final class S16Companions {
	public static final Identifier GOLEM_COMPANION_ID = id("golem_companion");
	public static final Identifier MUSHROOM_MAN_COMPANION_ID = id("mushroom_man_companion");

	public static final Identifier GOLEM_CHARM_ID = id("golem_charm");
	public static final Identifier MUSHROOM_MAN_CHARM_ID = id("mushroom_man_charm");

	public static final EntityType<GolemCompanionEntity> GOLEM_COMPANION = FabricEntityType.Builder.createMob(
			GolemCompanionEntity::new, MobCategory.CREATURE, mob -> mob
					.defaultAttributes(GolemCompanionEntity::attributes))
			.sized(0.95F, 1.55F)
			.build(ResourceKey.create(Registries.ENTITY_TYPE, GOLEM_COMPANION_ID));

	public static final EntityType<MushroomManCompanionEntity> MUSHROOM_MAN_COMPANION = FabricEntityType.Builder.createMob(
			MushroomManCompanionEntity::new, MobCategory.CREATURE, mob -> mob
					.defaultAttributes(MushroomManCompanionEntity::attributes))
			.sized(0.70F, 1.05F)
			.build(ResourceKey.create(Registries.ENTITY_TYPE, MUSHROOM_MAN_COMPANION_ID));

	public static final Item GOLEM_CHARM = new CompanionCharmItem(
			CompanionType.GOLEM,
			new Item.Properties().setId(ResourceKey.create(Registries.ITEM, GOLEM_CHARM_ID)).stacksTo(1));

	public static final Item MUSHROOM_MAN_CHARM = new CompanionCharmItem(
			CompanionType.MUSHROOM_MAN,
			new Item.Properties().setId(ResourceKey.create(Registries.ITEM, MUSHROOM_MAN_CHARM_ID)).stacksTo(1));

	private static boolean registered;

	private S16Companions() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;

		Registry.register(BuiltInRegistries.ENTITY_TYPE, GOLEM_COMPANION_ID, GOLEM_COMPANION);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, MUSHROOM_MAN_COMPANION_ID, MUSHROOM_MAN_COMPANION);

		Registry.register(BuiltInRegistries.ITEM, GOLEM_CHARM_ID, GOLEM_CHARM);
		Registry.register(BuiltInRegistries.ITEM, MUSHROOM_MAN_CHARM_ID, MUSHROOM_MAN_CHARM);

		ServerEntityEvents.ENTITY_LOAD.register(CompanionService::onEntityLoad);
		UseEntityCallback.EVENT.register(CompanionService::onUseEntity);

		MageArena.LOGGER.debug("Registered S16 companions (no natural biome spawns)");
	}
}
