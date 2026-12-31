package com.magearena.npc;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Passive wandering-trader Gnome Peddler with a persistent resident variant for future use. */
public class GnomePeddler extends WanderingTrader {
	public static final Identifier TYPE_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "gnome_peddler");
	private static final EntityDataAccessor<Boolean> RESIDENT =
			SynchedEntityData.defineId(GnomePeddler.class, EntityDataSerializers.BOOLEAN);

	public static final EntityType<GnomePeddler> TYPE = FabricEntityType.Builder.createMob(
			GnomePeddler::new, MobCategory.CREATURE, mob -> mob
					.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
							Mob::checkMobSpawnRules)
					.defaultAttributes(GnomePeddler::attributes))
			.build(ResourceKey.create(Registries.ENTITY_TYPE, TYPE_ID));

	private static boolean registered;

	public GnomePeddler(EntityType<? extends GnomePeddler> type, Level level) {
		super(type, level);
	}

	private static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.35);
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		Registry.register(BuiltInRegistries.ENTITY_TYPE, TYPE_ID, TYPE);
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register(GnomePeddler::onUseEntity);
		var cfg = ConfigManager.get().items.npcs;
		if (cfg.gnomeNaturalSpawnWeight > 0) {
			BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE, TYPE,
					cfg.gnomeNaturalSpawnWeight, cfg.gnomeNaturalSpawnMinGroup, cfg.gnomeNaturalSpawnMaxGroup);
		}
	}

	public boolean isResident() {
		return entityData.get(RESIDENT);
	}

	public void setResident(boolean resident) {
		entityData.set(RESIDENT, resident);
		if (resident) {
			setPersistenceRequired();
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(RESIDENT, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("MageArenaResident", isResident());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setResident(input.getBooleanOr("MageArenaResident", false));
	}

	public static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand,
			net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.EntityHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !(entity instanceof GnomePeddler gnome)) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof net.minecraft.server.level.ServerLevel sl)
				|| !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		GnomeTradeService.interact(sl, sp, gnome, hand);
		return InteractionResult.SUCCESS;
	}
}
