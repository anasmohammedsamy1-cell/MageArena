package com.magearena.spell.breath;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Dragon's Breath (S07, spec 05 / 06).
 *
 * <ul>
 *   <li>Mana: 40 (base I). Cooldown: 18 s (base I).</li>
 *   <li>I: purple forward cone, 2 s, ~10 HP distributed over ticks, 4 s lingering cloud.</li>
 *   <li>II: 3 s, wider cone.</li>
 *   <li>III: 4 s, lingering cloud remains an active damage pool.</li>
 * </ul>
 */
public final class DragonsBreathSpell implements Spell {
	public static final String ID = "dragons_breath";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.dragonsBreath.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.dragonsBreath.cooldownSeconds;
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
		DragonsBreathManager.startBreathFused(caster, eff, areaMultiplier);
	}
}
