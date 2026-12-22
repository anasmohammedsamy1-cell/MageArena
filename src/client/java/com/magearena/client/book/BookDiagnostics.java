package com.magearena.client.book;

import com.magearena.MageArena;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.InteractionHand;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * Dev-only diagnostics for the first-person Spell Book: frame time and FPS, a rolling graph of the last 120 frame
 * times, the time between book submits, hook call counts, the pose basis, and the hand's screen position.
 * Toggled from the tuning panel. Nothing here affects gameplay.
 */
public final class BookDiagnostics {
	/** Frames kept for the rolling graph and averages. */
	public static final int RING = 120;

	public static boolean overlay;
	public static boolean triad;
	/** When on, the arm is drawn exactly like vanilla: no empty-hand swap, no placement, no scale. */
	public static boolean vanillaHand;
	/** When on, a lime box is drawn at the hold point in arm coordinates. */
	public static boolean calibrationMarker;
	/** When on, the hand holding the Spell Book is not drawn (the book still is). */
	public static boolean hideHand;

	private static final float[] frameMs = new float[RING];
	private static final float[] gapMs = new float[RING];
	private static int frameCount;
	private static int gapCount;
	private static long lastHudNanos;
	private static long lastSubmitNanos;
	private static float lastSubmitCostMs;

	private static int handsThisFrame;
	private static int armsThisFrame;
	private static int bookArmsThisFrame;
	private static int handsLast;
	private static int armsLast;
	private static int bookArmsLast;
	private static String lastBookHand = "none yet";
	private static String basisLine = "pose basis: not captured yet";
	private static String handLine = "hold point: no book hand drawn yet";
	private static boolean basisLogged;

	/** The HUD element. Registered in MageArenaClient. */
	public static final HudElement HUD = new HudElement() {
		@Override
		public void extractRenderState(GuiGraphicsExtractor graphics) {
			drawHud(graphics);
		}
	};

	private BookDiagnostics() {
	}

	/** Called once per rendered frame from the HUD. Records frame time and resets the per-frame counters. */
	private static void onFrame(long now) {
		if (lastHudNanos != 0) {
			push(frameMs, frameCount++, (now - lastHudNanos) / 1.0e6f);
		}
		lastHudNanos = now;
		handsLast = handsThisFrame;
		armsLast = armsThisFrame;
		bookArmsLast = bookArmsThisFrame;
		handsThisFrame = 0;
		armsThisFrame = 0;
		bookArmsThisFrame = 0;
	}

	/** Called at HEAD of submitHandsWithItems, once per frame. Counts the call and reports the pose basis. */
	public static void onHands(PoseStack pose) {
		handsThisFrame++;
		Matrix4f received = pose.last().pose();
		boolean identityRotation = isIdentityRotation(received);
		basisLine = "pose basis: received rotation " + (identityRotation ? "identity" : "NON-identity")
				+ ", fresh stack = identity";
		if (!basisLogged) {
			basisLogged = true;
			MageArena.LOGGER.info("Spell Book pose basis (received, HEAD of submitHandsWithItems):\n{}", dump(received));
			MageArena.LOGGER.info("Spell Book pose basis (fresh PoseStack used for the book): identity");
		}
	}

	/** Called at HEAD of submitArmWithItem for every arm. */
	public static void onArm(InteractionHand hand, boolean bookInHand) {
		armsThisFrame++;
		if (bookInHand) {
			bookArmsThisFrame++;
			lastBookHand = hand.name();
		}
	}

	/** Called by the book renderer with the start and end nanoTime of one submit. */
	public static void onBookSubmit(long startNanos, long endNanos) {
		lastSubmitCostMs = (endNanos - startNanos) / 1.0e6f;
		if (lastSubmitNanos != 0) {
			push(gapMs, gapCount++, (startNanos - lastSubmitNanos) / 1.0e6f);
		}
		lastSubmitNanos = startNanos;
	}

	/** Called by the arm hook: the hand's hold point as a screen position (or off screen / behind the camera). */
	public static void setHandScreen(Minecraft mc, Matrix4f armPose, double hx, double hy, double hz) {
		Vector3f v = new Vector3f((float) hx, (float) hy, (float) hz);
		armPose.transformPosition(v);
		if (v.z >= 0) {
			handLine = "hold point: behind the camera";
			return;
		}
		double fovRad = Math.toRadians(mc.options.fov().get());
		double f = 1.0 / Math.tan(fovRad / 2.0);
		double aspect = mc.getWindow().getWidth() / (double) mc.getWindow().getHeight();
		double ndcX = v.x * f / aspect / -v.z;
		double ndcY = v.y * f / -v.z;
		int w = mc.getWindow().getGuiScaledWidth();
		int h = mc.getWindow().getGuiScaledHeight();
		double sx = (ndcX + 1) / 2 * w;
		double sy = (1 - ndcY) / 2 * h;
		boolean on = Math.abs(ndcX) <= 1 && Math.abs(ndcY) <= 1;
		handLine = String.format(Locale.ROOT, "hold point screen (%.0f, %.0f) of %dx%d gui px, %s",
				sx, sy, w, h, on ? "ON screen" : "OFF screen");
	}

	private static void push(float[] ring, int count, float value) {
		ring[count % RING] = value;
	}

	private static void drawHud(GuiGraphicsExtractor graphics) {
		onFrame(System.nanoTime());
		if (!overlay) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int n = Math.min(frameCount, RING);
		float avg = mean(frameMs, n);
		float last = n == 0 ? 0 : frameMs[(frameCount - 1 + RING) % RING];
		float max = max(frameMs, n);
		int gn = Math.min(gapCount, RING);
		float gapAvg = mean(gapMs, gn);
		float gapMax = max(gapMs, gn);
		float fps = avg > 0 ? 1000f / avg : 0f;

		int x = 6;
		int y = 30;
		int lineH = 10;
		int color = 0xFFFFFFFF;
		String[] lines = {
				String.format(Locale.ROOT, "Book diagnostics (dev). FPS %.0f", fps),
				String.format(Locale.ROOT, "frame ms: avg %.1f  last %.1f  max %.1f", avg, last, max),
				String.format(Locale.ROOT, "book submit gap ms: avg %.1f  max %.1f  cost last %.3f", gapAvg, gapMax,
						lastSubmitCostMs),
				String.format(Locale.ROOT, "hooks per frame: hands %d, arms %d, book arms %d (last hand %s)",
						handsLast, armsLast, bookArmsLast, lastBookHand),
				"clock: System.nanoTime for sway, bob and hand spin (no ticks, no partialTick)",
				basisLine,
				handLine,
				"modes: vanilla hand " + onOff(vanillaHand) + ", axis triad " + onOff(triad)
						+ ", hold marker " + onOff(calibrationMarker) + ", hide hand " + onOff(hideHand),
				String.format(Locale.ROOT, "follow: yaw %.2f, pitch %.2f (camera-attached basis, see CONTEXT.md)",
						BookTuning.get(BookTuning.Param.YAW_FOLLOW), BookTuning.get(BookTuning.Param.PITCH_FOLLOW)),
				voiceDiagLine(),
		};
		for (int i = 0; i < lines.length; i++) {
			graphics.text(mc.font, lines[i], x, y + i * lineH, color, true);
		}
		// Graph: one 2 px bar per frame, the last 120 frames, bottom at graphBottom.
		int graphTop = y + lines.length * lineH + 6;
		int graphH = 40;
		int graphBottom = graphTop + graphH;
		graphics.fill(x - 1, graphTop - 1, x + RING * 2 + 1, graphBottom + 1, 0xAA000000);
		for (int i = 0; i < n; i++) {
			float ms = frameMs[(frameCount - n + i + RING * 4) % RING];
			int barH = (int) Math.min(graphH, ms / 33f * graphH);
			int barColor = ms <= 17f ? 0xFF55DD55 : ms <= 33f ? 0xFFDDDD55 : 0xFFDD5555;
			int bx = x + i * 2;
			graphics.fill(bx, graphBottom - barH, bx + 1, graphBottom, barColor);
		}
		graphics.text(mc.font, "graph: 120 frames, 33 ms = full height", x, graphBottom + 3, 0xFFB0C8FF, true);
	}

	private static String voiceDiagLine() {
		com.magearena.voice.VoiceController vc = com.magearena.voice.VoiceController.get();
		String last = vc.lastKeyword();
		String shown = (last == null || last.isEmpty()) ? "none" : last;
		long at = vc.lastDetectedAtMs();
		String age = at == 0L ? "" : String.format(Locale.ROOT, " (%.1fs ago)",
				Math.max(0.0, (System.currentTimeMillis() - at) / 1000.0));
		return "voice: sens " + com.magearena.voice.VoiceSettings.sensitivity().name().toLowerCase(Locale.ROOT)
				+ ", last keyword: " + shown + age;
	}

	private static String onOff(boolean v) {
		return v ? "on" : "off";
	}

	private static float mean(float[] ring, int n) {
		if (n == 0) {
			return 0f;
		}
		float sum = 0f;
		for (int i = 0; i < n; i++) {
			sum += ring[i];
		}
		return sum / n;
	}

	private static float max(float[] ring, int n) {
		float m = 0f;
		for (int i = 0; i < n; i++) {
			m = Math.max(m, ring[i]);
		}
		return m;
	}

	private static boolean isIdentityRotation(Matrix4f m) {
		final float e = 1e-4f;
		return Math.abs(m.m00() - 1) < e && Math.abs(m.m11() - 1) < e && Math.abs(m.m22() - 1) < e
				&& Math.abs(m.m01()) < e && Math.abs(m.m02()) < e && Math.abs(m.m10()) < e
				&& Math.abs(m.m12()) < e && Math.abs(m.m20()) < e && Math.abs(m.m21()) < e;
	}

	private static String dump(Matrix4f m) {
		StringBuilder sb = new StringBuilder();
		for (int row = 0; row < 4; row++) {
			for (int col = 0; col < 4; col++) {
				sb.append(String.format(Locale.ROOT, "%9.4f", valueAt(m, col, row)));
			}
			sb.append('\n');
		}
		return sb.toString();
	}

	private static float valueAt(Matrix4f m, int col, int row) {
		switch (col * 4 + row) {
			case 0: return m.m00();  case 1: return m.m01();  case 2: return m.m02();  case 3: return m.m03();
			case 4: return m.m10();  case 5: return m.m11();  case 6: return m.m12();  case 7: return m.m13();
			case 8: return m.m20();  case 9: return m.m21();  case 10: return m.m22(); case 11: return m.m23();
			case 12: return m.m30(); case 13: return m.m31(); case 14: return m.m32(); default: return m.m33();
		}
	}
}
