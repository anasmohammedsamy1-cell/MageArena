package com.magearena.client.book;

import com.magearena.fx.BookVisualMath;
import com.magearena.fx.CastSequence;
import com.magearena.fx.SpellBookPalette;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side monotonic (System.nanoTime) state for Spell Book hold-to-open, page selection,
 * cast/fizzle sequence, stay-open, and cooldown animations.
 * Keyed by entity id so both the local player (first-person and F5) and other players (third-person)
 * animate accurately. Thread-safe across main-thread render-state extraction and render-thread submission.
 */
public final class BookCastState {
	private static final class Entry {
		String previousSpellId = "magic_missile";
		String spellId = "magic_missile";
		int spellLevel = 1;
		boolean fizzle;
		boolean hasCastOpen;
		boolean held;
		long holdStartNanos;
		long startNanos;
		long lastAmbientNanos;
		long lastSprintWindNanos;
		boolean sprinting;
		double sprintBlend;
		long lastSprintUpdateNanos;
		CastSequence.Phase lastPhase = CastSequence.Phase.IDLE;
		long cooldownEndNanos;
		double cooldownTotalSeconds;
	}

	private static final Map<Integer, Entry> ENTRIES = new ConcurrentHashMap<>();

	private BookCastState() {
	}

	/**
	 * Updates whether an entity is currently holding the Spell Book.
	 * On a {@code false -> true} transition, resets {@code holdStartNanos} so the opening animation plays cleanly.
	 */
	public static void setHeld(int entityId, boolean isHeld, long nowNanos) {
		if (entityId < 0) {
			return;
		}
		if (!isHeld) {
			Entry existing = ENTRIES.get(entityId);
			if (existing != null) {
				existing.held = false;
			}
			return;
		}
		Entry e = ENTRIES.computeIfAbsent(entityId, id -> new Entry());
		if (!e.held) {
			e.held = true;
			e.holdStartNanos = nowNanos;
		}
	}

	/** Smoothstep 0..1 progress for the book's hold-to-open animation. */
	public static double holdOpenProgress(int entityId, long nowNanos) {
		Entry e = ENTRIES.get(entityId);
		if (e == null || !e.held) {
			return 0.0;
		}
		double elapsed = (nowNanos - e.holdStartNanos) / 1.0e9;
		return BookVisualMath.holdOpenProgress(elapsed, BookVisualMath.DEFAULT_HOLD_OPEN_SECONDS);
	}

	/** Returns true and updates timestamp if this entity is due for a gentle ambient book particle mote. */
	public static boolean claimAmbientTick(int entityId, long nowNanos, long intervalNanos) {
		Entry e = ENTRIES.get(entityId);
		if (e == null || !e.held) {
			return false;
		}
		if (nowNanos - e.lastAmbientNanos < intervalNanos) {
			return false;
		}
		e.lastAmbientNanos = nowNanos;
		return true;
	}

	/** Updates whether this entity is sprinting and smoothly blends sprint paper flutter (0..1). */
	public static double updateSprintBlend(int entityId, boolean isSprinting, long nowNanos) {
		if (entityId < 0) {
			return 0.0;
		}
		Entry e = ENTRIES.get(entityId);
		if (e == null) {
			return 0.0;
		}
		double dt = e.lastSprintUpdateNanos == 0L ? 0.0 : Math.min(0.1, Math.max(0.0, (nowNanos - e.lastSprintUpdateNanos) / 1.0e9));
		e.lastSprintUpdateNanos = nowNanos;
		e.sprinting = isSprinting;
		double target = isSprinting ? 1.0 : 0.0;
		double rate = isSprinting ? 7.5 : 4.5;
		e.sprintBlend += (target - e.sprintBlend) * Math.min(1.0, dt * rate);
		if (Math.abs(e.sprintBlend - target) < 0.002) {
			e.sprintBlend = target;
		}
		return e.sprintBlend;
	}

	public static double sprintBlend(int entityId) {
		Entry e = ENTRIES.get(entityId);
		return e == null ? 0.0 : e.sprintBlend;
	}

	/** Returns true and updates timestamp if this entity is due for a tiny sprint-wind paper fleck. */
	public static boolean claimSprintWindTick(int entityId, long nowNanos, long intervalNanos) {
		Entry e = ENTRIES.get(entityId);
		if (e == null || !e.held || e.sprintBlend < 0.25) {
			return false;
		}
		if (nowNanos - e.lastSprintWindNanos < intervalNanos) {
			return false;
		}
		e.lastSprintWindNanos = nowNanos;
		return true;
	}

	public static void onCast(int entityId, String spellId, int level, boolean fizzle, int cooldownTicks) {
		long now = System.nanoTime();
		Entry e = ENTRIES.computeIfAbsent(entityId, id -> new Entry());
		String nextSpell = (spellId != null && !spellId.isEmpty()) ? spellId : "magic_missile";
		if (!fizzle) {
			e.previousSpellId = e.spellId;
			e.spellId = nextSpell;
			e.hasCastOpen = true;
		}
		e.spellLevel = Math.max(1, Math.min(3, level));
		e.fizzle = fizzle;
		e.startNanos = now;
		e.lastPhase = CastSequence.Phase.IDLE;
		if (!fizzle && cooldownTicks > 0) {
			e.cooldownTotalSeconds = cooldownTicks / 20.0;
			e.cooldownEndNanos = now + (long) (e.cooldownTotalSeconds * 1.0e9);
		}
	}

	public static void clear() {
		ENTRIES.clear();
	}

	/** Samples the active cast/fizzle animation for an entity using live {@link BookTuning#castParams()}. */
	public static CastSequence.Sample sample(int entityId, long nowNanos, boolean reduceMotion,
			PhaseListener listener) {
		Entry e = ENTRIES.get(entityId);
		if (e == null) {
			return CastSequence.Sample.IDLE;
		}
		CastSequence.Params params = BookTuning.castParams();
		double elapsed = (nowNanos - e.startNanos) / 1.0e9;
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(e.spellId);
		CastSequence.Sample s = e.fizzle
				? CastSequence.sampleFizzle(elapsed, params)
				: CastSequence.sampleCast(elapsed, e.spellLevel, palette.pageIndex(), reduceMotion, params);
		if (s.phase() != e.lastPhase) {
			e.lastPhase = s.phase();
			if (listener != null && s.phase() != CastSequence.Phase.IDLE) {
				listener.onEnterPhase(entityId, s.phase(), e.spellId, e.spellLevel);
			}
		}
		return s;
	}

	/** True when this entity's book should remain open after finishing a cast/attack. */
	public static boolean isKeptOpen(int entityId) {
		if (BookTuning.get(BookTuning.Param.BOOK_STAY_OPEN) < 0.5) {
			return false;
		}
		Entry e = ENTRIES.get(entityId);
		return e != null && e.hasCastOpen;
	}

	/** Returns the cooldown dimming factor (0 = ready, up to live maxCooldownDim right after cast). */
	public static double cooldownDim(int entityId, long nowNanos) {
		Entry e = ENTRIES.get(entityId);
		if (e == null || e.cooldownTotalSeconds <= 0.0 || nowNanos >= e.cooldownEndNanos) {
			return 0.0;
		}
		double remaining = (e.cooldownEndNanos - nowNanos) / 1.0e9;
		return CastSequence.cooldownDim(remaining, e.cooldownTotalSeconds,
				BookTuning.get(BookTuning.Param.CAST_COOLDOWN_DIM));
	}

	/** Active (most recently cast) spell id for this entity. */
	public static String activeSpellId(int entityId) {
		Entry e = ENTRIES.get(entityId);
		return e == null ? "magic_missile" : e.spellId;
	}

	/** Spell id whose page illustration should currently be shown on the open book spread. */
	public static String displayedSpellId(int entityId, CastSequence.Sample cast) {
		Entry e = ENTRIES.get(entityId);
		if (e == null) {
			return "magic_missile";
		}
		return BookVisualMath.displayedSpellId(e.previousSpellId, e.spellId, cast);
	}

	/** Palette for the entity's most recent cast spell. */
	public static SpellBookPalette.Entry activePalette(int entityId) {
		Entry e = ENTRIES.get(entityId);
		return SpellBookPalette.forSpell(e == null ? "magic_missile" : e.spellId);
	}

	@FunctionalInterface
	public interface PhaseListener {
		void onEnterPhase(int entityId, CastSequence.Phase phase, String spellId, int spellLevel);
	}
}
