package com.magearena.client.mobs;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Towering ~4.6m ancient-tree boss model matching the non-overlapping 128x128 UV layout emitted by
 * {@code tools/art/generate_s17_ancient_treant.py}. Animates walk sway, branch melee swing,
 * Root Slam windup/smash, and enraged Phase 2 tremor.
 */
public final class AncientTreantModels {
	private static final int TEX = 128;

	private AncientTreantModels() {
	}

	public static final class AncientTreantModel extends EntityModel<AncientTreantRenderState> {
		private final ModelPart rootGroup;
		private final ModelPart head;
		private final ModelPart crown;
		private final ModelPart heart;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public AncientTreantModel() {
			super(buildRoot());
			this.rootGroup = this.root();
			this.head = this.root().getChild("head");
			this.crown = this.head.getChild("crown_lo");
			this.heart = this.root().getChild("heart_core");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();

			// Feet rest at y=24; top of antlers/canopy reaches ~y=-49 (~4.56m tall).
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(63, 27).addBox(-7.0F, -12.0F, -6.0F, 14.0F, 12.0F, 12.0F),
					PartPose.offset(0.0F, -22.0F, -1.0F));
			PartDefinition crownLo = head.addOrReplaceChild("crown_lo",
					CubeListBuilder.create().texOffs(0, 0).addBox(-12.0F, -20.0F, -9.0F, 24.0F, 8.0F, 18.0F),
					PartPose.ZERO);
			crownLo.addOrReplaceChild("crown_hi",
					CubeListBuilder.create().texOffs(0, 67).addBox(-8.0F, -27.0F, -6.0F, 16.0F, 7.0F, 12.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("horn_r",
					CubeListBuilder.create().texOffs(94, 67).addBox(-11.0F, -18.0F, -2.0F, 4.0F, 10.0F, 4.0F),
					PartPose.rotation(-0.18F, 0.0F, -0.35F));
			head.addOrReplaceChild("horn_l",
					CubeListBuilder.create().texOffs(94, 67).mirror().addBox(7.0F, -18.0F, -2.0F, 4.0F, 10.0F, 4.0F),
					PartPose.rotation(-0.18F, 0.0F, 0.35F));

			root.addOrReplaceChild("trunk",
					CubeListBuilder.create().texOffs(0, 27).addBox(-9.0F, 0.0F, -6.5F, 18.0F, 26.0F, 13.0F),
					PartPose.offset(0.0F, -22.0F, 0.0F));
			root.addOrReplaceChild("heart_core",
					CubeListBuilder.create().texOffs(86, 93).addBox(-3.5F, -4.0F, -7.2F, 7.0F, 8.0F, 2.0F),
					PartPose.offset(0.0F, -10.0F, 0.0F));

			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(85, 0).addBox(-4.0F, -2.0F, -4.0F, 8.0F, 18.0F, 8.0F),
					PartPose.offset(-13.0F, -20.0F, 0.0F));
			rArm.addOrReplaceChild("forearm",
					CubeListBuilder.create().texOffs(57, 67).addBox(-4.5F, 15.0F, -4.5F, 9.0F, 16.0F, 9.0F),
					PartPose.rotation(-0.22F, 0.0F, 0.0F));
			rArm.addOrReplaceChild("thorn",
					CubeListBuilder.create().texOffs(111, 67).addBox(-2.0F, -8.0F, -2.0F, 4.0F, 7.0F, 4.0F),
					PartPose.rotation(0.0F, 0.0F, -0.42F));

			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(85, 0).mirror().addBox(-4.0F, -2.0F, -4.0F, 8.0F, 18.0F, 8.0F),
					PartPose.offset(13.0F, -20.0F, 0.0F));
			lArm.addOrReplaceChild("forearm",
					CubeListBuilder.create().texOffs(57, 67).mirror().addBox(-4.5F, 15.0F, -4.5F, 9.0F, 16.0F, 9.0F),
					PartPose.rotation(-0.22F, 0.0F, 0.0F));
			lArm.addOrReplaceChild("thorn",
					CubeListBuilder.create().texOffs(111, 67).mirror().addBox(-2.0F, -8.0F, -2.0F, 4.0F, 7.0F, 4.0F),
					PartPose.rotation(0.0F, 0.0F, 0.42F));

			PartDefinition rLeg = root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(0, 93).addBox(-4.5F, 0.0F, -4.5F, 9.0F, 16.0F, 9.0F),
					PartPose.offset(-5.5F, 4.0F, 0.0F));
			rLeg.addOrReplaceChild("foot",
					CubeListBuilder.create().texOffs(37, 93).addBox(-5.5F, 15.0F, -7.5F, 11.0F, 5.0F, 13.0F),
					PartPose.ZERO);

			PartDefinition lLeg = root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(0, 93).mirror().addBox(-4.5F, 0.0F, -4.5F, 9.0F, 16.0F, 9.0F),
					PartPose.offset(5.5F, 4.0F, 0.0F));
			lLeg.addOrReplaceChild("foot",
					CubeListBuilder.create().texOffs(37, 93).mirror().addBox(-5.5F, 15.0F, -7.5F, 11.0F, 5.0F, 13.0F),
					PartPose.ZERO);

			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(AncientTreantRenderState s) {
			super.setupAnim(s);
			float w = Mth.cos(s.walkAnimationPos * 0.55F) * 0.42F * s.walkAnimationSpeed;
			this.head.yRot = s.yRot * ((float) Math.PI / 180.0F) * 0.45F;
			this.head.xRot = s.xRot * ((float) Math.PI / 180.0F) * 0.30F;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
			this.crown.zRot = Mth.sin(s.ageInTicks * 0.07F) * (s.phase2 ? 0.06F : 0.025F);
			this.heart.z = s.phase2 ? -0.6F + Mth.sin(s.ageInTicks * 0.35F) * 0.35F : 0.0F;
			this.rootGroup.zRot = s.phase2 ? Mth.sin(s.ageInTicks * 0.9F) * 0.025F : 0.0F;

			if (s.slamPhase == 1) {
				// Telegraph windup: both giant arms raise high above the canopy!
				float lift = -2.2F * s.slamProgress;
				this.rightArm.xRot = lift;
				this.leftArm.xRot = lift;
				this.head.xRot = -0.25F * s.slamProgress;
				this.rootGroup.y = -2.0F * s.slamProgress;
			} else if (s.slamPhase == 2) {
				// Slam impact downward crush.
				this.rightArm.xRot = -0.2F;
				this.leftArm.xRot = -0.2F;
				this.head.xRot = 0.28F;
				this.rootGroup.y = 2.5F * (1.0F - s.slamProgress);
			} else if (s.meleeSwingTicks > 0) {
				float t = 1.0F - (s.meleeSwingTicks / 12.0F);
				this.rightArm.xRot = -1.6F * Mth.sin(t * (float) Math.PI);
				this.leftArm.xRot = w * 0.5F;
				this.rootGroup.y = 0.0F;
			} else {
				this.rightArm.xRot = -w * 0.9F;
				this.leftArm.xRot = w * 0.9F;
				this.rootGroup.y = 0.0F;
			}
		}
	}
}
