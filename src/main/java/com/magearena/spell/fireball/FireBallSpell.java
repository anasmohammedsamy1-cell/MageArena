package com.magearena.spell.fireball;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Fire Ball (S04 hero spell, levels I-III, spec 05).
 *
 * <ul>
 *   <li>Arcing projectile released from the floating Spell Book with orange/red glowing ring VFX.</li>
 *   <li>Mana cost: 20 (I) / 25 (II) / 30 (III). Cooldown: 5 s (I/II), 4 s (III, x0.8).</li>
 *   <li>Tracks the "Apprentice" advancement counter (10 casts).</li>
 * </ul>
 */
public final class FireBallSpell implements Spell {
	public static final String ID = "fire_ball";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.fireBall.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.fireBall.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.FireBall fb = cfg.spells.fireBall;
		ServerLevel world = (ServerLevel) caster.level();

		// Increment "Apprentice" advancement counter (UI tab arrives in S25).
		PlayerMageData data = caster.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		caster.setAttached(MageAttachments.PLAYER_DATA, data.incrementCounter(PlayerMageData.COUNTER_APPRENTICE));

		// Release from the floating Spell Book position (matching Magic Missile / spec 04).
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		MageArenaConfig.Book book = cfg.fx.book;
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 start = eye.add(bookOff[0], bookOff[1], bookOff[2]);

		double[] vel = FireBallMath.launchVelocity(look.x, look.y, look.z, fb.speedBlocksPerTick, fb.upwardBoost);
		CastBudget particleBudget = new CastBudget(particleBudget(cfg, level));
		CastBudget blockBudget = new CastBudget(cfg.fx.tempBlockCapPerCast);

		FxSync.sendCastBook(caster, ID, level.number(), start, look, level == SpellLevel.III);

		FireBall projectile = new FireBall(
				world,
				caster.getUUID(),
				level.number(),
				start,
				new Vec3(vel[0], vel[1], vel[2]),
				fb.lifetimeTicks,
				particleBudget,
				blockBudget);
		FireBallManager.spawn(projectile);
	}

	private static int particleBudget(MageArenaConfig cfg, SpellLevel level) {
		return switch (level) {
			case I -> cfg.fx.particleBudgetLevel1;
			case II -> (cfg.fx.particleBudgetLevel1 + cfg.fx.particleBudgetLevel3) / 2;
			case III -> cfg.fx.particleBudgetLevel3;
		};
	}
}
