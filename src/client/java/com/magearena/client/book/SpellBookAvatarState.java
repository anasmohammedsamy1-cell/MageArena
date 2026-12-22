package com.magearena.client.book;

/**
 * Duck interface implemented on {@code AvatarRenderState} via {@code AvatarRenderStateMixin}
 * so the third-person {@link ThirdPersonBookLayer} can read whether the avatar holds a Spell Book
 * and its entity id without touching a live entity during submission (MC 26.x render-state pipeline).
 */
public interface SpellBookAvatarState {
	boolean magearena$hasSpellBook();

	void magearena$setHasSpellBook(boolean held);

	int magearena$spellBookEntityId();

	void magearena$setSpellBookEntityId(int entityId);

	boolean magearena$isSprinting();

	void magearena$setSprinting(boolean sprinting);
}
