package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.spell.blink.BlinkSpell;
import com.magearena.spell.bubble.BubbleSpell;
import com.magearena.spell.darkblast.DarkBlastSpell;
import com.magearena.spell.divinelight.DivineLightSpell;
import com.magearena.spell.doom.DoomSpell;
import com.magearena.spell.rock.RockSpell;
import com.magearena.spell.thunderbolt.ThunderboltSpell;
import com.magearena.spell.wisp.WispSpell;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registers the S08 Torn Page scroll items (spec 02.4 / 05.2).
 * Later sessions (S09+) register the remaining 4 page spells through the same pattern.
 */
public final class TornPages {
	private static final int MAX_STACK = 16;

	public static final Identifier THUNDERBOLT_ID = id("torn_page_thunderbolt");
	public static final Identifier DARK_BLAST_ID = id("torn_page_dark_blast");
	public static final Identifier WISP_ID = id("torn_page_wisp");
	public static final Identifier ROCK_ID = id("torn_page_rock");
	public static final Identifier DIVINE_LIGHT_ID = id("torn_page_divine_light");
	public static final Identifier BLINK_ID = id("torn_page_blink");
	public static final Identifier DOOM_ID = id("torn_page_doom");
	public static final Identifier BUBBLE_ID = id("torn_page_bubble");

	public static final TornPageItem THUNDERBOLT = create(ThunderboltSpell.ID, THUNDERBOLT_ID);
	public static final TornPageItem DARK_BLAST = create(DarkBlastSpell.ID, DARK_BLAST_ID);
	public static final TornPageItem WISP = create(WispSpell.ID, WISP_ID);
	public static final TornPageItem ROCK = create(RockSpell.ID, ROCK_ID);
	public static final TornPageItem DIVINE_LIGHT = create(DivineLightSpell.ID, DIVINE_LIGHT_ID);
	public static final TornPageItem BLINK = create(BlinkSpell.ID, BLINK_ID);
	public static final TornPageItem DOOM = create(DoomSpell.ID, DOOM_ID);
	public static final TornPageItem BUBBLE = create(BubbleSpell.ID, BUBBLE_ID);

	private static final Map<String, TornPageItem> BY_SPELL = new LinkedHashMap<>();

	static {
		BY_SPELL.put(ThunderboltSpell.ID, THUNDERBOLT);
		BY_SPELL.put(DarkBlastSpell.ID, DARK_BLAST);
		BY_SPELL.put(WispSpell.ID, WISP);
		BY_SPELL.put(RockSpell.ID, ROCK);
		BY_SPELL.put(DivineLightSpell.ID, DIVINE_LIGHT);
		BY_SPELL.put(BlinkSpell.ID, BLINK);
		BY_SPELL.put(DoomSpell.ID, DOOM);
		BY_SPELL.put(BubbleSpell.ID, BUBBLE);
	}

	private TornPages() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static TornPageItem create(String spellId, Identifier itemId) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
		return new TornPageItem(spellId, new Item.Properties().setId(key).stacksTo(MAX_STACK));
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ITEM, THUNDERBOLT_ID, THUNDERBOLT);
		Registry.register(BuiltInRegistries.ITEM, DARK_BLAST_ID, DARK_BLAST);
		Registry.register(BuiltInRegistries.ITEM, WISP_ID, WISP);
		Registry.register(BuiltInRegistries.ITEM, ROCK_ID, ROCK);
		Registry.register(BuiltInRegistries.ITEM, DIVINE_LIGHT_ID, DIVINE_LIGHT);
		Registry.register(BuiltInRegistries.ITEM, BLINK_ID, BLINK);
		Registry.register(BuiltInRegistries.ITEM, DOOM_ID, DOOM);
		Registry.register(BuiltInRegistries.ITEM, BUBBLE_ID, BUBBLE);
	}

	public static Optional<TornPageItem> forSpell(String spellId) {
		if (spellId == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(BY_SPELL.get(spellId));
	}

	public static boolean isPageSpell(String spellId) {
		return spellId != null && BY_SPELL.containsKey(spellId);
	}

	public static Set<String> registeredSpellIds() {
		// Keep registration order: pity selection and tests must not depend on Set.copyOf's
		// unspecified iteration order.
		return Collections.unmodifiableSet(new LinkedHashSet<>(BY_SPELL.keySet()));
	}

	public static boolean isPage(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.getItem() instanceof TornPageItem;
	}

	public static Optional<String> spellIdOf(ItemStack stack) {
		if (stack != null && !stack.isEmpty() && stack.getItem() instanceof TornPageItem page) {
			return Optional.of(page.spellId());
		}
		return Optional.empty();
	}
}
