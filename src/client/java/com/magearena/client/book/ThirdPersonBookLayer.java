package com.magearena.client.book;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.fx.CastSequence;
import com.magearena.fx.SpellBookPalette;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Third-person floating 3D Spell Book (F5 and other players' view, spec 04, S03b).
 * Renders the purple/gold vanilla {@link BookModel} beside the avatar using only data extracted
 * into {@link SpellBookAvatarState} plus monotonic {@code System.nanoTime()} animation state.
 * Never touches a live {@code Player} entity during submission and never translates the player's arm.
 */
public final class ThirdPersonBookLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private final BookModel bookModel;

	public ThirdPersonBookLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet modelSet) {
		super(parent);
		this.bookModel = new BookModel(modelSet.bakeLayer(ModelLayers.BOOK));
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
			AvatarRenderState renderState, float yRot, float xRot) {
		if (!(renderState instanceof SpellBookAvatarState bookState) || !bookState.magearena$hasSpellBook()) {
			return;
		}
		int entityId = bookState.magearena$spellBookEntityId();
		long now = System.nanoTime();
		double seconds = now / 1.0e9;

		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Book book = cfg.fx.book;
		boolean reduceMotion = cfg.accessibility.reduceMotion;

		CastSequence.Sample cast = BookCastState.sample(entityId, now, reduceMotion, SpellBookFx::onEnterPhase);
		double cooldownDim = BookCastState.cooldownDim(entityId, now);
		SpellBookPalette.Entry palette = BookCastState.activePalette(entityId);
		double bob = BookMath.bobOffset(seconds, book.bobAmplitude, book.bobPeriodSeconds);

		// Entity-local space: Y points down from head toward feet, +X is the model's left, -X is the model's right.
		float sideSign = renderState.mainArm == HumanoidArm.LEFT ? 1.0F : -1.0F;
		float offsetX = sideSign * (float) Math.max(0.45, book.right + 0.25);
		float offsetY = (float) (0.28 + book.down * 0.25 - book.hoverHeight - bob);
		float offsetZ = (float) (-Math.max(0.28, book.forward * 0.55));
		float scale = (float) Math.max(0.35, book.scale * 0.95);

		poseStack.pushPose();
		poseStack.translate(offsetX, offsetY, offsetZ);
		poseStack.rotateDegrees(Axis.YP, 180.0F);
		poseStack.rotateDegrees(Axis.XP, (float) (book.tiltDegrees * 0.35 + cast.bookRecoilDegrees()));
		poseStack.scale(scale, scale, scale);
		SpellBookModelRenderer.submit(this.bookModel, poseStack, collector, cast, cooldownDim, palette);
		poseStack.popPose();
	}
}
