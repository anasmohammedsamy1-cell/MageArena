package com.magearena.spell.freeze;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Freeze (S06, spec 05 / 06).
 *
 * <ul>
 *   <li>Mana: 25 (base I). Cooldown: 8 s (base I).</li>
 *   <li>I: fast narrow ray, 4 dmg, 4 s freeze + temp ice cage.</li>
 *   <li>II: pulse r=3 freezes groups, 5 s.</li>
 *   <li>III: frost nova r=6, 6 s, ground frost.</li>
 * </ul>
 */
public final class FreezeSpell implements Spell {
	public static final String ID = "freeze";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.freeze.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.freeze.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		castFused(caster, level.number(), 1.0);
	}

	@Override
	public void castFused(ServerPlayer caster, int rawEffectiveLevel, double areaMultiplier) {
		int effectiveLevel = Math.max(1, Math.min(com.magearena.spell.fusion.FusionMath.MAX_EFFECTIVE_LEVEL, rawEffectiveLevel));
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 bookPos = eye.add(bookOff[0], bookOff[1], bookOff[2]);
		FxSync.sendCastBook(caster, ID, effectiveLevel, bookPos, look, effectiveLevel >= 3);
		FreezeManager.castRayFused(caster, effectiveLevel, areaMultiplier);
	}
}
