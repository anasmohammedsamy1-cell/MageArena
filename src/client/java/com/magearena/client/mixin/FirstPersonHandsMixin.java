package com.magearena.client.mixin;

import com.magearena.client.book.BookDiagnostics;
import com.magearena.client.book.BookGizmos;
import com.magearena.client.book.BookTuning;
import com.magearena.client.book.SpellBookRenderer;
import com.magearena.items.SpellBook;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Spell Book in first person (dev build), round 12.
 * - The book hand is RIGID to the book. Its PoseStack is replaced by this frame's attachment (SpellBookRenderer), so
 *   it moves exactly as the book does. The provided pose is discarded for this arm.
 * - Vanilla arm motion is neutralised for the book hand: swing, equip (equipProgress), attack, hand height are passed
 *   as 0; the stack is EMPTY (no use animation, no second book). Other items are not touched.
 * - Local chain after the attachment (applied in order): translate HAND_X/Y/Z; tilt (book tilt); spin about the book's
 *   local axis (HAND_SPIN_*); rotation HAND_ROT X, then Y, then Z; translate so the hold point sits at the book
 *   position (the pivot); scale HAND_SCALE.
 * - The only own motion is the spin. Phase: the monotonic clock in SpellBookRenderer.
 * Order assumption: the four float ModifyVariables read the flag set by the ItemStack ModifyVariable, which is
 * declared first. Not runtime-tested yet.
 * Handler parameters must match the target descriptor exactly.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
	/** Render thread only: the arm being drawn holds the Spell Book (set in the ItemStack ModifyVariable). */
	private static boolean magearena$bookInHand;

	@Inject(method = "submitHandsWithItems", at = @At("HEAD"))
	private void magearena$submitSpellBook(float partialTick, PoseStack pose, SubmitNodeCollector collector,
			PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handsState, CallbackInfo ci) {
		if (com.magearena.core.DevBuildFlags.DEV_TOOLS) {
			BookDiagnostics.onHands(pose);
		}
		SpellBookRenderer.submitFirstPerson(collector);
	}

	/** Book in hand: the stack is swapped for EMPTY (no second book, no use animation). Vanilla mode keeps it (dev only). */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack magearena$emptyBookHand(ItemStack stack) {
		magearena$bookInHand = SpellBook.is(stack);
		boolean vanilla = com.magearena.core.DevBuildFlags.DEV_TOOLS && BookDiagnostics.vanillaHand;
		return magearena$bookInHand && !vanilla ? ItemStack.EMPTY : stack;
	}

	/** Swing progress (left click, attacks): 0 for the book hand. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float magearena$neutralSwing(float value) {
		return magearena$bookInHand ? 0.0F : value;
	}

	/** Equip / unequip and item-switch progress: 0 for the book hand. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float magearena$neutralEquip(float value) {
		return magearena$bookInHand ? 0.0F : value;
	}

	/** Attack animation progress: 0 for the book hand. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private float magearena$neutralAttack(float value) {
		return magearena$bookInHand ? 0.0F : value;
	}

	/** Hand height (vanilla equip offset): 0 for the book hand. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float magearena$neutralHeight(float value) {
		return magearena$bookInHand ? 0.0F : value;
	}

	/** Boosts the hand's lightmap so the glowing Spell Book visibly illuminates the player's hand in dark caves. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true)
	private int magearena$boostBookHandLight(int light) {
		if (!magearena$bookInHand || !SpellBookRenderer.attachReady()) {
			return light;
		}
		return com.magearena.fx.BookVisualMath.boostHandLight(
				light, SpellBookRenderer.currentCast(), SpellBookRenderer.currentCooldownDim(),
				true, SpellBookRenderer.holdOpenProgress());
	}

	/** Places the book hand from the attachment; hides it when asked (dev only). */
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void magearena$placeBookHand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handsState,
			float swing, float equipProgress, InteractionHand hand, float attackAnim, ItemStack stack,
			float handHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (com.magearena.core.DevBuildFlags.DEV_TOOLS) {
			BookDiagnostics.onArm(hand, magearena$bookInHand);
		}
		if (!magearena$bookInHand) {
			return;
		}
		if ((com.magearena.core.DevBuildFlags.DEV_TOOLS && BookDiagnostics.hideHand) || !SpellBookRenderer.attachReady()) {
			ci.cancel();
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		double hx = BookTuning.get(BookTuning.Param.HOLD_X);
		double hy = BookTuning.get(BookTuning.Param.HOLD_Y);
		double hz = BookTuning.get(BookTuning.Param.HOLD_Z);
		float s = (float) BookTuning.get(BookTuning.Param.HAND_SCALE);

		// Discard the provided pose for this arm: the top of the stack becomes this frame's attachment.
		boolean reduceMotion = SpellBookRenderer.reduceMotion();
		double holdOpen = SpellBookRenderer.holdOpenProgress();
		double[] flourish = com.magearena.fx.BookVisualMath.handOpenFlourish(holdOpen, reduceMotion);
		double[] organic = com.magearena.fx.BookVisualMath.organicHandAngles(SpellBookRenderer.frameSeconds(), reduceMotion);
		float entryY = (float) com.magearena.fx.BookVisualMath.entrySlideY(holdOpen, reduceMotion);
		float entryZDeg = (float) com.magearena.fx.BookVisualMath.entryTiltZDegrees(holdOpen, reduceMotion);

		pose.last().set(SpellBookRenderer.attachment().last());
		pose.translate((float) BookTuning.get(BookTuning.Param.HAND_X),
				(float) (BookTuning.get(BookTuning.Param.HAND_Y) + entryY + flourish[0]),
				(float) BookTuning.get(BookTuning.Param.HAND_Z));
		if (entryZDeg != 0.0F) {
			pose.rotateDegrees(Axis.ZP, entryZDeg);
		}
		pose.rotateDegrees(Axis.XP, (float) BookTuning.get(BookTuning.Param.TILT));
		float spin = SpellBookRenderer.spinDegrees();
		if (spin != 0.0F) {
			int axis = (int) Math.round(BookTuning.get(BookTuning.Param.HAND_SPIN_AXIS));
			pose.rotateDegrees(axis == 0 ? Axis.XP : axis == 2 ? Axis.ZP : Axis.YP, spin);
		}
		pose.rotateDegrees(Axis.XP, (float) (BookTuning.get(BookTuning.Param.HAND_ROT_X) + flourish[1] + organic[0]));
		pose.rotateDegrees(Axis.YP, (float) (BookTuning.get(BookTuning.Param.HAND_ROT_Y) + flourish[2] + organic[1]));
		pose.rotateDegrees(Axis.ZP, (float) (BookTuning.get(BookTuning.Param.HAND_ROT_Z) + flourish[3] + organic[2]));
		pose.translate((float) (-s * hx), (float) (-s * hy), (float) (-s * hz));
		pose.scale(s, s, s);

		if (com.magearena.core.DevBuildFlags.DEV_TOOLS) {
			SpellBookRenderer.checkPivot(pose.last().pose(), (float) hx, (float) hy, (float) hz);
			if (BookDiagnostics.calibrationMarker) {
				LocalPlayer player = mc.player;
				BookGizmos.box(pose, collector, player, BookGizmos.MARKER, hx, hy, hz, 0.04, 0.04, 0.04,
						BookGizmos.markerStack());
			}
		}
	}
}
