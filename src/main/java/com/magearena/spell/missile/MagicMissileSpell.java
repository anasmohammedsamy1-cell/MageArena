package com.magearena.spell.missile;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.CastBudget;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Magic Missile (spec 05, fix pass 2). The player does not aim: missiles lock onto the nearest valid target within
 * targetRange. With no target they fly along the look direction and expire at the lifetime cap.
 *
 * <ul>
 *   <li>Level I: 3 independent homing missiles, 2 HP each. Level II: 5 independent missiles.</li>
 *   <li>Level III: 7 missiles spiral around one axis as ONE unified bolt. Past splitDistance it splits into one
 *       stream per valid target (up to 7), the nearest target getting the remainder.</li>
 *   <li>No explosion and no blast. A hit is direct single-target damage only.</li>
 * </ul>
 */
public final class MagicMissileSpell implements Spell {
	public static final String ID = "magic_missile";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public int baseManaCost() {
		return ConfigManager.get().spells.magicMissile.manaCost;
	}

	@Override
	public double baseCooldownSeconds() {
		return ConfigManager.get().spells.magicMissile.cooldownSeconds;
	}

	@Override
	public void cast(ServerPlayer caster, SpellLevel level) {
		castInternal(caster, level.number(), 1.0);
	}

	@Override
	public void castFused(ServerPlayer caster, int effectiveLevel, double areaMultiplier) {
		castInternal(caster, Math.max(1, Math.min(6, effectiveLevel)), Math.max(1.0, areaMultiplier));
	}

	private void castInternal(ServerPlayer caster, int effectiveLevel, double areaMultiplier) {
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.MagicMissile mm = cfg.spells.magicMissile;
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(effectiveLevel);
		int count = switch (baseLevel) {
			case I -> mm.missilesLevel1;
			case II -> mm.missilesLevel2;
			case III -> mm.missilesLevel3;
		};
		// Per-missile damage uses SpellBalance + Arcane Rank (strictly capped at x4).
		double dmgMult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(ID, effectiveLevel, cfg);
		dmgMult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, dmgMult);
		float damage = (float) (mm.missileDamage * dmgMult);
		double targetRange = Math.min(64.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(
				caster, mm.targetRange * Math.max(1.0, areaMultiplier)));

		ServerLevel world = (ServerLevel) caster.level();
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		// Spec 04: release from the floating Spell Book position, not from the caster's eyes.
		MageArenaConfig.Book book = cfg.fx.book;
		double[] bookOff = com.magearena.fx.BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 start = eye.add(bookOff[0], bookOff[1], bookOff[2]);
		UUID casterId = caster.getUUID();

		// Auto-target: nearest valid target from the caster, regardless of where the player looks.
		List<LivingEntity> targets = MissileTargeting.nearest(world, caster, eye, targetRange);
		LivingEntity first = targets.isEmpty() ? null : targets.get(0);
		Vec3 aim = first == null ? look : MissileTargeting.aimPoint(first).subtract(start).normalize();
		UUID firstId = first == null ? null : first.getUUID();

		// S03c: broadcast cast FX (3 glows at book, tier rings, light/strong shake, whistle sound).
		com.magearena.net.FxSync.sendCastBook(caster, ID, baseLevel.number(), start, aim, baseLevel == SpellLevel.III);

		CastBudget budget = new CastBudget(particleBudget(cfg, baseLevel));
		if (baseLevel == SpellLevel.III) {
			// One unified bolt: seven missiles evenly spaced around the helix.
			List<Missile> members = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				members.add(new Missile(damage, 2 * Math.PI * i / count));
			}
			Bolt bolt = new Bolt(world, casterId, true, start, aim.scale(mm.speedBlocksPerTick), firstId,
					mm.lifetimeTicks, members, budget, baseLevel.number());
			MissileManager.spawn(bolt);
			return;
		}

		// Levels I and II: independent homing missiles fanned out at launch.
		for (int i = 0; i < count; i++) {
			double offset = (i - (count - 1) / 2.0) * mm.spreadDegrees;
			Vec3 dir = rotateY(aim, Math.toRadians(offset));
			List<Missile> single = List.of(new Missile(damage, 0.0));
			Bolt bolt = new Bolt(world, casterId, false, start, dir.scale(mm.speedBlocksPerTick), firstId,
					mm.lifetimeTicks, single, budget, baseLevel.number());
			if (!MissileManager.spawn(bolt)) {
				break;
			}
		}
	}

	private static Vec3 rotateY(Vec3 v, double radians) {
		double cos = Math.cos(radians);
		double sin = Math.sin(radians);
		return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos).normalize();
	}

	/** Per-cast particle budget by level (spec 01: budget grows from level I to level III). */
	private static int particleBudget(MageArenaConfig cfg, SpellLevel level) {
		return switch (level) {
			case I -> cfg.fx.particleBudgetLevel1;
			case II -> (cfg.fx.particleBudgetLevel1 + cfg.fx.particleBudgetLevel3) / 2;
			case III -> cfg.fx.particleBudgetLevel3;
		};
	}
}
