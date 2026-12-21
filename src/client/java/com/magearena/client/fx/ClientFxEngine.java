package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
import com.magearena.fx.FxBudgetTracker;
import com.magearena.fx.FxEmitters;
import com.magearena.fx.FxKind;
import com.magearena.fx.FxSoundSpec;
import com.magearena.fx.FxTier;
import com.magearena.fx.SpellBookPalette;
import com.magearena.net.FxEventPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Client-side FX runtime (S03c / spec 04): executes emitters (ring / helix / sphere / tripleGlow),
 * enforces particle budget & distance LOD, triggers screen shake, and layers vanilla SoundEvents.
 *
 * <p>Uses MC 26.4.1 {@code DustParticleOptions(int rgb, float scale)} tuned to {@link SpellBookPalette}
 * plus vanilla particle types. Custom 16x16 particle textures are also shipped under
 * {@code assets/mage_arena/textures/particle/} and {@code assets/mage_arena/particles/*.json}
 * so resource-pack overrides work cleanly (see {@code docs/ART_SPEC.md}).
 */
public final class ClientFxEngine {
	private static final FxBudgetTracker BUDGET = new FxBudgetTracker();

	private ClientFxEngine() {
	}

	public static int activeParticleCount() {
		return BUDGET.activeCount(System.nanoTime());
	}

	public static int lastBudget() {
		return BUDGET.lastBudget();
	}

	public static double lastLod() {
		return BUDGET.lastLod();
	}

	public static void reset() {
		BUDGET.reset();
	}

	public static void handle(FxEventPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		LocalPlayer player = mc.player;
		if (level == null || player == null) {
			return;
		}
		Vec3 pos = new Vec3(payload.x(), payload.y(), payload.z());
		Vec3 dir = new Vec3(payload.dx(), payload.dy(), payload.dz());
		FxKind kind = FxKind.fromId(payload.kindId());
		boolean helix = (payload.flags() & FxEventPayload.FLAG_HELIX) != 0;
		boolean withSound = (payload.flags() & FxEventPayload.FLAG_WITH_SOUND) != 0;
		boolean withShake = (payload.flags() & FxEventPayload.FLAG_WITH_SHAKE) != 0;
		play(level, player, kind, payload.spellId(), payload.level(), pos, dir, helix, withSound, withShake);
	}

	public static void play(Level level, LocalPlayer viewer, FxKind kind, String spellId, int spellLevel,
			Vec3 pos, Vec3 dir, boolean helix, boolean withSound, boolean withShake) {
		var cfg = ConfigManager.get();
		boolean reduceMotion = cfg.accessibility.reduceMotion;
		FxTier tier = FxTier.forLevel(spellLevel, cfg.fx.particleBudgetLevel1, cfg.fx.particleBudgetLevel3);
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(spellId);
		double dist = Math.sqrt(viewer.distanceToSqr(pos.x, pos.y, pos.z));
		long now = System.nanoTime();
		double phase = (now / 1.0e9) * 3.2;

		DustParticleOptions primary = new DustParticleOptions(palette.primaryRgb(), (float) (0.75 * tier.glowScale()));
		DustParticleOptions secondary = new DustParticleOptions(palette.secondaryRgb(), (float) (0.60 * tier.glowScale()));
		DustParticleOptions coreWhite = new DustParticleOptions(0xF5E6FF, (float) (0.45 * tier.glowScale()));

		switch (kind) {
			case CAST_BOOK -> {
				// Spec 04: Magic Missile signature 3 glows at the book + expanding rings for II/III.
				int glowBudget = reserve(3 * tier.castParticleMultiplier() + 3, tier.particleBudget(), dist, now);
				if (glowBudget > 0) {
					List<double[]> glows = FxEmitters.tripleGlow(0.32 + 0.08 * (tier.level() - 1), phase);
					for (double[] g : glows) {
						level.addParticle(secondary, pos.x + g[0], pos.y + g[1], pos.z + g[2], 0, 0.015, 0);
						level.addParticle(ParticleTypes.END_ROD, pos.x + g[0], pos.y + g[1], pos.z + g[2], 0, 0.02, 0);
					}
					if (reduceMotion) {
						spawnDustCluster(level, primary, pos, 2, 0.14);
					} else {
						spawnRings(level, primary, secondary, pos, tier, dist, now, phase, false);
						if (tier.level() >= 3 || helix) {
							spawnHelixBurst(level, primary, coreWhite, pos, dir, 0.28, 1.4, 1.6, 12, tier, dist, now, phase);
						}
					}
				}
				if (withShake && tier.shakeStrengthDeg() > 0.0) {
					ScreenShakeService.trigger(viewer, spellLevel, pos.x, pos.y, pos.z);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case MISSILE_TRAIL -> {
				int req = helix ? tier.trailParticlesPerStep() + 2 : tier.trailParticlesPerStep() + 1;
				int allowed = reserve(req, tier.particleBudget(), dist, now);
				if (allowed <= 0) {
					return;
				}
				// Dark purple outer aura + bright lilac/white core.
				level.addParticle(primary, pos.x, pos.y, pos.z, 0, 0, 0);
				if (allowed >= 2) {
					level.addParticle(coreWhite, pos.x, pos.y, pos.z, 0, 0.005, 0);
				}
				if (allowed >= 3 && !reduceMotion) {
					level.addParticle(helix ? ParticleTypes.END_ROD : ParticleTypes.WITCH,
							pos.x + jitter(level, 0.06), pos.y + jitter(level, 0.06), pos.z + jitter(level, 0.06),
							0, 0, 0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.TRAVEL, spellLevel));
				}
			}
			case MISSILE_SPLIT -> {
				// Level III unified helix bolt divides: tight violet ring + brief harmonic chime + shake.
				if (!reduceMotion) {
					spawnRings(level, secondary, coreWhite, pos, tier, dist, now, phase, true);
				}
				int core = reserve(6, tier.particleBudget(), dist, now);
				for (int i = 0; i < core; i++) {
					level.addParticle(ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
							jitter(level, 0.14), jitter(level, 0.14), jitter(level, 0.14));
				}
				if (withShake) {
					ScreenShakeService.trigger(viewer, spellLevel, pos.x, pos.y, pos.z);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.SPLIT, spellLevel));
				}
			}
			case MISSILE_HIT -> {
				// Spec 04: small non-damaging sparkle/hit puff ONLY — NO blast, NO explosion!
				int count = reserve(tier.hitPuffParticles(), tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.END_ROD : (i % 2 == 0 ? secondary : primary);
					double spread = 0.08 + (tier.level() - 1) * 0.03;
					level.addParticle(p, pos.x + jitter(level, spread), pos.y + jitter(level, spread),
							pos.z + jitter(level, spread), jitter(level, 0.04), 0.01 + jitter(level, 0.02),
							jitter(level, 0.04));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case FIZZLE -> {
				int count = reserve(12, tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.ASH : ParticleTypes.SMOKE;
					level.addParticle(p, pos.x + jitter(level, 0.12), pos.y + jitter(level, 0.10),
							pos.z + jitter(level, 0.12), jitter(level, 0.015), 0.02, jitter(level, 0.015));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.FIZZLE, 1));
				}
			}
			case RING_BURST -> spawnRings(level, primary, secondary, pos, tier, dist, now, phase, true);
			case HELIX_PULSE -> spawnHelixBurst(level, primary, secondary, pos, dir, 0.35, 2.2, 2.0,
					16 + tier.level() * 6, tier, dist, now, phase);
			case SPHERE_BURST -> {
				int pts = reserve(12 * tier.castParticleMultiplier(), tier.particleBudget(), dist, now);
				for (double[] s : FxEmitters.sphere(0.55 * tier.glowScale(), pts)) {
					level.addParticle(secondary, pos.x + s[0], pos.y + s[1], pos.z + s[2], 0, 0.01, 0);
				}
			}
			case PREVIEW -> {
				// Full preview: triple glow, rings, helix pulse (level III), hit puff, spell accents, sound & shake.
				play(level, viewer, FxKind.CAST_BOOK, spellId, spellLevel, pos, dir, spellLevel >= 3, withSound, withShake);
				if (!reduceMotion) {
					spawnSpellAccent(level, spellId, pos, tier, dist, now);
				}
			}
		}
	}

	private static void spawnRings(Level level, DustParticleOptions primary, DustParticleOptions secondary,
			Vec3 pos, FxTier tier, double dist, long now, double phase, boolean horizontal) {
		for (int r = 0; r < tier.ringCount(); r++) {
			double radius = tier.ringRadius() * (0.65 + r * 0.42);
			int pts = reserve(8 + tier.level() * 4 + r * 2, tier.particleBudget(), dist, now);
			if (pts <= 0) {
				break;
			}
			double nx = horizontal ? 0.0 : (r % 2 == 0 ? 0.25 : -0.25);
			double ny = 1.0;
			double nz = horizontal ? 0.0 : (r % 2 == 0 ? 0.0 : 0.25);
			DustParticleOptions opt = (r % 2 == 0) ? primary : secondary;
			for (double[] off : FxEmitters.ring(radius, pts, nx, ny, nz, phase + r * 0.9)) {
				level.addParticle(opt, pos.x + off[0], pos.y + off[1], pos.z + off[2], 0, 0.008, 0);
			}
		}
	}

	private static void spawnHelixBurst(Level level, DustParticleOptions primary, DustParticleOptions secondary,
			Vec3 pos, Vec3 dir, double radius, double length, double turns, int count,
			FxTier tier, double dist, long now, double phase) {
		int pts = reserve(count, tier.particleBudget(), dist, now);
		if (pts <= 0) {
			return;
		}
		List<double[]> offsets = FxEmitters.helix(radius, length, turns, pts, dir.x, dir.y, dir.z, phase);
		for (int i = 0; i < offsets.size(); i++) {
			double[] off = offsets.get(i);
			level.addParticle((i % 2 == 0) ? primary : secondary,
					pos.x + off[0], pos.y + off[1], pos.z + off[2], 0, 0, 0);
		}
	}

	private static void spawnSpellAccent(Level level, String spellId, Vec3 pos, FxTier tier, double dist, long now) {
		ParticleOptions accent = switch (spellId == null ? "" : spellId) {
			case "fire_ball", "dragons_breath" -> ParticleTypes.FLAME;
			case "freeze", "bubble" -> ParticleTypes.SNOWFLAKE;
			case "dark_blast", "doom" -> ParticleTypes.SMOKE;
			case "divine_light", "wisp", "thunderbolt" -> ParticleTypes.END_ROD;
			default -> ParticleTypes.ENCHANT;
		};
		int count = reserve(4 + tier.level() * 3, tier.particleBudget(), dist, now);
		for (int i = 0; i < count; i++) {
			level.addParticle(accent, pos.x + jitter(level, 0.35), pos.y + jitter(level, 0.25),
					pos.z + jitter(level, 0.35), jitter(level, 0.03), 0.03, jitter(level, 0.03));
		}
	}

	private static void spawnDustCluster(Level level, ParticleOptions opt, Vec3 pos, int count, double spread) {
		for (int i = 0; i < count; i++) {
			level.addParticle(opt, pos.x + jitter(level, spread), pos.y + jitter(level, spread),
					pos.z + jitter(level, spread), 0, 0.01, 0);
		}
	}

	private static int reserve(int requested, int budget, double dist, long now) {
		return BUDGET.reserve(requested, budget, dist, now);
	}

	private static double jitter(Level level, double amp) {
		return (level.getRandom().nextDouble() - 0.5) * 2.0 * amp;
	}

	private static void playLayers(Level level, Vec3 pos, List<FxSoundSpec.Layer> layers) {
		for (FxSoundSpec.Layer layer : layers) {
			SoundEvent sound = resolveSound(layer.key());
			if (sound != null) {
				level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS,
						layer.volume(), layer.pitch(), false);
			}
		}
	}

	private static SoundEvent resolveSound(String key) {
		return switch (key) {
			case "amethyst_chime" -> unwrap(SoundEvents.AMETHYST_BLOCK_CHIME);
			case "amethyst_resonate" -> unwrap(SoundEvents.AMETHYST_BLOCK_RESONATE);
			case "page_turn" -> unwrap(SoundEvents.BOOK_PAGE_TURN);
			case "wind_charge_burst" -> unwrap(SoundEvents.WIND_CHARGE_BURST);
			case "xp_pickup" -> unwrap(SoundEvents.EXPERIENCE_ORB_PICKUP);
			case "fire_extinguish" -> unwrap(SoundEvents.FIRE_EXTINGUISH);
			case "candle_extinguish" -> unwrap(SoundEvents.CANDLE_EXTINGUISH);
			case "blaze_shoot" -> unwrap(SoundEvents.BLAZE_SHOOT);
			case "glass_break" -> unwrap(SoundEvents.AMETHYST_BLOCK_CHIME);
			case "lightning_thunder" -> unwrap(SoundEvents.LIGHTNING_BOLT_THUNDER);
			case "warden_heartbeat" -> unwrap(SoundEvents.WARDEN_HEARTBEAT);
			case "beacon_activate" -> unwrap(SoundEvents.BEACON_ACTIVATE);
			default -> null;
		};
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
