package com.magearena.voice;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Turns recognized keyword ids into spell ids to send to the server (spec 03, S02 "Worm/Hole state machine").
 *
 * <ul>
 *   <li>Debounce: the same keyword is accepted at most once per {@code debounceMillis}.</li>
 *   <li>Worm Hole: "worm" arms a window of {@code holeWindowMillis}. "hole" inside the window casts
 *       {@code worm_hole} once. "hole" without an armed window does nothing. "worm" alone casts nothing, because
 *       the packet carries only a spell id and the spell session (S06) defines the entrance stage. See CONTEXT.md.</li>
 * </ul>
 *
 * <p>Pure logic, all times in milliseconds from one monotonic clock.
 */
public final class VoiceRouter {
	public static final String WORM = "worm_hole";
	public static final String HOLE = "worm_hole_exit";
	private static final long NEVER = Long.MIN_VALUE;

	private final long holeWindowMillis;
	private final long debounceMillis;
	private final Map<String, Long> lastAccepted = new HashMap<>();
	private long wormAt = NEVER;

	public VoiceRouter(long holeWindowMillis, long debounceMillis) {
		if (holeWindowMillis < 0 || debounceMillis < 0) {
			throw new IllegalArgumentException("windows must be >= 0");
		}
		this.holeWindowMillis = holeWindowMillis;
		this.debounceMillis = debounceMillis;
	}

	/** Structured outcome of routing a recognized keyword (used by client UI for Worm Hole feedback). */
	public record RouteResult(Optional<String> spellId, boolean wormArmed, boolean wormExpired) {
		static final RouteResult NONE = new RouteResult(Optional.empty(), false, false);
		static final RouteResult ARMED_WORM = new RouteResult(Optional.empty(), true, false);
		static final RouteResult EXPIRED_HOLE = new RouteResult(Optional.empty(), false, true);

		static RouteResult cast(String id) {
			return new RouteResult(Optional.of(id), false, false);
		}
	}

	/** Returns the spell id to cast for this recognized keyword, or empty when nothing should be cast. */
	public Optional<String> onKeyword(String keywordId, long nowMillis) {
		return route(keywordId, nowMillis).spellId();
	}

	/** Routes a keyword and reports whether Worm Hole was armed or its 5 s window expired. */
	public RouteResult route(String keywordId, long nowMillis) {
		if (keywordId == null || keywordId.isEmpty()) {
			return RouteResult.NONE;
		}
		Long last = lastAccepted.get(keywordId);
		if (last != null && nowMillis - last < debounceMillis) {
			return RouteResult.NONE;
		}
		lastAccepted.put(keywordId, nowMillis);

		if (WORM.equals(keywordId)) {
			wormAt = nowMillis;
			return RouteResult.ARMED_WORM;
		}
		if (HOLE.equals(keywordId)) {
			boolean wasArmed = wormAt != NEVER;
			boolean inWindow = wasArmed && nowMillis - wormAt <= holeWindowMillis;
			wormAt = NEVER;
			if (inWindow) {
				return RouteResult.cast(WORM);
			}
			return wasArmed ? RouteResult.EXPIRED_HOLE : RouteResult.NONE;
		}
		return RouteResult.cast(keywordId);
	}

	/** True if "worm" was heard and the follow-up "hole" window is still open at {@code nowMillis}. */
	public boolean isWormArmed(long nowMillis) {
		return remainingWormWindowMillis(nowMillis) > 0L;
	}

	/** Remaining milliseconds in the "hole" window, or 0 when unarmed or expired. */
	public long remainingWormWindowMillis(long nowMillis) {
		if (wormAt == NEVER) {
			return 0L;
		}
		long elapsed = nowMillis - wormAt;
		if (elapsed < 0L || elapsed > holeWindowMillis) {
			return 0L;
		}
		return holeWindowMillis - elapsed;
	}

	/** Forgets the armed Worm Hole window and debounce history (used when the engine stops). */
	public void reset() {
		lastAccepted.clear();
		wormAt = NEVER;
	}
}
