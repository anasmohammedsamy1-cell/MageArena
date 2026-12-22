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
		boolean reduceMotion = cfg.accessibility.reduceMotion;

		CastSequence.Sample cast = BookCastState.sample(entityId, now, reduceMotion, SpellBookFx::onEnterPhase);
		double cooldownDim = BookCastState.cooldownDim(entityId, now);
		double holdOpen = BookCastState.holdOpenProgress(entityId, now);
		String displayedSpellId = BookCastState.displayedSpellId(entityId, cast);
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(displayedSpellId);
		boolean keepOpen = BookCastState.isKeptOpen(entityId);
		double bob = BookMath.bobOffset(seconds,
				BookTuning.get(BookTuning.Param.BOB_AMPLITUDE),
				BookTuning.get(BookTuning.Param.BOB_PERIOD))
				* BookTuning.get(BookTuning.Param.TP_BOB_MULT);

		// Entity-local space: Y points down from head toward feet, +X is the model's left, -X is the model's right.
		// Rendered in body/entity space (independent of arm swing) while the player's arm stays normal.
		float sideSign = renderState.mainArm == HumanoidArm.LEFT ? 1.0F : -1.0F;
		float offsetX = sideSign * (float) BookTuning.get(BookTuning.Param.TP_X);
		float offsetY = (float) (BookTuning.get(BookTuning.Param.TP_Y) - bob);
		float offsetZ = (float) BookTuning.get(BookTuning.Param.TP_Z);
		float scale = (float) BookTuning.get(BookTuning.Param.TP_SCALE);

		double sprintBlend = BookCastState.sprintBlend(entityId);
		double entryY = com.magearena.fx.BookVisualMath.entrySlideY(holdOpen, reduceMotion);
		double entryZDeg = com.magearena.fx.BookVisualMath.entryTiltZDegrees(holdOpen, reduceMotion);

		poseStack.pushPose();
		poseStack.translate(offsetX, (float) (offsetY - entryY), offsetZ);
		// Entity-local space has +Y down and -X right (Rz(180°) relative to first-person camera view space).
		// Rotate to upright player-forward basis, then apply entry roll + 3-axis book orientation (X tilt + recoil, Y, Z)
		// matching SpellBookRenderer so the open pages face up/toward the wizard and the spine points forward.
		poseStack.rotateDegrees(Axis.ZP, 180.0F);
		if (entryZDeg != 0.0F) {
			poseStack.rotateDegrees(Axis.ZP, (float) entryZDeg);
		}
		poseStack.rotateDegrees(Axis.XP, (float) (BookTuning.get(BookTuning.Param.TP_ROT_X) + cast.bookRecoilDegrees()));
		float tpRotY = (float) BookTuning.get(BookTuning.Param.TP_ROT_Y);
		if (tpRotY != 0.0F) {
			poseStack.rotateDegrees(Axis.YP, tpRotY);
		}
		float tpRotZ = (float) BookTuning.get(BookTuning.Param.TP_ROT_Z);
		if (tpRotZ != 0.0F) {
			poseStack.rotateDegrees(Axis.ZP, tpRotZ);
		}
		poseStack.scale(scale, scale, scale);
		SpellBookModelRenderer.submit(this.bookModel, poseStack, collector, cast, cooldownDim,
				palette, keepOpen, holdOpen, displayedSpellId, seconds, sprintBlend, reduceMotion, lightCoords);
		poseStack.popPose();
	}
}
