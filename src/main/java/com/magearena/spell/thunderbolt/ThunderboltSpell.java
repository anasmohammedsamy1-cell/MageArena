package com.magearena.spell.thunderbolt;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Thunderbolt (S08, spec 05.2 / 06).
 * Bound mana: 60, cooldown: 20 s. Page spell (scroll once or bind permanently).
 */
public final class ThunderboltSpell implements Spell {
	public static final String ID = "thunderbolt";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.thunderbolt.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.thunderbolt.cooldownSeconds;
	}

	@Override
	public boolean canCast(ServerPlayer caster, SpellLevel level) {
		return ThunderboltManager.canCast(caster, level);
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
		ThunderboltManager.castFused(caster, eff, areaMultiplier);
	}
}
