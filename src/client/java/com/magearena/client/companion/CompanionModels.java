package com.magearena.client.companion;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Distinct blocky vanilla-style EntityModels matching the 128x128 non-overlapping UV atlases
 * emitted by {@code tools/art/generate_s16_companions.py} 1-for-1.
 */
public final class CompanionModels {
	private static final int TEX = 128;

	private CompanionModels() {
	}

	private static float swing(CompanionRenderState s) {
		return Mth.cos(s.walkAnimationPos * 0.6662F) * 1.15F * s.walkAnimationSpeed;
	}

	private static float yawRad(CompanionRenderState s) {
		return s.yRot * ((float) Math.PI / 180.0F);
	}

	private static float pitchRad(CompanionRenderState s) {
		return s.xRot * ((float) Math.PI / 180.0F);
	}

	/** Friendly pocket cobblestone & amethyst guardian companion (~1.55m tall). */
	public static final class GolemCompanionModel extends EntityModel<CompanionRenderState> {
		private final ModelPart head;
		private final ModelPart crest;
		private final ModelPart torso;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;
		private final ModelPart rightShoulderGem;
		private final ModelPart leftShoulderGem;
		private final ModelPart backCrystal;

		public GolemCompanionModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.crest = this.head.getChild("crest");
			this.torso = this.root().getChild("torso");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
			this.rightShoulderGem = this.rightArm.getChild("right_shoulder_gem");
			this.leftShoulderGem = this.leftArm.getChild("left_shoulder_gem");
			this.backCrystal = this.torso.getChild("back_crystal");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();

			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -7.0F, -3.5F, 8.0F, 7.0F, 7.0F),
					PartPose.offset(0.0F, 5.0F, 0.0F));
			head.addOrReplaceChild("crest",
					CubeListBuilder.create().texOffs(34, 0).addBox(-2.0F, -10.5F, -1.5F, 4.0F, 4.0F, 3.0F),
					PartPose.rotation(0.10F, 0.0F, 0.0F));

			PartDefinition torso = root.addOrReplaceChild("torso",
					CubeListBuilder.create().texOffs(0, 18).addBox(-6.0F, 0.0F, -4.0F, 12.0F, 9.0F, 8.0F),
					PartPose.offset(0.0F, 5.0F, 0.0F));
			torso.addOrReplaceChild("chest_core",
					CubeListBuilder.create().texOffs(44, 18).addBox(-2.0F, 2.5F, -4.8F, 4.0F, 4.0F, 2.0F),
					PartPose.ZERO);
			torso.addOrReplaceChild("back_crystal",
					CubeListBuilder.create().texOffs(52, 58).addBox(-2.0F, 1.5F, 3.2F, 4.0F, 5.0F, 3.0F),
					PartPose.rotation(-0.18F, 0.0F, 0.0F));

			root.addOrReplaceChild("waist",
					CubeListBuilder.create().texOffs(0, 38).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 4.0F, 6.0F),
					PartPose.offset(0.0F, 14.0F, 0.0F));

			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(32, 38).addBox(-5.0F, -1.0F, -2.5F, 5.0F, 11.0F, 5.0F),
					PartPose.offset(-6.0F, 6.0F, 0.0F));
			rArm.addOrReplaceChild("right_shoulder_gem",
					CubeListBuilder.create().texOffs(80, 38).addBox(-4.5F, -3.2F, -1.5F, 3.0F, 3.0F, 3.0F),
					PartPose.rotation(0.0F, 0.0F, -0.22F));

			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(56, 38).addBox(0.0F, -1.0F, -2.5F, 5.0F, 11.0F, 5.0F),
					PartPose.offset(6.0F, 6.0F, 0.0F));
			lArm.addOrReplaceChild("left_shoulder_gem",
					CubeListBuilder.create().texOffs(94, 38).addBox(1.5F, -3.2F, -1.5F, 3.0F, 3.0F, 3.0F),
					PartPose.rotation(0.0F, 0.0F, 0.22F));

			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(0, 58).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 6.0F, 5.0F),
					PartPose.offset(-3.0F, 18.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(24, 58).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 6.0F, 5.0F),
					PartPose.offset(3.0F, 18.0F, 0.0F));

			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(CompanionRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightLeg.xRot = w * 0.72F;
			this.leftLeg.xRot = -w * 0.72F;
			this.rightArm.xRot = -w * 0.55F;
			this.leftArm.xRot = w * 0.55F;

			// Show extra crystal accents as the Golem ranks up (Novice -> Adept -> Master).
			this.crest.visible = s.level >= 2;
			this.rightShoulderGem.visible = s.level >= 2;
			this.leftShoulderGem.visible = s.level >= 2;
			this.backCrystal.visible = s.level >= 3;

			if (s.swingTicks > 0) {
				float p = Math.clamp(s.swingTicks / 10.0F, 0.0F, 1.0F);
				float punch = Mth.sin(p * (float) Math.PI) * 1.45F;
				this.rightArm.xRot = -punch;
				this.leftArm.xRot = -punch * 0.65F;
			}
			float bob = Mth.sin(s.ageInTicks * 0.12F) * 0.25F;
			this.torso.y = 5.0F + bob;
			this.head.y = 5.0F + bob;
		}
	}

	/** Bouncy red-capped mushroom buddy companion (~1.05m tall). */
	public static final class MushroomManCompanionModel extends EntityModel<CompanionRenderState> {
		private final ModelPart head;
		private final ModelPart body;
		private final ModelPart collar;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightFoot;
		private final ModelPart leftFoot;

		public MushroomManCompanionModel() {
			super(buildRoot());
			this.head = this.root().getChild("head_stem");
			this.body = this.root().getChild("body");
			this.collar = this.root().getChild("collar");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightFoot = this.root().getChild("right_foot");
			this.leftFoot = this.root().getChild("left_foot");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();

			PartDefinition head = root.addOrReplaceChild("head_stem",
					CubeListBuilder.create().texOffs(0, 24).addBox(-4.0F, -7.0F, -4.0F, 8.0F, 7.0F, 8.0F),
					PartPose.offset(0.0F, 14.0F, 0.0F));
			head.addOrReplaceChild("cap_main",
					CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -11.0F, -7.0F, 14.0F, 5.0F, 14.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("cap_top",
					CubeListBuilder.create().texOffs(60, 0).addBox(-5.0F, -13.5F, -5.0F, 10.0F, 3.0F, 10.0F),
					PartPose.ZERO);

			root.addOrReplaceChild("collar",
					CubeListBuilder.create().texOffs(36, 24).addBox(-5.0F, 0.0F, -5.0F, 10.0F, 2.0F, 10.0F),
					PartPose.offset(0.0F, 14.0F, 0.0F));

			root.addOrReplaceChild("body",
					CubeListBuilder.create().texOffs(0, 44).addBox(-4.0F, 0.0F, -3.5F, 8.0F, 5.0F, 7.0F),
					PartPose.offset(0.0F, 16.0F, 0.0F));

			root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(36, 44).addBox(-3.0F, -0.5F, -1.5F, 3.0F, 5.0F, 3.0F),
					PartPose.offset(-4.0F, 16.5F, 0.0F));
			root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(52, 44).addBox(0.0F, -0.5F, -1.5F, 3.0F, 5.0F, 3.0F),
					PartPose.offset(4.0F, 16.5F, 0.0F));

			root.addOrReplaceChild("right_foot",
					CubeListBuilder.create().texOffs(0, 62).addBox(-1.5F, 0.0F, -2.5F, 3.0F, 3.0F, 4.0F),
					PartPose.offset(-2.0F, 21.0F, 0.0F));
			root.addOrReplaceChild("left_foot",
					CubeListBuilder.create().texOffs(18, 62).addBox(-1.5F, 0.0F, -2.5F, 3.0F, 3.0F, 4.0F),
					PartPose.offset(2.0F, 21.0F, 0.0F));

			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(CompanionRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			float idleBounce = Mth.abs(Mth.sin(s.ageInTicks * 0.14F)) * 0.85F;
			float hopLift = s.bounceTicks > 0
					? Mth.sin(Math.clamp(s.bounceTicks / 12.0F, 0.0F, 1.0F) * (float) Math.PI) * 3.0F
					: 0.0F;
			float lift = idleBounce + hopLift;

			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s) * 0.5F;
			this.head.zRot = Mth.sin(s.ageInTicks * 0.10F) * 0.06F;

			this.head.y = 14.0F - lift;
			this.collar.y = 14.0F - lift * 0.85F;
			this.body.y = 16.0F - lift * 0.65F;
			this.rightArm.y = 16.5F - lift * 0.70F;
			this.leftArm.y = 16.5F - lift * 0.70F;

			this.rightArm.xRot = -w * 0.85F - (s.bounceTicks > 0 ? 0.9F : 0.15F);
			this.leftArm.xRot = w * 0.85F - (s.bounceTicks > 0 ? 0.9F : 0.15F);
			this.rightArm.zRot = 0.25F + (s.bounceTicks > 0 ? 0.35F : 0.0F);
			this.leftArm.zRot = -0.25F - (s.bounceTicks > 0 ? 0.35F : 0.0F);

			this.rightFoot.xRot = w * 0.75F;
			this.leftFoot.xRot = -w * 0.75F;
		}
	}
}
