package com.magearena.binding;

/**
 * Outcome of a Binding Service unlock or upgrade attempt (S08, spec 02.3 &amp; 02.4).
 */
public enum BindingResult {
	SUCCESS,
	INVALID_SPELL,
	NOT_A_PAGE_SPELL,
	WRONG_PAGE_TYPE,
	ALREADY_MAX_LEVEL,
	INSUFFICIENT_PAGES,
	INSUFFICIENT_MANA_DUST,
	INSUFFICIENT_ARCANE_CORE,
	/** Upgrade requires a resource item (e.g. Mana Dust or Arcane Core from S11) that is not registered yet. */
	RESOURCES_UNAVAILABLE,
	CONCURRENT_TRANSACTION
}
