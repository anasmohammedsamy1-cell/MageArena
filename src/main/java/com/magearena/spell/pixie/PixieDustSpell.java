package com.magearena.spell.pixie;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Pixie Dust (S07, spec 05 / 06).
 *
 * <ul>
 *   <li>Mana: 30 (base I). Cooldown: 12 s (base I).</li>
 *   <li>I: caster Speed I + Slow Falling 6 s; nearby hostile mobs blinded 2 s.</li>
 *   <li>II: buffs 10 s; visible trail that heals allies.</li>
 *   <li>III: controlled hover 3 s (server-side gravity restore, hard-capped).</li>
 * </ul>
 */
public final class PixieDustSpell implements Spell {
	public static final String ID = "pixie_dust";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.pixieDust.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.pixieDust.cooldownSeconds;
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
		PixieDustManager.cast(caster, level);
	}
}
