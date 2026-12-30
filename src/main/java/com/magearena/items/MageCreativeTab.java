package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * The dedicated "Mage Arena" Creative Mode tab (S11 feedback pass).
 *
 * <p>One centralized registration path: every registered {@code mage_arena} item (including
 * block items) is enumerated through {@link MageItemCatalogue#orderedItems()}, so the tab
 * always matches the Survival catalogue and needs no per-item maintenance. Registration is
 * common code (the tab registry is synced), keeping dedicated servers compatible; the
 * display-items generator only runs on the client when the tab is opened.
 */
public final class MageCreativeTab {
	public static final Identifier TAB_ID =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "mage_arena");

	public static CreativeModeTab TAB;

	private MageCreativeTab() {
	}

	public static void register() {
		// Vanilla builder in common code: Fabric's creative-tab module is not visible to the
		// common compile classpath on 26.4.1, and 26.4.1 tolerates duplicate (row, column)
		// slots (tabs paginate in the navigation bar), so Row.TOP/0 is safe on both sides.
		TAB = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
				.title(Component.translatable("itemGroup.mage_arena.main"))
				.icon(() -> new ItemStack(SpellBook.ITEM))
				.displayItems((parameters, output) -> {
					for (net.minecraft.world.item.Item item : MageItemCatalogue.orderedItems()) {
						output.accept(item);
					}
				})
				.build();
		Registry.register(net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB, TAB_ID, TAB);
	}
}
