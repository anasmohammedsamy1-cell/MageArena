package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.block.MageBlocks;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Registers the single authoritative Mage Arena Creative Mode Tab ({@code mage_arena:main}) using
 * MC 26.4.1 / Fabric API 0.170.0 {@link FabricCreativeModeTab}.
 *
 * <p>Both the Creative Tab and the browse-only Survival Catalogue read their ordered, duplicate-free
 * entries from {@link MageCatalogueModel#allEntries()} and {@link #stackFor(MageCatalogueModel.CatalogueEntry)}.
 */
public final class MageCreativeTab {
	public static final Identifier TAB_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "main");
	public static final ResourceKey<CreativeModeTab> TAB_KEY =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, TAB_ID);

	public static final CreativeModeTab TAB = FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.mage_arena.main"))
			.icon(() -> new ItemStack(SpellBook.ITEM))
			.displayItems((parameters, output) -> {
				for (ItemStack stack : buildOrderedStacks()) {
					output.accept(stack);
				}
			})
			.build();

	private MageCreativeTab() {
	}

	public static void register() {
		if (!BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(TAB_ID)) {
			Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, TAB);
		}
	}

	/** Builds fresh ordered, duplicate-free {@link ItemStack}s for every catalogue entry. */
	public static List<ItemStack> buildOrderedStacks() {
		List<ItemStack> stacks = new ArrayList<>(MageCatalogueModel.allEntries().size());
		Set<String> seenIds = new LinkedHashSet<>();
		for (MageCatalogueModel.CatalogueEntry entry : MageCatalogueModel.allEntries()) {
			if (!seenIds.add(entry.id())) {
				continue;
			}
			ItemStack stack = stackFor(entry);
			if (!stack.isEmpty()) {
				stacks.add(stack);
			}
		}
		return stacks;
	}

	/** Resolves the real registered {@link ItemStack} for a single catalogue entry. */
	public static ItemStack stackFor(MageCatalogueModel.CatalogueEntry entry) {
		if (entry == null) {
			return ItemStack.EMPTY;
		}
		if (entry.isSpellOrb()) {
			return SpellOrbItem.of(entry.spellId());
		}
		if (entry.category() == MageCatalogueModel.Category.TORN_PAGES) {
			return TornPages.forSpell(entry.spellId())
					.map(ItemStack::new)
					.orElse(ItemStack.EMPTY);
		}
		return switch (entry.id()) {
			case "spell_book" -> new ItemStack(SpellBook.ITEM);
			case "magic_ore" -> new ItemStack(MageBlocks.MAGIC_ORE_ITEM);
			case "mana_dust" -> new ItemStack(S11Items.MANA_DUST);
			case "flag_compass" -> new ItemStack(CompassItems.FLAG_COMPASS);
			case "nether_flag_compass" -> new ItemStack(CompassItems.NETHER_FLAG_COMPASS);
			case "arcane_core" -> new ItemStack(S11Items.ARCANE_CORE);
			case "toad" -> new ItemStack(S11Items.TOAD);
			case "empty_soup_bowl" -> new ItemStack(S11Items.EMPTY_SOUP_BOWL);
			case "excalibur_broken_hilt" -> new ItemStack(S11Items.EXCALIBUR_BROKEN_HILT);
			case "excalibur_blade" -> new ItemStack(S11Items.EXCALIBUR_BLADE);
			case "ember_berry" -> new ItemStack(S11Items.EMBER_BERRY);
			case "frostbloom" -> new ItemStack(S11Items.FROSTBLOOM);
			case "voidcap" -> new ItemStack(S11Items.VOIDCAP);
			case "stormleaf" -> new ItemStack(S11Items.STORMLEAF);
			case "dawnpetal" -> new ItemStack(S11Items.DAWNPETAL);
			case "stonebud" -> new ItemStack(S11Items.STONEBUD);
			case "wildroot" -> new ItemStack(S11Items.WILDROOT);
			case "log_soup" -> new ItemStack(S11Items.LOG_SOUP);
			case "rock_soup" -> new ItemStack(S11Items.ROCK_SOUP);
			case "crystal_soup" -> new ItemStack(S11Items.CRYSTAL_SOUP);
			case "mushroom_soup" -> new ItemStack(S11Items.MUSHROOM_SOUP);
			case "frog_soup" -> new ItemStack(S11Items.FROG_SOUP);
			case "excalibur" -> new ItemStack(S11Items.EXCALIBUR);
			case "walking_stick" -> new ItemStack(S11Items.WALKING_STICK);
			case "fungal_walking_stick" -> new ItemStack(S11Items.FUNGAL_WALKING_STICK);
			case "boinger" -> new ItemStack(S11Items.BOINGER);
			case "ray_of_shrink" -> new ItemStack(S11Items.RAY_OF_SHRINK);
			case "levitator" -> new ItemStack(S11Items.LEVITATOR);
			case "throwing_stone" -> new ItemStack(S11Items.THROWING_STONE);
			case "bramble_spikes" -> new ItemStack(S11Items.BRAMBLE_SPIKES);
			case "spore_frog" -> new ItemStack(S11Items.SPORE_FROG);
			case "frog_balloon" -> new ItemStack(S11Items.FROG_BALLOON);
			case "flag_altar" -> new ItemStack(MageBlocks.FLAG_ALTAR_ITEM);
			case "dungeon_chest" -> new ItemStack(MageBlocks.DUNGEON_CHEST_ITEM);
			case "talking_mirror" -> new ItemStack(MageBlocks.TALKING_MIRROR_ITEM);
			case "dungeon_note" -> new ItemStack(DungeonItems.DUNGEON_NOTE);
			default -> ItemStack.EMPTY;
		};
	}
}
