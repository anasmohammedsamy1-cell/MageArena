package com.magearena.client.mobs;

import com.magearena.MageArena;
import com.magearena.mobs.AncientTreantEntity;
import com.magearena.mobs.S17Bosses;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/** Client-only renderer registration for S17 boss Ancient Treant. */
public final class S17BossesClient {
	private static final Identifier ANCIENT_TREANT_TEX =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/entity/bosses/ancient_treant.png");

	private S17BossesClient() {
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public static void register() {
		ResourceKey<EntityRendererProvider<?>> key = ResourceKey.create(
				ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(S17Bosses.ANCIENT_TREANT));
		EntityRendererProvider provider = AncientTreantRenderer::new;
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
	}

	private static final class AncientTreantRenderer
			extends LivingEntityRenderer<AncientTreantEntity, AncientTreantRenderState, AncientTreantModels.AncientTreantModel> {
		AncientTreantRenderer(EntityRendererProvider.Context context) {
			super(context, new AncientTreantModels.AncientTreantModel(), 1.65F);
		}

		@Override
		public AncientTreantRenderState createRenderState() {
			return new AncientTreantRenderState();
		}

		@Override
		public Identifier getTextureLocation(AncientTreantRenderState state) {
			return ANCIENT_TREANT_TEX;
		}

		@Override
		public void extractRenderState(AncientTreantEntity entity, AncientTreantRenderState state, float partialTick) {
			super.extractRenderState(entity, state, partialTick);
			state.slamPhase = entity.slamPhaseOrdinal();
			state.slamProgress = entity.slamProgress();
			state.phase2 = entity.isPhase2();
			state.meleeSwingTicks = entity.meleeSwingTicks();
		}
	}
}
