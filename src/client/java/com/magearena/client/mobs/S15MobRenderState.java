package com.magearena.client.mobs;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Shared render state for all 10 S15 regular mobs (no live entity references held during submit). */
public class S15MobRenderState extends LivingEntityRenderState {
	public boolean casting;
	public boolean burrowed;
	public boolean shattered;
	public boolean leaping;
	public boolean diving;
	public int tongueTicks;
}
