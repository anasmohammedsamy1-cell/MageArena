package com.magearena.net;

import com.magearena.fx.FxKind;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Registers and broadcasts {@link FxEventPayload} (and dev-only {@link FxPreviewPayload}).
 * Safe to invoke during GameTests with mock players or null connections.
 */
public final class FxSync {
	private static final double BROADCAST_RADIUS = 72.0;

	private FxSync() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(FxEventPayload.TYPE, FxEventPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FxPreviewPayload.TYPE, FxPreviewPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ExplosionShakePayload.TYPE, ExplosionShakePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FireBallVisualPayload.TYPE, FireBallVisualPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PolymorphSyncPayload.TYPE, PolymorphSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SoupVisualPayload.TYPE, SoupVisualPayload.CODEC);
	}

	public static void sendCastBook(ServerPlayer caster, String spellId, int level, Vec3 bookPos, Vec3 dir, boolean helix) {
		int flags = FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE
				| (helix ? FxEventPayload.FLAG_HELIX : 0);
		broadcastAround((ServerLevel) caster.level(), bookPos, new FxEventPayload(
				FxKind.CAST_BOOK.id(), spellId, level,
				bookPos.x, bookPos.y, bookPos.z,
				dir.x, dir.y, dir.z,
				caster.getId(), flags));
	}

	public static void sendTrail(ServerLevel world, String spellId, int level, Vec3 pos, Vec3 dir, boolean helix, boolean playTravelSound) {
		int flags = (helix ? FxEventPayload.FLAG_HELIX : 0) | (playTravelSound ? FxEventPayload.FLAG_WITH_SOUND : 0);
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.MISSILE_TRAIL.id(), spellId, level,
				pos.x, pos.y, pos.z,
				dir.x, dir.y, dir.z,
				-1, flags));
	}

	public static void sendSplit(ServerLevel world, String spellId, int level, Vec3 pos, Vec3 dir) {
		int flags = FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_HELIX;
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.MISSILE_SPLIT.id(), spellId, level,
				pos.x, pos.y, pos.z,
				dir.x, dir.y, dir.z,
				-1, flags));
	}

	public static void sendHit(ServerLevel world, String spellId, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.MISSILE_HIT.id(), spellId, level,
				pos.x, pos.y, pos.z,
				0.0, 0.0, 0.0,
				-1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendFireBallImpact(ServerLevel world, String spellId, int level, Vec3 pos, boolean withShake) {
		sendFireBallImpact(world, spellId, level, pos, withShake, 0);
	}

	public static void sendFireBallImpact(ServerLevel world, String spellId, int level, Vec3 pos, boolean withShake, int extraFlags) {
		int flags = FxEventPayload.FLAG_WITH_SOUND | (withShake ? FxEventPayload.FLAG_WITH_SHAKE : 0) | extraFlags;
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.FIREBALL_IMPACT.id(), spellId, level,
				pos.x, pos.y, pos.z,
				0.0, 0.0, 0.0,
				-1, flags));
	}

	public static void sendFizzle(ServerPlayer caster, String spellId, Vec3 bookPos) {
		broadcastAround((ServerLevel) caster.level(), bookPos, new FxEventPayload(
				FxKind.FIZZLE.id(), spellId, 1,
				bookPos.x, bookPos.y, bookPos.z,
				0.0, 0.0, 0.0,
				caster.getId(), FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendFreezeImpact(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.FREEZE_IMPACT.id(), "freeze", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendFreezeNova(ServerLevel world, int level, Vec3 pos) {
		int flags = FxEventPayload.FLAG_WITH_SOUND | (level >= 3 ? FxEventPayload.FLAG_WITH_SHAKE : 0);
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.FREEZE_NOVA.id(), "freeze", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, flags));
	}

	public static void sendFreezeThaw(ServerLevel world, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.FREEZE_THAW.id(), "freeze", 1,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendPortalSwirl(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.PORTAL_SWIRL.id(), "worm_hole", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, 0));
	}

	public static void sendPortalTravel(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.PORTAL_TRAVEL.id(), "worm_hole", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendPortalClose(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.PORTAL_CLOSE.id(), "worm_hole", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendTongueBeam(ServerLevel world, int level, Vec3 start, Vec3 end) {
		sendTongueBeam(world, level, start, end, true);
	}

	public static void sendTongueBeam(ServerLevel world, int level, Vec3 start, Vec3 end, boolean withSound) {
		sendTongueBeam(world, level, start, end, withSound, 0);
	}

	public static void sendTongueBeam(ServerLevel world, int level, Vec3 start, Vec3 end, boolean withSound, int extraFlags) {
		Vec3 delta = end.subtract(start);
		int flags = (withSound ? FxEventPayload.FLAG_WITH_SOUND : 0) | extraFlags;
		broadcastAround(world, start, new FxEventPayload(
				FxKind.TONGUE_BEAM.id(), "sticky_tongue", level,
				start.x, start.y, start.z, delta.x, delta.y, delta.z, -1, flags));
	}

	public static void sendTongueHit(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.TONGUE_HIT.id(), "sticky_tongue", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendBreathCone(ServerLevel world, int level, Vec3 origin, Vec3 dir, boolean withSound) {
		int flags = withSound ? FxEventPayload.FLAG_WITH_SOUND : 0;
		broadcastAround(world, origin, new FxEventPayload(
				FxKind.BREATH_CONE.id(), "dragons_breath", level,
				origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, -1, flags));
	}

	public static void sendBreathCloud(ServerLevel world, int level, Vec3 center, double radius) {
		broadcastAround(world, center, new FxEventPayload(
				FxKind.BREATH_CLOUD.id(), "dragons_breath", level,
				center.x, center.y, center.z, radius, 0.0, 0.0, -1, 0));
	}

	public static void sendPixieBurst(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.PIXIE_BURST.id(), "pixie_dust", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendPixieTrail(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.PIXIE_TRAIL.id(), "pixie_dust", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, 0));
	}

	public static void sendPixieHover(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.PIXIE_HOVER.id(), "pixie_dust", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, 0));
	}

	public static void sendPolymorphStart(ServerLevel world, int level, Vec3 pos) {
		int flags = FxEventPayload.FLAG_WITH_SOUND | (level >= 3 ? FxEventPayload.FLAG_WITH_SHAKE : 0);
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.POLYMORPH_START.id(), "polymorph", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, flags));
	}

	public static void sendPolymorphEnd(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.POLYMORPH_END.id(), "polymorph", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendThunderboltStrike(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.THUNDERBOLT_STRIKE.id(), "thunderbolt", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1,
				FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE));
	}

	public static void sendDarkBlastBeam(ServerLevel world, int level, Vec3 start, Vec3 end) {
		sendDarkBlastBeamPulse(world, level, start, end, true, true);
	}

	public static void sendDarkBlastBeamPulse(ServerLevel world, int level, Vec3 start, Vec3 end,
			boolean withSound, boolean withShake) {
		sendDarkBlastBeamPulse(world, level, start, end, withSound, withShake, 0);
	}

	public static void sendDarkBlastBeamPulse(ServerLevel world, int level, Vec3 start, Vec3 end,
			boolean withSound, boolean withShake, int extraFlags) {
		Vec3 delta = end.subtract(start);
		int flags = (withSound ? FxEventPayload.FLAG_WITH_SOUND : 0)
				| (withShake ? FxEventPayload.FLAG_WITH_SHAKE : 0)
				| extraFlags;
		broadcastAround(world, start, new FxEventPayload(
				FxKind.DARK_BLAST_BEAM.id(), "dark_blast", level,
				start.x, start.y, start.z, delta.x, delta.y, delta.z, -1, flags));
	}

	public static void sendWispTrail(ServerLevel world, int level, Vec3 pos, Vec3 vel) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.WISP_TRAIL.id(), "wisp", level,
				pos.x, pos.y, pos.z, vel.x, vel.y, vel.z, -1, 0));
	}

	public static void sendWispImpact(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.WISP_IMPACT.id(), "wisp", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendRockErupt(ServerLevel world, int level, Vec3 baseCenter, double height) {
		broadcastAround(world, baseCenter, new FxEventPayload(
				FxKind.ROCK_ERUPT.id(), "rock", level,
				baseCenter.x, baseCenter.y, baseCenter.z, 0.0, height, 0.0, -1,
				FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE));
	}

	public static void sendRockShatter(ServerLevel world, int level, Vec3 center) {
		broadcastAround(world, center, new FxEventPayload(
				FxKind.ROCK_SHATTER.id(), "rock", level,
				center.x, center.y, center.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendDivineLightBeam(ServerLevel world, int level, Vec3 center, double radius, double skyHeight) {
		broadcastAround(world, center, new FxEventPayload(
				FxKind.DIVINE_LIGHT_BEAM.id(), "divine_light", level,
				center.x, center.y, center.z, radius, skyHeight, 0.0, -1,
				FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE));
	}

	public static void sendBlinkSmoke(ServerLevel world, int level, Vec3 from, Vec3 dest) {
		Vec3 delta = dest.subtract(from);
		broadcastAround(world, dest, new FxEventPayload(
				FxKind.BLINK_SMOKE.id(), "blink", level,
				dest.x, dest.y, dest.z, delta.x, delta.y, delta.z, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendDoomVortex(ServerLevel world, int level, Vec3 center, double radius, boolean initialCast) {
		int flags = initialCast ? (FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE) : 0;
		broadcastAround(world, center, new FxEventPayload(
				FxKind.DOOM_VORTEX.id(), "doom", level,
				center.x, center.y, center.z, radius, 0.0, 0.0, -1, flags));
	}

	public static void sendDoomEnd(ServerLevel world, int level, Vec3 center, double radius) {
		broadcastAround(world, center, new FxEventPayload(
				FxKind.DOOM_END.id(), "doom", level,
				center.x, center.y, center.z, radius, 0.0, 0.0, -1,
				FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE));
	}

	public static void sendDoomPullTrail(ServerLevel world, int level, Vec3 fromPos, Vec3 center) {
		Vec3 delta = center.subtract(fromPos);
		broadcastAround(world, fromPos, new FxEventPayload(
				FxKind.DOOM_PULL_TRAIL.id(), "doom", level,
				fromPos.x, fromPos.y, fromPos.z, delta.x, delta.y, delta.z, -1, 0));
	}

	public static void sendBubbleSphere(ServerLevel world, int level, Vec3 center, boolean withSound) {
		int flags = withSound ? FxEventPayload.FLAG_WITH_SOUND : 0;
		broadcastAround(world, center, new FxEventPayload(
				FxKind.BUBBLE_SPHERE.id(), "bubble", level,
				center.x, center.y, center.z, 0.0, 0.0, 0.0, -1, flags));
	}

	public static void sendBubbleAbsorb(ServerLevel world, int level, Vec3 center) {
		broadcastAround(world, center, new FxEventPayload(
				FxKind.BUBBLE_ABSORB.id(), "bubble", level,
				center.x, center.y, center.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendBubbleReflect(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.BUBBLE_REFLECT.id(), "bubble", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendBubblePop(ServerLevel world, int level, Vec3 center) {
		broadcastAround(world, center, new FxEventPayload(
				FxKind.BUBBLE_POP.id(), "bubble", level,
				center.x, center.y, center.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	/** Broadcasts interlocking-ring VFX for same-spell Co-op Fusion (S10). {@code delta} = casterB - casterA. */
	public static void sendFusionLock(ServerLevel world, String spellId, int effectiveLevel, Vec3 midpoint, Vec3 delta) {
		int flags = FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_HELIX
				| (effectiveLevel >= 4 ? FxEventPayload.FLAG_WITH_SHAKE : 0);
		broadcastAround(world, midpoint, new FxEventPayload(
				FxKind.FUSION_LOCK.id(), spellId, effectiveLevel,
				midpoint.x, midpoint.y, midpoint.z, delta.x, delta.y, delta.z, -1, flags));
	}

	/** Broadcasts synchronized dual-helix VFX for different-spell orbiting (S10). */
	public static void sendFusionOrbit(ServerLevel world, String spellA, String spellB, Vec3 center,
			Vec3 dir, int phaseMillis, boolean withSound) {
		int flags = FxEventPayload.FLAG_HELIX | (withSound ? FxEventPayload.FLAG_WITH_SOUND : 0);
		broadcastAround(world, center, new FxEventPayload(
				FxKind.FUSION_ORBIT.id(), spellA + "+" + spellB, 2,
				center.x, center.y, center.z, dir.x, dir.y, dir.z, phaseMillis, flags));
	}

	public static void sendPolymorphSync(ServerLevel world, int entityId, boolean active) {
		if (world == null) {
			return;
		}
		PolymorphSyncPayload payload = new PolymorphSyncPayload(entityId, active);
		try {
			for (ServerPlayer player : world.players()) {
				if (player.connection == null || !ServerPlayNetworking.canSend(player, PolymorphSyncPayload.TYPE)) {
					continue;
				}
				ServerPlayNetworking.send(player, payload);
			}
		} catch (RuntimeException ignored) {
			// Guard against mock servers/players in GameTests lacking full networking state.
		}
	}

	public static void sendPolymorphToPlayer(ServerPlayer player, int entityId, boolean active) {
		if (player == null) {
			return;
		}
		try {
			if (player.connection == null || !ServerPlayNetworking.canSend(player, PolymorphSyncPayload.TYPE)) {
				return;
			}
			ServerPlayNetworking.send(player, new PolymorphSyncPayload(entityId, active));
		} catch (RuntimeException ignored) {
			// Guard against mock players in GameTests lacking full networking state.
		}
	}

	/** Sends a single explosion shake event to every player within {@code maxRadius} blocks. */
	public static void sendExplosionShake(ServerLevel world, Vec3 pos, float power, double maxRadius) {
		if (world == null || power <= 0.0F || maxRadius <= 0.0) {
			return;
		}
		ExplosionShakePayload payload = new ExplosionShakePayload(pos.x, pos.y, pos.z, power);
		try {
			double maxSq = maxRadius * maxRadius;
			for (ServerPlayer player : world.players()) {
				if (player.connection == null || !ServerPlayNetworking.canSend(player, ExplosionShakePayload.TYPE)) {
					continue;
				}
				if (player.position().distanceToSqr(pos) <= maxSq) {
					ServerPlayNetworking.send(player, payload);
				}
			}
		} catch (RuntimeException ignored) {
			// Guard against mock servers/players in GameTests lacking full networking state.
		}
	}

	/** Broadcasts a Fire Ball projectile visual spawn/update/remove packet to nearby players. */
	public static void sendFireBallVisual(ServerLevel world, int id, int spellLevel, int rockTier, Vec3 pos, Vec3 vel, boolean alive) {
		if (world == null) {
			return;
		}
		FireBallVisualPayload payload = new FireBallVisualPayload(
				id, spellLevel, rockTier, pos.x, pos.y, pos.z, vel.x, vel.y, vel.z, alive);
		try {
			double maxSq = BROADCAST_RADIUS * BROADCAST_RADIUS;
			for (ServerPlayer player : world.players()) {
				if (player.connection == null || !ServerPlayNetworking.canSend(player, FireBallVisualPayload.TYPE)) {
					continue;
				}
				if (!alive || player.position().distanceToSqr(pos) <= maxSq) {
					ServerPlayNetworking.send(player, payload);
				}
			}
		} catch (RuntimeException ignored) {
			// Guard against mock servers/players in GameTests lacking full networking state.
		}
	}

	public static void broadcastAround(ServerLevel world, Vec3 pos, FxEventPayload payload) {
		if (world == null) {
			return;
		}
		try {
			double maxSq = BROADCAST_RADIUS * BROADCAST_RADIUS;
			for (ServerPlayer player : world.players()) {
				if (player.connection == null || !ServerPlayNetworking.canSend(player, FxEventPayload.TYPE)) {
					continue;
				}
				if (player.position().distanceToSqr(pos) <= maxSq) {
					ServerPlayNetworking.send(player, payload);
				}
			}
		} catch (RuntimeException ignored) {
			// Guard against mock servers/players in GameTests lacking full networking state.
		}
	}

	/**
	 * Broadcasts authoritative soup stack state for {@code target} to nearby players
	 * (including the target). Sent only on state changes; {@code stacks == 0} clears the
	 * client-side aura and is delivered level-wide so stale auras cannot survive.
	 */
	public static void sendSoupVisual(ServerLevel world, ServerPlayer target, int soupKind, int stacks) {
		if (world == null || target == null) {
			return;
		}
		SoupVisualPayload payload = new SoupVisualPayload(target.getId(), soupKind, Math.max(0, stacks));
		try {
			double maxSq = BROADCAST_RADIUS * BROADCAST_RADIUS;
			for (ServerPlayer player : world.players()) {
				if (player.connection == null || !ServerPlayNetworking.canSend(player, SoupVisualPayload.TYPE)) {
					continue;
				}
				if (stacks <= 0 || player.position().distanceToSqr(target.position()) <= maxSq) {
					ServerPlayNetworking.send(player, payload);
				}
			}
		} catch (RuntimeException ignored) {
			// Guard against mock servers/players in GameTests lacking full networking state.
		}
	}

	/** Sends one target's soup stack state directly to a single observer (join/dimension resync). */
	public static void sendSoupVisualTo(ServerPlayer observer, ServerPlayer target, int soupKind, int stacks) {
		if (observer == null || target == null) {
			return;
		}
		try {
			if (observer.connection != null && ServerPlayNetworking.canSend(observer, SoupVisualPayload.TYPE)) {
				ServerPlayNetworking.send(observer,
						new SoupVisualPayload(target.getId(), soupKind, Math.max(0, stacks)));
			}
		} catch (RuntimeException ignored) {
			// Guard against mock servers/players in GameTests lacking full networking state.
		}
	}
}
