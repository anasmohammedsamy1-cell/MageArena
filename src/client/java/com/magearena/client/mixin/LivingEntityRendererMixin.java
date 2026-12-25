package com.magearena.client.mixin;

import com.magearena.client.polymorph.ClientPolymorphState;
import com.magearena.client.polymorph.PolymorphRenderState;
import com.magearena.client.polymorph.PolymorphSheepRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the rendered model of polymorphed living entities (mobs and players) with a vanilla
 * blocky sheep model while preserving the original entity hitbox (S07).
 * Uses {@code require = 0} so a descriptor mismatch cannot crash the client.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"),
			require = 0
	)
	private void magearena$extractPolymorph(LivingEntity entity, LivingEntityRenderState state, float partialTick,
			CallbackInfo ci) {
		if (state instanceof PolymorphRenderState poly) {
			poly.magearena$setPolymorphed(entity != null && ClientPolymorphState.isPolymorphed(entity.getId()));
		}
	}

	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At("HEAD"),
			cancellable = true,
			require = 0
	)
	private void magearena$renderPolymorphSheep(LivingEntityRenderState state, PoseStack poseStack,
			SubmitNodeCollector collector, CameraRenderState cameraState, CallbackInfo ci) {
		if (state instanceof PolymorphRenderState poly && poly.magearena$isPolymorphed()) {
			if (PolymorphSheepRenderer.submit(state, poseStack, collector)) {
				ci.cancel();
			}
		}
	}
}
