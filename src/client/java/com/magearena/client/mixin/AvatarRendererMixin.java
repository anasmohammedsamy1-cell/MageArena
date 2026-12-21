package com.magearena.client.mixin;

import com.magearena.client.book.SpellBookAvatarState;
import com.magearena.items.SpellBook;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Extracts Spell Book held state and entity id during {@link AvatarRenderer#extractRenderState}
 * so {@code ThirdPersonBookLayer} never touches a live entity during submission.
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
		if (state instanceof SpellBookAvatarState bookState) {
			boolean held = avatar instanceof Player player && SpellBook.held(player);
			bookState.magearena$setHasSpellBook(held);
			bookState.magearena$setSpellBookEntityId(avatar != null ? avatar.getId() : -1);
		}
	}
}
