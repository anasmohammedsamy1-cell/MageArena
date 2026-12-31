package com.magearena.npc;

import com.magearena.MageArena;
import com.google.common.collect.ImmutableSet;
import com.magearena.block.MageBlocks;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;

/** S14 villager profession and job-site registry entries for Minecraft 26.4. */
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
		PoiTypes.register(ARCANE_ALTAR_POI,
				ImmutableSet.copyOf(MageBlocks.ARCANE_ALTAR.getStateDefinition().getPossibleStates()), 1, 48);
		PoiTypes.register(SOUP_POT_POI,
				ImmutableSet.copyOf(MageBlocks.SOUP_POT.getStateDefinition().getPossibleStates()), 1, 48);
		Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, ARCANE_WIZARD,
				profession("mage_arena.profession.arcane_wizard", ARCANE_ALTAR_POI, sound(SoundEvents.BOOK_PAGE_TURN)));
		Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, SOUP_SWEETIE,
				profession("mage_arena.profession.soup_sweetie", SOUP_POT_POI, sound(SoundEvents.AMETHYST_BLOCK_CHIME)));
		ServerEntityEvents.ENTITY_LOAD.register(NpcVillagerService::onEntityLoad);
		UseEntityCallback.EVENT.register(NpcVillagerService::onUseEntity);
		MageArena.LOGGER.debug("Registered S14 villager professions and job sites");
	}

	private static SoundEvent sound(SoundEvent event) {
		return event;
	}

	private static SoundEvent sound(Holder<SoundEvent> event) {
		return event.value();
	}

	private static VillagerProfession profession(String nameKey, ResourceKey<PoiType> jobSite, SoundEvent workSound) {
		return new VillagerProfession(Component.translatable(nameKey),
				holder -> holder.is(jobSite), holder -> holder.is(jobSite),
				ImmutableSet.of(), ImmutableSet.of(), workSound, new Int2ObjectOpenHashMap<ResourceKey<TradeSet>>());
	}
}
