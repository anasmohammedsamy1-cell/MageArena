package com.magearena.spell.fusion;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.net.FxSync;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Server-authoritative manager for S10 Co-op Fusion & Different-Spell Orbiting (spec 07).
 *
 * <p>Pairing rules (deterministic):
 * <ul>
 *   <li>Only the nine spells approved by {@link FusionEligibility} enter pairing; utility spells
 *       and scroll casts bypass fusion completely with zero latency.</li>
 *   <li>When no other alive non-spectator player stands within {@code fusion.distanceBlocks}
 *       (default 2.0), casts execute immediately with zero delay.</li>
 *   <li>When another player IS within range, the validated cast (mana already paid, cooldown already
 *       started) is held up to {@code fusion.windowTicks} (default 20 ticks = 1.0 s).</li>
 *   <li>Partner selection prefers exact same-spell match over different-spell orbit, breaking ties
 *       by earliest {@code castTick} (FIFO) and then smallest monotonic {@code sequenceId}.</li>
 *   <li>Same-spell match executes <b>one</b> fused spell at {@code min(maxEffectiveLevel, levelA + levelB)}.</li>
 *   <li>Different-spell match executes <b>both</b> spells independently with their own original levels
 *       and damage, each receiving {@code fusion.orbitAreaMultiplier} (x1.5), plus synchronized helix FX.</li>
 *   <li>If the window expires without a partner, the pending cast releases automatically as a normal solo cast.</li>
 * </ul>
 */
public final class CoopFusionManager {
	private static final int ORBIT_FX_INTERVAL_TICKS = 2;
	private static final double ORBIT_TRAVEL_STEP_BLOCKS = 0.55;

	private static final AtomicLong NEXT_SEQ = new AtomicLong(1L);
	private static final List<PendingCast> PENDING = new ArrayList<>();
	private static final List<ActiveOrbit> ORBITS = new ArrayList<>();

	private static int sameSpellFusionCount;
	private static int orbitCount;
	private static int lastEffectiveLevel;
	private static double lastOrbitAreaMultiplier;
	private static int lastOrbitFxCount;

	private static final class PendingCast {
		final FusionMath.PairingCandidate candidate;
		final ResourceKey<Level> dimension;
		final Spell spell;
		final SpellLevel level;

		PendingCast(FusionMath.PairingCandidate candidate, ResourceKey<Level> dimension,
				Spell spell, SpellLevel level) {
			this.candidate = candidate;
			this.dimension = dimension;
			this.spell = spell;
			this.level = level;
		}
	}

	private static final class ActiveOrbit {
		final ResourceKey<Level> dimension;
		final String spellA;
		final String spellB;
		Vec3 center;
		final Vec3 dir;
		int age;
		int remainingTicks;
		final double spinRadPerTick;

		ActiveOrbit(ResourceKey<Level> dimension, String spellA, String spellB,
				Vec3 center, Vec3 dir, int durationTicks, double spinDegPerTick) {
			this.dimension = dimension;
			this.spellA = spellA;
			this.spellB = spellB;
			this.center = center;
			this.dir = dir;
			this.age = 0;
			this.remainingTicks = Math.max(1, durationTicks);
			this.spinRadPerTick = Math.toRadians(Math.max(0.0, spinDegPerTick));
		}
	}

	private CoopFusionManager() {
	}

	public static synchronized int pendingCount() {
		return PENDING.size();
	}

	public static synchronized int activeOrbitCount() {
		return ORBITS.size();
	}

	public static synchronized int sameSpellFusionCount() {
		return sameSpellFusionCount;
	}

	public static synchronized int orbitCount() {
		return orbitCount;
	}

	public static synchronized int lastEffectiveLevel() {
		return lastEffectiveLevel;
	}

	public static synchronized double lastOrbitAreaMultiplier() {
		return lastOrbitAreaMultiplier;
	}

	public static synchronized int lastOrbitFxCount() {
		return lastOrbitFxCount;
	}

	public static synchronized void clear() {
		PENDING.clear();
		ORBITS.clear();
		sameSpellFusionCount = 0;
		orbitCount = 0;
		lastEffectiveLevel = 0;
		lastOrbitAreaMultiplier = 1.0;
		lastOrbitFxCount = 0;
	}

	/** Cancels any pending cast owned by {@code playerId} (disconnect, death/respawn, dimension change). */
	public static synchronized void forgetPlayer(UUID playerId) {
		if (playerId == null) {
			return;
		}
		PENDING.removeIf(p -> playerId.equals(p.candidate.casterId()));
	}

	/** Outcome returned to {@link com.magearena.spell.CastService} after submitting a validated cast. */
	public enum Outcome {
		/** Execute normally right now (non-eligible spell or no other player in fusion distance). */
		RUN_SOLO_NOW,
		/** Held inside the pending window waiting for a possible co-op partner. */
		HELD_PENDING,
		/** Paired immediately into a same-spell fusion (already executed). */
		FUSED_SAME,
		/** Paired immediately into a different-spell orbit (both already executed). */
		ORBITED_DIFFERENT
	}

	/**
	 * Submits a validated cast (mana already paid, cooldown already started).
	 * Returns {@link Outcome#RUN_SOLO_NOW} if the caller should execute {@code spell.cast} immediately.
	 */
	public static Outcome submitCast(ServerPlayer caster, Spell spell, SpellLevel level) {
		if (caster == null || spell == null || level == null) {
			return Outcome.RUN_SOLO_NOW;
		}
		if (!FusionEligibility.isEligible(spell.id())) {
			return Outcome.RUN_SOLO_NOW;
		}
		if (!(caster.level() instanceof ServerLevel world)) {
			return Outcome.RUN_SOLO_NOW;
		}
		MinecraftServer server = world.getServer();
		if (server == null) {
			return Outcome.RUN_SOLO_NOW;
		}

		MageArenaConfig.Fusion cfg = ConfigManager.get().fusion;
		long nowTick = server.getTickCount();
		String dimId = world.dimension().identifier().toString();
		Vec3 castPos = caster.position();
		UUID casterId = caster.getUUID();

		PendingCast matched = null;
		PendingCast displacedSelf = null;
		PendingCast expiredFlush = null;

		synchronized (CoopFusionManager.class) {
			// 1. Clean expired or invalid pending entries deterministically.
			Iterator<PendingCast> it = PENDING.iterator();
			while (it.hasNext()) {
				PendingCast p = it.next();
				ServerPlayer owner = server.getPlayerList().getPlayer(p.candidate.casterId());
				if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.isSpectator()
						|| !p.dimension.equals(owner.level().dimension())) {
					it.remove();
				} else if (nowTick > p.candidate.expiresAtTick()) {
					if (expiredFlush == null) {
						expiredFlush = p;
						it.remove();
					}
				}
			}

			// 2. If this player somehow already owns a pending cast, never allow two simultaneous entries.
			Iterator<PendingCast> selfIt = PENDING.iterator();
			while (selfIt.hasNext()) {
				PendingCast p = selfIt.next();
				if (casterId.equals(p.candidate.casterId())) {
					displacedSelf = p;
					selfIt.remove();
					break;
				}
			}

			// 3. Deterministic partner selection over remaining live candidates.
			List<FusionMath.PairingCandidate> snapshots = new ArrayList<>(PENDING.size());
			for (PendingCast p : PENDING) {
				snapshots.add(p.candidate);
			}
			FusionMath.PairingCandidate best = FusionMath.selectBestPartner(
					snapshots, casterId, dimId, spell.id(),
					castPos.x, castPos.y, castPos.z,
					nowTick, cfg.windowTicks, cfg.distanceBlocks);

			if (best != null) {
				Iterator<PendingCast> matchIt = PENDING.iterator();
				while (matchIt.hasNext()) {
					PendingCast p = matchIt.next();
					if (p.candidate.sequenceId() == best.sequenceId()) {
						matched = p;
						matchIt.remove();
						break;
					}
				}
			} else if (hasOtherPlayerInRange(world, caster, castPos, cfg.distanceBlocks)
					&& PENDING.size() < Math.max(1, cfg.maxPendingCasts)) {
				// Another player is within fusion distance; hold briefly for the pairing window.
				long seq = NEXT_SEQ.getAndIncrement();
				FusionMath.PairingCandidate cand = new FusionMath.PairingCandidate(
						seq, casterId, dimId, spell.id(), level.number(),
						castPos.x, castPos.y, castPos.z,
						nowTick, nowTick + Math.max(1, cfg.windowTicks));
				PENDING.add(new PendingCast(cand, world.dimension(), spell, level));
				// Flush any expired/displaced entry outside the lock below.
				if (displacedSelf == null && expiredFlush == null) {
					return Outcome.HELD_PENDING;
				}
				return finishHeldAndFlush(server, displacedSelf, expiredFlush);
			}
		}

		// Flush displaced/expired casts outside lock to avoid lock-ordering deadlocks.
		flushAsSolo(server, displacedSelf);
		flushAsSolo(server, expiredFlush);

		if (matched == null) {
			return Outcome.RUN_SOLO_NOW;
		}

		ServerPlayer partner = server.getPlayerList().getPlayer(matched.candidate.casterId());
		if (partner == null || !partner.isAlive() || partner.isRemoved()
				|| !matched.dimension.equals(partner.level().dimension())) {
			// Partner became invalid between snapshot and execution — safely fall back to solo cast.
			return Outcome.RUN_SOLO_NOW;
		}

		boolean sameSpell = spell.id().equals(matched.spell.id());
		if (sameSpell) {
			executeSameSpellFusion(world, partner, matched.level, caster, level, spell, cfg);
			return Outcome.FUSED_SAME;
		}
		executeDifferentSpellOrbit(world, partner, matched.spell, matched.level, caster, spell, level, cfg);
		return Outcome.ORBITED_DIFFERENT;
	}

	private static Outcome finishHeldAndFlush(MinecraftServer server, PendingCast displacedSelf, PendingCast expiredFlush) {
		flushAsSolo(server, displacedSelf);
		flushAsSolo(server, expiredFlush);
		return Outcome.HELD_PENDING;
	}

	private static void executeSameSpellFusion(ServerLevel world,
			ServerPlayer playerA, SpellLevel levelA,
			ServerPlayer playerB, SpellLevel levelB,
			Spell spell, MageArenaConfig.Fusion cfg) {
		int effectiveLevel = FusionMath.effectiveLevel(levelA.number(), levelB.number(), cfg.maxEffectiveLevel);
		Vec3 mid = playerA.position().add(playerB.position()).scale(0.5).add(0.0, 1.15, 0.0);
		Vec3 delta = playerB.position().subtract(playerA.position());

		synchronized (CoopFusionManager.class) {
			sameSpellFusionCount++;
			lastEffectiveLevel = effectiveLevel;
		}

		FxSync.sendFusionLock(world, spell.id(), effectiveLevel, mid, delta);
		spell.castFused(playerB, effectiveLevel, 1.0);

		Component spellName = Component.translatable("mage_arena.spell." + spell.id() + ".name");
		Component lvlName = Component.translatable("mage_arena.spell.level." + effectiveLevel);
		LocalizedMessages.sendThrottled(playerA, "fusion:" + spell.id(), "mage_arena.fusion.same", spellName, lvlName);
		LocalizedMessages.sendThrottled(playerB, "fusion:" + spell.id(), "mage_arena.fusion.same", spellName, lvlName);
		MageArena.LOGGER.debug("Co-op Fusion: {} L{} + L{} = L{}", spell.id(), levelA.number(), levelB.number(), effectiveLevel);
	}

	private static void executeDifferentSpellOrbit(ServerLevel world,
			ServerPlayer playerA, Spell spellA, SpellLevel levelA,
			ServerPlayer playerB, Spell spellB, SpellLevel levelB,
			MageArenaConfig.Fusion cfg) {
		double orbitArea = FusionMath.safeOrbitAreaMultiplier(cfg.orbitAreaMultiplier);
		Vec3 mid = playerA.position().add(playerB.position()).scale(0.5).add(0.0, 1.15, 0.0);
		Vec3 dir = playerA.getLookAngle().add(playerB.getLookAngle());
		if (dir.lengthSqr() < 1.0e-6) {
			dir = playerB.getLookAngle();
		}
		dir = dir.lengthSqr() < 1.0e-6 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();

		synchronized (CoopFusionManager.class) {
			orbitCount++;
			lastOrbitAreaMultiplier = orbitArea;
			if (cfg.orbitFxDurationTicks > 0 && ORBITS.size() < Math.max(1, cfg.maxActiveOrbits)) {
				ORBITS.add(new ActiveOrbit(world.dimension(), spellA.id(), spellB.id(),
						mid, dir, cfg.orbitFxDurationTicks, cfg.orbitSpinDegreesPerTick));
			}
		}

		// Each spell executes independently with its own original level, owner, damage type, and power.
		spellA.castFused(playerA, levelA.number(), orbitArea);
		spellB.castFused(playerB, levelB.number(), orbitArea);

		FxSync.sendFusionOrbit(world, spellA.id(), spellB.id(), mid, dir, 0, true);
		Component nameA = Component.translatable("mage_arena.spell." + spellA.id() + ".name");
		Component nameB = Component.translatable("mage_arena.spell." + spellB.id() + ".name");
		LocalizedMessages.sendThrottled(playerA, "fusion:orbit", "mage_arena.fusion.orbit", nameA, nameB);
		LocalizedMessages.sendThrottled(playerB, "fusion:orbit", "mage_arena.fusion.orbit", nameA, nameB);
		MageArena.LOGGER.debug("Co-op Orbit: {} L{} + {} L{} (area x{})",
				spellA.id(), levelA.number(), spellB.id(), levelB.number(), orbitArea);
	}

	/** Advances pending-cast expirations and active different-spell orbit helix FX every server tick. */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		long nowTick = server.getTickCount();
		List<PendingCast> expired = null;
		List<ActiveOrbit> fxToEmit = null;

		synchronized (CoopFusionManager.class) {
			if (PENDING.isEmpty() && ORBITS.isEmpty()) {
				return;
			}
			Iterator<PendingCast> pit = PENDING.iterator();
			while (pit.hasNext()) {
				PendingCast p = pit.next();
				ServerPlayer owner = server.getPlayerList().getPlayer(p.candidate.casterId());
				if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.isSpectator()
						|| !p.dimension.equals(owner.level().dimension())) {
					pit.remove();
					continue;
				}
				if (nowTick > p.candidate.expiresAtTick()) {
					if (expired == null) {
						expired = new ArrayList<>();
					}
					expired.add(p);
					pit.remove();
				}
			}

			Iterator<ActiveOrbit> oit = ORBITS.iterator();
			while (oit.hasNext()) {
				ActiveOrbit orbit = oit.next();
				ServerLevel world = server.getLevel(orbit.dimension);
				if (world == null) {
					oit.remove();
					continue;
				}
				orbit.age++;
				orbit.remainingTicks--;
				orbit.center = orbit.center.add(orbit.dir.scale(ORBIT_TRAVEL_STEP_BLOCKS));
				if (orbit.age % ORBIT_FX_INTERVAL_TICKS == 0) {
					if (fxToEmit == null) {
						fxToEmit = new ArrayList<>();
					}
					fxToEmit.add(orbit);
				}
				if (orbit.remainingTicks <= 0) {
					oit.remove();
				}
			}
		}

		if (expired != null) {
			for (PendingCast p : expired) {
				flushAsSolo(server, p);
			}
		}
		if (fxToEmit != null) {
			for (ActiveOrbit orbit : fxToEmit) {
				ServerLevel world = server.getLevel(orbit.dimension);
				if (world == null) {
					continue;
				}
				int phaseMillis = (int) Math.round(orbit.age * orbit.spinRadPerTick * 1000.0);
				FxSync.sendFusionOrbit(world, orbit.spellA, orbit.spellB, orbit.center, orbit.dir, phaseMillis, false);
				synchronized (CoopFusionManager.class) {
					lastOrbitFxCount++;
				}
			}
		}
	}

	private static void flushAsSolo(MinecraftServer server, PendingCast pending) {
		if (pending == null) {
			return;
		}
		ServerPlayer owner = server.getPlayerList().getPlayer(pending.candidate.casterId());
		if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.isSpectator()
				|| !pending.dimension.equals(owner.level().dimension())) {
			return;
		}
		Optional<Spell> spellOpt = SpellRegistry.get(pending.spell.id());
		if (spellOpt.isEmpty()) {
			return;
		}
		spellOpt.get().cast(owner, pending.level);
	}

	private static boolean hasOtherPlayerInRange(ServerLevel world, ServerPlayer caster, Vec3 pos, double maxDist) {
		UUID casterId = caster.getUUID();
		for (ServerPlayer other : world.players()) {
			if (other == null || other.getUUID().equals(casterId)
					|| !other.isAlive() || other.isRemoved() || other.isSpectator()) {
				continue;
			}
			if (FusionMath.isWithinDistance(pos.x, pos.y, pos.z, other.getX(), other.getY(), other.getZ(), maxDist)) {
				return true;
			}
		}
		return false;
	}
}
