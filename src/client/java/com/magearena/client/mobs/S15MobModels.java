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
 * Ten distinct blocky vanilla-style EntityModels matching the 64x64 UV layout emitted by
 * {@code tools/art/generate_s15_mobs.py}. Built with pure LayerDefinition/MeshDefinition so no
 * extra model-layer registry plumbing is required.
 */
public final class S15MobModels {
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

	/** Shadow Wizard & Ember Wizard: pointed hat, robe, casting arms, and rune staff. */
	public static final class WizardModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public WizardModel() {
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
					CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
					PartPose.offset(0.0F, 0.0F, 0.0F));
			head.addOrReplaceChild("brim",
					CubeListBuilder.create().texOffs(0, 48).addBox(-5.0F, -9.0F, -5.0F, 10.0F, 1.0F, 10.0F),
					PartPose.ZERO);
			head.addOrReplaceChild("hat_cone",
					CubeListBuilder.create().texOffs(32, 0).addBox(-3.0F, -15.0F, -3.0F, 6.0F, 6.0F, 6.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("body",
					CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F),
					PartPose.offset(0.0F, 0.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(-5.0F, 2.0F, 0.0F));
			rArm.addOrReplaceChild("staff",
					CubeListBuilder.create().texOffs(48, 36).addBox(-2.0F, 2.0F, -6.0F, 2.0F, 14.0F, 2.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(5.0F, 2.0F, 0.0F));
			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(-2.0F, 12.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
					PartPose.offset(2.0F, 12.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
			if (s.casting) {
				float wave = Mth.sin(s.ageInTicks * 0.45F) * 0.15F;
				this.rightArm.xRot = -1.65F + wave;
				this.leftArm.xRot = -1.45F - wave;
			} else {
				this.rightArm.xRot = -w * 0.55F;
				this.leftArm.xRot = w * 0.55F;
			}
		}
	}

	/** Skeleton Army: lean armored skeletal soldier with blade. */
	public static final class SkeletonArmyModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public SkeletonArmyModel() {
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
			root.addOrReplaceChild("head",
					CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
					PartPose.offset(0.0F, 0.0F, 0.0F));
			root.addOrReplaceChild("body",
					CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F),
					PartPose.offset(0.0F, 0.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm",
					CubeListBuilder.create().texOffs(40, 16).addBox(-1.5F, -2.0F, -1.5F, 3.0F, 12.0F, 3.0F),
					PartPose.offset(-5.5F, 2.0F, 0.0F));
			rArm.addOrReplaceChild("blade",
					CubeListBuilder.create().texOffs(48, 36).addBox(-1.0F, 6.0F, -8.0F, 2.0F, 12.0F, 2.0F),
					PartPose.rotation(1.1F, 0.0F, 0.0F));
			root.addOrReplaceChild("left_arm",
					CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.5F, -2.0F, -1.5F, 3.0F, 12.0F, 3.0F),
					PartPose.offset(5.5F, 2.0F, 0.0F));
			root.addOrReplaceChild("right_leg",
					CubeListBuilder.create().texOffs(0, 16).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 12.0F, 3.0F),
					PartPose.offset(-2.0F, 12.0F, 0.0F));
			root.addOrReplaceChild("left_leg",
					CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-1.5F, 0.0F, -1.5F, 3.0F, 12.0F, 3.0F),
					PartPose.offset(2.0F, 12.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightArm.xRot = -0.35F - w * 0.7F;
			this.leftArm.xRot = -0.25F + w * 0.7F;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
		}
	}

	/** Bone Dog: quadruped skeletal hound that lunges forward when leaping. */
	public static final class BoneDogModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart body;
		private final ModelPart legFL;
		private final ModelPart legFR;
		private final ModelPart legBL;
		private final ModelPart legBR;
		private final ModelPart tail;

		public BoneDogModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.body = this.root().getChild("body");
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
					CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 6.0F, 6.0F),
					PartPose.offset(0.0F, 13.0F, -6.0F));
			head.addOrReplaceChild("snout",
					CubeListBuilder.create().texOffs(24, 0).addBox(-2.0F, 0.0F, -9.0F, 4.0F, 3.0F, 4.0F),
					PartPose.ZERO);
			root.addOrReplaceChild("body",
					CubeListBuilder.create().texOffs(0, 16).addBox(-3.0F, -3.0F, -6.0F, 6.0F, 6.0F, 12.0F),
					PartPose.offset(0.0F, 15.0F, 0.0F));
			root.addOrReplaceChild("leg_fl", CubeListBuilder.create().texOffs(36, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F), PartPose.offset(-2.0F, 18.0F, -4.5F));
			root.addOrReplaceChild("leg_fr", CubeListBuilder.create().texOffs(36, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F), PartPose.offset(2.0F, 18.0F, -4.5F));
			root.addOrReplaceChild("leg_bl", CubeListBuilder.create().texOffs(36, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F), PartPose.offset(-2.0F, 18.0F, 4.5F));
			root.addOrReplaceChild("leg_br", CubeListBuilder.create().texOffs(36, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F), PartPose.offset(2.0F, 18.0F, 4.5F));
			root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(48, 16).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 13.5F, 6.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.body.xRot = s.leaping ? -0.3F : 0.0F;
			this.legFL.xRot = s.leaping ? -0.9F : w;
			this.legFR.xRot = s.leaping ? -0.9F : -w;
			this.legBL.xRot = s.leaping ? 0.9F : -w;
			this.legBR.xRot = s.leaping ? 0.9F : w;
			this.tail.yRot = Mth.sin(s.ageInTicks * 0.25F) * 0.35F;
		}
	}

	/** Boggart: hunched mud creature that sinks into the ground while burrowed. */
	public static final class BoggartModel extends EntityModel<S15MobRenderState> {
		private final ModelPart rootGroup;
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;

		public BoggartModel() {
			super(buildRoot());
			this.rootGroup = this.root();
			this.head = this.root().getChild("head");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -6.0F, -3.5F, 8.0F, 6.0F, 7.0F), PartPose.offset(0.0F, 9.0F, -1.0F));
			root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 9.0F, 6.0F), PartPose.offset(0.0F, 9.0F, 0.0F));
			root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(44, 16).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 8.0F, 3.0F), PartPose.offset(-5.5F, 10.0F, 0.0F));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(44, 16).mirror().addBox(-1.5F, 0.0F, -1.5F, 3.0F, 8.0F, 3.0F), PartPose.offset(5.5F, 10.0F, 0.0F));
			root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 18).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offset(-2.2F, 18.0F, 0.0F));
			root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 18).mirror().addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offset(2.2F, 18.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.rootGroup.y = s.burrowed ? 11.0F : 0.0F;
			this.head.yRot = yawRad(s);
			this.head.xRot = pitchRad(s);
			this.rightArm.xRot = -0.35F - w;
			this.leftArm.xRot = -0.35F + w;
		}
	}

	/** Frog Warrior: armed swamp frog-folk with spear and visible tongue-lash lunge. */
	public static final class FrogWarriorModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public FrogWarriorModel() {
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
			root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -6.0F, -3.5F, 9.0F, 6.0F, 7.0F), PartPose.offset(0.0F, 8.0F, 0.0F));
			root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 9.0F, 6.0F), PartPose.offset(0.0F, 8.0F, 0.0F));
			PartDefinition rArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(44, 16).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 9.0F, 3.0F), PartPose.offset(-5.5F, 9.0F, 0.0F));
			rArm.addOrReplaceChild("spear", CubeListBuilder.create().texOffs(48, 36).addBox(-1.0F, 0.0F, -6.0F, 2.0F, 14.0F, 2.0F), PartPose.rotation(0.95F, 0.0F, 0.0F));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(44, 16).mirror().addBox(-1.5F, 0.0F, -1.5F, 3.0F, 9.0F, 3.0F), PartPose.offset(5.5F, 9.0F, 0.0F));
			root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 18).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 7.0F, 4.0F), PartPose.offset(-2.5F, 17.0F, 0.0F));
			root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 18).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 7.0F, 4.0F), PartPose.offset(2.5F, 17.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.head.yRot = yawRad(s);
			this.head.xRot = s.tongueTicks > 0 ? -0.3F : pitchRad(s);
			this.rightArm.xRot = -0.6F - w * 0.5F;
			this.leftArm.xRot = w * 0.5F;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
		}
	}

	/** Thorn Treant: tall woody guardian with crown foliage and heavy arms. */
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
			PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -10.0F, -4.0F, 10.0F, 10.0F, 8.0F), PartPose.offset(0.0F, -2.0F, 0.0F));
			head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -15.0F, -4.0F, 8.0F, 5.0F, 8.0F), PartPose.ZERO);
			root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 20).addBox(-5.0F, 0.0F, -4.0F, 10.0F, 14.0F, 8.0F), PartPose.offset(0.0F, -2.0F, 0.0F));
			root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(44, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 16.0F, 4.0F), PartPose.offset(-7.0F, -1.0F, 0.0F));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(44, 16).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 16.0F, 4.0F), PartPose.offset(7.0F, -1.0F, 0.0F));
			root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 22).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-3.0F, 12.0F, 0.0F));
			root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 22).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(3.0F, 12.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s) * 0.6F;
			this.head.yRot = yawRad(s) * 0.6F;
			this.rightArm.xRot = -w;
			this.leftArm.xRot = w;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
		}
	}

	/** Sporeling: compact bouncing mushroom mob. */
	public static final class SporelingModel extends EntityModel<S15MobRenderState> {
		private final ModelPart cap;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public SporelingModel() {
			super(buildRoot());
			this.cap = this.root().getChild("cap");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			root.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -5.0F, -5.0F, 10.0F, 5.0F, 10.0F), PartPose.offset(0.0F, 13.0F, 0.0F));
			root.addOrReplaceChild("stem", CubeListBuilder.create().texOffs(16, 18).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 7.0F, 6.0F), PartPose.offset(0.0F, 13.0F, 0.0F));
			root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 20).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offset(-1.8F, 20.0F, 0.0F));
			root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 20).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offset(1.8F, 20.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s);
			this.cap.zRot = Mth.sin(s.ageInTicks * 0.25F) * 0.08F;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
		}
	}

	/** Crystal Golem: heavy armored brute with shoulder crystal shards (hides shards once shattered). */
	public static final class CrystalGolemModel extends EntityModel<S15MobRenderState> {
		private final ModelPart head;
		private final ModelPart shards;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public CrystalGolemModel() {
			super(buildRoot());
			this.head = this.root().getChild("head");
			this.shards = this.root().getChild("shards");
			this.rightArm = this.root().getChild("right_arm");
			this.leftArm = this.root().getChild("left_arm");
			this.rightLeg = this.root().getChild("right_leg");
			this.leftLeg = this.root().getChild("left_leg");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.offset(0.0F, -2.0F, 0.0F));
			root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 18).addBox(-6.0F, 0.0F, -4.0F, 12.0F, 14.0F, 8.0F), PartPose.offset(0.0F, -2.0F, 0.0F));
			root.addOrReplaceChild("shards", CubeListBuilder.create().texOffs(36, 0).addBox(-8.5F, -6.0F, -2.0F, 4.0F, 6.0F, 4.0F).addBox(4.5F, -6.0F, -2.0F, 4.0F, 6.0F, 4.0F), PartPose.offset(0.0F, -1.0F, 0.0F));
			root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(44, 16).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 16.0F, 5.0F), PartPose.offset(-8.5F, -1.0F, 0.0F));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(44, 16).mirror().addBox(-2.5F, 0.0F, -2.5F, 5.0F, 16.0F, 5.0F), PartPose.offset(8.5F, -1.0F, 0.0F));
			root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 20).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-3.5F, 12.0F, 0.0F));
			root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 20).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(3.5F, 12.0F, 0.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			float w = swing(s) * 0.55F;
			this.head.yRot = yawRad(s) * 0.6F;
			this.shards.visible = !s.shattered;
			this.rightArm.xRot = -w;
			this.leftArm.xRot = w;
			this.rightLeg.xRot = w;
			this.leftLeg.xRot = -w;
		}
	}

	/** Storm Hawk: winged raptor with flapping animation and dive pitch. */
	public static final class StormHawkModel extends EntityModel<S15MobRenderState> {
		private final ModelPart rootGroup;
		private final ModelPart head;
		private final ModelPart rightWing;
		private final ModelPart leftWing;

		public StormHawkModel() {
			super(buildRoot());
			this.rootGroup = this.root();
			this.head = this.root().getChild("head");
			this.rightWing = this.root().getChild("right_wing");
			this.leftWing = this.root().getChild("left_wing");
		}

		private static ModelPart buildRoot() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -2.5F, -5.0F, 6.0F, 5.0F, 6.0F), PartPose.offset(0.0F, 12.0F, -5.0F));
			head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, 0.0F, -8.0F, 2.0F, 2.0F, 3.0F), PartPose.ZERO);
			root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 6.0F, 10.0F), PartPose.offset(0.0F, 14.0F, 0.0F));
			root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 32).addBox(-12.0F, -1.0F, -3.0F, 12.0F, 2.0F, 6.0F), PartPose.offset(-3.0F, 13.0F, 0.0F));
			root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 32).mirror().addBox(0.0F, -1.0F, -3.0F, 12.0F, 2.0F, 6.0F), PartPose.offset(3.0F, 13.0F, 0.0F));
			root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(36, 32).addBox(-2.0F, -0.5F, 0.0F, 4.0F, 1.0F, 8.0F), PartPose.offset(0.0F, 13.5F, 5.0F));
			root.addOrReplaceChild("talons", CubeListBuilder.create().texOffs(44, 16).addBox(-2.5F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F).addBox(0.5F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offset(0.0F, 17.0F, 1.0F));
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		@Override
		public void setupAnim(S15MobRenderState s) {
			super.setupAnim(s);
			this.head.yRot = yawRad(s);
			this.rootGroup.xRot = s.diving ? 0.55F : 0.0F;
			float flap = s.diving ? -0.45F : Mth.sin(s.ageInTicks * 0.45F) * 0.65F;
			this.rightWing.zRot = flap;
			this.leftWing.zRot = -flap;
		}
	}
}
