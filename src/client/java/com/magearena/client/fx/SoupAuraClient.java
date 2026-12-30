package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
import com.magearena.net.SoupVisualPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Client-side soup aura state (S11 feedback pass), fed exclusively by authoritative
 * server {@link SoupVisualPayload} updates (drink / expiry / join / dimension / clear) —
 * never from client-guessed counts. Renders stack-responsive ambient visuals:
 *
 * <ul>
 *   <li>LOG (0): warm heartwood-amber motes rising around the drinker.</li>
 *   <li>ROCK (1): no ambient aura (rock tiers surface on Fire Ball / Dark Blast instead).</li>
 *   <li>CRYSTAL (2): cyan sparkles; extra bursts on book casts and mana regeneration.</li>
 *   <li>MUSHROOM (3): bioluminescent spores at the feet, puff on jump landings.</li>
 *   <li>FROG (4): green motes low around the feet (tongue beam tint is handled in the FX engine).</li>
 * </ul>
 *
 * <p>Density scales with stacks (1/2/3). Output is heavily throttled (staggered per-entity
 * tick intervals, distance LOD past 32 blocks for other players), fully suppressed under
 * the accessibility {@code reduceMotion} setting, and entries are pruned when their entity
 * disappears (dimension change / disconnect / death), so no state can leak across scenes.
 */
public final class SoupAuraClient {
	private static final int KINDS = 5;
	private static final int MAX_MISSING_TICKS = 100;
	private static final double LOD_DIST_SQ = 32.0 * 32.0;

	private static final Map<Integer, int[]> STACKS = new HashMap<>();
	private static final Map<Integer, Integer> MISSING_TICKS = new HashMap<>();
	private static final Map<Integer, Double> PREV_FALL = new HashMap<>();
	private static int tickCounter;
	private static int lastSelfMana = -1;

	private SoupAuraClient() {
	}

	public static synchronized void handle(SoupVisualPayload payload) {
		if (payload == null || payload.soupKind() < 0 || payload.soupKind() >= KINDS) {
			return;
		}
		int[] arr = STACKS.computeIfAbsent(payload.entityId(), k -> new int[KINDS]);
		arr[payload.soupKind()] = Math.max(0, Math.min(3, payload.stacks()));
		if (allZero(arr)) {
			STACKS.remove(payload.entityId());
			MISSING_TICKS.remove(payload.entityId());
			PREV_FALL.remove(payload.entityId());
		}
	}

	public static synchronized void clearAll() {
		STACKS.clear();
		MISSING_TICKS.clear();
		PREV_FALL.clear();
		lastSelfMana = -1;
	}

	/** Test/diagnostic visibility into the tracked stack count for one entity/kind. */
	public static synchronized int stacksOf(int entityId, int kind) {
		int[] arr = STACKS.get(entityId);
		return arr == null || kind < 0 || kind >= KINDS ? 0 : arr[kind];
	}

	public static void tick(Minecraft mc) {
		if (mc == null || mc.level == null || mc.player == null) {
			return;
		}
		tickCounter++;
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		synchronized (SoupAuraClient.class) {
			Iterator<Map.Entry<Integer, int[]>> it = STACKS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<Integer, int[]> entry = it.next();
				int entityId = entry.getKey();
				int[] arr = entry.getValue();
				Entity entity = mc.level.getEntity(entityId);
				if (entity == null || !entity.isAlive()) {
					int missing = MISSING_TICKS.getOrDefault(entityId, 0) + 1;
					if (missing > MAX_MISSING_TICKS) {
						it.remove();
						MISSING_TICKS.remove(entityId);
						PREV_FALL.remove(entityId);
					} else {
						MISSING_TICKS.put(entityId, missing);
					}
					continue;
				}
				MISSING_TICKS.remove(entityId);
				boolean self = entity == mc.player;
				double distSq = entity.distanceToSqr(mc.player);
				boolean lodSkip = !self && distSq > LOD_DIST_SQ;

				// Mushroom Soup landing accent: burst when a fall ends on the ground.
				double fall = entity.fallDistance;
				double prevFall = PREV_FALL.getOrDefault(entityId, 0.0);
				if (!reduceMotion && !lodSkip && arr[SoupVisualPayload.KIND_MUSHROOM] > 0
						&& prevFall > 0.5F && entity.onGround() && fall < 0.1F) {
					landingBurst(mc, entity, arr[SoupVisualPayload.KIND_MUSHROOM]);
				}
				PREV_FALL.put(entityId, fall);

				if (reduceMotion || lodSkip) {
					continue;
				}
				for (int kind = 0; kind < KINDS; kind++) {
					int stacks = arr[kind];
					if (stacks <= 0 || kind == SoupVisualPayload.KIND_ROCK) {
						continue;
					}
					int interval = self ? Math.max(2, 8 - stacks * 2) : Math.max(4, 14 - stacks * 3);
					if (((tickCounter + entityId) % interval) == 0) {
						emitAmbient(mc, entity, kind, stacks);
					}
				}
			}
		}
	}

	private static boolean allZero(int[] arr) {
		for (int v : arr) {
			if (v > 0) {
				return false;
			}
		}
		return true;
	}

	private static double jitter(Minecraft mc, double spread) {
		return (mc.level.getRandom().nextDouble() * 2.0 - 1.0) * spread;
	}

	private static void emitAmbient(Minecraft mc, Entity entity, int kind, int stacks) {
		double x = entity.getX();
		double y = entity.getY();
		double z = entity.getZ();
		switch (kind) {
			case SoupVisualPayload.KIND_LOG -> {
				// Warm heartwood / amber aura slowly rising around the body.
				DustParticleOptions dust = new DustParticleOptions(0xD98E32, 0.55F + stacks * 0.12F);
				mc.level.addParticle(dust,
						x + jitter(mc, 0.45), y + 0.2 + mc.level.getRandom().nextDouble() * 1.5, z + jitter(mc, 0.45),
						0.0, 0.02, 0.0);
			}
			case SoupVisualPayload.KIND_CRYSTAL -> {
				// Cyan sparkle motes orbiting at shoulder height.
				DustParticleOptions dust = new DustParticleOptions(0x67E8F9, 0.4F + stacks * 0.1F);
				double ang = tickCounter * 0.35 + entity.getId();
				double r = 0.55 + stacks * 0.08;
				mc.level.addParticle(dust,
						x + Math.cos(ang) * r, y + 1.1 + jitter(mc, 0.35), z + Math.sin(ang) * r,
						0.0, 0.012, 0.0);
			}
			case SoupVisualPayload.KIND_MUSHROOM -> {
				// Bioluminescent spores drifting low around the feet.
				DustParticleOptions dust = new DustParticleOptions(0x5EEAD4, 0.45F + stacks * 0.1F);
				mc.level.addParticle(dust,
						x + jitter(mc, 0.5), y + 0.08 + jitter(mc, 0.12), z + jitter(mc, 0.5),
						jitter(mc, 0.01), 0.008, jitter(mc, 0.01));
			}
			case SoupVisualPayload.KIND_FROG -> {
				// Green motes hugging the ground around the drinker.
				DustParticleOptions dust = new DustParticleOptions(0x8FE34D, 0.4F + stacks * 0.1F);
				mc.level.addParticle(dust,
						x + jitter(mc, 0.5), y + 0.1 + jitter(mc, 0.15), z + jitter(mc, 0.5),
						jitter(mc, 0.012), 0.006, jitter(mc, 0.012));
			}
			default -> {
				// ROCK has no ambient aura by design.
			}
		}
	}

	private static void landingBurst(Minecraft mc, Entity entity, int stacks) {
		DustParticleOptions dust = new DustParticleOptions(0x5EEAD4, 0.5F + stacks * 0.12F);
		int count = 5 + stacks * 3;
		for (int i = 0; i < count; i++) {
			double ang = (2.0 * Math.PI * i) / count;
			double speed = 0.12 + stacks * 0.03;
			mc.level.addParticle(dust,
					entity.getX() + Math.cos(ang) * 0.3, entity.getY() + 0.1, entity.getZ() + Math.sin(ang) * 0.3,
					Math.cos(ang) * speed, 0.05, Math.sin(ang) * speed);
		}
	}

	/** Crystal Soup sparkle burst when the tracked player casts from their book. */
	public static void onBookCast(int casterEntityId) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
			return;
		}
		Entity entity = mc.level.getEntity(casterEntityId);
		if (entity == null || stacksOf(casterEntityId, SoupVisualPayload.KIND_CRYSTAL) <= 0) {
			return;
		}
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		int stacks = stacksOf(casterEntityId, SoupVisualPayload.KIND_CRYSTAL);
		DustParticleOptions dust = new DustParticleOptions(0x67E8F9, 0.5F);
		int count = reduceMotion ? 2 : 4 + stacks * 2;
		for (int i = 0; i < count; i++) {
			mc.level.addParticle(dust,
					entity.getX() + jitter(mc, 0.5), entity.getY() + 1.3 + jitter(mc, 0.3), entity.getZ() + jitter(mc, 0.5),
					jitter(mc, 0.03), 0.03, jitter(mc, 0.03));
		}
	}

	/** Crystal Soup sparkle burst on the local player's mana regeneration ticks. */
	public static void onManaSync(int mana) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || mc.player == null) {
			return;
		}
		boolean increased = lastSelfMana >= 0 && mana > lastSelfMana;
		lastSelfMana = mana;
		if (!increased) {
			return;
		}
		Player self = mc.player;
		int stacks = stacksOf(self.getId(), SoupVisualPayload.KIND_CRYSTAL);
		if (stacks <= 0) {
			return;
		}
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		DustParticleOptions dust = new DustParticleOptions(0x67E8F9, 0.45F);
		int count = reduceMotion ? 1 : 2 + stacks;
		for (int i = 0; i < count; i++) {
			mc.level.addParticle(dust,
					self.getX() + jitter(mc, 0.45), self.getY() + 1.2 + jitter(mc, 0.4), self.getZ() + jitter(mc, 0.45),
					0.0, 0.025, 0.0);
		}
	}
}
