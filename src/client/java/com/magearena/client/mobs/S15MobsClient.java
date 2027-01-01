package com.magearena.client.mobs;

import com.magearena.MageArena;
import com.magearena.mobs.AbstractWizardMob;
import com.magearena.mobs.BoggartEntity;
import com.magearena.mobs.BoneDogEntity;
import com.magearena.mobs.CrystalGolemEntity;
import com.magearena.mobs.FrogWarriorEntity;
import com.magearena.mobs.S15Mobs;
import com.magearena.mobs.StormHawkEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Supplier;

/** Client-only renderer registrations for all 10 redesigned S15 regular mobs. */
public final class S15MobsClient {
	private S15MobsClient() {
	}

	public static void register() {
		registerMob(S15Mobs.SHADOW_WIZARD, S15MobModels.ShadowWizardModel::new, tex("shadow_wizard"), 0.5F);
		registerMob(S15Mobs.EMBER_WIZARD, S15MobModels.EmberWizardModel::new, tex("ember_wizard"), 0.52F);
		registerMob(S15Mobs.SKELETON_ARMY, S15MobModels.SkeletonArmyModel::new, tex("skeleton_army"), 0.48F);
		registerMob(S15Mobs.BONE_DOG, S15MobModels.BoneDogModel::new, tex("bone_dog"), 0.52F);
		registerMob(S15Mobs.BOGGART, S15MobModels.BoggartModel::new, tex("boggart"), 0.55F);
		registerMob(S15Mobs.FROG_WARRIOR, S15MobModels.FrogWarriorModel::new, tex("frog_warrior"), 0.6F);
		registerMob(S15Mobs.THORN_TREANT, S15MobModels.ThornTreantModel::new, tex("thorn_treant"), 0.95F);
		registerMob(S15Mobs.SPORELING, S15MobModels.SporelingModel::new, tex("sporeling"), 0.38F);
		registerMob(S15Mobs.CRYSTAL_GOLEM, S15MobModels.CrystalGolemModel::new, tex("crystal_golem"), 1.35F);
		registerMob(S15Mobs.STORM_HAWK, S15MobModels.StormHawkModel::new, tex("storm_hawk"), 0.65F);
	}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/entity/mobs/" + name + ".png");
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static <T extends LivingEntity> void registerMob(EntityType<T> type,
			Supplier<EntityModel<S15MobRenderState>> modelFactory, Identifier texture, float shadowRadius) {
		ResourceKey<EntityRendererProvider<?>> key = ResourceKey.create(
				ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type));
		EntityRendererProvider provider = context -> new S15MobRenderer<>(context, modelFactory.get(), texture, shadowRadius);
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
	}

	private static final class S15MobRenderer<T extends LivingEntity>
			extends LivingEntityRenderer<T, S15MobRenderState, EntityModel<S15MobRenderState>> {
		private final Identifier texture;

		S15MobRenderer(EntityRendererProvider.Context context, EntityModel<S15MobRenderState> model,
				Identifier texture, float shadowRadius) {
			super(context, model, shadowRadius);
			this.texture = texture;
		}

		@Override
		public S15MobRenderState createRenderState() {
			return new S15MobRenderState();
		}

		@Override
		public Identifier getTextureLocation(S15MobRenderState state) {
			return this.texture;
		}

		@Override
		public void extractRenderState(T entity, S15MobRenderState state, float partialTick) {
			super.extractRenderState(entity, state, partialTick);
			state.casting = entity instanceof AbstractWizardMob wizard && wizard.isCasting();
			if (entity instanceof BoggartEntity boggart) {
				state.burrowPhase = boggart.burrowPhaseOrdinal();
				state.burrowProgress = boggart.burrowProgress();
				state.burrowed = boggart.isBurrowed();
			} else {
				state.burrowPhase = 0;
				state.burrowProgress = 0.0F;
				state.burrowed = false;
			}
			state.shattered = entity instanceof CrystalGolemEntity golem && golem.hasShattered();
			state.leaping = entity instanceof BoneDogEntity dog && dog.isLeaping();
			if (entity instanceof StormHawkEntity hawk) {
				state.diving = hawk.isDiving();
				state.airborne = hawk.isAirborne();
				state.flightPitch = hawk.flightPitch();
				state.flightBank = hawk.flightBank();
			} else {
				state.diving = false;
				state.airborne = false;
				state.flightPitch = 0.0F;
				state.flightBank = 0.0F;
			}
			if (entity instanceof FrogWarriorEntity frog) {
				state.tongueTicks = frog.tongueTicks();
				state.tongueDurationTicks = frog.tongueDurationTicks();
				state.tonguePitch = frog.tonguePitch();
			} else {
				state.tongueTicks = 0;
				state.tongueDurationTicks = 14;
				state.tonguePitch = 0.0F;
			}
		}
	}
}
