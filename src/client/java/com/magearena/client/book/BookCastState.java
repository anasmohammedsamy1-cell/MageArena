package com.magearena.client.book;

import com.magearena.fx.CastSequence;
import com.magearena.fx.SpellBookPalette;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side monotonic (System.nanoTime) state for Spell Book cast, fizzle, stay-open, and cooldown animations.
 * Keyed by entity id so both the local player (first-person and F5) and other players (third-person)
 * animate accurately. No game ticks, no partialTick.
 */
public final class BookCastState {
	private static final class Entry {
		String spellId = "magic_missile";
		int spellLevel = 1;
		boolean fizzle;
		boolean hasCastOpen;
		long startNanos;
		CastSequence.Phase lastPhase = CastSequence.Phase.IDLE;
		long cooldownEndNanos;
		double cooldownTotalSeconds;
	}

	private static final Map<Integer, Entry> ENTRIES = new HashMap<>();

	private BookCastState() {
	}

	public static void onCast(int entityId, String spellId, int level, boolean fizzle, int cooldownTicks) {
		long now = System.nanoTime();
		Entry e = ENTRIES.computeIfAbsent(entityId, id -> new Entry());
		e.spellId = spellId != null ? spellId : "magic_missile";
		e.spellLevel = Math.max(1, Math.min(3, level));
		e.fizzle = fizzle;
		if (!fizzle) {
			e.hasCastOpen = true;
		}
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
