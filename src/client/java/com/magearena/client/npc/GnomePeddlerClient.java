package com.magearena.client.npc;

import com.magearena.npc.GnomePeddler;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;

/** Client-only renderer registration for the Gnome Peddler. */
public final class GnomePeddlerClient {
	private GnomePeddlerClient() {
	}

	@SuppressWarnings("unchecked")
	public static void register() {
		ResourceKey<EntityRendererProvider<?>> key = ResourceKey.create(ClientRegistries.ENTITY_RENDERER,
				BuiltInRegistries.ENTITY_TYPE.getKey(GnomePeddler.TYPE));
		// WanderingTraderRenderer accepts the Gnome superclass; the entity registry provider is
			// typed to the concrete subtype at this registration boundary.
		EntityRendererProvider<GnomePeddler> provider = context ->
				(EntityRenderer<GnomePeddler>) (EntityRenderer<?>) new WanderingTraderRenderer(context);
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
	}
}
