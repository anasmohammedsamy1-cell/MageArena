package com.magearena.client.book;

import com.magearena.MageArena;
import com.magearena.fx.BookMath;
import com.magearena.fx.BookSpin;
import com.magearena.items.SpellBook;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * First-person Spell Book (dev build). One attachment matrix is built per frame (ATTACH). The book is ATTACH times
 * its tilt and scale. The book hand is ATTACH times a fixed local chain (see FirstPersonHandsMixin), so the hand
 * moves exactly as the book does, and its only own motion is the spin.
 * All animation uses one clock: System.nanoTime (monotonic). No game ticks, no partialTick.
 * Render thread only. Not runtime-tested yet.
 */
public final class SpellBookRenderer {
	/** Full-bright light, so the book reads as glowing. */
	private static final int FULL_BRIGHT = 0xF000F0;
	/** Longest step used by the spring, seconds. Protects against a long pause jumping the spring. */
	private static final double MAX_STEP_SECONDS = 0.1;

	/** Cached: the book's item stack and its render state slot. */
	private static final ItemStack BOOK_STACK = new ItemStack(SpellBook.ITEM);

	/** Turn spring state (yaw and pitch, degrees; yaw unwrapped) and velocities. Render thread only. */
	private static boolean springInit;
	private static double yawPos;
	private static double yawVel;
	private static double pitchPos;
	private static double pitchVel;
	private static long lastNanos;
	private static Object lastLevel;
	/** Outputs of {@link #smoothDamp}, read right after the call (no allocation). */
	private static double outPos;
	private static double outVel;

	/** This frame's attachment (book frame). Reset every frame by submitFirstPerson. */
	private static final PoseStack ATTACH = new PoseStack();
	/** This frame's book matrix, copied for the pivot check. */
	private static final Matrix4f BOOK_MAT = new Matrix4f();
	private static final Vector3f PIVOT_TMP = new Vector3f();
	private static final Matrix4f INV_TMP = new Matrix4f();
	private static boolean attachReady;
	/** Spin angle this frame, degrees (0 when spin is off). */
	private static float spinDegrees;
	private static int pivotLogCounter;

	private SpellBookRenderer() {
	}

	/** Called at HEAD of submitHandsWithItems. Builds this frame's attachment; draws nothing unless the book is held. */
	public static void submitFirstPerson(SubmitNodeCollector collector) {
		long start = System.nanoTime();
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || !SpellBook.held(player)) {
			springInit = false;
			lastLevel = null;
			attachReady = false;
			return;
		}
		if (mc.level != lastLevel) {
			springInit = false;
			lastLevel = mc.level;
		}
		ItemStackRenderState state = BookGizmos.state(BookGizmos.BOOK);
		mc.getItemModelResolver().updateForNonLiving(state, BOOK_STACK, ItemDisplayContext.NONE, player);

		// One clock for every animation in this file: monotonic nanoseconds.
		double seconds = start / 1.0e9;
		double bob = BookMath.bobOffset(seconds, BookTuning.get(BookTuning.Param.BOB_AMPLITUDE),
				BookTuning.get(BookTuning.Param.BOB_PERIOD));
		float x = (float) BookTuning.get(BookTuning.Param.RIGHT);
		float y = (float) (-BookTuning.get(BookTuning.Param.DOWN) + BookTuning.get(BookTuning.Param.HOVER) + bob);
		float z = (float) -BookTuning.get(BookTuning.Param.FORWARD);

		// Camera turn: the camera's own yaw and pitch for this frame, through a critically damped spring.
		float yaw = player.getYRot();
		float pitch = player.getXRot();
		double smoothTime = BookTuning.get(BookTuning.Param.SWAY_SMOOTH_TIME);
		double maxSway = BookTuning.get(BookTuning.Param.SWAY_MAX_DEGREES);
		if (!springInit) {
			yawPos = yaw;
			yawVel = 0.0;
			pitchPos = pitch;
			pitchVel = 0.0;
			springInit = true;
		}
		double dt = Math.min(MAX_STEP_SECONDS, Math.max(0.0, (start - lastNanos) / 1.0e9));
		lastNanos = start;
		double yawTarget = yawPos + Mth.wrapDegrees(yaw - yawPos);
		smoothDamp(yawPos, yawTarget, yawVel, smoothTime, dt);
		yawPos = outPos;
		yawVel = outVel;
		smoothDamp(pitchPos, pitch, pitchVel, smoothTime, dt);
		pitchPos = outPos;
		pitchVel = outVel;
		float factor = (float) BookTuning.get(BookTuning.Param.SWAY);
		float swayYaw = clampSway(-Mth.wrapDegrees((float) (yaw - yawPos)) * factor, maxSway);
		float swayPitch = clampSway(-(float) (pitch - pitchPos) * factor, maxSway);

		// The one attachment matrix of this frame.
		ATTACH.setIdentity();
		applyAttachment(ATTACH, x, y, z, yaw, pitch, swayYaw, swayPitch);
		attachReady = true;

		// Hand spin (proposal). Phase is the same monotonic clock; no reset on screens, hands, water or pose.
		if (BookTuning.get(BookTuning.Param.HAND_SPIN_ON) >= 0.5) {
			spinDegrees = (float) BookSpin.angleDegrees(seconds,
					BookTuning.get(BookTuning.Param.HAND_SPIN_MODE) >= 0.5,
					BookTuning.get(BookTuning.Param.HAND_SPIN_DEGREES),
					BookTuning.get(BookTuning.Param.HAND_SPIN_PERIOD),
					BookTuning.get(BookTuning.Param.HAND_SPIN_EASE) >= 0.5);
		} else {
			spinDegrees = 0.0F;
		}

		// The book: the attachment, then its tilt and scale. Its only own motion is none.
		PoseStack bookPose = new PoseStack();
		bookPose.last().set(ATTACH.last());
		bookPose.rotateDegrees(Axis.XP, (float) BookTuning.get(BookTuning.Param.TILT));
		float scale = (float) BookTuning.get(BookTuning.Param.SCALE);
		bookPose.scale(scale, scale, scale);
		if (BookDiagnostics.triad) {
			BookGizmos.triad(bookPose, collector, player);
		}
		BOOK_MAT.set(bookPose.last().pose());
		state.submit(bookPose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		BookDiagnostics.onBookSubmit(start, System.nanoTime());
	}

	/** True when this frame's attachment was built (the book is held). The book hand is drawn only then. */
	public static boolean attachReady() {
		return attachReady;
	}

	/** This frame's attachment. Read it only when {@link #attachReady()} is true. */
	public static PoseStack attachment() {
		return ATTACH;
	}

	/** This frame's spin angle, degrees. */
	public static float spinDegrees() {
		return spinDegrees;
	}

	/**
	 * The one shared function that builds the attachment: follow yaw (YAW_FOLLOW), follow pitch (PITCH_FOLLOW),
	 * the book's position, then the sway. The book and the hand both come from this.
	 */
	private static void applyAttachment(PoseStack ps, float x, float y, float z, float yaw, float pitch,
			float swayYaw, float swayPitch) {
		float yawFollow = (float) BookTuning.get(BookTuning.Param.YAW_FOLLOW);
		ps.rotateDegrees(Axis.YP, 180.0F);
		ps.rotateDegrees(Axis.YP, -yawFollow * yaw);
		ps.rotateDegrees(Axis.XP, pitchCancelDegrees(pitch));
		ps.translate(x, y, z);
		ps.rotateDegrees(Axis.YP, swayYaw);
		ps.rotateDegrees(Axis.XP, swayPitch);
	}

	/**
	 * Pitch part of the camera follow, degrees (PITCH_FOLLOW times the pitch, cancelled). Used only inside the
	 * shared attachment.
	 */
	public static float pitchCancelDegrees(float pitchDegrees) {
		return (float) (-BookTuning.get(BookTuning.Param.PITCH_FOLLOW) * pitchDegrees);
	}

	/**
	 * Debug check (dev overlay only, sparse): the hand's pivot (the hold point) in the book's local space must stay
	 * constant. Pass the hand matrix after the hand chain and the hold point in arm coordinates.
	 */
	public static void checkPivot(Matrix4f hand, float hx, float hy, float hz) {
		if (!BookDiagnostics.overlay || (++pivotLogCounter % 120) != 0) {
			return;
		}
		PIVOT_TMP.set(hx, hy, hz);
		hand.transformPosition(PIVOT_TMP);
		INV_TMP.set(BOOK_MAT).invert();
		INV_TMP.transformPosition(PIVOT_TMP);
		MageArena.LOGGER.info(String.format("book pivot (book-local): %.5f %.5f %.5f spin=%.3f",
				PIVOT_TMP.x, PIVOT_TMP.y, PIVOT_TMP.z, spinDegrees));
	}

	/**
	 * Critically damped spring (smooth-damp, frame-rate independent). Writes the result to outPos and outVel.
	 * dt is seconds from the monotonic clock. Allocation-free.
	 */
	private static void smoothDamp(double current, double target, double velocity, double smoothTime, double dt) {
		double omega = 2.0 / smoothTime;
		double xs = omega * dt;
		double decay = 1.0 / (1.0 + xs + 0.48 * xs * xs + 0.235 * xs * xs * xs);
		double change = current - target;
		double temp = (velocity + omega * change) * dt;
		outVel = (velocity - omega * temp) * decay;
		outPos = target + (change + temp) * decay;
	}

	private static float clampSway(float degrees, double max) {
		return (float) Math.max(-max, Math.min(max, degrees));
	}
}
