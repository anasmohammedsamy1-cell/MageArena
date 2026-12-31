package com.magearena.spell.missile;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.CastBudget;
import com.magearena.spell.SpellDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs all live Magic Missile bolts on the server tick.
 *
 * <p>Per tick, each bolt: checks its lifetime, keeps or re-finds its target (immediately when the target dies or
 * leaves line of sight), splits once if it is a level III unified bolt past the split distance, turns toward the
 * target at the turn rate, moves, and tests each missile for a hit or a wall. A hit is direct damage and a small
 * non-damaging chime and particles. Nothing explodes and no block changes (human decision for fix pass 2).
 *
 * <p>Missiles are runtime-only. They end on world unload or restart.
 */
public final class MissileManager {
	private static final List<Bolt> ACTIVE = new ArrayList<>();

	private MissileManager() {
	}

	/** Number of missiles alive (bolt members). Used by the cap and by tests. */
	public static synchronized int activeCount() {
		int n = 0;
		for (Bolt b : ACTIVE) {
			n += b.members.size();
		}
		return n;
	}

	/** Missiles alive that were launched by one caster. Tests use this so concurrent tests do not count each other. */
	public static synchronized int activeCountFor(UUID caster) {
		int n = 0;
		for (Bolt b : ACTIVE) {
			if (b.caster.equals(caster)) {
				n += b.members.size();
			}
		}
		return n;
	}

	/** Number of bolts alive. A level III cast is one bolt until it splits. Used by tests. */
	public static synchronized int activeBoltCount() {
		return ACTIVE.size();
	}

	/** Adds a bolt unless the server-wide missile cap would be exceeded. */
	static synchronized boolean spawn(Bolt bolt) {
		if (activeCount() + bolt.members.size() > ConfigManager.get().spells.magicMissile.maxActive) {
			return false;
		}
		ACTIVE.add(bolt);
		return true;
	}

	/** Spawns real Magic Missile projectiles cast directly by a hostile mob (no fake player). */
	public static synchronized boolean spawnForMob(ServerLevel level, LivingEntity mobCaster,
			LivingEntity target, int rawSpellLevel) {
		if (level == null || mobCaster == null || target == null || !target.isAlive()) {
			return false;
		}
		MageArenaConfig rootCfg = ConfigManager.get();
		MageArenaConfig.MagicMissile mm = rootCfg.spells.magicMissile;
		int spellLevel = Math.max(1, Math.min(3, rawSpellLevel));
		int count = switch (spellLevel) {
			case 1 -> mm.missilesLevel1;
			case 2 -> mm.missilesLevel2;
			default -> mm.missilesLevel3;
		};
		float damage = (float) mm.missileDamage;
		Vec3 start = mobCaster.getEyePosition();
		Vec3 aim = MissileTargeting.aimPoint(target).subtract(start);
		if (aim.lengthSqr() < 1e-6) {
			aim = new Vec3(0.0, 0.0, 1.0);
		} else {
			aim = aim.normalize();
		}
		CastBudget budget = new CastBudget(Math.max(1, spellLevel >= 3
				? rootCfg.fx.particleBudgetLevel3
				: rootCfg.fx.particleBudgetLevel1));
		boolean spawned = false;
		for (int i = 0; i < count; i++) {
			double offset = (i - (count - 1) / 2.0) * mm.spreadDegrees;
			double rad = Math.toRadians(offset);
			double cos = Math.cos(rad);
			double sin = Math.sin(rad);
			Vec3 dir = new Vec3(aim.x * cos - aim.z * sin, aim.y, aim.x * sin + aim.z * cos).normalize();
			Bolt bolt = new Bolt(level, mobCaster.getUUID(), false, start, dir.scale(mm.speedBlocksPerTick),
					target.getUUID(), mm.lifetimeTicks, List.of(new Missile(damage, 0.0)), budget, spellLevel, true);
			if (!spawn(bolt)) {
				break;
			}
			spawned = true;
		}
		return spawned;
	}

	public static synchronized void clear() {
		ACTIVE.clear();
	}

	/** Advances all bolts one tick. Called by the server tick handler. */
	public static synchronized void tick(MinecraftServer server) {
		List<Bolt> next = new ArrayList<>(ACTIVE.size());
		for (Bolt b : ACTIVE) {
			next.addAll(step(server, b));
		}
		ACTIVE.clear();
		ACTIVE.addAll(next);
	}

	/** Returns the bolts that continue (the bolt itself, its split children, or nothing). */
	private static List<Bolt> step(MinecraftServer server, Bolt b) {
		b.ticksLeft--;
		b.age++;
		if (b.ticksLeft <= 0 || b.members.isEmpty()) {
			return List.of();
		}
		ServerLevel level = b.level;
		if (!level.isLoaded(BlockPos.containing(b.center))) {
			return List.of();
		}
		MageArenaConfig.MagicMissile mm = ConfigManager.get().spells.magicMissile;
		ServerPlayer caster = b.mobCaster ? null : server.getPlayerList().getPlayer(b.caster);
		Entity attacker = b.mobCaster ? level.getEntity(b.caster) : caster;

		// 1. Target upkeep. A lost target is replaced at once; with no target, search every retargetInterval ticks.
		boolean hadTarget = b.target != null;
		LivingEntity target = MissileTargeting.resolve(level, attacker, b.target, b.center, mm.targetRange, b.mobCaster);
		if (target == null) {
			b.target = null;
			if (hadTarget || b.retargetCooldown <= 0) {
				List<LivingEntity> found = MissileTargeting.nearest(level, attacker, b.center, mm.targetRange, b.mobCaster);
				if (!found.isEmpty()) {
					target = found.get(0);
					b.target = target.getUUID();
				}
				b.retargetCooldown = mm.retargetInterval;
			} else {
				b.retargetCooldown--;
			}
		}

		// 2. Level III unified bolt splits once, after splitDistance blocks, toward the valid targets in range.
		if (b.canSplit && b.members.size() > 1 && b.travelled >= mm.splitDistance) {
			b.canSplit = false;
			List<LivingEntity> targets = MissileTargeting.nearest(level, attacker, b.center, mm.targetRange, b.mobCaster);
			if (targets.size() >= 2) {
				return split(b, targets);
			}
		}

		// 3. Homing and movement. The bolt turns toward its target at the turn rate, then moves.
		double speed = mm.speedBlocksPerTick;
		if (target != null) {
			Vec3 aim = MissileTargeting.aimPoint(target).subtract(b.center);
			if (aim.lengthSqr() > 1e-9) {
				b.velocity = MissileMath.turnToward(b.velocity, aim, Math.toRadians(mm.turnRate)).scale(speed);
			}
		}
		b.center = b.center.add(b.velocity);
		b.travelled += speed;

		// 4. Each missile is tested on its own helix position: a wall dissipates it, the target takes its damage.
		Vec3 dir = b.velocity.normalize();
		double radius = b.members.size() > 1 ? mm.helixRadius : 0.0;
		double spin = Math.toRadians(mm.helixSpinDegreesPerTick) * b.age;
		List<Bolt> nextOut = new ArrayList<>();
		var it = b.members.iterator();
		while (it.hasNext()) {
			Missile m = it.next();
			Vec3 pos = b.center.add(MissileMath.helixOffset(dir, radius, m.phase + spin));
			BlockPos at = BlockPos.containing(pos);
			if (!level.isLoaded(at)) {
				it.remove();
				continue;
			}
			if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
				it.remove(); // a wall stops the missile; it just dissipates (Throwing Stone blocks the same way later)
				continue;
			}
			if (com.magearena.items.ToolManager.interceptMagicMissile(level, pos, b.caster)) {
				it.remove();
				continue;
			}
			if (target != null && target.isAlive() && target.getBoundingBox().inflate(mm.hitMargin).contains(pos)) {
				hit(level, attacker, target, m.damage, pos, b.spellLevel);
				if (b.canRicochet && caster != null
						&& com.magearena.relic.RelicService.hasRelic(caster, com.magearena.relic.RelicType.PRISM_CORE)) {
					Bolt bounce = createRicochetBolt(level, caster, target, m.damage, pos, b.spellLevel, mm, b.budget);
					if (bounce != null) {
						nextOut.add(bounce);
					}
				}
				it.remove();
				continue;
			}
			if (b.budget.spend(1)) {
				boolean isHelix = b.members.size() > 1 || b.spellLevel >= 3;
				boolean travelWhistle = isHelix && (b.age % 6 == 0) && m == b.members.get(0);
				FxSync.sendTrail(level, MagicMissileSpell.ID, b.spellLevel, pos, dir, isHelix, travelWhistle);
			}
		}
		if (!b.members.isEmpty()) {
			nextOut.add(0, b);
		}
		return nextOut;
	}

	private static Bolt createRicochetBolt(ServerLevel level, ServerPlayer caster, LivingEntity hitTarget,
			float damage, Vec3 pos, int spellLevel, MageArenaConfig.MagicMissile mm, com.magearena.spell.CastBudget budget) {
		double range = ConfigManager.get().relics.prismCoreRicochetRange;
		LivingEntity nextTarget = com.magearena.relic.RelicService.findRicochetTarget(
				level, caster, pos, java.util.Set.of(hitTarget.getUUID()), range);
		if (nextTarget == null) {
			return null;
		}
		Vec3 aim = MissileTargeting.aimPoint(nextTarget).subtract(pos).normalize();
		Bolt bounce = new Bolt(level, caster.getUUID(), false, pos, aim.scale(mm.speedBlocksPerTick),
				nextTarget.getUUID(), Math.max(20, mm.lifetimeTicks / 2), List.of(new Missile(damage, 0.0)), budget, spellLevel);
		bounce.canRicochet = false;
		return bounce;
	}

	/** Splits a unified bolt into one stream per target, up to its member count. The nearest gets the remainder. */
	private static List<Bolt> split(Bolt b, List<LivingEntity> targets) {
		FxSync.sendSplit(b.level, MagicMissileSpell.ID, b.spellLevel, b.center, b.velocity.normalize());
		int streams = Math.min(targets.size(), b.members.size());
		int[] sizes = MissileMath.splitSizes(b.members.size(), streams);
		List<Bolt> out = new ArrayList<>(streams);
		int from = 0;
		for (int i = 0; i < streams; i++) {
			List<Missile> group = new ArrayList<>(b.members.subList(from, from + sizes[i]));
			from += sizes[i];
			out.add(b.splitInto(targets.get(i).getUUID(), group));
		}
		return out;
	}

	/**
	 * One missile hits. Each missile is its own hit: the damage cooldown is cleared first, otherwise the vanilla
	 * window would merge simultaneous missiles into one (spec 05: each missile keeps its own damage).
	 * No blast or area damage — only a small non-damaging hit puff and chime.
	 */
	private static void hit(ServerLevel level, Entity attacker, LivingEntity target, float damage, Vec3 pos, int spellLevel) {
		DamageSource source = SpellDamage.source(level, SpellDamage.MAGIC_DARK, attacker);
		target.damageCooldownTime = 0;
		target.hurtServer(level, source, damage);
		FxSync.sendHit(level, MagicMissileSpell.ID, spellLevel, pos);
	}
}
