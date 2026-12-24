package com.magearena.spell.wormhole;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Worm Hole (S06, spec 05 / 06).
 *
 * <ul>
 *   <li>Mana: 35 (base I). Cooldown: 15 s AFTER expiry or Freeze closure.</li>
 *   <li>Voice flow: say "worm" then "hole" within 5 s ({@code VoiceRouter}).</li>
 *   <li>I: 25 s, range 60, players & mobs pass.</li>
 *   <li>II: 40 s, range 120, projectiles pass.</li>
 *   <li>III: 60 s, range 250, allies get Speed on exit.</li>
 * </ul>
 */
public final class WormHoleSpell implements Spell {
	public static final String ID = "worm_hole";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.wormHole.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.wormHole.cooldownSeconds;
	}

	@Override
	public boolean managesOwnCooldown() {
		return true;
	}

	@Override
	public boolean canCast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		if (WormHoleManager.hasActivePortal(caster.getUUID())) {
			LocalizedMessages.sendThrottled(caster, "worm_hole:active",
					"mage_arena.spell.worm_hole.already_active");
			return false;
		}
		if (WormHoleManager.isForbiddenStructure(world, caster.blockPosition())) {
			LocalizedMessages.sendThrottled(caster, "worm_hole:forbidden",
					"mage_arena.spell.worm_hole.forbidden");
			return false;
		}
		return true;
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
		WormHoleManager.castFromPlayer(caster, level);
	}
}
