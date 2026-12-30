package com.magearena.npc;

import com.magearena.config.ConfigManager;
import com.magearena.items.CompassItems;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Data-only trade definitions shared with the later Gnome Peddler integration.
 *
 * <p>No entity, profession, or trade list is registered here. S14 supplies the NPC and chooses
 * stock/XP/price policy when it creates an offer; S13 owns the compass and emerald cost data.
 */
public final class GnomePeddlerTrades {
	private GnomePeddlerTrades() {
	}

	/** Creates one replacement-compass offer template without registering any Peddler behavior. */
	public static MerchantOffer replacementFlagCompass(int maxUses, int xp, float priceMultiplier) {
		int emeraldCost = ConfigManager.get().items.compasses.replacementFlagCompassEmeraldCost;
		return new MerchantOffer(
				new ItemCost(Items.EMERALD, emeraldCost),
				new ItemStack(CompassItems.FLAG_COMPASS),
				maxUses,
				xp,
				priceMultiplier);
	}
}
