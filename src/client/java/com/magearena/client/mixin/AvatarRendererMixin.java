package com.magearena.client.mixin;

import com.magearena.client.book.BookCastState;
import com.magearena.client.book.SpellBookAvatarState;
import com.magearena.items.SpellBook;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Extracts Spell Book held state and entity id during {@link AvatarRenderer#extractRenderState}
 * so {@code ThirdPersonBookLayer} never touches a live entity during submission.
 * Also hides the flat Spell Book item from the avatar's hand and restores a normal
 * {@link HumanoidModel.ArmPose#EMPTY} pose for whichever arm holds the book, so the book
 * floats autonomously beside the player while their hand looks completely normal.
 * Uses {@code require = 0} so a mismatch cannot crash extraction.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL"),
			require = 0
	)
	private void magearena$extractSpellBook(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		if (!(state instanceof SpellBookAvatarState bookState)) {
			return;
		}
		boolean mainHeld = avatar instanceof Player player && SpellBook.is(player.getMainHandItem());
		boolean offHeld = avatar instanceof Player player && SpellBook.is(player.getOffhandItem());
		boolean held = mainHeld || offHeld;
		int entityId = avatar != null ? avatar.getId() : -1;

		boolean sprinting = avatar instanceof Player player && player.isSprinting();
		bookState.magearena$setHasSpellBook(held);
		bookState.magearena$setSpellBookEntityId(entityId);
		bookState.magearena$setSprinting(sprinting);
		if (entityId >= 0) {
			long now = System.nanoTime();
			BookCastState.setHeld(entityId, held, now);
			BookCastState.updateSprintBlend(entityId, held && sprinting, now);
		}

		// In third-person, clear ONLY the hand(s) holding the Spell Book and return the arm pose to normal.
		if (held) {
			HumanoidArm mainArm = state.mainArm;
			boolean rightBook = (mainArm == HumanoidArm.RIGHT && mainHeld) || (mainArm == HumanoidArm.LEFT && offHeld);
			boolean leftBook = (mainArm == HumanoidArm.LEFT && mainHeld) || (mainArm == HumanoidArm.RIGHT && offHeld);
			if (rightBook) {
				state.rightHandItemState.clear();
				state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
			}
			if (leftBook) {
				state.leftHandItemState.clear();
				state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
			}
		}
	}
}
