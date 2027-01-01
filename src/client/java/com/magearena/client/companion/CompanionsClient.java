package com.magearena.client.companion;

import com.magearena.MageArena;
import com.magearena.companion.AbstractCompanionEntity;
import com.magearena.companion.GolemCompanionEntity;
import com.magearena.companion.MushroomManCompanionEntity;
import com.magearena.companion.S16Companions;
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

import java.util.function.Supplier;

/** Client-only entity renderer registrations for S16 Golem and Mushroom Man companions. */
public final class CompanionsClient {
	private CompanionsClient() {
	}

	public static void register() {
		registerCompanion(
				S16Companions.GOLEM_COMPANION,
				CompanionModels.GolemCompanionModel::new,
				tex("golem_companion"),
				0.58F);
		registerCompanion(
				S16Companions.MUSHROOM_MAN_COMPANION,
				CompanionModels.MushroomManCompanionModel::new,
				tex("mushroom_man_companion"),
				0.42F);
	}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/entity/companions/" + name + ".png");
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static <T extends AbstractCompanionEntity> void registerCompanion(
			EntityType<T> type,
			Supplier<EntityModel<CompanionRenderState>> modelFactory,
			Identifier texture,
			float shadowRadius) {
		ResourceKey<EntityRendererProvider<?>> key = ResourceKey.create(
				ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type));
		EntityRendererProvider provider = context -> new CompanionRenderer<>(context, modelFactory.get(), texture, shadowRadius);
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
	}

	private static final class CompanionRenderer<T extends AbstractCompanionEntity>
			extends LivingEntityRenderer<T, CompanionRenderState, EntityModel<CompanionRenderState>> {
		private final Identifier texture;

		CompanionRenderer(EntityRendererProvider.Context context,
				EntityModel<CompanionRenderState> model,
				Identifier texture,
				float shadowRadius) {
			super(context, model, shadowRadius);
			this.texture = texture;
		}

		@Override
		public CompanionRenderState createRenderState() {
			return new CompanionRenderState();
		}

		@Override
		public Identifier getTextureLocation(CompanionRenderState state) {
			return this.texture;
		}

		@Override
		public void extractRenderState(T entity, CompanionRenderState state, float partialTick) {
			super.extractRenderState(entity, state, partialTick);
			state.level = entity.companionLevel();
			state.levelUpFlashTicks = entity.levelUpFlashTicks();
			state.swingTicks = entity instanceof GolemCompanionEntity golem ? golem.swingTicks() : 0;
			state.bounceTicks = entity instanceof MushroomManCompanionEntity mush ? mush.bounceTicks() : 0;
		}
	}
}
