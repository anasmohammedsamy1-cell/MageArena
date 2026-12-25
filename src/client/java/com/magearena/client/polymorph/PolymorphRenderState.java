package com.magearena.client.polymorph;

/** Duck interface mixed onto {@code LivingEntityRenderState} to carry Polymorph sheep visibility. */
public interface PolymorphRenderState {
	boolean magearena$isPolymorphed();

	void magearena$setPolymorphed(boolean polymorphed);
}
