package com.magearena.client.mobs;

import com.magearena.mobs.MobBehaviorMath;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Ten completely distinct blocky vanilla-style EntityModels matching the 128x128 non-overlapping UV
 * layouts emitted by {@code tools/art/generate_s15_mobs.py}. Every box matches the texture generator
 * 1-for-1 and uses proportions aligned with entity hitboxes in {@code S15Mobs}.
 */
public final class S15MobModels {
	private static final int TEX = 128;

	private S15MobModels() {
	}

	private static float swing(S15MobRenderState s) {
		return Mth.cos(s.walkAnimationPos * 0.6662F) * 1.1F * s.walkAnimationSpeed;
	}

	private static float yawRad(S15MobRenderState s) {
		return s.yRot * ((float) Math.PI / 180.0F);
	}

	private static float pitchRad(S15MobRenderState s) {
		return s.xRot * ((float) Math.PI / 180.0F);
	}

	/** Shadow Wizard (~2.15m): tall slender hooded void caster with wide crooked hat, mantle & void staff. */
	public static final class ShadowWizardModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart orb;
		private final ModelPart rightFoot;
		private final ModelPart leftFoot;

		public ShadowWizardModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.orb = this.leftArm.getChild("orb");
			this.rightFoot = this.root().getChild("right_foot");
			this.leftFoot = this.root().getChild("left_foot");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -7.0F, -3.5F, 7.0F, 7.0F, 7.0F),
					PartPose.offset(0.0F, -2.0F, 0.0F));
			head.addOrReplaceChild("brim",
					CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -7.5F, -6.0F, 12.0F, 1.0F, 12.0F),
					PartPose.rotation(-0.08F, 0.0F, 0.03F));
			head.addOrReplaceChild("hat_mid",
					CubeListBuilder.create().texOffs(52, 0).addBox(-3.5F, -12.2F, -3.5F, 7.0F, 5.0F, 7.0F),
					PartPose.rotation(-0.14F, 0.0F, 0.05F));
			head.addOrReplaceChild("hat_tip",
					CubeListBuilder.create().texOffs(84, 0).addBox(-2.5F, -17.5F, -2.0F, 5.0F, 6.0F, 5.0F),
					PartPose.rotation(-0.34F, 0.0F, 0.08F));
			head.addOrReplaceChild("hat_curl",
					CubeListBuilder.create().texOffs(106, 0).addBox(-1.5F, -20.5F, -0.5F, 3.0F, 4.0F, 3.0F),
					PartPose.rotation(-0.62F, 0.0F, 0.12F));
			root.addOrReplaceChild("collar",
					CubeListBuilder.create().texOffs(0, 36).addBox(-4.5F, -2.5F, -3.0F, 9.0F, 3.0F, 6.0F),
					PartPose.offset(0.0F, 0.0F, 0.0F));
			root.addOrReplaceChild("torso",
					CubeListBuilder.create().texOffs(34, 36).addBox(-3.5F, 0.0F, -2.5F, 7.0F, 12.0F, 5.0F),
					PartPose.offset(0.0F, -1.5F, 0.0F));
			root.addOrReplaceChild("skirt",
					CubeListBuilder.create().texOffs(0, 56).addBox(-4.5F, 0.0F, -3.5F, 9.0F, 13.0F, 7.0F),
					PartPose.offset(0.0F, 10.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(40, 56).addBox(-3.0F, -1.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(-5.0F, 0.5F, 0.0F));
			rArm.addOrReplaceChild("sleeve",
					CubeListBuilder.create().texOffs(60, 56).addBox(-3.5F, 4.0F, -2.5F, 5.0F, 6.0F, 5.0F),
					PartPose.ZERO);
			rArm.addOrReplaceChild("staff",
					CubeListBuilder.create().texOffs(84, 56).addBox(-2.0F, -6.0F, -6.0F, 2.0F, 22.0F, 2.0F),
					PartPose.rotation(0.28F, 0.0F, 0.0F));
			rArm.addOrReplaceChild("staff_head",
					CubeListBuilder.create().texOffs(96, 56).addBox(-3.0F, -9.8F, -7.0F, 4.0F, 4.0F, 4.0F),
					PartPose.rotation(0.28F, 0.0F, 0.0F));
			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(40, 56).mirror().addBox(-1.0F, -1.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(5.0F, 0.5F, 0.0F));
			lArm.addOrReplaceChild("sleeve",
					CubeListBuilder.create().texOffs(60, 56).mirror().addBox(-1.5F, 4.0F, -2.5F, 5.0F, 6.0F, 5.0F),
					PartPose.ZERO);
			lArm.addOrReplaceChild("orb",
					CubeListBuilder.create().texOffs(96, 68).addBox(-1.0F, 9.0F, -6.5F, 3.0F, 3.0F, 3.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("right_foot",
					CubeListBuilder.create().texOffs(0, 80).addBox(-1.5F, 0.0F, -2.5F, 3.0F, 2.0F, 4.0F),
					PartPose.offset(-2.0F, 22.0F, 0.0F));
			root.addOrReplaceChild("left_foot",
					CubeListBuilder.create().texOffs(0, 80).mirror().addBox(-1.5F, 0.0F, -2.5F, 3.0F, 2.0F, 4.0F),
					PartPose.offset(2.0F, 22.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightFoot.xRot = w * 0.45F;
			this.leftFoot.xRot = -w * 0.45F;
			this.orb.y = Mth.sin(s.ageInTicks * 0.16F) * 1.1F;
			this.orb.yRot = s.ageInTicks * 0.08F;
			if (s.casting) {
				float wave = Mth.sin(s.ageInTicks * 0.45F) * 0.16F;
				this.rightArm.xRot = -1.65F + wave;
				this.leftArm.xRot = -1.35F - wave;
				this.orb.visible = true;
			} else {
				this.rightArm.xRot = -0.25F - w * 0.35F;
				this.leftArm.xRot = -0.15F + w * 0.35F;
				this.orb.visible = true;
			}
		}
	}

	/** Ember Wizard (~2.20m): horned brass-crowned Nether pyromancer with magma mantle & brazier staff. */
	public static final class EmberWizardModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart core;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;
		private final ModelPart coatBack;

		public EmberWizardModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.core = this.rightArm.getChild("core");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
			this.coatBack = this.root().getChild("coat_back");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -8.0F, -3.5F, 7.0F, 8.0F, 7.0F),
					PartPose.offset(0.0F, -2.0F, 0.0F));
			head.addOrReplaceChild("crown",
					CubeListBuilder.create().texOffs(32, 0).addBox(-4.5F, -9.8F, -4.5F, 9.0F, 3.0F, 9.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("horn_l",
					CubeListBuilder.create().texOffs(72, 0).addBox(4.0F, -14.5F, -1.5F, 2.0F, 7.0F, 2.0F),
					PartPose.rotation(-0.22F, 0.0F, 0.28F));
			head.addOrReplaceChild("horn_r",
					CubeListBuilder.create().texOffs(72, 0).mirror().addBox(-6.0F, -14.5F, -1.5F, 2.0F, 7.0F, 2.0F),
					PartPose.rotation(-0.22F, 0.0F, -0.28F));
			head.addOrReplaceChild("spike_f",
					CubeListBuilder.create().texOffs(84, 0).addBox(-1.0F, -13.0F, -5.0F, 2.0F, 4.0F, 2.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("mantle",
					CubeListBuilder.create().texOffs(0, 20).addBox(-6.5F, -2.0F, -3.5F, 13.0F, 4.0F, 7.0F),
					PartPose.offset(0.0F, -0.5F, 0.0F));
			root.addOrReplaceChild("pauldron_r",
					CubeListBuilder.create().texOffs(44, 20).addBox(-2.5F, -2.5F, -3.0F, 5.0F, 5.0F, 6.0F),
					PartPose.offsetAndRotation(-7.0F, -0.5F, 0.0F, 0.0F, 0.0F, 0.22F));
			root.addOrReplaceChild("pauldron_l",
					CubeListBuilder.create().texOffs(44, 20).mirror().addBox(-2.5F, -2.5F, -3.0F, 5.0F, 5.0F, 6.0F),
					PartPose.offsetAndRotation(7.0F, -0.5F, 0.0F, 0.0F, 0.0F, -0.22F));
			root.addOrReplaceChild("torso",
					CubeListBuilder.create().texOffs(70, 20).addBox(-4.0F, 0.0F, -2.5F, 8.0F, 12.0F, 5.0F),
					PartPose.offset(0.0F, -1.0F, 0.0F));
			root.addOrReplaceChild("coat_r",
					CubeListBuilder.create().texOffs(0, 42).addBox(-4.5F, 0.0F, -2.5F, 4.0F, 12.0F, 5.0F),
					PartPose.offsetAndRotation(-0.5F, 10.5F, 0.0F, 0.08F, 0.0F, 0.14F));
			root.addOrReplaceChild("coat_l",
					CubeListBuilder.create().texOffs(0, 42).mirror().addBox(0.5F, 0.0F, -2.5F, 4.0F, 12.0F, 5.0F),
					PartPose.offsetAndRotation(0.5F, 10.5F, 0.0F, 0.08F, 0.0F, -0.14F));
			root.addOrReplaceChild("coat_back",
					CubeListBuilder.create().texOffs(22, 42).addBox(-4.5F, 0.0F, 1.5F, 9.0F, 13.0F, 2.0F),
					PartPose.offsetAndRotation(0.0F, 10.0F, 1.0F, 0.18F, 0.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(50, 42).addBox(-3.0F, -1.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(-5.5F, 0.5F, 0.0F));
			rArm.addOrReplaceChild("staff",
					CubeListBuilder.create().texOffs(90, 42).addBox(-2.0F, -8.0F, -6.5F, 2.0F, 24.0F, 2.0F),
					PartPose.rotation(0.2F, 0.0F, 0.0F));
			rArm.addOrReplaceChild("prong_l",
					CubeListBuilder.create().texOffs(102, 42).addBox(-4.2F, -12.0F, -6.5F, 2.0F, 5.0F, 2.0F),
					PartPose.rotation(0.2F, 0.0F, 0.22F));
			rArm.addOrReplaceChild("prong_r",
					CubeListBuilder.create().texOffs(102, 42).mirror().addBox(0.2F, -12.0F, -6.5F, 2.0F, 5.0F, 2.0F),
					PartPose.rotation(0.2F, 0.0F, -0.22F));
			rArm.addOrReplaceChild("core",
					CubeListBuilder.create().texOffs(102, 54).addBox(-3.0F, -11.5F, -7.5F, 4.0F, 4.0F, 4.0F),
					PartPose.rotation(0.2F, 0.0F, 0.0F));
			root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(50, 42).mirror().addBox(-1.0F, -1.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(5.5F, 0.5F, 0.0F));
			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(70, 42).addBox(-1.5F, 0.0F, -2.0F, 3.0F, 12.0F, 4.0F),
					PartPose.offset(-2.2F, 12.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(70, 42).mirror().addBox(-1.5F, 0.0F, -2.0F, 3.0F, 12.0F, 4.0F),
					PartPose.offset(2.2F, 12.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightLeg.xRot = w * 0.85F;
			this.leftLeg.xRot = -w * 0.85F;
			this.coatBack.xRot = 0.16F + Math.abs(w) * 0.18F + Mth.sin(s.ageInTicks * 0.1F) * 0.05F;
			this.core.yRot = s.ageInTicks * 0.12F;
			if (s.casting) {
				float pulse = Mth.sin(s.ageInTicks * 0.5F) * 0.18F;
				this.rightArm.xRot = -1.8F + pulse;
				this.leftArm.xRot = -1.25F - pulse;
			} else {
				this.rightArm.xRot = -0.35F - w * 0.5F;
				this.leftArm.xRot = -0.15F + w * 0.5F;
			}
		}
	}

	/** Skeleton Army (~1.99m): lean skeletal soldier with nasal helm, ribcage armor, buckler & broad blade. */
	public static final class SkeletonArmyModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;
		private final ModelPart cloak;

		public SkeletonArmyModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
			this.cloak = this.root().getChild("cloak");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -7.0F, -3.5F, 7.0F, 7.0F, 7.0F),
					PartPose.offset(0.0F, 1.0F, 0.0F));
			head.addOrReplaceChild("helm",
					CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -8.2F, -4.0F, 8.0F, 3.0F, 8.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("nasal",
					CubeListBuilder.create().texOffs(68, 0).addBox(-0.5F, -5.5F, -4.2F, 1.0F, 4.0F, 1.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("crest",
					CubeListBuilder.create().texOffs(76, 0).addBox(-1.0F, -10.5F, -2.5F, 2.0F, 3.0F, 6.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("torso",
					CubeListBuilder.create().texOffs(0, 18).addBox(-3.5F, 0.0F, -2.0F, 7.0F, 11.0F, 4.0F),
					PartPose.offset(0.0F, 1.0F, 0.0F));
			root.addOrReplaceChild("cloak",
					CubeListBuilder.create().texOffs(72, 18).addBox(-3.0F, 0.0F, 2.0F, 6.0F, 12.0F, 1.0F),
					PartPose.offsetAndRotation(0.0F, 1.5F, 0.2F, 0.14F, 0.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(46, 18).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 12.0F, 2.0F),
					PartPose.offset(-5.0F, 2.0F, 0.0F));
			rArm.addOrReplaceChild("pauldron",
					CubeListBuilder.create().texOffs(26, 18).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 3.0F, 4.0F),
					PartPose.ZERO);
			rArm.addOrReplaceChild("blade",
					CubeListBuilder.create().texOffs(20, 38).addBox(-1.0F, -3.5F, -8.5F, 2.0F, 13.0F, 1.0F),
					PartPose.rotation(1.22F, 0.0F, 0.0F));
			rArm.addOrReplaceChild("hilt",
					CubeListBuilder.create().texOffs(30, 38).addBox(-2.0F, 9.0F, -9.0F, 4.0F, 1.0F, 2.0F),
					PartPose.rotation(1.22F, 0.0F, 0.0F));
			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(46, 18).mirror().addBox(-1.0F, -1.0F, -1.0F, 2.0F, 12.0F, 2.0F),
					PartPose.offset(5.0F, 2.0F, 0.0F));
			lArm.addOrReplaceChild("pauldron",
					CubeListBuilder.create().texOffs(26, 18).mirror().addBox(-2.0F, -2.0F, -2.0F, 4.0F, 3.0F, 4.0F),
					PartPose.ZERO);
			lArm.addOrReplaceChild("shield",
					CubeListBuilder.create().texOffs(0, 38).addBox(0.5F, 4.0F, -3.5F, 6.0F, 7.0F, 1.0F),
					PartPose.rotation(0.0F, -0.65F, 0.0F));
			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(58, 18).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 12.0F, 2.0F),
					PartPose.offset(-2.0F, 12.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(58, 18).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 12.0F, 2.0F),
					PartPose.offset(2.0F, 12.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightArm.xRot = -0.45F - w * 0.72F;
			this.leftArm.xRot = -0.32F + w * 0.45F;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
			this.cloak.xRot = 0.14F + Math.abs(w) * 0.22F;
		}
	}

	/** Bone Dog (~0.90m high x 1.4m long): quadrupedal skeletal hound with skull+jaw, ribcage & leaping stretch. */
	public static final class BoneDogModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart jaw;
		private final ModelPart chest;
		private final ModelPart legFL;
		private final ModelPart legFR;
		private final ModelPart legBL;
		private final ModelPart legBR;
		private final ModelPart tail;

		public BoneDogModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.jaw = this.head.getChild("jaw");
			this.chest = this.root().getChild("chest");
			this.legFL = this.root().getChild("leg_fl");
			this.legFR = this.root().getChild("leg_fr");
			this.legBL = this.root().getChild("leg_bl");
			this.legBR = this.root().getChild("leg_br");
			this.tail = this.root().getChild("tail");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 5.0F, 6.0F),
					PartPose.offset(0.0F, 12.0F, -7.5F));
			head.addOrReplaceChild("snout",
					CubeListBuilder.create().texOffs(28, 0).addBox(-2.0F, -0.5F, -9.5F, 4.0F, 2.0F, 5.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("jaw",
					CubeListBuilder.create().texOffs(50, 0).addBox(-2.0F, 1.5F, -8.5F, 4.0F, 1.0F, 4.0F),
					PartPose.offset(0.0F, 0.2F, 0.0F));
			head.addOrReplaceChild("ear_l",
					CubeListBuilder.create().texOffs(70, 0).addBox(1.5F, -5.5F, -1.5F, 2.0F, 3.0F, 1.0F),
					PartPose.rotation(-0.2F, 0.0F, 0.15F));
			head.addOrReplaceChild("ear_r",
					CubeListBuilder.create().texOffs(70, 0).mirror().addBox(-3.5F, -5.5F, -1.5F, 2.0F, 3.0F, 1.0F),
					PartPose.rotation(-0.2F, 0.0F, -0.15F));
			PartDefinition chest = root.addOrReplaceChild("chest",
					CubeListBuilder.create().texOffs(0, 16).addBox(-3.0F, -3.0F, -3.5F, 6.0F, 6.0F, 7.0F),
					PartPose.offset(0.0F, 14.0F, -3.0F));
			chest.addOrReplaceChild("spine_fin",
					CubeListBuilder.create().texOffs(56, 16).addBox(-0.5F, -4.5F, -2.5F, 1.0F, 2.0F, 5.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("pelvis",
					CubeListBuilder.create().texOffs(30, 16).addBox(-2.0F, -2.0F, 0.0F, 4.0F, 4.0F, 7.0F),
					PartPose.offset(0.0F, 13.5F, 0.0F));
			PartDefinition fl = root.addOrReplaceChild("leg_fl",
					CubeListBuilder.create().texOffs(0, 34).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.offset(-2.2F, 15.5F, -5.0F));
			fl.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(14, 34).addBox(-1.0F, 4.5F, -0.8F, 2.0F, 4.0F, 2.0F), PartPose.ZERO);
			PartDefinition fr = root.addOrReplaceChild("leg_fr",
					CubeListBuilder.create().texOffs(0, 34).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.offset(2.2F, 15.5F, -5.0F));
			fr.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(14, 34).mirror().addBox(-1.0F, 4.5F, -0.8F, 2.0F, 4.0F, 2.0F), PartPose.ZERO);
			PartDefinition bl = root.addOrReplaceChild("leg_bl",
					CubeListBuilder.create().texOffs(0, 34).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.offset(-1.9F, 15.5F, 5.5F));
			bl.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(14, 34).addBox(-1.0F, 4.5F, -1.2F, 2.0F, 4.0F, 2.0F), PartPose.ZERO);
			PartDefinition br = root.addOrReplaceChild("leg_br",
					CubeListBuilder.create().texOffs(0, 34).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.offset(1.9F, 15.5F, 5.5F));
			br.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(14, 34).mirror().addBox(-1.0F, 4.5F, -1.2F, 2.0F, 4.0F, 2.0F), PartPose.ZERO);
			root.addOrReplaceChild("tail",
					CubeListBuilder.create().texOffs(28, 34).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 7.0F),
					PartPose.offsetAndRotation(0.0F, 12.2F, 6.8F, 0.45F, 0.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s) * 1.15F;
			this.head.yRot = yawRad(s);
			this.head.xRot = s.leaping ? -0.25F : pitchRad(s);
			this.jaw.xRot = s.leaping ? 0.52F : 0.06F + Mth.sin(s.ageInTicks * 0.22F) * 0.04F;
			this.chest.xRot = s.leaping ? -0.28F : 0.0F;
			this.legFL.xRot = s.leaping ? -1.05F : w;
			this.legFR.xRot = s.leaping ? -0.95F : -w;
			this.legBL.xRot = s.leaping ? 1.05F : -w;
			this.legBR.xRot = s.leaping ? 0.95F : w;
			this.tail.yRot = Mth.sin(s.ageInTicks * 0.35F) * 0.4F;
		}
	}

	/** Boggart (~1.15m): short hunched asymmetrical mud creature with explicit multi-phase sink/emerge offsets. */
	public static final class BoggartModel extends EntityModel<S15MobRenderState> {
		private final ModelPart rootGroup;
		private final ModelPart head;
		private final ModelPart leftArmLong;
		private final ModelPart rightArmShort;

		public BoggartModel() {
			super(buildRoot());
			this.rootGroup = this.root();
			this.head = this.root().getChild("head");
			this.leftArmLong = this.root().getChild("arm_long");
			this.rightArmShort = this.root().getChild("arm_short");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -5.5F, -4.0F, 8.0F, 6.0F, 7.0F),
					PartPose.offsetAndRotation(-0.6F, 11.5F, -2.0F, 0.16F, 0.0F, -0.08F));
			head.addOrReplaceChild("reed",
					CubeListBuilder.create().texOffs(54, 22).addBox(2.0F, -10.0F, -1.0F, 1.0F, 5.0F, 1.0F),
					PartPose.rotation(0.18F, 0.0F, 0.25F));
			root.addOrReplaceChild("body",
					CubeListBuilder.create().texOffs(34, 0).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 8.0F, 6.0F),
					PartPose.offsetAndRotation(0.0F, 11.0F, -0.2F, 0.2F, 0.0F, 0.0F));
			root.addOrReplaceChild("hump",
					CubeListBuilder.create().texOffs(68, 0).addBox(1.0F, -2.5F, -2.0F, 5.0F, 6.0F, 5.0F),
					PartPose.offsetAndRotation(0.0F, 10.5F, 1.0F, 0.24F, 0.0F, 0.16F));
			root.addOrReplaceChild("moss_tuft",
					CubeListBuilder.create().texOffs(64, 22).addBox(-5.0F, -1.5F, -1.0F, 4.0F, 3.0F, 3.0F),
					PartPose.offset(0.0F, 11.5F, 1.5F));
			// Intentionally asymmetrical arms (left drags low near ground!)
			root.addOrReplaceChild("arm_long",
					CubeListBuilder.create().texOffs(0, 22).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 12.0F, 3.0F),
					PartPose.offset(-5.5F, 11.5F, -0.5F));
			root.addOrReplaceChild("arm_short",
					CubeListBuilder.create().texOffs(18, 22).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 8.0F, 3.0F),
					PartPose.offset(5.5F, 12.0F, 0.0F));
			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(36, 22).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 5.0F, 3.0F),
					PartPose.offset(-2.0F, 19.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(36, 22).mirror().addBox(-1.5F, 0.0F, -1.5F, 3.0F, 5.0F, 3.0F),
					PartPose.offset(2.0F, 19.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			float sinkFraction = switch (s.burrowPhase) {
				case 1 -> 0.12F * s.burrowProgress;                 // TELEGRAPHING crouch shake
				case 2 -> 0.12F + 0.88F * s.burrowProgress;         // SINKING smoothly underground
				case 3 -> 1.0F;                                     // BURROWED mostly beneath mud
				case 4 -> 1.0F - s.burrowProgress;                  // EMERGING burst upward
				default -> s.burrowed ? 1.0F : 0.0F;
			};
			this.rootGroup.y = sinkFraction * 19.5F;
			this.rootGroup.zRot = s.burrowPhase == 1 ? Mth.sin(s.ageInTicks * 1.6F) * 0.14F : 0.0F;
			this.rootGroup.visible = s.burrowPhase != 3;
			this.head.yRot = yawRad(s);
			this.head.xRot = 0.16F + pitchRad(s);
			this.leftArmLong.xRot = s.burrowPhase == 1 ? -0.9F : -0.35F - w * 0.9F;
			this.rightArmShort.xRot = s.burrowPhase == 4 ? -1.4F : -0.25F + w * 0.9F;
		}
	}

	/** Frog Warrior (~1.45m): stocky amphibian warrior with protruding eyes, spear & aimed telescoping mouth tongue! */
	public static final class FrogWarriorModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart jaw;
		private final ModelPart tonguePivot;
		private final ModelPart tongueSeg1;
		private final ModelPart tongueSeg2;
		private final ModelPart tongueTip;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public FrogWarriorModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.jaw = this.head.getChild("jaw");
			this.tonguePivot = this.head.getChild("tongue_pivot");
			this.tongueSeg1 = this.tonguePivot.getChild("tongue_seg1");
			this.tongueSeg2 = this.tonguePivot.getChild("tongue_seg2");
			this.tongueTip = this.tonguePivot.getChild("tongue_tip");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -5.0F, -4.0F, 10.0F, 5.0F, 8.0F),
					PartPose.offset(0.0F, 7.0F, -0.5F));
			head.addOrReplaceChild("eye_r",
					CubeListBuilder.create().texOffs(40, 0).addBox(-4.6F, -7.2F, -3.6F, 3.0F, 3.0F, 3.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("eye_l",
					CubeListBuilder.create().texOffs(40, 0).mirror().addBox(1.6F, -7.2F, -3.6F, 3.0F, 3.0F, 3.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("jaw",
					CubeListBuilder.create().texOffs(56, 0).addBox(-4.5F, -0.8F, -3.8F, 9.0F, 2.0F, 7.0F),
					PartPose.offset(0.0F, 0.2F, 0.0F));
			// Dedicated telescoping coral-pink tongue anchored RIGHT inside the mouth opening (z = -3.8, y = -1.2)!
			PartDefinition tPivot = head.addOrReplaceChild("tongue_pivot",
					CubeListBuilder.create(),
					PartPose.offset(0.0F, -1.2F, -3.6F));
			tPivot.addOrReplaceChild("tongue_seg1",
					CubeListBuilder.create().texOffs(0, 20).addBox(-1.0F, -0.5F, -16.0F, 2.0F, 1.0F, 16.0F),
					PartPose.ZERO);
			tPivot.addOrReplaceChild("tongue_seg2",
					CubeListBuilder.create().texOffs(0, 20).addBox(-1.0F, -0.5F, -16.0F, 2.0F, 1.0F, 16.0F),
					PartPose.ZERO);
			tPivot.addOrReplaceChild("tongue_tip",
					CubeListBuilder.create().texOffs(40, 20).addBox(-1.5F, -0.6F, -4.0F, 3.0F, 1.0F, 4.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("torso",
					CubeListBuilder.create().texOffs(0, 42).addBox(-4.5F, 0.0F, -3.5F, 9.0F, 9.0F, 7.0F),
					PartPose.offset(0.0F, 7.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(56, 42).addBox(-2.0F, 0.0F, -1.5F, 3.0F, 9.0F, 3.0F),
					PartPose.offset(-6.0F, 8.0F, 0.0F));
			rArm.addOrReplaceChild("pauldron",
					CubeListBuilder.create().texOffs(36, 42).addBox(-2.5F, -1.0F, -2.0F, 4.0F, 3.0F, 4.0F),
					PartPose.ZERO);
			rArm.addOrReplaceChild("spear_shaft",
					CubeListBuilder.create().texOffs(0, 62).addBox(-2.2F, -10.0F, -4.5F, 2.0F, 22.0F, 2.0F),
					PartPose.rotation(0.75F, 0.0F, 0.0F));
			rArm.addOrReplaceChild("spear_head",
					CubeListBuilder.create().texOffs(14, 62).addBox(-2.7F, -15.5F, -4.0F, 3.0F, 6.0F, 1.0F),
					PartPose.rotation(0.75F, 0.0F, 0.0F));
			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(56, 42).mirror().addBox(-1.0F, 0.0F, -1.5F, 3.0F, 9.0F, 3.0F),
					PartPose.offset(6.0F, 8.0F, 0.0F));
			lArm.addOrReplaceChild("pauldron",
					CubeListBuilder.create().texOffs(36, 42).mirror().addBox(-1.5F, -1.0F, -2.0F, 4.0F, 3.0F, 4.0F),
					PartPose.ZERO);
			PartDefinition rLeg = root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(72, 42).addBox(-2.0F, 0.0F, -2.5F, 4.0F, 6.0F, 5.0F),
					PartPose.offset(-3.0F, 16.0F, 0.0F));
			rLeg.addOrReplaceChild("foot",
					CubeListBuilder.create().texOffs(94, 42).addBox(-2.5F, 6.0F, -4.0F, 5.0F, 2.0F, 6.0F),
					PartPose.ZERO);
			PartDefinition lLeg = root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(72, 42).mirror().addBox(-2.0F, 0.0F, -2.5F, 4.0F, 6.0F, 5.0F),
					PartPose.offset(3.0F, 16.0F, 0.0F));
			lLeg.addOrReplaceChild("foot",
					CubeListBuilder.create().texOffs(94, 42).mirror().addBox(-2.5F, 6.0F, -4.0F, 5.0F, 2.0F, 6.0F),
					PartPose.ZERO);
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			float ext = (float) MobBehaviorMath.tongueExtensionFraction(s.tongueTicks, Math.max(1, s.tongueDurationTicks));
			this.head.xRot = ext > 0.05F ? -0.18F : pitchRad(s);
			this.jaw.xRot = ext > 0.02F ? 0.58F * Math.min(1.0F, ext * 1.6F) : 0.0F;
			boolean showTongue = ext > 0.02F;
			this.tonguePivot.visible = showTongue;
			if (showTongue) {
				// Pure z-telescoping segments (zero stretched UVs, extends up to ~2.4 blocks visually from mouth!)
				float totalPx = ext * 34.0F;
				this.tonguePivot.xRot = s.tonguePitch;
				this.tongueSeg1.z = Math.max(0.0F, 16.0F - Math.min(16.0F, totalPx));
				this.tongueSeg2.visible = totalPx > 16.0F;
				this.tongueSeg2.z = Math.max(-16.0F, 16.0F - totalPx);
				this.tongueTip.z = -totalPx;
			}
			this.rightArm.xRot = -0.55F - w * 0.55F;
			this.leftArm.xRot = w * 0.55F;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
		}
	}

	/** Thorn Treant (~3.25m): towering ancient bark guardian with tiered foliage crown, thorns & root legs. */
	public static final class ThornTreantModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public ThornTreantModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -10.0F, -4.0F, 10.0F, 10.0F, 8.0F),
					PartPose.offset(0.0F, -7.0F, -0.5F));
			head.addOrReplaceChild("canopy_lo",
					CubeListBuilder.create().texOffs(40, 0).addBox(-9.0F, -16.0F, -7.0F, 18.0F, 6.0F, 14.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("canopy_hi",
					CubeListBuilder.create().texOffs(0, 24).addBox(-6.0F, -21.0F, -5.0F, 12.0F, 5.0F, 10.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("vine_l",
					CubeListBuilder.create().texOffs(104, 24).addBox(6.5F, -10.0F, -6.5F, 2.0F, 8.0F, 1.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("vine_r",
					CubeListBuilder.create().texOffs(104, 24).addBox(-8.5F, -10.0F, -5.5F, 2.0F, 8.0F, 1.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("trunk",
					CubeListBuilder.create().texOffs(48, 24).addBox(-6.0F, 0.0F, -4.0F, 12.0F, 16.0F, 8.0F),
					PartPose.offset(0.0F, -7.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(0, 52).addBox(-3.0F, -1.0F, -3.0F, 6.0F, 12.0F, 6.0F),
					PartPose.offset(-9.0F, -6.0F, 0.0F));
			rArm.addOrReplaceChild("forearm",
					CubeListBuilder.create().texOffs(28, 52).addBox(-3.5F, 10.0F, -3.5F, 7.0F, 11.0F, 6.0F),
					PartPose.rotation(-0.18F, 0.0F, 0.0F));
			rArm.addOrReplaceChild("thorn",
					CubeListBuilder.create().texOffs(92, 24).addBox(-1.0F, -5.5F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.rotation(0.0F, 0.0F, -0.35F));
			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(0, 52).mirror().addBox(-3.0F, -1.0F, -3.0F, 6.0F, 12.0F, 6.0F),
					PartPose.offset(9.0F, -6.0F, 0.0F));
			lArm.addOrReplaceChild("forearm",
					CubeListBuilder.create().texOffs(28, 52).mirror().addBox(-3.5F, 10.0F, -3.5F, 7.0F, 11.0F, 6.0F),
					PartPose.rotation(-0.18F, 0.0F, 0.0F));
			lArm.addOrReplaceChild("thorn",
					CubeListBuilder.create().texOffs(92, 24).addBox(-1.0F, -5.5F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.rotation(0.0F, 0.0F, 0.35F));
			PartDefinition rLeg = root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(58, 52).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 13.0F, 6.0F),
					PartPose.offset(-3.5F, 8.5F, 0.0F));
			rLeg.addOrReplaceChild("foot",
					CubeListBuilder.create().texOffs(86, 52).addBox(-3.5F, 12.5F, -5.0F, 7.0F, 3.0F, 9.0F),
					PartPose.ZERO);
			PartDefinition lLeg = root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(58, 52).mirror().addBox(-3.0F, 0.0F, -3.0F, 6.0F, 13.0F, 6.0F),
					PartPose.offset(3.5F, 8.5F, 0.0F));
			lLeg.addOrReplaceChild("foot",
					CubeListBuilder.create().texOffs(86, 52).mirror().addBox(-3.5F, 12.5F, -5.0F, 7.0F, 3.0F, 9.0F),
					PartPose.ZERO);
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s) * 0.5F;
			this.head.yRot = yawRad(s) * 0.55F;
			this.head.xRot = pitchRad(s) * 0.4F;
			this.rightArm.xRot = -w;
			this.leftArm.xRot = w;
			this.rightLeg.xRot = w * 0.9F;
			this.leftLeg.xRot = -w * 0.9F;
		}
	}

	/** Sporeling (~0.85m): tiny cap-dominant bouncing mushroom mob. */
	public static final class SporelingModel extends EntityModel<S15MobRenderState> {
		private final ModelPart capMain;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightFoot;
		private final ModelPart leftFoot;

		public SporelingModel() {
			super(buildRoot());
			this.capMain = this.root().getChild("cap_main");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightFoot = this.root().getChild("right_foot");
			this.leftFoot = this.root().getChild("left_foot");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition cap = root.addOrReplaceChild("cap_main",
					CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -4.0F, -6.0F, 12.0F, 4.0F, 12.0F),
					PartPose.offset(0.0F, 16.0F, 0.0F));
			cap.addOrReplaceChild("cap_top",
					CubeListBuilder.create().texOffs(54, 0).addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("stem",
					CubeListBuilder.create().texOffs(0, 22).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 5.0F, 6.0F),
					PartPose.offset(0.0F, 16.0F, 0.0F));
			root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(28, 22).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F),
					PartPose.offset(-4.0F, 17.0F, 0.0F));
			root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(28, 22).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F),
					PartPose.offset(4.0F, 17.0F, 0.0F));
			root.addOrReplaceChild("right_foot",
					CubeListBuilder.create().texOffs(40, 22).addBox(-1.0F, 0.0F, -1.5F, 2.0F, 3.0F, 3.0F),
					PartPose.offset(-1.8F, 21.0F, 0.0F));
			root.addOrReplaceChild("left_foot",
					CubeListBuilder.create().texOffs(40, 22).mirror().addBox(-1.0F, 0.0F, -1.5F, 2.0F, 3.0F, 3.0F),
					PartPose.offset(1.8F, 21.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s) * 1.2F;
			this.capMain.zRot = Mth.sin(s.ageInTicks * 0.25F) * 0.1F;
			this.capMain.y = 16.0F - Math.abs(Mth.sin(s.walkAnimationPos * 0.7F)) * s.walkAnimationSpeed * 1.6F;
			this.rightArm.xRot = -w;
			this.leftArm.xRot = w;
			this.rightFoot.xRot = w;
			this.leftFoot.xRot = -w;
		}
	}

	/**
	 * Crystal Golem (~3.75m tall x 2.2m wide): enormous stone-and-amethyst monolith brute.
	 * All shoulder/back/forearm crystal spires hide cleanly once {@code s.shattered == true}.
	 */
	public static final class CrystalGolemModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart shoulderShards;
		private final ModelPart backCore;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rArmShard;
		private final ModelPart lArmShard;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public CrystalGolemModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.shoulderShards = this.root().getChild("shoulder_shards");
			this.backCore = this.root().getChild("back_core");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rArmShard = this.rightArm.getChild("arm_shard");
			this.lArmShard = this.leftArm.getChild("arm_shard");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			// Feet rest at y=24; top of head hits y=-27 (3.19m) and shoulder crystal cluster hits y=-36 (~3.75m)!
			root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -9.0F, -4.5F, 10.0F, 9.0F, 9.0F),
					PartPose.offset(0.0F, -18.0F, -1.0F));
			root.addOrReplaceChild("chest",
					CubeListBuilder.create().texOffs(42, 0).addBox(-10.0F, 0.0F, -6.0F, 20.0F, 16.0F, 12.0F),
					PartPose.offset(0.0F, -18.0F, 0.0F));
			root.addOrReplaceChild("pelvis",
					CubeListBuilder.create().texOffs(0, 32).addBox(-7.0F, 0.0F, -5.0F, 14.0F, 7.0F, 10.0F),
					PartPose.offset(0.0F, -2.0F, 0.0F));
			// Angled geode crystal clusters erupting outward from colossal shoulders (hidden after shatter!)
			PartDefinition shards = root.addOrReplaceChild("shoulder_shards", CubeListBuilder.create(), PartPose.offset(0.0F, -18.0F, 0.0F));
			shards.addOrReplaceChild("r_lg",
					CubeListBuilder.create().texOffs(86, 32).addBox(-13.5F, -12.0F, -2.5F, 5.0F, 13.0F, 5.0F),
					PartPose.rotation(-0.18F, 0.0F, -0.42F));
			shards.addOrReplaceChild("r_sm",
					CubeListBuilder.create().texOffs(74, 56).addBox(-15.5F, -7.0F, 1.0F, 4.0F, 8.0F, 4.0F),
					PartPose.rotation(0.22F, 0.0F, -0.78F));
			shards.addOrReplaceChild("l_lg",
					CubeListBuilder.create().texOffs(86, 32).mirror().addBox(8.5F, -12.0F, -2.5F, 5.0F, 13.0F, 5.0F),
					PartPose.rotation(-0.18F, 0.0F, 0.42F));
			shards.addOrReplaceChild("l_sm",
					CubeListBuilder.create().texOffs(74, 56).mirror().addBox(11.5F, -7.0F, 1.0F, 4.0F, 8.0F, 4.0F),
					PartPose.rotation(0.22F, 0.0F, 0.78F));
			root.addOrReplaceChild("back_core",
					CubeListBuilder.create().texOffs(94, 56).addBox(-3.0F, -5.0F, 5.5F, 6.0F, 8.0F, 4.0F),
					PartPose.offsetAndRotation(0.0F, -12.0F, 0.5F, -0.25F, 0.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(52, 32).addBox(-4.0F, -1.0F, -4.0F, 8.0F, 13.0F, 8.0F),
					PartPose.offset(-14.0F, -16.0F, 0.0F));
			rArm.addOrReplaceChild("fist",
					CubeListBuilder.create().texOffs(0, 56).addBox(-5.0F, 11.5F, -4.5F, 10.0F, 15.0F, 9.0F),
					PartPose.ZERO);
			rArm.addOrReplaceChild("arm_shard",
					CubeListBuilder.create().texOffs(74, 56).addBox(-7.0F, 10.0F, -2.0F, 4.0F, 8.0F, 4.0F),
					PartPose.rotation(0.0F, 0.0F, -0.35F));
			PartDefinition lArm = root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(52, 32).mirror().addBox(-4.0F, -1.0F, -4.0F, 8.0F, 13.0F, 8.0F),
					PartPose.offset(14.0F, -16.0F, 0.0F));
			lArm.addOrReplaceChild("fist",
					CubeListBuilder.create().texOffs(0, 56).mirror().addBox(-5.0F, 11.5F, -4.5F, 10.0F, 15.0F, 9.0F),
					PartPose.ZERO);
			lArm.addOrReplaceChild("arm_shard",
					CubeListBuilder.create().texOffs(74, 56).mirror().addBox(3.0F, 10.0F, -2.0F, 4.0F, 8.0F, 4.0F),
					PartPose.rotation(0.0F, 0.0F, 0.35F));
			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(42, 56).addBox(-3.5F, 0.0F, -3.5F, 7.0F, 16.0F, 7.0F),
					PartPose.offset(-4.5F, 8.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(42, 56).mirror().addBox(-3.5F, 0.0F, -3.5F, 7.0F, 16.0F, 7.0F),
					PartPose.offset(4.5F, 8.0F, 0.0F));
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s) * 0.48F;
			this.head.yRot = yawRad(s) * 0.5F;
			this.head.xRot = pitchRad(s) * 0.35F;
			boolean intact = !s.shattered;
			this.shoulderShards.visible = intact;
			this.backCore.visible = intact;
			this.rArmShard.visible = intact;
			this.lArmShard.visible = intact;
			this.rightArm.xRot = -w * 1.15F;
			this.leftArm.xRot = w * 1.15F;
			this.rightLeg.xRot = w * 0.85F;
			this.leftLeg.xRot = -w * 0.85F;
		}
	}

	/** Storm Hawk (~0.9m tall x ~2.85m wingspan): wide articulated two-segment feathered wings, hooked beak & banking. */
	public static final class StormHawkModel extends EntityModel<S15MobRenderState> {
		private final ModelPart rootGroup;
		private final ModelPart head;
		private final ModelPart rightWingInner;
		private final ModelPart rightWingOuter;
		private final ModelPart leftWingInner;
		private final ModelPart leftWingOuter;
		private final ModelPart tail;
		private final ModelPart talonsR;
		private final ModelPart talonsL;

		public StormHawkModel() {
			super(buildRoot());
			this.rootGroup = this.root();
			this.head = this.root().getChild("head");
			this.rightWingInner = this.root().getChild("right_wing_inner");
			this.rightWingOuter = this.rightWingInner.getChild("right_wing_outer");
			this.leftWingInner = this.root().getChild("left_wing_inner");
			this.leftWingOuter = this.leftWingInner.getChild("left_wing_outer");
			this.tail = this.root().getChild("tail");
			this.talonsR = this.root().getChild("talon_r");
			this.talonsL = this.root().getChild("talon_l");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -2.5F, -6.5F, 6.0F, 5.0F, 7.0F),
					PartPose.offset(0.0F, 12.0F, -5.5F));
			head.addOrReplaceChild("crest",
					CubeListBuilder.create().texOffs(28, 0).addBox(-2.0F, -4.0F, -1.5F, 4.0F, 2.0F, 4.0F),
					PartPose.rotation(-0.32F, 0.0F, 0.0F));
			head.addOrReplaceChild("beak_up",
					CubeListBuilder.create().texOffs(46, 0).addBox(-1.0F, -0.5F, -10.5F, 2.0F, 2.0F, 4.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("beak_tip",
					CubeListBuilder.create().texOffs(60, 0).addBox(-1.0F, 1.0F, -11.0F, 2.0F, 2.0F, 1.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("torso",
					CubeListBuilder.create().texOffs(0, 16).addBox(-3.5F, -3.0F, -5.5F, 7.0F, 6.0F, 11.0F),
					PartPose.offset(0.0F, 13.5F, 0.0F));

			PartDefinition rIn = root.addOrReplaceChild("right_wing_inner",
					CubeListBuilder.create().texOffs(40, 16).addBox(-10.0F, -1.0F, -3.5F, 10.0F, 2.0F, 7.0F),
					PartPose.offset(-3.5F, 12.5F, -1.0F));
			PartDefinition rOut = rIn.addOrReplaceChild("right_wing_outer",
					CubeListBuilder.create().texOffs(0, 36).addBox(-11.0F, -0.5F, -3.0F, 11.0F, 1.0F, 6.0F),
					PartPose.offset(-10.0F, 0.0F, 0.5F));
			rOut.addOrReplaceChild("tip",
					CubeListBuilder.create().texOffs(40, 36).addBox(-14.5F, -0.5F, -1.0F, 5.0F, 1.0F, 3.0F),
					PartPose.ZERO);

			PartDefinition lIn = root.addOrReplaceChild("left_wing_inner",
					CubeListBuilder.create().texOffs(40, 16).mirror().addBox(0.0F, -1.0F, -3.5F, 10.0F, 2.0F, 7.0F),
					PartPose.offset(3.5F, 12.5F, -1.0F));
			PartDefinition lOut = lIn.addOrReplaceChild("left_wing_outer",
					CubeListBuilder.create().texOffs(0, 36).mirror().addBox(0.0F, -0.5F, -3.0F, 11.0F, 1.0F, 6.0F),
					PartPose.offset(10.0F, 0.0F, 0.5F));
			lOut.addOrReplaceChild("tip",
					CubeListBuilder.create().texOffs(40, 36).mirror().addBox(9.5F, -0.5F, -1.0F, 5.0F, 1.0F, 3.0F),
					PartPose.ZERO);

			root.addOrReplaceChild("tail",
					CubeListBuilder.create().texOffs(0, 52).addBox(-4.5F, -0.5F, 0.0F, 9.0F, 1.0F, 10.0F),
					PartPose.offset(0.0F, 13.0F, 5.5F));
			PartDefinition tr = root.addOrReplaceChild("talon_r",
					CubeListBuilder.create().texOffs(42, 52).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.offset(-2.0F, 16.5F, 1.5F));
			tr.addOrReplaceChild("claw", CubeListBuilder.create().texOffs(54, 52).addBox(-1.5F, 4.5F, -2.0F, 3.0F, 1.0F, 3.0F), PartPose.ZERO);
			PartDefinition tl = root.addOrReplaceChild("talon_l",
					CubeListBuilder.create().texOffs(42, 52).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
					PartPose.offset(2.0F, 16.5F, 1.5F));
			tl.addOrReplaceChild("claw", CubeListBuilder.create().texOffs(54, 52).mirror().addBox(-1.5F, 4.5F, -2.0F, 3.0F, 1.0F, 3.0F), PartPose.ZERO);
			return LayerDefinition.create(mesh, TEX, TEX).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			this.head.yRot = yawRad(s) * 0.7F;
			if (s.diving) {
				this.rootGroup.xRot = Math.clamp(s.flightPitch + 0.55F, 0.35F, 0.95F);
				this.rootGroup.zRot = s.flightBank;
				this.rightWingInner.zRot = -0.35F;
				this.leftWingInner.zRot = 0.35F;
				this.rightWingOuter.zRot = -0.55F;
				this.leftWingOuter.zRot = 0.55F;
				this.talonsR.xRot = -0.75F;
				this.talonsL.xRot = -0.75F;
			} else if (s.airborne) {
				this.rootGroup.xRot = Math.clamp(s.flightPitch, -0.45F, 0.45F);
				this.rootGroup.zRot = s.flightBank;
				float flap = Mth.sin(s.ageInTicks * 0.48F) * 0.58F;
				float outerLag = Mth.sin(s.ageInTicks * 0.48F - 0.75F) * 0.42F;
				this.rightWingInner.zRot = flap;
				this.leftWingInner.zRot = -flap;
				this.rightWingOuter.zRot = outerLag;
				this.leftWingOuter.zRot = -outerLag;
				this.talonsR.xRot = 0.65F;
				this.talonsL.xRot = 0.65F;
			} else {
				this.rootGroup.xRot = 0.0F;
				this.rootGroup.zRot = 0.0F;
				this.rightWingInner.zRot = 0.95F;
				this.leftWingInner.zRot = -0.95F;
				this.rightWingOuter.zRot = 0.65F;
				this.leftWingOuter.zRot = -0.65F;
				this.talonsR.xRot = 0.0F;
				this.talonsL.xRot = 0.0F;
			}
			this.tail.xRot = Mth.sin(s.ageInTicks * 0.18F) * 0.08F + (s.diving ? -0.18F : 0.0F);
		}
	}
}
