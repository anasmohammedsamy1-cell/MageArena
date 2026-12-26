package com.magearena.spell.blink;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Blink (S09, spec 05.2).
 * No {@code net.minecraft} imports so it can be unit-tested directly with JUnit.
 */
public final class BlinkMath {
	private BlinkMath() {
	}

	public static double hopDistance(SpellLevel level, MageArenaConfig.Blink cfg) {
		return switch (level) {
			case I -> Math.max(2.0, cfg.distanceLevel1);
			case II -> Math.max(cfg.distanceLevel1, cfg.distanceLevel2);
			case III -> Math.max(2.0, cfg.distanceLevel3);
		};
	}

	public static int hopCount(SpellLevel level, MageArenaConfig.Blink cfg) {
		return level == SpellLevel.III ? Math.max(1, cfg.hopsLevel3) : 1;
	}

	public static int hopDelayTicks(MageArenaConfig.Blink cfg) {
		return Math.max(1, cfg.hopDelayTicks);
	}

	public static boolean isWithinWorldBounds(double y, int minY, int maxY) {
		return y >= (minY + 1) && y <= (maxY - 2);
	}

	public static boolean passesAntiExploit(long lastBlinkTick, long currentTick, int minTicks) {
		if (lastBlinkTick < 0) {
			return true;
		}
		return (currentTick - lastBlinkTick) >= Math.max(0, minTicks);
	}
}
