package com.magearena.client.book;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Dev-only debug shapes: boxes built from block items (wool colours give the axes). Render states and item stacks
 * are cached per slot, so nothing is allocated per frame. Each slot is used by one shape per frame.
 */
public final class BookGizmos {
	public static final int BOOK = 0;
	public static final int AXIS_X = 1;
	public static final int AXIS_Y = 2;
	public static final int AXIS_Z = 3;
	public static final int MARKER = 4;

	private static final int FULL_BRIGHT = 0xF000F0;
	private static final ItemStackRenderState[] STATES = {
			new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState(),
			new ItemStackRenderState(), new ItemStackRenderState()};
	private static final ItemStack RED = new ItemStack(Items.WOOL.red());
	private static final ItemStack LIME = new ItemStack(Items.WOOL.lime());
	private static final ItemStack BLUE = new ItemStack(Items.WOOL.blue());

	private BookGizmos() {
	}

	/** Shared cached render state for a slot, cleared and ready for an update. */
	public static ItemStackRenderState state(int slot) {
		ItemStackRenderState s = STATES[slot];
		s.clear();
		return s;
	}

	/** Draws an axis-aligned box centred at (cx, cy, cz) in the pose's space. Colour: red X, lime Y, blue Z. */
	public static void box(PoseStack pose, SubmitNodeCollector collector, LocalPlayer player, int slot,
			double cx, double cy, double cz, double sx, double sy, double sz, ItemStack stack) {
		if (player == null) {
			return;
		}
		pose.pushPose();
		pose.translate((float) (cx - sx / 2), (float) (cy - sy / 2), (float) (cz - sz / 2));
		pose.scale((float) sx, (float) sy, (float) sz);
		ItemStackRenderState s = state(slot);
		Minecraft.getInstance().getItemModelResolver().updateForNonLiving(s, stack,
				ItemDisplayContext.NONE, player);
		s.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	/** Axis triad at the pose origin: red X, lime Y, blue Z, each 0.25 long. */
	public static void triad(PoseStack pose, SubmitNodeCollector collector, LocalPlayer player) {
		double len = 0.25;
		double thick = 0.01;
		box(pose, collector, player, AXIS_X, len / 2, 0, 0, len, thick, thick, RED);
		box(pose, collector, player, AXIS_Y, 0, len / 2, 0, thick, len, thick, LIME);
		box(pose, collector, player, AXIS_Z, 0, 0, len / 2, thick, thick, len, BLUE);
	}

	/** The hold-point marker's item (lime wool). */
	public static ItemStack markerStack() {
		return LIME;
	}
}
