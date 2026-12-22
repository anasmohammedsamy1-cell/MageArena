package com.magearena.client.mixin;

import com.magearena.client.book.SpellBookAvatarState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Stores Spell Book visibility and entity id on {@link AvatarRenderState} for third-person rendering. */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements SpellBookAvatarState {
	@Unique
	private boolean magearena$hasSpellBook;

	@Unique
	private int magearena$spellBookEntityId;

	@Unique
	private boolean magearena$sprinting;

	@Override
	public boolean magearena$hasSpellBook() {
		return this.magearena$hasSpellBook;
	}

	@Override
	public void magearena$setHasSpellBook(boolean held) {
		this.magearena$hasSpellBook = held;
	}

	@Override
	public int magearena$spellBookEntityId() {
		return this.magearena$spellBookEntityId;
	}

	@Override
	public void magearena$setSpellBookEntityId(int entityId) {
		this.magearena$spellBookEntityId = entityId;
	}

	@Override
	public boolean magearena$isSprinting() {
		return this.magearena$sprinting;
	}

	@Override
	public void magearena$setSprinting(boolean sprinting) {
		this.magearena$sprinting = sprinting;
	}
}
