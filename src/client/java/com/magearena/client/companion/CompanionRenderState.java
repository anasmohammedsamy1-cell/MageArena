package com.magearena.client.companion;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Shared render state for S16 player-owned companions (no live entity references held). */
public class CompanionRenderState extends LivingEntityRenderState {
	public int level = 1;
	public int swingTicks;
	public int bounceTicks;
	public int levelUpFlashTicks;
}
