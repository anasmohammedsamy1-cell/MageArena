package com.magearena.client.polymorph;

import com.magearena.MageArena;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.animal.sheep.SheepFurModel;
import net.minecraft.client.model.animal.sheep.SheepModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Submits the vanilla blocky sheep model + wool coat for any polymorphed living entity (S07).
 * Uses only extracted render-state data and never mutates live entities or hitboxes.
 */
public final class PolymorphSheepRenderer {
	private static final Identifier SHEEP_TEXTURE =
			Identifier.fromNamespaceAndPath("minecraft", "textures/entity/sheep/sheep.png");
	private static final Identifier SHEEP_WOOL_TEXTURE =
			Identifier.fromNamespaceAndPath("minecraft", "textures/entity/sheep/sheep_wool.png");

	private static SheepModel bodyModel;
	private static SheepFurModel woolModel;
	private static boolean bakeFailed;

	private PolymorphSheepRenderer() {
	}

	public static void resetCache() {
		bodyModel = null;
		woolModel = null;
		bakeFailed = false;
	}

	private static boolean ensureModels() {
		if (bodyModel != null) {
			return true;
		}
		if (bakeFailed) {
			return false;
		}
		EntityModelSet modelSet = Minecraft.getInstance().getEntityModels();
		if (modelSet == null) {
			return false;
		}
		try {
			bodyModel = new SheepModel(modelSet.bakeLayer(ModelLayers.SHEEP));
			woolModel = new SheepFurModel(modelSet.bakeLayer(ModelLayers.SHEEP_WOOL));
			return true;
		} catch (Throwable t) {
			bakeFailed = true;
			MageArena.LOGGER.warn("Could not bake vanilla SheepModel for Polymorph rendering: {}", t.toString());
			return false;
		}
	}

	/**
	 * Renders a white blocky vanilla sheep in place of the hidden living entity.
	 * Returns {@code true} if the sheep model was submitted successfully.
	 */
	public static boolean submit(LivingEntityRenderState source, PoseStack poseStack, SubmitNodeCollector collector) {
		if (!ensureModels()) {
			return false;
		}
		try {
			SheepRenderState sheepState = new SheepRenderState();
			sheepState.ageInTicks = source.ageInTicks;
			sheepState.walkAnimationPos = source.walkAnimationPos;
			sheepState.walkAnimationSpeed = source.walkAnimationSpeed;
			sheepState.bodyRot = source.bodyRot;
			sheepState.yRot = source.yRot;
			sheepState.xRot = source.xRot;
			sheepState.lightCoords = source.lightCoords;

			poseStack.pushPose();
			// Align vanilla sheep entity model orientation to match LivingEntityRenderer's upright world frame.
			poseStack.rotateDegrees(Axis.YP, 180.0F - source.bodyRot);
			poseStack.scale(-1.0F, -1.0F, 1.0F);
			poseStack.translate(0.0F, -1.501F, 0.0F);

			collector.submitModel(
					bodyModel,
					sheepState,
					poseStack,
					RenderTypes.entitySolid(SHEEP_TEXTURE),
					source.lightCoords,
					OverlayTexture.NO_OVERLAY,
					-1,
					null,
					0
			);
			if (woolModel != null) {
				collector.submitModel(
						woolModel,
						sheepState,
						poseStack,
						RenderTypes.entityCutoutNoCull(SHEEP_WOOL_TEXTURE),
						source.lightCoords,
						OverlayTexture.NO_OVERLAY,
						-1,
						null,
						0
				);
			}
			poseStack.popPose();
			return true;
		} catch (Throwable t) {
			MageArena.LOGGER.warn("Polymorph sheep render submission failed: {}", t.toString());
			return false;
		}
	}
}
