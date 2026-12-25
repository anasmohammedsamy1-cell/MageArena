package com.magearena.client.mixin;

import com.magearena.client.polymorph.PolymorphRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Stores Polymorph transformation flag on {@link LivingEntityRenderState}. */
@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements PolymorphRenderState {
	@Unique
	private boolean magearena$polymorphed;

	@Override
	public boolean magearena$isPolymorphed() {
		return this.magearena$polymorphed;
	}

	@Override
	public void magearena$setPolymorphed(boolean polymorphed) {
		this.magearena$polymorphed = polymorphed;
	}
}
