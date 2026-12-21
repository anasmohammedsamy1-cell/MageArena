package com.magearena.voice;

/**
 * Decides whether the microphone may be listening (spec 03: listening only while the Spell Book is active and the
 * game window is focused; first-run consent; master mute). Pure logic.
 *
 * <p>{@code bookActive} is a placeholder until S03 adds the Spell Book item. The client passes "in a world and no
 * screen open" for it. The placeholder is listed in CONTEXT.md.
 */
public final class ListenGate {
	private ListenGate() {
	}

	public enum State {
		/** The microphone may listen. */
		LISTENING,
		/** The player has not answered the consent screen, or said no. */
		NO_CONSENT,
		/** Master mute is on in the options screen. */
		MUTED,
		/** The game window is not focused (alt-tabbed). */
		UNFOCUSED,
		/** Not in a world (title screen, loading). */
		NOT_IN_WORLD,
		/** A GUI screen is open (placeholder for "Spell Book not active"). */
		NO_BOOK_ACTIVE
	}

	public static State decide(boolean consentGiven, boolean muted, boolean windowFocused, boolean inWorld,
			boolean bookActive) {
		if (!consentGiven) {
			return State.NO_CONSENT;
		}
		if (muted) {
			return State.MUTED;
		}
		if (!inWorld) {
			return State.NOT_IN_WORLD;
		}
		if (!windowFocused) {
			return State.UNFOCUSED;
		}
		if (!bookActive) {
			return State.NO_BOOK_ACTIVE;
		}
		return State.LISTENING;
	}
}
