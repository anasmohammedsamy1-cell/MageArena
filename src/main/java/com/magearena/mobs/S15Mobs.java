package com.magearena.mobs;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Central registry for all 10 S15 regular mobs, their spawn eggs, and biome-level natural spawns.
 * Structure spawn_overrides are intentionally deferred until S17–S22 custom dungeon structures exist.
 */
public final class S15Mobs {
	public static final Identifier SHADOW_WIZARD_ID = id("shadow_wizard");
	public static final Identifier EMBER_WIZARD_ID = id("ember_wizard");
	public static final Identifier SKELETON_ARMY_ID = id("skeleton_army");
	public static final Identifier BONE_DOG_ID = id("bone_dog");
	public static final Identifier BOGGART_ID = id("boggart");
	public static final Identifier FROG_WARRIOR_ID = id("frog_warrior");
	public static final Identifier THORN_TREANT_ID = id("thorn_treant");
	public static final Identifier SPORELING_ID = id("sporeling");
	public static final Identifier CRYSTAL_GOLEM_ID = id("crystal_golem");
	public static final Identifier STORM_HAWK_ID = id("storm_hawk");

	public static final EntityType<ShadowWizardEntity> SHADOW_WIZARD = buildMob(
			SHADOW_WIZARD_ID, ShadowWizardEntity::new, ShadowWizardEntity::attributes, 0.65F, 2.15F);
	public static final EntityType<EmberWizardEntity> EMBER_WIZARD = buildMob(
			EMBER_WIZARD_ID, EmberWizardEntity::new, EmberWizardEntity::attributes, 0.70F, 2.20F);
	public static final EntityType<SkeletonArmyEntity> SKELETON_ARMY = buildMob(
			SKELETON_ARMY_ID, SkeletonArmyEntity::new, SkeletonArmyEntity::attributes, 0.65F, 1.99F);
	public static final EntityType<BoneDogEntity> BONE_DOG = buildMob(
			BONE_DOG_ID, BoneDogEntity::new, BoneDogEntity::attributes, 0.75F, 0.90F);
	public static final EntityType<BoggartEntity> BOGGART = buildMob(
			BOGGART_ID, BoggartEntity::new, BoggartEntity::attributes, 0.85F, 1.15F);
	public static final EntityType<FrogWarriorEntity> FROG_WARRIOR = buildMob(
			FROG_WARRIOR_ID, FrogWarriorEntity::new, FrogWarriorEntity::attributes, 0.90F, 1.45F);
	public static final EntityType<ThornTreantEntity> THORN_TREANT = buildMob(
			THORN_TREANT_ID, ThornTreantEntity::new, ThornTreantEntity::attributes, 1.35F, 3.25F);
	public static final EntityType<SporelingEntity> SPORELING = buildMob(
			SPORELING_ID, SporelingEntity::new, SporelingEntity::attributes, 0.62F, 0.85F);
	public static final EntityType<CrystalGolemEntity> CRYSTAL_GOLEM = buildMob(
			CRYSTAL_GOLEM_ID, CrystalGolemEntity::new, CrystalGolemEntity::attributes, 2.20F, 3.75F);
	public static final EntityType<StormHawkEntity> STORM_HAWK = buildMob(
			STORM_HAWK_ID, StormHawkEntity::new, StormHawkEntity::attributes, 1.10F, 0.90F);

	// Spawn eggs
	public static final Item SHADOW_WIZARD_SPAWN_EGG = egg("shadow_wizard_spawn_egg", () -> SHADOW_WIZARD, ShadowWizardEntity::new);
	public static final Item EMBER_WIZARD_SPAWN_EGG = egg("ember_wizard_spawn_egg", () -> EMBER_WIZARD, EmberWizardEntity::new);
	public static final Item SKELETON_ARMY_SPAWN_EGG = egg("skeleton_army_spawn_egg", () -> SKELETON_ARMY, SkeletonArmyEntity::new);
	public static final Item BONE_DOG_SPAWN_EGG = egg("bone_dog_spawn_egg", () -> BONE_DOG, BoneDogEntity::new);
	public static final Item BOGGART_SPAWN_EGG = egg("boggart_spawn_egg", () -> BOGGART, BoggartEntity::new);
	public static final Item FROG_WARRIOR_SPAWN_EGG = egg("frog_warrior_spawn_egg", () -> FROG_WARRIOR, FrogWarriorEntity::new);
	public static final Item THORN_TREANT_SPAWN_EGG = egg("thorn_treant_spawn_egg", () -> THORN_TREANT, ThornTreantEntity::new);
	public static final Item SPORELING_SPAWN_EGG = egg("sporeling_spawn_egg", () -> SPORELING, SporelingEntity::new);
	public static final Item CRYSTAL_GOLEM_SPAWN_EGG = egg("crystal_golem_spawn_egg", () -> CRYSTAL_GOLEM, CrystalGolemEntity::new);
	public static final Item STORM_HAWK_SPAWN_EGG = egg("storm_hawk_spawn_egg", () -> STORM_HAWK, StormHawkEntity::new);

	private static boolean registered;

	private S15Mobs() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, path);
	}

	private static <T extends Mob> EntityType<T> buildMob(Identifier id,
			EntityType.EntityFactory<T> factory, Supplier<AttributeSupplier.Builder> attributes,
			float width, float height) {
		return FabricEntityType.Builder.createMob(
				factory, MobCategory.MONSTER, mob -> mob
						.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
								Mob::checkMobSpawnRules)
						.defaultAttributes(attributes))
				.sized(width, height)
				.build(ResourceKey.create(Registries.ENTITY_TYPE, id));
	}

	private static <T extends Mob> Item egg(String path, Supplier<EntityType<T>> typeSupplier,
			BiFunction<EntityType<T>, Level, T> factory) {
		Identifier eggId = id(path);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, eggId);
		return new MageSpawnEggItem<>(typeSupplier, factory, new Item.Properties().setId(key).stacksTo(64));
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;

		Registry.register(BuiltInRegistries.ENTITY_TYPE, SHADOW_WIZARD_ID, SHADOW_WIZARD);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, EMBER_WIZARD_ID, EMBER_WIZARD);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, SKELETON_ARMY_ID, SKELETON_ARMY);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, BONE_DOG_ID, BONE_DOG);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, BOGGART_ID, BOGGART);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, FROG_WARRIOR_ID, FROG_WARRIOR);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, THORN_TREANT_ID, THORN_TREANT);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, SPORELING_ID, SPORELING);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, CRYSTAL_GOLEM_ID, CRYSTAL_GOLEM);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, STORM_HAWK_ID, STORM_HAWK);

		Registry.register(BuiltInRegistries.ITEM, id("shadow_wizard_spawn_egg"), SHADOW_WIZARD_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("ember_wizard_spawn_egg"), EMBER_WIZARD_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("skeleton_army_spawn_egg"), SKELETON_ARMY_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("bone_dog_spawn_egg"), BONE_DOG_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("boggart_spawn_egg"), BOGGART_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("frog_warrior_spawn_egg"), FROG_WARRIOR_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("thorn_treant_spawn_egg"), THORN_TREANT_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("sporeling_spawn_egg"), SPORELING_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("crystal_golem_spawn_egg"), CRYSTAL_GOLEM_SPAWN_EGG);
		Registry.register(BuiltInRegistries.ITEM, id("storm_hawk_spawn_egg"), STORM_HAWK_SPAWN_EGG);

		registerEggDispenser(SHADOW_WIZARD_SPAWN_EGG);
		registerEggDispenser(EMBER_WIZARD_SPAWN_EGG);
		registerEggDispenser(SKELETON_ARMY_SPAWN_EGG);
		registerEggDispenser(BONE_DOG_SPAWN_EGG);
		registerEggDispenser(BOGGART_SPAWN_EGG);
		registerEggDispenser(FROG_WARRIOR_SPAWN_EGG);
		registerEggDispenser(THORN_TREANT_SPAWN_EGG);
		registerEggDispenser(SPORELING_SPAWN_EGG);
		registerEggDispenser(CRYSTAL_GOLEM_SPAWN_EGG);
		registerEggDispenser(STORM_HAWK_SPAWN_EGG);

		registerNaturalSpawns();
	}

	private static void registerEggDispenser(Item item) {
		if (item instanceof MageSpawnEggItem<?> egg) {
			DispenserBlock.registerBehavior(egg, new DefaultDispenseItemBehavior() {
				@Override
				protected ItemStack execute(BlockSource source, ItemStack stack) {
					return egg.spawnFromDispenser(source, stack);
				}
			});
		}
	}

	private static void registerNaturalSpawns() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		addSpawn(BiomeSelectors.tag(BiomeTags.IS_FOREST), SHADOW_WIZARD,
				cfg.shadowWizardSpawnWeight, cfg.shadowWizardMinGroup, cfg.shadowWizardMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.NETHER_WASTES, Biomes.BASALT_DELTAS, Biomes.CRIMSON_FOREST),
				EMBER_WIZARD, cfg.emberWizardSpawnWeight, cfg.emberWizardMinGroup, cfg.emberWizardMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.DARK_FOREST, Biomes.PALE_GARDEN), SKELETON_ARMY,
				cfg.skeletonArmySpawnWeight, cfg.skeletonArmyMinGroup, cfg.skeletonArmyMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.DARK_FOREST, Biomes.PALE_GARDEN), BONE_DOG,
				cfg.boneDogSpawnWeight, cfg.boneDogMinGroup, cfg.boneDogMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.DARK_FOREST), BOGGART,
				cfg.boggartSpawnWeight, cfg.boggartMinGroup, cfg.boggartMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP), FROG_WARRIOR,
				cfg.frogWarriorSpawnWeight, cfg.frogWarriorMinGroup, cfg.frogWarriorMaxGroup);
		addSpawn(BiomeSelectors.tag(BiomeTags.IS_FOREST), THORN_TREANT,
				cfg.thornTreantSpawnWeight, cfg.thornTreantMinGroup, cfg.thornTreantMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.LUSH_CAVES, Biomes.DARK_FOREST, Biomes.SWAMP, Biomes.MANGROVE_SWAMP),
				SPORELING, cfg.sporelingSpawnWeight, cfg.sporelingMinGroup, cfg.sporelingMaxGroup);
		addSpawn(BiomeSelectors.includeByKey(Biomes.DRIPSTONE_CAVES, Biomes.LUSH_CAVES, Biomes.DEEP_DARK),
				CRYSTAL_GOLEM, cfg.crystalGolemSpawnWeight, cfg.crystalGolemMinGroup, cfg.crystalGolemMaxGroup);
		addSpawn(BiomeSelectors.foundInOverworld(), STORM_HAWK,
				cfg.stormHawkSpawnWeight, cfg.stormHawkMinGroup, cfg.stormHawkMaxGroup);
	}

	private static void addSpawn(Predicate<BiomeSelectionContext> selector, EntityType<?> type,
			int weight, int minGroup, int maxGroup) {
		if (weight > 0 && MobBehaviorMath.isValidSpawnGroup(weight, minGroup, maxGroup)) {
			BiomeModifications.addSpawn(selector, MobCategory.MONSTER, type, weight, minGroup, maxGroup);
		}
	}
}
