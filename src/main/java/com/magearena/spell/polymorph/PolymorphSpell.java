package com.magearena.spell.polymorph;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Polymorph (S07, spec 05 / 06).
 *
 * <ul>
 *   <li>Mana: 45 (base I). Cooldown: 25 s (base I).</li>
 *   <li>I: radius 5, duration 8 s, turns eligible mobs and players (incl. friends) into sheep.</li>
 *   <li>II: radius 8, duration 12 s.</li>
 *   <li>III: radius 12, duration 12 s, damage break has a 1 s delay.</li>
 *   <li>Bosses are immune; transformed players can still use the Spell Book and cast spells.</li>
 * </ul>
 */
public final class PolymorphSpell implements Spell {
	public static final String ID = "polymorph";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.polymorph.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.polymorph.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 bookPos = eye.add(bookOff[0], bookOff[1], bookOff[2]);
		FxSync.sendCastBook(caster, ID, level.number(), bookPos, look, level == SpellLevel.III);
		PolymorphManager.cast(caster, level);
	}
}
