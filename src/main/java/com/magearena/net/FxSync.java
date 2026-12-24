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
		int flags = FxEventPayload.FLAG_WITH_SOUND | (withShake ? FxEventPayload.FLAG_WITH_SHAKE : 0);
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
		Vec3 delta = end.subtract(start);
		broadcastAround(world, start, new FxEventPayload(
				FxKind.TONGUE_BEAM.id(), "sticky_tongue", level,
				start.x, start.y, start.z, delta.x, delta.y, delta.z, -1, FxEventPayload.FLAG_WITH_SOUND));
	}

	public static void sendTongueHit(ServerLevel world, int level, Vec3 pos) {
		broadcastAround(world, pos, new FxEventPayload(
				FxKind.TONGUE_HIT.id(), "sticky_tongue", level,
				pos.x, pos.y, pos.z, 0.0, 0.0, 0.0, -1, FxEventPayload.FLAG_WITH_SOUND));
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
	public static void sendFireBallVisual(ServerLevel world, int id, int spellLevel, Vec3 pos, Vec3 vel, boolean alive) {
		if (world == null) {
			return;
		}
		FireBallVisualPayload payload = new FireBallVisualPayload(
				id, spellLevel, pos.x, pos.y, pos.z, vel.x, vel.y, vel.z, alive);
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
}
