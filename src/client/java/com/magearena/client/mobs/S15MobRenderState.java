package com.magearena.client.mobs;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Shared render state for all 10 S15 regular mobs (no live entity references held during submit). */
public class S15MobRenderState extends LivingEntityRenderState {
	public boolean casting;
	public boolean burrowed;
	/** Boggart state machine ordinal: 0=SURFACED, 1=TELEGRAPHING, 2=SINKING, 3=BURROWED, 4=EMERGING. */
	public int burrowPhase;
	/** Smooth 0..1 animation progress within the active burrow phase. */
	public float burrowProgress;
	public boolean shattered;
	public boolean leaping;
	public boolean diving;
	public boolean airborne;
	public float flightPitch;
	public float flightBank;
	public int tongueTicks;
	public int tongueDurationTicks;
	public float tonguePitch;
}
