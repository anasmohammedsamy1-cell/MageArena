package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
import com.magearena.core.DevBuildFlags;
import com.magearena.fx.BookMath;
import com.magearena.fx.FxKind;
import com.magearena.fx.FxTier;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Dev-only controller for {@code /mage fx <spell> <level> [slow] [loop]} and {@code /mage fx stop}.
 * Also renders a compact particle-budget overlay when a preview is active (or during dev testing).
 */
public final class FxPreviewController {
	private static final double BASE_CYCLE_SECONDS = 1.6;
	private static final double SLOW_MO_FACTOR = 0.35;

	private static boolean active;
	private static String spellId = "magic_missile";
	private static int level = 1;
	private static boolean slowMotion;
	private static boolean loop;
	private static long cycleStartNanos;
	private static boolean trailSentThisCycle;
	private static boolean hitSentThisCycle;

	private FxPreviewController() {
	}

	public static final HudElement BUDGET_HUD = FxPreviewController::renderHud;

	public static void start(String newSpellId, int newLevel, boolean slow, boolean shouldLoop) {
		if (!DevBuildFlags.DEV_TOOLS) {
			return;
		}
		spellId = newSpellId;
		level = Math.max(1, Math.min(3, newLevel));
		slowMotion = slow;
		loop = shouldLoop;
		active = true;
		cycleStartNanos = System.nanoTime();
		trailSentThisCycle = false;
		hitSentThisCycle = false;
		fireCastNow();
	}

	private static final int PREVIEW_FIREBALL_ID = -999;

	public static void stop() {
		active = false;
		FireBallVisualClient.updateSynthetic(PREVIEW_FIREBALL_ID, level, Vec3.ZERO, Vec3.ZERO, false);
	}

	public static void tick(Minecraft mc) {
		if (!DevBuildFlags.DEV_TOOLS || !active || mc.player == null || mc.level == null) {
			return;
		}
		double cycleSec = slowMotion ? (BASE_CYCLE_SECONDS / SLOW_MO_FACTOR) : BASE_CYCLE_SECONDS;
		double elapsed = (System.nanoTime() - cycleStartNanos) / 1.0e9;

		if ("fire_ball".equals(spellId) && elapsed < cycleSec * 0.65) {
			Vec3[] originAndDir = previewOriginAndDir(mc.player);
			double progress = Math.max(0.0, Math.min(1.0, elapsed / (cycleSec * 0.62)));
			Vec3 orbPos = originAndDir[0].add(originAndDir[1].scale(progress * 4.5));
			FireBallVisualClient.updateSynthetic(PREVIEW_FIREBALL_ID, level, orbPos, originAndDir[1].scale(0.35), true);
		} else {
			FireBallVisualClient.updateSynthetic(PREVIEW_FIREBALL_ID, level, Vec3.ZERO, Vec3.ZERO, false);
		}

		if ("doom".equals(spellId)) {
			Vec3[] originAndDir = previewOriginAndDir(mc.player);
			Vec3 center = originAndDir[0].add(originAndDir[1].scale(7.5));
			double dmR = switch (level) {
				case 1 -> ConfigManager.get().spells.doom.radiusLevel1;
				case 2 -> ConfigManager.get().spells.doom.radiusLevel2;
				default -> ConfigManager.get().spells.doom.radiusLevel3;
			};
			if (!trailSentThisCycle && elapsed >= cycleSec * 0.30) {
				trailSentThisCycle = true;
				ClientFxEngine.play(mc.level, mc.player, FxKind.DOOM_VORTEX, "doom", level,
						center, new Vec3(dmR, 0.0, 0.0), false, false, false);
				Vec3 sampleEntity = center.add(dmR * 0.72, 0.4, 0.0);
				ClientFxEngine.play(mc.level, mc.player, FxKind.DOOM_PULL_TRAIL, "doom", level,
						sampleEntity, center.subtract(sampleEntity), false, false, false);
			}
			if (!hitSentThisCycle && elapsed >= cycleSec * 0.75) {
				hitSentThisCycle = true;
				ClientFxEngine.play(mc.level, mc.player, FxKind.DOOM_END, "doom", level,
						center, new Vec3(dmR, 0.0, 0.0), false, true, true);
			}
		} else if ("bubble".equals(spellId)) {
			Vec3[] originAndDir = previewOriginAndDir(mc.player);
			Vec3 center = originAndDir[0].add(originAndDir[1].scale(2.4));
			if (!trailSentThisCycle && elapsed >= cycleSec * 0.36) {
				trailSentThisCycle = true;
				ClientFxEngine.play(mc.level, mc.player, FxKind.BUBBLE_ABSORB, "bubble", level,
						center, new Vec3(0.0, 1.0, 0.0), false, false, true);
				if (level >= 3) {
					ClientFxEngine.play(mc.level, mc.player, FxKind.BUBBLE_REFLECT, "bubble", level,
							center, new Vec3(0.0, 1.0, 0.0), false, false, false);
				}
			}
			if (!hitSentThisCycle && elapsed >= cycleSec * 0.76) {
				hitSentThisCycle = true;
				ClientFxEngine.play(mc.level, mc.player, FxKind.BUBBLE_POP, "bubble", level,
						center, new Vec3(0.0, 1.0, 0.0), false, true, true);
			}
		} else {
			if (!trailSentThisCycle && elapsed >= cycleSec * 0.32) {
				trailSentThisCycle = true;
				Vec3[] originAndDir = previewOriginAndDir(mc.player);
				Vec3 travelPos = originAndDir[0].add(originAndDir[1].scale(1.8));
				ClientFxEngine.play(mc.level, mc.player, FxKind.HELIX_PULSE, spellId, level,
						travelPos, originAndDir[1], level >= 3, false, false);
			}
			if (!hitSentThisCycle && elapsed >= cycleSec * 0.62) {
				hitSentThisCycle = true;
				Vec3[] originAndDir = previewOriginAndDir(mc.player);
				Vec3 hitPos = originAndDir[0].add(originAndDir[1].scale(3.6));
				ClientFxEngine.play(mc.level, mc.player,
						"fire_ball".equals(spellId) ? FxKind.FIREBALL_IMPACT : FxKind.MISSILE_HIT,
						spellId, level, hitPos, originAndDir[1], level >= 3, true, false);
			}
		}
		if (elapsed >= cycleSec) {
			if (loop) {
				cycleStartNanos = System.nanoTime();
				trailSentThisCycle = false;
				hitSentThisCycle = false;
				fireCastNow();
			} else {
				active = false;
				FireBallVisualClient.updateSynthetic(PREVIEW_FIREBALL_ID, level, Vec3.ZERO, Vec3.ZERO, false);
			}
		}
	}

	private static void fireCastNow() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		Vec3[] originAndDir = previewOriginAndDir(mc.player);
		if ("doom".equals(spellId)) {
			Vec3 center = originAndDir[0].add(originAndDir[1].scale(7.5));
			double dmR = switch (level) {
				case 1 -> ConfigManager.get().spells.doom.radiusLevel1;
				case 2 -> ConfigManager.get().spells.doom.radiusLevel2;
				default -> ConfigManager.get().spells.doom.radiusLevel3;
			};
			ClientFxEngine.play(mc.level, mc.player, FxKind.DOOM_VORTEX, "doom", level,
					center, new Vec3(dmR, 0.0, 0.0), false, true, true);
			return;
		}
		if ("bubble".equals(spellId)) {
			Vec3 center = originAndDir[0].add(originAndDir[1].scale(2.4));
			ClientFxEngine.play(mc.level, mc.player, FxKind.BUBBLE_SPHERE, "bubble", level,
					center, new Vec3(0.0, 1.0, 0.0), false, true, true);
			return;
		}
		ClientFxEngine.play(mc.level, mc.player, FxKind.PREVIEW, spellId, level,
				originAndDir[0], originAndDir[1], level >= 3, true, true);
	}

	private static Vec3[] previewOriginAndDir(LocalPlayer player) {
		var book = ConfigManager.get().fx.book;
		double[] off = BookMath.bookWorldOffset(player.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 start = player.getEyePosition().add(off[0], off[1], off[2]);
		Vec3 dir = player.getLookAngle().normalize();
		return new Vec3[]{start, dir};
	}

	private static void renderHud(GuiGraphicsExtractor graphics) {
		if (!DevBuildFlags.DEV_TOOLS) {
			return;
		}
		int count = ClientFxEngine.activeParticleCount();
		if (!active && count == 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		var fx = ConfigManager.get().fx;
		FxTier tier = FxTier.forLevel(level, fx.particleBudgetLevel1, fx.particleBudgetLevel3);
		int budget = active ? tier.particleBudget() : ClientFxEngine.lastBudget();
		String mode = active
				? String.format("%s L%d%s%s", spellId, level, slowMotion ? " SLOW" : "", loop ? " LOOP" : "")
				: "live";
		int x = 6;
		int y = 6;
		int color = count >= budget ? 0xFFFF6B6B : (count >= budget * 0.75 ? 0xFFFFD23F : 0xFFE0C8FF);
		graphics.fill(x - 3, y - 3, x + 210, y + 24, 0xAA14101A);
		graphics.text(mc.font,
				Component.translatable("mage_arena.fx.hud.budget", count, budget, String.format("%.2f", ClientFxEngine.lastLod())),
				x, y, color, true);
		graphics.text(mc.font,
				Component.translatable("mage_arena.fx.hud.preview", mode),
				x, y + 11, 0xFFC7A8EE, true);
	}
}
