package com.magearena.npc;

import com.magearena.MageArena;
import com.magearena.block.MageBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

import java.util.Set;

/** S14 villager profession and job-site registry entries. */
public final class NpcRegistrations {
	public static final Identifier ARCANE_ALTAR_POI_ID = id("arcane_altar");
	public static final Identifier SOUP_POT_POI_ID = id("soup_pot");
	public static final ResourceKey<PoiType> ARCANE_ALTAR_POI = ResourceKey.create(
			Registries.POINT_OF_INTEREST_TYPE, ARCANE_ALTAR_POI_ID);
	public static final ResourceKey<PoiType> SOUP_POT_POI = ResourceKey.create(
			Registries.POINT_OF_INTEREST_TYPE, SOUP_POT_POI_ID);

	public static final ResourceKey<VillagerProfession> ARCANE_WIZARD = professionKey("arcane_wizard");
	public static final ResourceKey<VillagerProfession> SOUP_SWEETIE = professionKey("soup_sweetie");

	private static boolean registered;

	private NpcRegistrations() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static ResourceKey<VillagerProfession> professionKey(String path) {
		return ResourceKey.create(Registries.VILLAGER_PROFESSION, id(path));
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		PoiTypes.register(BuiltInRegistries.POINT_OF_INTEREST_TYPE, ARCANE_ALTAR_POI,
				Set.of(MageBlocks.ARCANE_ALTAR.defaultBlockState()), 1, 48);
		PoiTypes.register(BuiltInRegistries.POINT_OF_INTEREST_TYPE, SOUP_POT_POI,
				Set.of(MageBlocks.SOUP_POT.defaultBlockState()), 1, 48);
		VillagerProfession.register(BuiltInRegistries.VILLAGER_PROFESSION, ARCANE_WIZARD,
				holder -> holder.is(ARCANE_ALTAR_POI), holder -> holder.is(ARCANE_ALTAR_POI),
				SoundEvents.LIBRARIAN_WORK);
		VillagerProfession.register(BuiltInRegistries.VILLAGER_PROFESSION, SOUP_SWEETIE,
				holder -> holder.is(SOUP_POT_POI), holder -> holder.is(SOUP_POT_POI),
				SoundEvents.BREWING_STAND_BREW);
		ServerEntityEvents.ENTITY_LOAD.register(NpcVillagerService::onEntityLoad);
		UseEntityCallback.EVENT.register(NpcVillagerService::onUseEntity);
		MageArena.LOGGER.debug("Registered S14 villager professions and job sites");
	}
}
