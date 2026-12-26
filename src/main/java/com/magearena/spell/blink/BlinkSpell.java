package com.magearena.spell.blink;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Blink (S09, spec 05.2 / 06).
 * Bound mana: 20, cooldown: 10 s. Page spell (scroll once or bind permanently).
 */
public final class BlinkSpell implements Spell {
	public static final String ID = "blink";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.blink.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.blink.cooldownSeconds;
	}

	@Override
	public boolean canCast(ServerPlayer caster, SpellLevel level) {
		return BlinkManager.canCast(caster, level);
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
		BlinkManager.cast(caster, level);
	}
}
