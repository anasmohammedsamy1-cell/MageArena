package com.magearena.items;

import com.magearena.MageArena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.Map;

/**
 * Central registry for all S11 items: materials, Spell Orb, 7 Spell Essence Fruits,
 * Empty Soup Bowl, 5 Soups, Excalibur components, and 10 crafted tools (spec 08).
 */
public final class S11Items {
	// Materials
	public static final Identifier MANA_DUST_ID = id("mana_dust");
	public static final Identifier ARCANE_CORE_ID = id("arcane_core");
	public static final Identifier TOAD_ID = id("toad");
	public static final Identifier EMPTY_SOUP_BOWL_ID = id("empty_soup_bowl");
	public static final Identifier SPELL_ORB_ID = id("spell_orb");
	public static final Identifier EXCALIBUR_BROKEN_HILT_ID = id("excalibur_broken_hilt");
	public static final Identifier EXCALIBUR_BLADE_ID = id("excalibur_blade");

	public static final Item MANA_DUST = simple(MANA_DUST_ID, 64);
	public static final Item ARCANE_CORE = simple(ARCANE_CORE_ID, 16);
	public static final Item TOAD = simple(TOAD_ID, 16);
	public static final Item EMPTY_SOUP_BOWL = simple(EMPTY_SOUP_BOWL_ID, 16);
	public static final Item SPELL_ORB = new SpellOrbItem(props(SPELL_ORB_ID, 1));
	public static final Item EXCALIBUR_BROKEN_HILT = simple(EXCALIBUR_BROKEN_HILT_ID, 1);
	public static final Item EXCALIBUR_BLADE = simple(EXCALIBUR_BLADE_ID, 1);

	// 7 Spell Essence Fruits
	public static final Identifier EMBER_BERRY_ID = id("ember_berry");
	public static final Identifier FROSTBLOOM_ID = id("frostbloom");
	public static final Identifier VOIDCAP_ID = id("voidcap");
	public static final Identifier STORMLEAF_ID = id("stormleaf");
	public static final Identifier DAWNPETAL_ID = id("dawnpetal");
	public static final Identifier STONEBUD_ID = id("stonebud");
	public static final Identifier WILDROOT_ID = id("wildroot");

	public static final FruitItem EMBER_BERRY = fruit(EMBER_BERRY_ID, FruitSchool.EMBER_BERRY);
	public static final FruitItem FROSTBLOOM = fruit(FROSTBLOOM_ID, FruitSchool.FROSTBLOOM);
	public static final FruitItem VOIDCAP = fruit(VOIDCAP_ID, FruitSchool.VOIDCAP);
	public static final FruitItem STORMLEAF = fruit(STORMLEAF_ID, FruitSchool.STORMLEAF);
	public static final FruitItem DAWNPETAL = fruit(DAWNPETAL_ID, FruitSchool.DAWNPETAL);
	public static final FruitItem STONEBUD = fruit(STONEBUD_ID, FruitSchool.STONEBUD);
	public static final FruitItem WILDROOT = fruit(WILDROOT_ID, FruitSchool.WILDROOT);

	private static final Map<FruitSchool, FruitItem> FRUITS_BY_SCHOOL = new EnumMap<>(FruitSchool.class);

	// 5 Soups
	public static final Identifier LOG_SOUP_ID = id("log_soup");
	public static final Identifier ROCK_SOUP_ID = id("rock_soup");
	public static final Identifier CRYSTAL_SOUP_ID = id("crystal_soup");
	public static final Identifier MUSHROOM_SOUP_ID = id("mushroom_soup");
	public static final Identifier FROG_SOUP_ID = id("frog_soup");

	public static final SoupItem LOG_SOUP = soup(LOG_SOUP_ID, SoupRules.SoupType.LOG);
	public static final SoupItem ROCK_SOUP = soup(ROCK_SOUP_ID, SoupRules.SoupType.ROCK);
	public static final SoupItem CRYSTAL_SOUP = soup(CRYSTAL_SOUP_ID, SoupRules.SoupType.CRYSTAL);
	public static final SoupItem MUSHROOM_SOUP = soup(MUSHROOM_SOUP_ID, SoupRules.SoupType.MUSHROOM);
	public static final SoupItem FROG_SOUP = soup(FROG_SOUP_ID, SoupRules.SoupType.FROG);

	// 10 Crafted Tools
	public static final Identifier EXCALIBUR_ID = id("excalibur");
	public static final Identifier WALKING_STICK_ID = id("walking_stick");
	public static final Identifier FUNGAL_WALKING_STICK_ID = id("fungal_walking_stick");
	public static final Identifier BOINGER_ID = id("boinger");
	public static final Identifier RAY_OF_SHRINK_ID = id("ray_of_shrink");
	public static final Identifier LEVITATOR_ID = id("levitator");
	public static final Identifier THROWING_STONE_ID = id("throwing_stone");
	public static final Identifier BRAMBLE_SPIKES_ID = id("bramble_spikes");
	public static final Identifier SPORE_FROG_ID = id("spore_frog");
	public static final Identifier FROG_BALLOON_ID = id("frog_balloon");

	public static final Item EXCALIBUR = new S11ToolItems.ExcaliburItem(props(EXCALIBUR_ID, 1).durability(750));
	public static final Item WALKING_STICK = new S11ToolItems.WalkingStickItem(false, props(WALKING_STICK_ID, 1).durability(220));
	public static final Item FUNGAL_WALKING_STICK = new S11ToolItems.WalkingStickItem(true, props(FUNGAL_WALKING_STICK_ID, 1).durability(260));
	public static final Item BOINGER = new S11ToolItems.BoingerItem(props(BOINGER_ID, 1).durability(180));
	public static final Item RAY_OF_SHRINK = new S11ToolItems.RayOfShrinkItem(props(RAY_OF_SHRINK_ID, 1).durability(120));
	public static final Item LEVITATOR = new S11ToolItems.LevitatorItem(props(LEVITATOR_ID, 1).durability(120));
	public static final Item THROWING_STONE = new S11ToolItems.ThrowingStoneItem(props(THROWING_STONE_ID, 16));
	public static final Item BRAMBLE_SPIKES = new S11ToolItems.BrambleSpikesItem(props(BRAMBLE_SPIKES_ID, 8));
	public static final Item SPORE_FROG = new S11ToolItems.SporeFrogItem(props(SPORE_FROG_ID, 8));
	public static final Item FROG_BALLOON = new S11ToolItems.FrogBalloonItem(props(FROG_BALLOON_ID, 1).durability(100));

	static {
		FRUITS_BY_SCHOOL.put(FruitSchool.EMBER_BERRY, EMBER_BERRY);
		FRUITS_BY_SCHOOL.put(FruitSchool.FROSTBLOOM, FROSTBLOOM);
		FRUITS_BY_SCHOOL.put(FruitSchool.VOIDCAP, VOIDCAP);
		FRUITS_BY_SCHOOL.put(FruitSchool.STORMLEAF, STORMLEAF);
		FRUITS_BY_SCHOOL.put(FruitSchool.DAWNPETAL, DAWNPETAL);
		FRUITS_BY_SCHOOL.put(FruitSchool.STONEBUD, STONEBUD);
		FRUITS_BY_SCHOOL.put(FruitSchool.WILDROOT, WILDROOT);
	}

	private S11Items() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static Item.Properties props(Identifier itemId, int maxStack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
		return new Item.Properties().setId(key).stacksTo(maxStack);
	}

	private static Item simple(Identifier itemId, int maxStack) {
		return new Item(props(itemId, maxStack));
	}

	private static FruitItem fruit(Identifier itemId, FruitSchool school) {
		return new FruitItem(school, props(itemId, 64));
	}

	private static SoupItem soup(Identifier itemId, SoupRules.SoupType type) {
		return new SoupItem(type, props(itemId, 4));
	}

	public static FruitItem fruitFor(FruitSchool school) {
		return FRUITS_BY_SCHOOL.get(school);
	}

	public static void register() {
		SpellOrbItem.registerComponent();

		// Materials & components
		reg(MANA_DUST_ID, MANA_DUST);
		reg(ARCANE_CORE_ID, ARCANE_CORE);
		reg(TOAD_ID, TOAD);
		reg(EMPTY_SOUP_BOWL_ID, EMPTY_SOUP_BOWL);
		reg(SPELL_ORB_ID, SPELL_ORB);
		reg(EXCALIBUR_BROKEN_HILT_ID, EXCALIBUR_BROKEN_HILT);
		reg(EXCALIBUR_BLADE_ID, EXCALIBUR_BLADE);

		// Fruits
		reg(EMBER_BERRY_ID, EMBER_BERRY);
		reg(FROSTBLOOM_ID, FROSTBLOOM);
		reg(VOIDCAP_ID, VOIDCAP);
		reg(STORMLEAF_ID, STORMLEAF);
		reg(DAWNPETAL_ID, DAWNPETAL);
		reg(STONEBUD_ID, STONEBUD);
		reg(WILDROOT_ID, WILDROOT);

		// Soups
		reg(LOG_SOUP_ID, LOG_SOUP);
		reg(ROCK_SOUP_ID, ROCK_SOUP);
		reg(CRYSTAL_SOUP_ID, CRYSTAL_SOUP);
		reg(MUSHROOM_SOUP_ID, MUSHROOM_SOUP);
		reg(FROG_SOUP_ID, FROG_SOUP);

		// Tools
		reg(EXCALIBUR_ID, EXCALIBUR);
		reg(WALKING_STICK_ID, WALKING_STICK);
		reg(FUNGAL_WALKING_STICK_ID, FUNGAL_WALKING_STICK);
		reg(BOINGER_ID, BOINGER);
		reg(RAY_OF_SHRINK_ID, RAY_OF_SHRINK);
		reg(LEVITATOR_ID, LEVITATOR);
		reg(THROWING_STONE_ID, THROWING_STONE);
		reg(BRAMBLE_SPIKES_ID, BRAMBLE_SPIKES);
		reg(SPORE_FROG_ID, SPORE_FROG);
		reg(FROG_BALLOON_ID, FROG_BALLOON);
	}

	private static void reg(Identifier id, Item item) {
		Registry.register(BuiltInRegistries.ITEM, id, item);
	}
}
