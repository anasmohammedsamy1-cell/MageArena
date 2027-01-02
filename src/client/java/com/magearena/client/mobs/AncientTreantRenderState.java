package com.magearena.client.mobs;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state for Flag 1 boss Ancient Treant (no live entity references retained). */
public class AncientTreantRenderState extends LivingEntityRenderState {
	/** 0 = IDLE, 1 = TELEGRAPHING, 2 = SLAMMING. */
	public int slamPhase;
	/** Smooth 0..1 progress inside the current slam phase. */
	public float slamProgress;
	public boolean phase2;
	public int meleeSwingTicks;
}
