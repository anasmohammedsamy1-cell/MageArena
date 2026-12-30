package com.magearena.relic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure, Minecraft-independent rules and math for Spell Book Relic Sockets and all 8 Relic effects (S12, spec 08).
 */
public final class RelicRules {
	public static final int MAX_SOCKETS = 2;
	public static final int BASE_UNLOCKED_SOCKETS = 1;
	public static final int SECOND_SOCKET_REQUIRED_FLAG = 3;

	/** Result of attempting to equip a relic into a Spell Book socket. */
	public enum SocketResult {
		SUCCESS,
		INVALID_RELIC,
		INVALID_SLOT,
		SOCKET_LOCKED,
		DUPLICATE_RELIC
	}

	private RelicRules() {
	}

	public static int unlockedSocketCount(boolean flag3Unlocked) {
		return flag3Unlocked ? MAX_SOCKETS : BASE_UNLOCKED_SOCKETS;
	}

	/** Normalizes a persisted socket list to at most {@link #MAX_SOCKETS} valid, unique entries. */
	public static List<String> normalizeSockets(List<String> raw) {
		List<String> out = new ArrayList<>(MAX_SOCKETS);
		if (raw == null) {
			return List.of();
		}
		for (String entry : raw) {
			if (out.size() >= MAX_SOCKETS) {
				break;
			}
			if (entry == null || entry.isBlank()) {
				out.add("");
				continue;
			}
			if (RelicType.byId(entry).isPresent() && !out.contains(entry)) {
				out.add(entry);
			} else {
				out.add("");
			}
		}
		while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) {
			out.remove(out.size() - 1);
		}
		return Collections.unmodifiableList(out);
	}

	/** Slot getter returning empty string if absent/empty. */
	public static String relicInSlot(List<String> sockets, int slot) {
		if (sockets == null || slot < 0 || slot >= sockets.size()) {
			return "";
		}
		String v = sockets.get(slot);
		return v == null ? "" : v;
	}

	/** Checks whether {@code relicId} is actively equipped in an unlocked socket. */
	public static boolean hasActiveRelic(List<String> sockets, boolean flag3Unlocked, RelicType type) {
		if (sockets == null || type == null) {
			return false;
		}
		int unlocked = unlockedSocketCount(flag3Unlocked);
		for (int i = 0; i < Math.min(unlocked, sockets.size()); i++) {
			if (type.id().equals(sockets.get(i))) {
				return true;
			}
		}
		return false;
	}

	/** Validates equipping {@code relicId} into {@code slot} (0 or 1), rejecting locks and duplicates. */
	public static SocketResult validateEquip(List<String> currentSockets, int slot, String relicId, boolean flag3Unlocked) {
		if (slot < 0 || slot >= MAX_SOCKETS) {
			return SocketResult.INVALID_SLOT;
		}
		if (slot >= unlockedSocketCount(flag3Unlocked)) {
			return SocketResult.SOCKET_LOCKED;
		}
		if (RelicType.byId(relicId).isEmpty()) {
			return SocketResult.INVALID_RELIC;
		}
		List<String> normalized = normalizeSockets(currentSockets);
		for (int i = 0; i < normalized.size(); i++) {
			if (i != slot && relicId.equals(normalized.get(i))) {
				return SocketResult.DUPLICATE_RELIC;
			}
		}
		return SocketResult.SUCCESS;
	}

	/** Returns the updated socket list with {@code relicId} placed at {@code slot}. */
	public static List<String> withSocket(List<String> currentSockets, int slot, String relicId) {
		List<String> next = new ArrayList<>(MAX_SOCKETS);
		List<String> normalized = normalizeSockets(currentSockets);
		for (int i = 0; i < MAX_SOCKETS; i++) {
			next.add(i < normalized.size() ? normalized.get(i) : "");
		}
		next.set(slot, relicId == null ? "" : relicId);
		return normalizeSockets(next);
	}

	/** Heartwood Acorn: mana regen +25% (rounded carefully, minimum +1 when bonus > 0 and base > 0). */
	public static int applyHeartwoodRegen(int baseRegen, boolean active, double bonusFraction) {
		if (!active || baseRegen <= 0 || bonusFraction <= 0.0) {
			return baseRegen;
		}
		return Math.max(baseRegen + 1, (int) Math.round(baseRegen * (1.0 + bonusFraction)));
	}

	/** Cooldown multiplier reduction for Toad King's Tongue-Stone / Storm Feather, respecting global floor (x0.5). */
	public static double applyCooldownReduction(double baseMultiplier, double reductionFraction, double globalFloor) {
		double floor = Math.max(0.5, Math.min(1.0, globalFloor));
		double safeReduction = Math.max(0.0, Math.min(0.5, reductionFraction));
		return Math.max(floor, baseMultiplier * (1.0 - safeReduction));
	}

	/** Cooldown ticks with relic reduction applied, strictly floored at {@code globalFloor} of base ticks. */
	public static long applyCooldownTicks(long currentTicks, double baseSeconds, double reductionFraction, double globalFloor) {
		if (currentTicks <= 0L) {
			return 0L;
		}
		double floor = Math.max(0.5, Math.min(1.0, globalFloor));
		double safeReduction = Math.max(0.0, Math.min(0.5, reductionFraction));
		long reduced = Math.round(currentTicks * (1.0 - safeReduction));
		long minTicks = Math.max(1L, Math.round(Math.max(0.0, baseSeconds) * 20.0 * floor));
		return Math.max(minTicks, reduced);
	}

	/** Ember Heart: Fire Ball damage +15% inside the global damage multiplier cap (x4). */
	public static double applyEmberHeartDamageMultiplier(double baseMultiplier, boolean active, double bonusFraction, double globalCap) {
		if (!active || bonusFraction <= 0.0) {
			return Math.min(Math.max(1.0, Math.min(4.0, globalCap)), Math.max(0.0, baseMultiplier));
		}
		double cap = Math.max(1.0, Math.min(4.0, globalCap));
		return Math.min(cap, Math.max(0.0, baseMultiplier) * (1.0 + bonusFraction));
	}

	/** Returns cooldown duration in ticks from seconds. */
	public static long secondsToTicks(double seconds) {
		return Math.max(0L, Math.round(Math.max(0.0, seconds) * 20.0));
	}

	/** True when {@code currentTick >= readyAtTick}. */
	public static boolean isCooldownReady(long currentTick, long readyAtTick) {
		return currentTick >= readyAtTick;
	}
}
