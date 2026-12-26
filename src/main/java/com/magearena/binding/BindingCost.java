package com.magearena.binding;

/**
 * Resource cost for a single spell unlock or upgrade step (S08, spec 02.3 &amp; 02.4).
 *
 * @param pages       matching Torn Pages required
 * @param manaDust    Mana Dust required (item arrives in S11)
 * @param arcaneCores Arcane Cores required (item arrives in S11)
 */
public record BindingCost(int pages, int manaDust, int arcaneCores) {
	public BindingCost {
		pages = Math.max(0, pages);
		manaDust = Math.max(0, manaDust);
		arcaneCores = Math.max(0, arcaneCores);
	}
}
