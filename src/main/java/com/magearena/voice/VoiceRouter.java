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

	/** Returns the spell id to cast for this recognized keyword, or empty when nothing should be cast. */
	public Optional<String> onKeyword(String keywordId, long nowMillis) {
		Long last = lastAccepted.get(keywordId);
		if (last != null && nowMillis - last < debounceMillis) {
			return Optional.empty();
		}
		lastAccepted.put(keywordId, nowMillis);

		if (WORM.equals(keywordId)) {
			wormAt = nowMillis;
			return Optional.empty();
		}
		if (HOLE.equals(keywordId)) {
			boolean armed = wormAt != NEVER && nowMillis - wormAt <= holeWindowMillis;
			wormAt = NEVER;
			return armed ? Optional.of(WORM) : Optional.empty();
		}
		return Optional.of(keywordId);
	}

	/** Forgets the armed Worm Hole window and debounce history (used when the engine stops). */
	public void reset() {
		lastAccepted.clear();
		wormAt = NEVER;
	}
}
