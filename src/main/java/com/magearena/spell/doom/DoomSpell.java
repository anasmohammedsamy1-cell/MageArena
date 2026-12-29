package com.magearena.spell.doom;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * DOOM (S09, spec 05.2 / 06).
 * Bound mana: 90, cooldown: 60 s (cooldown reduction strictly capped at 50%).
 * Page spell (scroll once or bind permanently).
 */
public final class DoomSpell implements Spell {
	public static final String ID = "doom";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.doom.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.doom.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		castFused(caster, level.number(), 1.0);
	}

	@Override
	public void castFused(ServerPlayer caster, int effectiveLevel, double areaMultiplier) {
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 bookPos = eye.add(bookOff[0], bookOff[1], bookOff[2]);
		FxSync.sendCastBook(caster, ID, baseLevel.number(), bookPos, look, baseLevel == SpellLevel.III);
		DoomManager.castFused(caster, eff, areaMultiplier);
	}
}
