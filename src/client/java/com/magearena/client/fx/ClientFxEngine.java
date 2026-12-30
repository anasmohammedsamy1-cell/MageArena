package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
import com.magearena.fx.FxBudgetTracker;
import com.magearena.fx.FxEmitters;
import com.magearena.fx.FxKind;
import com.magearena.fx.FxSoundSpec;
import com.magearena.fx.FxTier;
import com.magearena.fx.SpellBookPalette;
import com.magearena.fx.SpellBookVfxSpec;
import com.magearena.net.FxEventPayload;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.breath.DragonsBreathMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Client-side FX runtime (S03c / spec 04): executes emitters (ring / helix / sphere / spiral / arc / tripleGlow),
 * enforces particle budget & distance LOD, triggers screen shake, and layers vanilla SoundEvents.
 *
 * <p>Uses MC 26.4.1 {@code DustParticleOptions(int rgb, float scale)} tuned to {@link SpellBookPalette}
 * plus verified vanilla {@code ParticleTypes} mapped through {@link SpellBookVfxSpec}.
 */
public final class ClientFxEngine {
	private static final FxBudgetTracker BUDGET = new FxBudgetTracker();
	private static int breathConeRenderCount = 0;
	private static int lastBreathConeParticleCount = 0;
	private static int doomVortexRenderCount = 0;
	private static int lastDoomParticleCount = 0;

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

	/** Lightweight client render counter for BREATH_CONE (no noisy logging). */
	public static int breathConeRenderCount() {
		return breathConeRenderCount;
	}

	/** Particle count emitted by the most recent BREATH_CONE render request. */
	public static int lastBreathConeParticleCount() {
		return lastBreathConeParticleCount;
	}

	/** Lightweight client render counter for DOOM_VORTEX (no noisy logging). */
	public static int doomVortexRenderCount() {
		return doomVortexRenderCount;
	}

	/** Particle count emitted by the most recent DOOM_VORTEX render request. */
	public static int lastDoomParticleCount() {
		return lastDoomParticleCount;
	}

	public static void reset() {
		BUDGET.reset();
		breathConeRenderCount = 0;
		lastBreathConeParticleCount = 0;
		doomVortexRenderCount = 0;
		lastDoomParticleCount = 0;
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
		int rockTier = FxEventPayload.rockTierOf(payload.flags());
		boolean frogSoup = (payload.flags() & FxEventPayload.FLAG_FROG_SOUP) != 0;
		play(level, player, kind, payload.spellId(), payload.level(), pos, dir, helix, withSound, withShake,
				payload.casterEntityId(), rockTier, frogSoup);
	}

	/** Spawns faint gentle ambient motes around the floating Spell Book (spec 04), throttled by caller. */
	public static void spawnAmbientMotes(Level level, LocalPlayer viewer, String spellId, Vec3 pos, boolean reduceMotion) {
		var cfg = ConfigManager.get();
		FxTier tier = FxTier.forLevel(1, cfg.fx.particleBudgetLevel1, cfg.fx.particleBudgetLevel3);
		double dist = Math.sqrt(viewer.distanceToSqr(pos.x, pos.y, pos.z));
		long now = System.nanoTime();
		int requested = reduceMotion ? 1 : 2;
		int allowed = reserve(requested, tier.particleBudget(), dist, now);
		if (allowed <= 0) {
			return;
		}
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(spellId);
		SpellBookVfxSpec.Entry spec = SpellBookVfxSpec.forSpell(spellId);
		DustParticleOptions dust = new DustParticleOptions(palette.secondaryRgb(), particleScale(0.22));
		level.addParticle(dust, pos.x + jitter(level, 0.24), pos.y + jitter(level, 0.16),
				pos.z + jitter(level, 0.24), 0.0, Math.max(0.004, spec.riseSpeed() * 0.25), 0.0);
		if (allowed >= 2) {
			ParticleOptions mote = (level.getRandom().nextBoolean())
					? resolveAccent(spec.primaryAccent())
					: ParticleTypes.ENCHANT;
			level.addParticle(mote, pos.x + jitter(level, 0.28), pos.y + jitter(level, 0.18),
					pos.z + jitter(level, 0.28), jitter(level, 0.015), 0.015, jitter(level, 0.015));
		}
	}

	/** Plays a spell-specific burst at the floating Spell Book for FLASH, CHARGE, or RELEASE phases. */
	public static void spawnBookPattern(Level level, LocalPlayer viewer, String spellId, int spellLevel,
			Vec3 pos, Vec3 dir, boolean releasePhase) {
		var cfg = ConfigManager.get();
		boolean reduceMotion = cfg.accessibility.reduceMotion;
		FxTier tier = FxTier.forLevel(spellLevel, cfg.fx.particleBudgetLevel1, cfg.fx.particleBudgetLevel3);
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(spellId);
		SpellBookVfxSpec.Entry spec = SpellBookVfxSpec.forSpell(spellId);
		double dist = Math.sqrt(viewer.distanceToSqr(pos.x, pos.y, pos.z));
		long now = System.nanoTime();
		double phase = (now / 1.0e9) * 3.8;

		DustParticleOptions primary = new DustParticleOptions(palette.primaryRgb(), particleScale(0.36 * tier.glowScale()));
		DustParticleOptions secondary = new DustParticleOptions(palette.secondaryRgb(), particleScale(0.30 * tier.glowScale()));
		ParticleOptions accentA = resolveAccent(spec.primaryAccent());
		ParticleOptions accentB = resolveAccent(spec.secondaryAccent());

		int baseCount = releasePhase ? spec.baseReleaseCount() : spec.baseChargeCount();
		int targetCount = reduceMotion ? Math.max(3, baseCount / 3) : baseCount + (tier.level() - 1) * 6;
		int allowed = reserve(targetCount, tier.particleBudget(), dist, now);
		if (allowed <= 0) {
			return;
		}
		double radius = spec.radius() * (0.85 + 0.18 * (tier.level() - 1));
		double rise = spec.riseSpeed() * (releasePhase ? 1.5 : 1.0);

		switch (spec.pattern()) {
			case TRIPLE_GLOW -> {
				List<double[]> glows = FxEmitters.tripleGlow(radius, phase);
				for (double[] g : glows) {
					level.addParticle(secondary, pos.x + g[0], pos.y + g[1], pos.z + g[2], 0, 0.015, 0);
					level.addParticle(accentA, pos.x + g[0], pos.y + g[1], pos.z + g[2], 0, rise, 0);
				}
				if (!reduceMotion && releasePhase) {
					for (double[] off : FxEmitters.ring(radius * 1.15, Math.min(allowed, 10), 0.2, 1.0, 0.0, phase)) {
						level.addParticle(accentB, pos.x + off[0], pos.y + off[1], pos.z + off[2], 0, 0.02, 0);
					}
				}
			}
			case RING_RISE -> {
				List<double[]> ring = FxEmitters.ring(radius, allowed, 0.0, 1.0, 0.0, phase);
				for (int i = 0; i < ring.size(); i++) {
					double[] off = ring.get(i);
					ParticleOptions p = (i % 3 == 0) ? accentA : (i % 2 == 0 ? secondary : primary);
					level.addParticle(p, pos.x + off[0], pos.y + off[1] - 0.1, pos.z + off[2],
							off[0] * 0.08, rise, off[2] * 0.08);
				}
			}
			case SPIRAL_VORTEX -> {
				List<double[]> spiral = SpellBookVfxSpec.spiralOffsets(radius * 1.25, 0.55, 2.2, allowed, phase);
				for (int i = 0; i < spiral.size(); i++) {
					double[] off = spiral.get(i);
					ParticleOptions p = (i % 3 == 0) ? accentA : (i % 2 == 0 ? primary : accentB);
					level.addParticle(p, pos.x + off[0], pos.y + off[1], pos.z + off[2],
							-off[2] * 0.12, rise, off[0] * 0.12);
				}
			}
			case CRYSTAL_SPHERE -> {
				List<double[]> pts = FxEmitters.sphere(radius, allowed);
				for (int i = 0; i < pts.size(); i++) {
					double[] s = pts.get(i);
					ParticleOptions p = (i % 3 == 0) ? accentA : (i % 2 == 0 ? secondary : accentB);
					level.addParticle(p, pos.x + s[0], pos.y + s[1], pos.z + s[2],
							s[0] * 0.05, rise + s[1] * 0.04, s[2] * 0.05);
				}
			}
			case ELECTRIC_ARC -> {
				List<double[]> arc = SpellBookVfxSpec.arcOffsets(radius * 0.9, 0.72, allowed, phase);
				for (int i = 0; i < arc.size(); i++) {
					double[] a = arc.get(i);
					ParticleOptions p = (i % 2 == 0) ? accentA : (i % 3 == 0 ? accentB : secondary);
					level.addParticle(p, pos.x + a[0], pos.y + a[1], pos.z + a[2],
							jitter(level, 0.04), rise * 0.5, jitter(level, 0.04));
				}
			}
			case VOID_IMPLOSION -> {
				List<double[]> pts = FxEmitters.sphere(radius * 1.15, allowed);
				for (int i = 0; i < pts.size(); i++) {
					double[] s = pts.get(i);
					ParticleOptions p = (i % 3 == 0) ? accentA : (i % 2 == 0 ? primary : accentB);
					// Pull inward on charge, expand out slightly on release.
					double sign = releasePhase ? 0.12 : -0.14;
					level.addParticle(p, pos.x + s[0], pos.y + s[1], pos.z + s[2],
							s[0] * sign, s[1] * sign + rise * 0.3, s[2] * sign);
				}
			}
			case HALO_ASCEND -> {
				List<double[]> halo = FxEmitters.ring(radius * 1.1, allowed, 0.0, 1.0, 0.0, phase);
				for (int i = 0; i < halo.size(); i++) {
					double[] h = halo.get(i);
					ParticleOptions p = (i % 2 == 0) ? accentA : (i % 3 == 0 ? accentB : secondary);
					level.addParticle(p, pos.x + h[0], pos.y + h[1] - 0.12, pos.z + h[2],
							0.0, rise, 0.0);
				}
			}
			case HELIX_STREAM -> {
				Vec3 fwd = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
				List<double[]> helix = FxEmitters.helix(radius * 0.65, releasePhase ? 1.1 : 0.6, 1.8, allowed,
						fwd.x, fwd.y, fwd.z, phase);
				for (int i = 0; i < helix.size(); i++) {
					double[] h = helix.get(i);
					ParticleOptions p = (i % 3 == 0) ? accentA : (i % 2 == 0 ? accentB : secondary);
					level.addParticle(p, pos.x + h[0], pos.y + h[1], pos.z + h[2],
							fwd.x * 0.04, rise * 0.5, fwd.z * 0.04);
				}
			}
			case SCATTER_BURST -> {
				for (int i = 0; i < allowed; i++) {
					ParticleOptions p = (i % 3 == 0) ? accentA : (i % 2 == 0 ? primary : accentB);
					level.addParticle(p, pos.x + jitter(level, radius), pos.y + jitter(level, radius * 0.7),
							pos.z + jitter(level, radius),
							jitter(level, 0.06), rise + jitter(level, 0.03), jitter(level, 0.06));
				}
			}
		}
	}

	public static void play(Level level, LocalPlayer viewer, FxKind kind, String spellId, int spellLevel,
			Vec3 pos, Vec3 dir, boolean helix, boolean withSound, boolean withShake) {
		play(level, viewer, kind, spellId, spellLevel, pos, dir, helix, withSound, withShake, -1, 1, false);
	}

	public static void play(Level level, LocalPlayer viewer, FxKind kind, String spellId, int spellLevel,
			Vec3 pos, Vec3 dir, boolean helix, boolean withSound, boolean withShake, int casterEntityId,
			int rockTier, boolean frogSoup) {
		var cfg = ConfigManager.get();
		boolean reduceMotion = cfg.accessibility.reduceMotion;
		FxTier tier = FxTier.forLevel(spellLevel, cfg.fx.particleBudgetLevel1, cfg.fx.particleBudgetLevel3);
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(spellId);
		double dist = Math.sqrt(viewer.distanceToSqr(pos.x, pos.y, pos.z));
		long now = System.nanoTime();
		double phase = (now / 1.0e9) * 3.2;

		DustParticleOptions primary = new DustParticleOptions(palette.primaryRgb(), particleScale(0.38 * tier.glowScale()));
		DustParticleOptions secondary = new DustParticleOptions(palette.secondaryRgb(), particleScale(0.30 * tier.glowScale()));
		DustParticleOptions coreWhite = new DustParticleOptions(0xF5E6FF, particleScale(0.24 * tier.glowScale()));

		switch (kind) {
			case CAST_BOOK -> {
				// Per-spell signature book FX + expanding rings for II/III.
				spawnBookPattern(level, viewer, spellId, spellLevel, pos, dir, true);
				if (!reduceMotion) {
					spawnRings(level, primary, secondary, pos, tier, dist, now, phase, false);
					if (tier.level() >= 3 || helix) {
						spawnHelixBurst(level, primary, coreWhite, pos, dir, 0.28, 1.4, 1.6, 12, tier, dist, now, phase);
					}
				}
				if (withShake) {
					if ("fire_ball".equals(spellId)) {
						// Unmistakable meteor-launch camera shake when firing Fire Ball (strictly 0 under reduceMotion).
						double peak = switch (tier.level()) {
							case 1 -> 0.45;
							case 2 -> 1.25;
							default -> 3.2;
						};
						double dur = switch (tier.level()) {
							case 1 -> 0.15;
							case 2 -> 0.24;
							default -> 0.42;
						};
						double rad = switch (tier.level()) {
							case 1 -> 16.0;
							case 2 -> 24.0;
							default -> 36.0;
						};
						ScreenShakeService.triggerCustom(viewer, peak, dur, pos.x, pos.y, pos.z, rad);
					} else if (tier.shakeStrengthDeg() > 0.0) {
						ScreenShakeService.trigger(viewer, spellLevel, pos.x, pos.y, pos.z);
					}
				}
				if ("fire_ball".equals(spellId) && tier.level() >= 3 && !reduceMotion) {
					// Extra volcanic eruption on Level III meteor cast.
					Vec3 fwd = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
					level.addParticle(ParticleTypes.EXPLOSION, pos.x + fwd.x * 0.6, pos.y + fwd.y * 0.6,
							pos.z + fwd.z * 0.6, 0.0, 0.0, 0.0);
					for (int i = 0; i < 8; i++) {
						level.addParticle(ParticleTypes.LAVA, pos.x + jitter(level, 0.35), pos.y + jitter(level, 0.25),
								pos.z + jitter(level, 0.35), fwd.x * 0.18 + jitter(level, 0.08),
								0.06 + jitter(level, 0.05), fwd.z * 0.18 + jitter(level, 0.08));
					}
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case MISSILE_TRAIL -> {
				if ("fire_ball".equals(spellId)) {
					double ringRadius = com.magearena.spell.fireball.FireBallMath.ringRadiusForLevel(spellLevel);
					boolean meteor = tier.level() >= 3;
					int req = reduceMotion ? 3 : (meteor ? 22 : 6 + tier.level() * 3);
					int allowed = reserve(req, tier.particleBudget(), dist, now);
					if (allowed <= 0) {
						return;
					}
					DustParticleOptions ember = new DustParticleOptions(0xFF4500,
							meteor ? 2.4F : particleScale(0.34 * tier.glowScale()));
					DustParticleOptions goldRing = new DustParticleOptions(0xFFB000,
							meteor ? 1.8F : particleScale(0.28 * tier.glowScale()));
					level.addParticle(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 0, 0.01, 0);
					if (allowed >= 2) {
						level.addParticle(meteor ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
								pos.x, pos.y + 0.05, pos.z, 0, meteor ? 0.04 : 0.02, 0);
					}
					if (meteor && allowed >= 3 && !reduceMotion) {
						level.addParticle(ParticleTypes.LAVA, pos.x, pos.y, pos.z,
								jitter(level, 0.08), 0.08, jitter(level, 0.08));
					}
					int ringPts = Math.max(0, allowed - (meteor ? 3 : 2));
					if (ringPts > 0) {
						Vec3 fwd = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
						for (double[] off : FxEmitters.ring(meteor ? ringRadius * 1.35 : ringRadius, ringPts,
								fwd.x, fwd.y, fwd.z, phase)) {
							level.addParticle(ember, pos.x + off[0], pos.y + off[1], pos.z + off[2], 0, 0, 0);
						}
						if (meteor && !reduceMotion) {
							for (double[] off : FxEmitters.ring(ringRadius * 0.85, Math.max(6, ringPts / 2),
									fwd.x, fwd.y, fwd.z, -phase * 1.4)) {
								level.addParticle(goldRing, pos.x + off[0], pos.y + off[1], pos.z + off[2], 0, 0.01, 0);
							}
						}
					}
					if (withSound) {
						playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.TRAVEL, spellLevel));
					}
					break;
				}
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
				// Level III unified helix bolt divides: tight violet ring + brief harmonic chime (no second shake).
				if (!reduceMotion) {
					spawnRings(level, secondary, coreWhite, pos, tier, dist, now, phase, true);
				}
				int core = reserve(6, tier.particleBudget(), dist, now);
				for (int i = 0; i < core; i++) {
					level.addParticle(ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
							jitter(level, 0.14), jitter(level, 0.14), jitter(level, 0.14));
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
				// Full preview: signature spell pattern, rings, helix pulse (level III), dual accents, sound & shake.
				play(level, viewer, FxKind.CAST_BOOK, spellId, spellLevel, pos, dir, spellLevel >= 3, withSound, withShake);
				if (!reduceMotion) {
					spawnSpellAccent(level, spellId, pos, tier, dist, now);
				}
			}
			case FIREBALL_IMPACT -> {
				// S04 Fire Ball impact: Level III delivers a full TNT-style meteor explosion (emitter, shockwave rings,
				// rising mushroom plume, lava droplets, and heavy explosion shake).
				boolean meteor = tier.level() >= 3;
				// Rock Soup tier recolors the impact rings violet (tier 3 fully, tier 2 partially);
				// scales, counts, and shake behavior are unchanged.
				int cWhite = rockTier >= 3 ? 0xF2D6FF : 0xFFF6C2;
				int cGold = rockTier >= 3 ? 0x9B30FF : rockTier == 2 ? 0xC77DFF : 0xFFB000;
				int cOrange = rockTier >= 3 ? 0x7C1DFF : rockTier == 2 ? 0x9B30FF : 0xFF5E00;
				int cRed = rockTier >= 3 ? 0x4C0E99 : rockTier == 2 ? 0x6D28D9 : 0xC81D00;
				DustParticleOptions whiteCore = new DustParticleOptions(cWhite,
						meteor ? 3.0F : particleScale(0.36 * tier.glowScale()));
				DustParticleOptions goldRing = new DustParticleOptions(cGold,
						meteor ? 2.8F : particleScale(0.40 * tier.glowScale()));
				DustParticleOptions orangeRing = new DustParticleOptions(cOrange,
						meteor ? 3.2F : particleScale(0.44 * tier.glowScale()));
				DustParticleOptions redCore = new DustParticleOptions(cRed,
						meteor ? 3.6F : particleScale(0.48 * tier.glowScale()));

				if (meteor) {
					level.addParticle(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.2, pos.z, 0.0, 0.0, 0.0);
					if (!reduceMotion) {
						for (double[] off : FxEmitters.ring(2.0, 8, 0.0, 1.0, 0.0, phase)) {
							level.addParticle(ParticleTypes.EXPLOSION,
									pos.x + off[0], pos.y + 0.4 + jitter(level, 0.5), pos.z + off[2], 0.0, 0.0, 0.0);
						}
					}
				} else if (tier.level() >= 2) {
					level.addParticle(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.15, pos.z, 0.0, 0.0, 0.0);
				}

				int rings = meteor ? 4 : com.magearena.spell.fireball.FireBallMath.ringCountForLevel(spellLevel);
				if (!reduceMotion) {
					double baseRadius = meteor ? 1.25 : 0.85 + (tier.level() - 1) * 0.55;
					for (int r = 0; r < rings; r++) {
						int pts = reserve(meteor ? 22 + r * 6 : 12 + tier.level() * 5 + r * 3,
								tier.particleBudget(), dist, now);
						if (pts <= 0) {
							break;
						}
						double radius = baseRadius + r * (meteor ? 1.15 : 0.7);
						DustParticleOptions opt = switch (r % 4) {
							case 0 -> whiteCore;
							case 1 -> goldRing;
							case 2 -> orangeRing;
							default -> redCore;
						};
						for (double[] off : FxEmitters.ring(radius, pts, 0.0, 1.0, 0.0, phase + r * 0.6)) {
							level.addParticle(opt, pos.x + off[0], pos.y + 0.15 + off[1], pos.z + off[2],
									off[0] * (meteor ? 0.18 : 0.08), meteor ? 0.05 : 0.02, off[2] * (meteor ? 0.18 : 0.08));
						}
					}
					if (meteor) {
						// Rising vertical shockwave ring for a dramatic TNT meteor blast silhouette.
						int domePts = reserve(20, tier.particleBudget(), dist, now);
						if (domePts > 0) {
							for (double[] off : FxEmitters.ring(2.8, domePts, 1.0, 0.0, 0.0, phase)) {
								level.addParticle(goldRing, pos.x + off[0], pos.y + 0.6 + Math.abs(off[1]), pos.z + off[2],
										off[0] * 0.12, 0.18, off[2] * 0.12);
							}
						}
					}
				}

				int burst = reserve(reduceMotion ? 10 : (meteor ? 72 : 16 + tier.level() * 12),
						tier.particleBudget(), dist, now);
				for (int i = 0; i < burst; i++) {
					ParticleOptions p;
					if (meteor) {
						p = switch (i % 6) {
							case 0 -> ParticleTypes.LARGE_SMOKE;
							case 1 -> ParticleTypes.CAMPFIRE_COSY_SMOKE;
							case 2 -> ParticleTypes.FLAME;
							case 3 -> ParticleTypes.LAVA;
							case 4 -> orangeRing;
							default -> ParticleTypes.ASH;
						};
					} else {
						p = (i % 4 == 0) ? ParticleTypes.LARGE_SMOKE
								: (i % 3 == 0 ? ParticleTypes.FLAME : (i % 2 == 0 ? ParticleTypes.SMOKE : redCore));
					}
					double spd = meteor ? 0.42 : 0.16 + tier.level() * 0.06;
					double vy = meteor ? 0.18 + level.getRandom().nextDouble() * 0.34 : 0.06 + jitter(level, spd * 0.5);
					level.addParticle(p,
							pos.x + jitter(level, meteor ? 0.95 : 0.35),
							pos.y + jitter(level, meteor ? 0.55 : 0.25),
							pos.z + jitter(level, meteor ? 0.95 : 0.35),
							jitter(level, spd), vy, jitter(level, spd));
				}
				if (withShake && tier.level() >= 2 && !reduceMotion) {
					if (meteor) {
						ScreenShakeService.triggerExplosion(viewer, 6.5F, pos.x, pos.y, pos.z,
								cfg.fx.explosionShakeMaxDistance);
					} else {
						ScreenShakeService.trigger(viewer, spellLevel, pos.x, pos.y, pos.z);
					}
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor(spellId, FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case FREEZE_IMPACT -> {
				DustParticleOptions ice = new DustParticleOptions(0x7DE3FF, particleScale(0.45 * tier.glowScale()));
				DustParticleOptions frost = new DustParticleOptions(0xE8F9FF, particleScale(0.32 * tier.glowScale()));
				int count = reserve(reduceMotion ? 6 : 16 + tier.level() * 6, tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.SNOWFLAKE : (i % 2 == 0 ? ice : frost);
					level.addParticle(p, pos.x + jitter(level, 0.55), pos.y + jitter(level, 0.65),
							pos.z + jitter(level, 0.55), jitter(level, 0.05), 0.02 + jitter(level, 0.03), jitter(level, 0.05));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("freeze", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case FREEZE_NOVA -> {
				DustParticleOptions ice = new DustParticleOptions(0x7DE3FF, particleScale(0.55 * tier.glowScale()));
				double maxR = tier.level() >= 3 ? 6.0 : 3.0;
				if (!reduceMotion) {
					int rings = tier.level() >= 3 ? 3 : 2;
					for (int r = 0; r < rings; r++) {
						double radius = maxR * ((r + 1.0) / rings);
						int pts = reserve(16 + r * 8, tier.particleBudget(), dist, now);
						if (pts <= 0) {
							break;
						}
						for (double[] off : FxEmitters.ring(radius, pts, 0.0, 1.0, 0.0, phase + r * 0.5)) {
							level.addParticle(r % 2 == 0 ? ice : ParticleTypes.SNOWFLAKE,
									pos.x + off[0], pos.y + 0.15 + off[1], pos.z + off[2],
									off[0] * 0.04, 0.03, off[2] * 0.04);
						}
					}
				}
				int burst = reserve(reduceMotion ? 8 : 24 + tier.level() * 8, tier.particleBudget(), dist, now);
				for (int i = 0; i < burst; i++) {
					level.addParticle(ParticleTypes.SNOWFLAKE,
							pos.x + jitter(level, maxR * 0.5), pos.y + jitter(level, 0.7), pos.z + jitter(level, maxR * 0.5),
							jitter(level, 0.06), 0.04, jitter(level, 0.06));
				}
				if (withShake && tier.level() >= 3 && !reduceMotion) {
					ScreenShakeService.trigger(viewer, spellLevel, pos.x, pos.y, pos.z);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("freeze", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case FREEZE_THAW -> {
				int count = reserve(reduceMotion ? 4 : 14, tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					ParticleOptions p = (i % 2 == 0) ? ParticleTypes.POOF : ParticleTypes.SNOWFLAKE;
					level.addParticle(p, pos.x + jitter(level, 0.6), pos.y + jitter(level, 0.6), pos.z + jitter(level, 0.6),
							jitter(level, 0.02), 0.06, jitter(level, 0.02));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("freeze", FxSoundSpec.Phase.TRAVEL, spellLevel));
				}
			}
			case PORTAL_SWIRL -> {
				DustParticleOptions indigo = new DustParticleOptions(0x7B2CFF, particleScale(0.42 * tier.glowScale()));
				DustParticleOptions cyan = new DustParticleOptions(0x38D6FF, particleScale(0.32 * tier.glowScale()));
				int pts = reserve(reduceMotion ? 4 : 14, tier.particleBudget(), dist, now);
				if (pts > 0) {
					for (double[] off : SpellBookVfxSpec.spiralOffsets(1.05, 0.8, 2.0, pts, phase)) {
						level.addParticle((Math.abs(off[1]) > 0.25) ? ParticleTypes.PORTAL : (off[0] >= 0 ? indigo : cyan),
								pos.x + off[0], pos.y + off[1], pos.z + off[2],
								-off[2] * 0.08, 0.02, off[0] * 0.08);
					}
				}
			}
			case PORTAL_TRAVEL -> {
				int count = reserve(reduceMotion ? 5 : 18, tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					level.addParticle((i % 2 == 0) ? ParticleTypes.PORTAL : ParticleTypes.END_ROD,
							pos.x + jitter(level, 0.45), pos.y + jitter(level, 0.85), pos.z + jitter(level, 0.45),
							jitter(level, 0.14), jitter(level, 0.10), jitter(level, 0.14));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("worm_hole", FxSoundSpec.Phase.TRAVEL, spellLevel));
				}
			}
			case PORTAL_CLOSE -> {
				DustParticleOptions frost = new DustParticleOptions(0x7DE3FF, particleScale(0.42));
				int count = reserve(reduceMotion ? 6 : 20, tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					ParticleOptions p = (i % 3 == 0) ? frost : (i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.POOF);
					level.addParticle(p, pos.x + jitter(level, 0.65), pos.y + jitter(level, 0.65), pos.z + jitter(level, 0.65),
							jitter(level, 0.10), 0.05, jitter(level, 0.10));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("worm_hole", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case TONGUE_BEAM -> {
				// dir encodes (end - start) delta for beam rendering.
				// Frog Soup tongue strikes render green instead of the spell's pink.
				int tgA = frogSoup ? 0x9BE15D : 0xFF4D8D;
				int tgB = frogSoup ? 0x43A832 : 0xC9184A;
				DustParticleOptions tgPink = new DustParticleOptions(tgA, particleScale(0.95 * tier.glowScale()));
				DustParticleOptions tgSlime = new DustParticleOptions(tgB, particleScale(0.72 * tier.glowScale()));
				double tgLen = dir.length();
				int tgSteps = Math.max(6, Math.min(44, (int) Math.ceil(tgLen * 2.4)));
				int tgReq = reduceMotion ? Math.max(4, tgSteps / 2) : tgSteps;
				int tgMin = dist < 64.0 ? (reduceMotion ? 6 : 16) : 0;
				int tgAllowed = Math.max(tgMin, reserve(tgReq, tier.particleBudget(), dist, now));
				for (int i = 0; i < tgAllowed; i++) {
					double t = tgAllowed <= 1 ? 0.0 : (double) i / (tgAllowed - 1);
					double x = pos.x + dir.x * t;
					double y = pos.y + dir.y * t;
					double z = pos.z + dir.z * t;
					level.addAlwaysVisibleParticle((i % 2 == 0) ? tgPink : tgSlime, x, y, z, 0.0, 0.01, 0.0);
				}
				if (frogSoup && !reduceMotion) {
					// Green impact accent where the Frog Soup tongue lands.
					Vec3 tgEnd = pos.add(dir);
					int tgBurst = reserve(8, tier.particleBudget(), dist, now);
					for (int i = 0; i < tgBurst; i++) {
						level.addParticle(tgPink,
								tgEnd.x + jitter(level, 0.25), tgEnd.y + jitter(level, 0.25), tgEnd.z + jitter(level, 0.25),
								jitter(level, 0.07), 0.05, jitter(level, 0.07));
					}
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("sticky_tongue", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case TONGUE_HIT -> {
				DustParticleOptions pink = new DustParticleOptions(0xFF4D8D, particleScale(0.40));
				int count = reserve(reduceMotion ? 4 : 12, tier.particleBudget(), dist, now);
				for (int i = 0; i < count; i++) {
					level.addParticle((i % 3 == 0) ? ParticleTypes.POOF : pink,
							pos.x + jitter(level, 0.35), pos.y + jitter(level, 0.35), pos.z + jitter(level, 0.35),
							jitter(level, 0.08), 0.05, jitter(level, 0.08));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("sticky_tongue", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case BREATH_CONE -> {
				// dir encodes forward cone vector scaled by reach; origin is already shifted slightly ahead/below eye level.
				SpellLevel dbLevel = SpellLevel.ofNumber(spellLevel);
				if (dbLevel == null) {
					dbLevel = SpellLevel.I;
				}
				double halfAngleDeg = DragonsBreathMath.halfAngleDegrees(dbLevel, cfg.spells.dragonsBreath);
				double len = Math.max(2.0, dir.length());
				double lod = FxBudgetTracker.lodMultiplier(dist);

				if (dbLevel == SpellLevel.III) {
					if (lod <= 0.0) {
						break;
					}
					int target = reduceMotion
							? DragonsBreathMath.EPIC_LEVEL3_REDUCED_PARTICLES
							: Math.max(12, (int) Math.round(DragonsBreathMath.EPIC_LEVEL3_MAX_PARTICLES * lod));
					// Record against budget window without letting concurrent bursts starve the roaring Level III beam to specks.
					reserve(target, tier.particleBudget(), dist, now);

					DustParticleOptions epicCoreWhite = new DustParticleOptions(0xFFE6FF, 2.2F);
					DustParticleOptions epicCoreMagenta = new DustParticleOptions(0xF056FF, 2.8F);
					DustParticleOptions helixCrimson = new DustParticleOptions(0xFF007F, 2.4F);
					DustParticleOptions helixViolet = new DustParticleOptions(0xC77DFF, 2.2F);
					DustParticleOptions wallObsidian = new DustParticleOptions(0x3C096C, 3.8F);
					DustParticleOptions wallDeep = new DustParticleOptions(0x5A189A, 3.4F);
					DustParticleOptions wallRoyal = new DustParticleOptions(0x9D4EDD, 3.0F);
					DustParticleOptions ringCrimson = new DustParticleOptions(0xFF006E, 3.0F);
					DustParticleOptions ringViolet = new DustParticleOptions(0xE066FF, 2.6F);

					List<DragonsBreathMath.EpicConeParticle> samples = DragonsBreathMath.sampleEpicLevel3Cone(
							dir.x, dir.y, dir.z, len, halfAngleDeg, target, phase * 1.35, reduceMotion);
					for (int i = 0; i < samples.size(); i++) {
						DragonsBreathMath.EpicConeParticle pt = samples.get(i);
						ParticleOptions p = switch (pt.layer()) {
							case CORE -> (i % 2 == 0) ? epicCoreWhite : epicCoreMagenta;
							case INNER_HELIX -> switch (i % 3) {
								case 0 -> helixCrimson;
								case 1 -> ParticleTypes.END_ROD;
								default -> helixViolet;
							};
							case OUTER_WALL -> switch (i % 3) {
								case 0 -> wallObsidian;
								case 1 -> wallDeep;
								default -> wallRoyal;
							};
							case SHOCK_RING -> (i % 2 == 0) ? ringCrimson : ringViolet;
							case EMBER -> switch (i % 4) {
								case 0 -> ParticleTypes.SOUL_FIRE_FLAME;
								case 1 -> ParticleTypes.FLAME;
								case 2 -> ParticleTypes.ELECTRIC_SPARK;
								default -> ParticleTypes.PORTAL;
							};
							case SMOKE -> switch (i % 3) {
								case 0 -> ParticleTypes.LARGE_SMOKE;
								case 1 -> ParticleTypes.ASH;
								default -> ParticleTypes.WITCH;
							};
						};
						level.addAlwaysVisibleParticle(p,
								pos.x + pt.ox(), pos.y + pt.oy(), pos.z + pt.oz(),
								pt.vx(), pt.vy(), pt.vz());
					}

					int extraCount = 0;
					if (!reduceMotion) {
						if (withSound) {
							// Opening muzzle eruption: violent flash + radial mouth shockwave ring + heavy jolt.
							level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION,
									pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
							extraCount++;
							List<double[]> mouthRing = FxEmitters.ring(1.15, 16, dir.x, dir.y, dir.z, phase);
							for (int i = 0; i < mouthRing.size(); i++) {
								double[] off = mouthRing.get(i);
								ParticleOptions rp = (i % 2 == 0) ? ringCrimson : wallRoyal;
								level.addAlwaysVisibleParticle(rp,
										pos.x + off[0], pos.y + off[1], pos.z + off[2],
										off[0] * 0.22, off[1] * 0.22, off[2] * 0.22);
								if (i % 3 == 0) {
									level.addAlwaysVisibleParticle(
											(i % 6 == 0) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.LARGE_SMOKE,
											pos.x + off[0] * 0.65, pos.y + off[1] * 0.65, pos.z + off[2] * 0.65,
											off[0] * 0.14, off[1] * 0.14 + 0.03, off[2] * 0.14);
									extraCount++;
								}
								extraCount++;
							}
							ScreenShakeService.triggerCustom(viewer, 1.8, 0.35, pos.x, pos.y, pos.z, 22.0);
						} else {
							// Continuous low rumble throughout the roaring Level III stream.
							ScreenShakeService.triggerCustom(viewer, 0.28, 0.12, pos.x, pos.y, pos.z, 14.0);
						}
					}

					breathConeRenderCount++;
					lastBreathConeParticleCount = samples.size() + extraCount;
					if (withSound) {
						playLayers(level, pos, FxSoundSpec.layersFor("dragons_breath", FxSoundSpec.Phase.CAST, spellLevel));
					}
					break;
				}

				// Scale dust visibly (default fx.particleSize=0.5 yielded 0.18..0.24 specks before, nearly invisible).
				DustParticleOptions outerPurple = new DustParticleOptions(0x9D4EDD, particleScale(2.40 * tier.glowScale()));
				DustParticleOptions coreMagenta = new DustParticleOptions(0xE066FF, particleScale(1.90 * tier.glowScale()));
				DustParticleOptions hotLilac = new DustParticleOptions(0xF5B8FF, particleScale(1.45 * tier.glowScale()));

				int req = reduceMotion
						? (tier.level() == 1 ? 10 : (tier.level() == 2 ? 14 : 18))
						: (tier.level() == 1 ? 22 : (tier.level() == 2 ? 32 : 42));
				int allowed = reserve(req, tier.particleBudget(), dist, now);
				// Never starve the continuous breath cone to zero inside visible range when another burst filled the 1s window.
				if (lod > 0.0) {
					int minVisible = reduceMotion ? 6 : Math.max(8, (int) Math.round((8 + tier.level() * 3) * lod));
					if (allowed < minVisible) {
						allowed = minVisible;
					}
				}
				List<DragonsBreathMath.ConeParticle> samples = DragonsBreathMath.sampleCone(
						dir.x, dir.y, dir.z, len, halfAngleDeg, allowed, phase, reduceMotion);
				for (int i = 0; i < samples.size(); i++) {
					DragonsBreathMath.ConeParticle pt = samples.get(i);
					ParticleOptions p;
					if (pt.accent()) {
						p = (i % 8 == 0) ? ParticleTypes.PORTAL : ParticleTypes.WITCH;
					} else if (!pt.outer()) {
						p = (i % 2 == 0) ? hotLilac : coreMagenta;
					} else {
						p = outerPurple;
					}
					level.addAlwaysVisibleParticle(p,
							pos.x + pt.ox(), pos.y + pt.oy(), pos.z + pt.oz(),
							pt.vx(), pt.vy(), pt.vz());
				}
				breathConeRenderCount++;
				lastBreathConeParticleCount = samples.size();
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("dragons_breath", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case BREATH_CLOUD -> {
				// dir.x encodes cloud radius.
				double r = Math.max(1.0, dir.x > 0.1 ? dir.x : 2.5);
				if (tier.level() >= 3) {
					double lod = FxBudgetTracker.lodMultiplier(dist);
					if (lod <= 0.0) {
						break;
					}
					int total = reduceMotion ? 16 : Math.max(18, (int) Math.round(56 * lod));
					reserve(total, tier.particleBudget(), dist, now);

					DustParticleOptions edgeCrimson = new DustParticleOptions(0xFF006E, 3.0F);
					DustParticleOptions edgeViolet = new DustParticleOptions(0x9D4EDD, 2.8F);
					DustParticleOptions voidDark = new DustParticleOptions(0x240046, 3.8F);
					DustParticleOptions voidBright = new DustParticleOptions(0x7B2CBF, 3.4F);

					// Crisp crimson-violet boundary ring clearly marking the lethal Level III damage zone.
					int ringPts = reduceMotion ? 10 : Math.max(12, total / 3);
					List<double[]> edge = FxEmitters.ring(r, ringPts, 0.0, 1.0, 0.0, phase);
					for (int i = 0; i < edge.size(); i++) {
						double[] off = edge.get(i);
						ParticleOptions ep = (i % 2 == 0) ? edgeCrimson : edgeViolet;
						level.addAlwaysVisibleParticle(ep,
								pos.x + off[0], pos.y + 0.12 + off[1], pos.z + off[2],
								0.0, 0.035, 0.0);
					}

					// Boiling dark-void interior with soul flames, smoke, ash, and crackling arcane sparks.
					int interior = Math.max(6, total - ringPts);
					for (int i = 0; i < interior; i++) {
						double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
						double distR = Math.sqrt(level.getRandom().nextDouble()) * r * 0.94;
						double px = pos.x + Math.cos(angle) * distR;
						double py = pos.y + 0.08 + level.getRandom().nextDouble() * 0.85;
						double pz = pos.z + Math.sin(angle) * distR;
						ParticleOptions p;
						double vy = 0.04;
						if (reduceMotion) {
							p = (i % 2 == 0) ? voidDark : voidBright;
						} else if (i % 9 == 0) {
							p = ParticleTypes.ELECTRIC_SPARK;
							vy = 0.10;
						} else if (i % 7 == 0) {
							p = ParticleTypes.SOUL_FIRE_FLAME;
							vy = 0.08;
						} else if (i % 6 == 0) {
							p = ParticleTypes.LARGE_SMOKE;
							vy = 0.06;
						} else if (i % 5 == 0) {
							p = ParticleTypes.ASH;
							vy = 0.05;
						} else if (i % 4 == 0) {
							p = ParticleTypes.PORTAL;
							vy = 0.04;
						} else if (i % 3 == 0) {
							p = ParticleTypes.WITCH;
							vy = 0.05;
						} else {
							p = (i % 2 == 0) ? voidDark : voidBright;
						}
						level.addAlwaysVisibleParticle(p, px, py, pz,
								jitter(level, 0.03), vy, jitter(level, 0.03));
					}
					break;
				}
				DustParticleOptions cloudDust = new DustParticleOptions(tier.level() >= 3 ? 0xD94DFF : 0x9933FF,
						particleScale(0.50 * tier.glowScale()));
				int req = reduceMotion ? 5 : 14 + tier.level() * 4;
				int allowed = reserve(req, tier.particleBudget(), dist, now);
				for (int i = 0; i < allowed; i++) {
					double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
					double distR = Math.sqrt(level.getRandom().nextDouble()) * r;
					double px = pos.x + Math.cos(angle) * distR;
					double py = pos.y + (level.getRandom().nextDouble() - 0.5) * 0.6;
					double pz = pos.z + Math.sin(angle) * distR;
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.PORTAL
							: (tier.level() >= 3 && i % 5 == 0 ? ParticleTypes.WITCH : cloudDust);
					level.addParticle(p, px, py, pz, 0.0, 0.025, 0.0);
				}
			}
			case PIXIE_BURST -> {
				DustParticleOptions gold = new DustParticleOptions(0xFFE066, particleScale(0.38 * tier.glowScale()));
				DustParticleOptions pink = new DustParticleOptions(0xFFA8E2, particleScale(0.34 * tier.glowScale()));
				int allowed = reserve(reduceMotion ? 6 : 20 + tier.level() * 6, tier.particleBudget(), dist, now);
				for (int i = 0; i < allowed; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.END_ROD : (i % 2 == 0 ? gold : pink);
					level.addParticle(p, pos.x + jitter(level, 0.9), pos.y + jitter(level, 0.9), pos.z + jitter(level, 0.9),
							jitter(level, 0.06), 0.05 + jitter(level, 0.03), jitter(level, 0.06));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("pixie_dust", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case PIXIE_TRAIL -> {
				DustParticleOptions gold = new DustParticleOptions(0xFFF0A6, particleScale(0.34));
				int allowed = reserve(reduceMotion ? 3 : 8, tier.particleBudget(), dist, now);
				for (int i = 0; i < allowed; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.HAPPY_VILLAGER : (i % 2 == 0 ? gold : ParticleTypes.END_ROD);
					level.addParticle(p, pos.x + jitter(level, 0.55), pos.y + jitter(level, 0.3), pos.z + jitter(level, 0.55),
							0.0, 0.03, 0.0);
				}
			}
			case PIXIE_HOVER -> {
				DustParticleOptions shimmer = new DustParticleOptions(0xFFCCF2, particleScale(0.30));
				int allowed = reserve(reduceMotion ? 2 : 7, tier.particleBudget(), dist, now);
				if (!reduceMotion && allowed >= 4) {
					for (double[] off : FxEmitters.ring(0.75, allowed, 0.0, 1.0, 0.0, phase)) {
						level.addParticle(shimmer, pos.x + off[0], pos.y + off[1], pos.z + off[2], 0.0, -0.02, 0.0);
					}
				} else {
					for (int i = 0; i < allowed; i++) {
						level.addParticle(ParticleTypes.END_ROD, pos.x + jitter(level, 0.4), pos.y, pos.z + jitter(level, 0.4),
								0.0, -0.02, 0.0);
					}
				}
			}
			case POLYMORPH_START -> {
				DustParticleOptions wool = new DustParticleOptions(0xFFFFFF, particleScale(0.46 * tier.glowScale()));
				DustParticleOptions arcane = new DustParticleOptions(0xD88CFF, particleScale(0.38 * tier.glowScale()));
				int allowed = reserve(reduceMotion ? 6 : 18 + tier.level() * 4, tier.particleBudget(), dist, now);
				for (int i = 0; i < allowed; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.POOF : (i % 2 == 0 ? wool : arcane);
					level.addParticle(p, pos.x + jitter(level, 0.7), pos.y + jitter(level, 0.7), pos.z + jitter(level, 0.7),
							jitter(level, 0.08), 0.06, jitter(level, 0.08));
				}
				if (withShake && tier.level() >= 3 && !reduceMotion) {
					ScreenShakeService.trigger(viewer, spellLevel, pos.x, pos.y, pos.z);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("polymorph", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case POLYMORPH_END -> {
				int allowed = reserve(reduceMotion ? 4 : 12, tier.particleBudget(), dist, now);
				for (int i = 0; i < allowed; i++) {
					ParticleOptions p = (i % 2 == 0) ? ParticleTypes.POOF : ParticleTypes.ENCHANT;
					level.addParticle(p, pos.x + jitter(level, 0.55), pos.y + jitter(level, 0.55), pos.z + jitter(level, 0.55),
							jitter(level, 0.05), 0.05, jitter(level, 0.05));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("polymorph", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case THUNDERBOLT_STRIKE -> {
				boolean tbEpic = tier.level() >= 3;
				DustParticleOptions tbCyan = new DustParticleOptions(0x6CEBFF,
						particleScale((tbEpic ? 2.8 : 1.8) * tier.glowScale()));
				DustParticleOptions tbWhite = new DustParticleOptions(0xFFFFFF,
						particleScale((tbEpic ? 2.4 : 1.5) * tier.glowScale()));
				DustParticleOptions tbFire = new DustParticleOptions(0xFF7B1A, particleScale(2.6 * tier.glowScale()));
				int tbReq = reduceMotion ? (tbEpic ? 22 : 14) : (tbEpic ? 96 : 36 + tier.level() * 14);
				int tbMin = dist < 64.0 ? (reduceMotion ? 14 : (tbEpic ? 56 : 28)) : 0;
				int tbAllowed = Math.max(tbMin, reserve(tbReq, tier.particleBudget(), dist, now));
				int tbColPts = Math.max(10, tbAllowed / 2);
				double tbColH = reduceMotion ? 10.0 : (tbEpic ? 28.0 : 16.0 + tier.level() * 3.0);
				for (int i = 0; i < tbColPts; i++) {
					double t = (double) i / Math.max(1, tbColPts - 1);
					double jx = jitter(level, reduceMotion ? 0.18 : (tbEpic ? 0.72 : 0.48) * (1.0 - t * 0.35));
					double jz = jitter(level, reduceMotion ? 0.18 : (tbEpic ? 0.72 : 0.48) * (1.0 - t * 0.35));
					ParticleOptions p = (i % 4 == 0) ? ParticleTypes.ELECTRIC_SPARK
							: (i % 3 == 0 ? ParticleTypes.END_ROD : (i % 2 == 0 ? tbWhite : tbCyan));
					level.addAlwaysVisibleParticle(p, pos.x + jx, pos.y + t * tbColH, pos.z + jz, 0.0, 0.05, 0.0);
					if (tbEpic && !reduceMotion && i % 5 == 0) {
						double ang = level.getRandom().nextDouble() * Math.PI * 2.0;
						double br = 0.9 + level.getRandom().nextDouble() * 1.8;
						level.addAlwaysVisibleParticle(tbCyan,
								pos.x + Math.cos(ang) * br, pos.y + t * tbColH * 0.85, pos.z + Math.sin(ang) * br,
								Math.cos(ang) * 0.08, -0.05, Math.sin(ang) * 0.08);
					}
				}
				int tbRingPts = Math.max(8, tbAllowed - tbColPts);
				for (double[] off : FxEmitters.ring(1.8 + tier.level() * 0.7, tbRingPts, 0.0, 1.0, 0.0, phase)) {
					level.addAlwaysVisibleParticle(tbCyan, pos.x + off[0], pos.y + 0.22 + off[1], pos.z + off[2],
							off[0] * 0.09, 0.06, off[2] * 0.09);
				}
				if (tbEpic) {
					level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.9, pos.z, 0.0, 0.0, 0.0);
					if (!reduceMotion) {
						level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION, pos.x + 1.1, pos.y + 0.6, pos.z - 0.8, 0.0, 0.0, 0.0);
						level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION, pos.x - 1.1, pos.y + 0.6, pos.z + 0.8, 0.0, 0.0, 0.0);
						for (double[] off : FxEmitters.ring(3.6, 20, 0.0, 1.0, 0.0, phase + 0.5)) {
							level.addAlwaysVisibleParticle(tbFire, pos.x + off[0], pos.y + 0.25, pos.z + off[2],
									off[0] * 0.10, 0.08, off[2] * 0.10);
						}
						for (int i = 0; i < 24; i++) {
							ParticleOptions ep = switch (i % 4) {
								case 0 -> ParticleTypes.FLAME;
								case 1 -> ParticleTypes.LAVA;
								case 2 -> ParticleTypes.LARGE_SMOKE;
								default -> ParticleTypes.CAMPFIRE_COSY_SMOKE;
							};
							level.addAlwaysVisibleParticle(ep,
									pos.x + jitter(level, 2.2), pos.y + 0.3 + level.getRandom().nextDouble() * 1.4,
									pos.z + jitter(level, 2.2),
									jitter(level, 0.16), 0.12 + level.getRandom().nextDouble() * 0.22, jitter(level, 0.16));
						}
					}
				}
				if (withShake && !reduceMotion) {
					double tbShake = switch (tier.level()) {
						case 1 -> 1.1;
						case 2 -> 1.8;
						default -> 3.4;
					};
					double tbDur = switch (tier.level()) {
						case 1 -> 0.38;
						case 2 -> 0.48;
						default -> 0.72;
					};
					ScreenShakeService.triggerCustom(viewer, tbShake, tbDur, pos.x, pos.y, pos.z, 42.0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("thunderbolt", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case DARK_BLAST_BEAM -> {
				double dbLen = dir.length();
				double dbDrawLen = Math.max(dbLen, 0.25);
				Vec3 dbDir = dbLen > 1e-4 ? dir.scale(1.0 / dbLen) : viewer.getLookAngle().normalize();
				if (dbDir.lengthSqr() < 1e-4) {
					dbDir = new Vec3(0.0, 0.0, 1.0);
				}
				double dbHalfW = switch (tier.level()) {
					case 1 -> 0.45;
					case 2 -> 0.95;
					default -> 1.55;
				};
				// Rock Soup violet enhancement: wider sheath at tiers 2/3 (still visible).
				if (rockTier >= 3) {
					dbHalfW *= 1.18;
				} else if (rockTier == 2) {
					dbHalfW *= 1.08;
				}
				// Build orthonormal basis around beam axis for crisp rings & sheath layers.
				Vec3 dbRef = Math.abs(dbDir.y) < 0.9 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
				Vec3 dbU = dbDir.cross(dbRef).normalize();
				Vec3 dbV = dbDir.cross(dbU).normalize();

				int dbCoreRgb = rockTier >= 3 ? 0xF8E6FF : 0xF2D6FF;
				int dbMidRgb = rockTier >= 3 ? 0xB44DFF : rockTier == 2 ? 0xA63DFF : 0x9B30FF;
				int dbEdgeRgb = rockTier >= 3 ? 0x2A0650 : rockTier == 2 ? 0x1E0538 : 0x160428;
				DustParticleOptions dbCore = new DustParticleOptions(dbCoreRgb,
						particleScale((1.8 + tier.level() * 0.45) * tier.glowScale()));
				DustParticleOptions dbMid = new DustParticleOptions(dbMidRgb,
						particleScale((2.4 + tier.level() * 0.55) * tier.glowScale()));
				DustParticleOptions dbEdge = new DustParticleOptions(dbEdgeRgb,
						particleScale((2.8 + tier.level() * 0.65) * tier.glowScale()));

				boolean dbFullPulse = withSound;
				int dbReq = reduceMotion ? (dbFullPulse ? 28 : 16)
						: (dbFullPulse ? 84 + tier.level() * 28 : 42 + tier.level() * 14);
				int dbMin = dist < 64.0 ? (reduceMotion ? 20 : (dbFullPulse ? 54 + tier.level() * 18 : 28)) : 0;
				int dbAllowed = Math.max(dbMin, reserve(dbReq, tier.particleBudget(), dist, now));
				int dbSteps = Math.max(12, dbAllowed);

				for (int i = 0; i < dbSteps; i++) {
					double t = (double) i / Math.max(1, dbSteps - 1);
					double bx = pos.x + dbDir.x * dbDrawLen * t;
					double by = pos.y + dbDir.y * dbDrawLen * t;
					double bz = pos.z + dbDir.z * dbDrawLen * t;
					// Bright white-violet core right along the beam spine.
					level.addAlwaysVisibleParticle(dbCore, bx, by, bz,
							dbDir.x * 0.04, 0.01, dbDir.z * 0.04);
					// Outer swirling dark-void & violet sheath widening cleanly at II / III.
					double ang = t * 14.0 + phase + i * 0.9;
					double rad = dbHalfW * (reduceMotion ? 0.55 : (0.55 + 0.45 * (i % 2)));
					double sx = (dbU.x * Math.cos(ang) + dbV.x * Math.sin(ang)) * rad;
					double sy = (dbU.y * Math.cos(ang) + dbV.y * Math.sin(ang)) * rad;
					double sz = (dbU.z * Math.cos(ang) + dbV.z * Math.sin(ang)) * rad;
					ParticleOptions sp = (i % 6 == 0) ? ParticleTypes.SOUL_FIRE_FLAME
							: (i % 5 == 0 ? ParticleTypes.PORTAL : (i % 2 == 0 ? dbMid : dbEdge));
					level.addAlwaysVisibleParticle(sp, bx + sx, by + sy, bz + sz,
							dbDir.x * 0.06, 0.02, dbDir.z * 0.06);
					if (dbFullPulse && !reduceMotion && i % 4 == 0) {
						level.addAlwaysVisibleParticle(dbEdge, bx - sx, by - sy, bz - sz,
								dbDir.x * 0.03, 0.01, dbDir.z * 0.03);
					}
				}

				if (dbFullPulse) {
					// Muzzle blast at the book so the beam reads instantly even during caster recoil.
					level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
					for (int i = 0; i < (reduceMotion ? 4 : 10); i++) {
						double ang = (2.0 * Math.PI * i) / (reduceMotion ? 4.0 : 10.0) + phase;
						double mx = (dbU.x * Math.cos(ang) + dbV.x * Math.sin(ang)) * (dbHalfW * 1.15);
						double my = (dbU.y * Math.cos(ang) + dbV.y * Math.sin(ang)) * (dbHalfW * 1.15);
						double mz = (dbU.z * Math.cos(ang) + dbV.z * Math.sin(ang)) * (dbHalfW * 1.15);
						level.addAlwaysVisibleParticle(i % 2 == 0 ? dbMid : ParticleTypes.LARGE_SMOKE,
								pos.x + mx, pos.y + my, pos.z + mz,
								mx * 0.14, my * 0.14, mz * 0.14);
					}
					// Impact burst at the beam tip (works even when stopped immediately at a wall).
					Vec3 dbEnd = pos.add(dbDir.scale(dbLen));
					level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION, dbEnd.x, dbEnd.y, dbEnd.z, 0.0, 0.0, 0.0);
					int dbImpCount = reduceMotion ? 6 : 16 + tier.level() * 6;
					if (rockTier >= 3) {
						dbImpCount = (int) Math.ceil(dbImpCount * 1.5);
					} else if (rockTier == 2) {
						dbImpCount = (int) Math.ceil(dbImpCount * 1.25);
					}
					for (int i = 0; i < dbImpCount; i++) {
						ParticleOptions ip = switch (i % 4) {
							case 0 -> ParticleTypes.SOUL_FIRE_FLAME;
							case 1 -> ParticleTypes.PORTAL;
							case 2 -> ParticleTypes.ASH;
							default -> dbMid;
						};
						level.addAlwaysVisibleParticle(ip,
								dbEnd.x + jitter(level, dbHalfW * 0.9),
								dbEnd.y + jitter(level, dbHalfW * 0.9),
								dbEnd.z + jitter(level, dbHalfW * 0.9),
								jitter(level, 0.14), 0.06 + jitter(level, 0.08), jitter(level, 0.14));
					}
				}
				if (withShake && !reduceMotion) {
					double dbShake = switch (tier.level()) {
						case 1 -> 1.3;
						case 2 -> 1.9;
						default -> 2.6;
					};
					double dbDur = switch (tier.level()) {
						case 1 -> 0.36;
						case 2 -> 0.44;
						default -> 0.54;
					};
					ScreenShakeService.triggerCustom(viewer, dbShake, dbDur, pos.x, pos.y, pos.z, 30.0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("dark_blast", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case WISP_TRAIL -> {
				DustParticleOptions wispGold = new DustParticleOptions(0xFFE78A, particleScale(0.85 * tier.glowScale()));
				DustParticleOptions wispCore = new DustParticleOptions(0xFFFBE0, particleScale(0.65 * tier.glowScale()));
				int wispReq = reduceMotion ? 2 : 5 + tier.level();
				int wispAllowed = reserve(wispReq, tier.particleBudget(), dist, now);
				for (int i = 0; i < wispAllowed; i++) {
					ParticleOptions p = (i == 0) ? ParticleTypes.END_ROD : (i % 2 == 0 ? wispGold : wispCore);
					level.addAlwaysVisibleParticle(p,
							pos.x + jitter(level, 0.16), pos.y + jitter(level, 0.16), pos.z + jitter(level, 0.16),
							dir.x * 0.1, 0.015, dir.z * 0.1);
				}
			}
			case WISP_IMPACT -> {
				DustParticleOptions wispBurst = new DustParticleOptions(0xFFF3B0, particleScale(0.95 * tier.glowScale()));
				int wispImpReq = reduceMotion ? 6 : 16 + tier.level() * 4;
				int wispImpAllowed = reserve(wispImpReq, tier.particleBudget(), dist, now);
				for (double[] off : FxEmitters.sphere(0.85, wispImpAllowed)) {
					level.addAlwaysVisibleParticle((Math.abs(off[1]) > 0.45) ? ParticleTypes.END_ROD : wispBurst,
							pos.x + off[0], pos.y + off[1], pos.z + off[2],
							off[0] * 0.05, 0.04, off[2] * 0.05);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("wisp", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case ROCK_ERUPT -> {
				double rkHeight = dir.y > 0.5 ? dir.y : 6.0;
				DustParticleOptions rkStone = new DustParticleOptions(0x7B7770, particleScale(0.55 * tier.glowScale()));
				DustParticleOptions rkDust = new DustParticleOptions(0xA89F91, particleScale(0.45 * tier.glowScale()));
				int req = reduceMotion ? 10 : 28 + tier.level() * 6;
				int allowed = reserve(req, tier.particleBudget(), dist, now);
				int ringPts = Math.max(6, allowed / 2);
				for (double[] off : FxEmitters.ring(1.9, ringPts, 0.0, 1.0, 0.0, phase)) {
					level.addParticle(rkStone, pos.x + off[0], pos.y + 0.15, pos.z + off[2],
							off[0] * 0.08, 0.08, off[2] * 0.08);
				}
				int plumePts = Math.max(4, allowed - ringPts);
				for (int i = 0; i < plumePts; i++) {
					double py = pos.y + (level.getRandom().nextDouble() * rkHeight);
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.POOF : (i % 2 == 0 ? rkDust : rkStone);
					level.addParticle(p, pos.x + jitter(level, 1.6), py, pos.z + jitter(level, 1.6),
							jitter(level, 0.06), 0.10, jitter(level, 0.06));
				}
				if (withShake && !reduceMotion) {
					ScreenShakeService.triggerCustom(viewer, 0.55 + tier.level() * 0.18, 0.30, pos.x, pos.y, pos.z, 22.0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("rock", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case ROCK_SHATTER -> {
				DustParticleOptions rkChip = new DustParticleOptions(0x6D6963, particleScale(0.50 * tier.glowScale()));
				int req = reduceMotion ? 6 : 20 + tier.level() * 5;
				int allowed = reserve(req, tier.particleBudget(), dist, now);
				for (int i = 0; i < allowed; i++) {
					ParticleOptions p = (i % 3 == 0) ? ParticleTypes.POOF : (i % 2 == 0 ? ParticleTypes.ASH : rkChip);
					level.addParticle(p, pos.x + jitter(level, 1.5), pos.y + jitter(level, 2.2), pos.z + jitter(level, 1.5),
							jitter(level, 0.10), 0.03 + jitter(level, 0.05), jitter(level, 0.10));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("rock", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case DIVINE_LIGHT_BEAM -> {
				double dlRadius = Math.max(2.0, dir.x > 0.5 ? dir.x : 4.0);
				double dlHeight = Math.max(10.0, dir.y > 1.0 ? dir.y : 24.0);
				DustParticleOptions dlGold = new DustParticleOptions(0xFFE066, particleScale((1.5 + tier.level() * 0.25) * tier.glowScale()));
				DustParticleOptions dlWhite = new DustParticleOptions(0xFFFBE6, particleScale((1.8 + tier.level() * 0.3) * tier.glowScale()));
				int dlReq = reduceMotion ? 26 : 80 + tier.level() * 24;
				int dlMin = dist < 64.0 ? (reduceMotion ? 18 : 48 + tier.level() * 14) : 0;
				int dlAllowed = Math.max(dlMin, reserve(dlReq, tier.particleBudget(), dist, now));
				// Vertical sky pillar core.
				int dlColCount = Math.max(10, dlAllowed / 2);
				for (int i = 0; i < dlColCount; i++) {
					double t = (double) i / Math.max(1, dlColCount - 1);
					double y = pos.y + t * dlHeight;
					double r = (reduceMotion ? 0.35 : 0.75) * (i % 3 == 0 ? 0.4 : 1.0);
					double ang = phase + i * 0.85;
					ParticleOptions p = (i % 4 == 0) ? ParticleTypes.END_ROD : (i % 2 == 0 ? dlWhite : dlGold);
					level.addAlwaysVisibleParticle(p,
							pos.x + Math.cos(ang) * r, y, pos.z + Math.sin(ang) * r,
							0.0, -0.05, 0.0);
				}
				// Ground sanctuary ring + rising healing motes/feathers.
				int dlRingCount = Math.max(8, dlAllowed / 3);
				for (double[] off : FxEmitters.ring(dlRadius, dlRingCount, 0.0, 1.0, 0.0, phase)) {
					level.addAlwaysVisibleParticle(dlGold, pos.x + off[0], pos.y + 0.18, pos.z + off[2],
							0.0, 0.06, 0.0);
				}
				int dlMoteCount = Math.max(4, dlAllowed - dlColCount - dlRingCount);
				for (int i = 0; i < dlMoteCount; i++) {
					double ang = level.getRandom().nextDouble() * Math.PI * 2.0;
					double rr = Math.sqrt(level.getRandom().nextDouble()) * dlRadius;
					ParticleOptions mp = (i % 3 == 0) ? ParticleTypes.HAPPY_VILLAGER
							: (i % 2 == 0 ? ParticleTypes.END_ROD : dlWhite);
					level.addAlwaysVisibleParticle(mp,
							pos.x + Math.cos(ang) * rr, pos.y + 0.3 + level.getRandom().nextDouble() * 3.0,
							pos.z + Math.sin(ang) * rr,
							jitter(level, 0.02), 0.05 + jitter(level, 0.02), jitter(level, 0.02));
				}
				if (withShake && !reduceMotion) {
					ScreenShakeService.triggerCustom(viewer, 0.45 + tier.level() * 0.12, 0.25, pos.x, pos.y, pos.z, 24.0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("divine_light", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case BLINK_SMOKE -> {
				DustParticleOptions blSmoke = new DustParticleOptions(0x7A948A, particleScale(1.15 * tier.glowScale()));
				DustParticleOptions blDark = new DustParticleOptions(0x4C5F58, particleScale(1.35 * tier.glowScale()));
				int blReq = reduceMotion ? 10 : 28 + tier.level() * 8;
				int blMin = dist < 64.0 ? (reduceMotion ? 8 : 20) : 0;
				int blAllowed = Math.max(blMin, reserve(blReq, tier.particleBudget(), dist, now));
				for (int i = 0; i < blAllowed; i++) {
					ParticleOptions bp = (i % 4 == 0) ? ParticleTypes.CAMPFIRE_COSY_SMOKE
							: (i % 2 == 0 ? blSmoke : blDark);
					level.addAlwaysVisibleParticle(bp,
							pos.x + jitter(level, 0.65), pos.y + 0.2 + level.getRandom().nextDouble() * 1.6,
							pos.z + jitter(level, 0.65),
							jitter(level, 0.04), 0.03 + jitter(level, 0.03), jitter(level, 0.04));
				}
				// Subtle brief green-grey trail connecting origin to destination (dir = dest - from).
				Vec3 blOrigin = pos.subtract(dir);
				if (dir.lengthSqr() > 0.25 && !reduceMotion) {
					for (int i = 0; i < 6; i++) {
						double t = (double) i / 5.0;
						level.addAlwaysVisibleParticle(blSmoke,
								blOrigin.x + dir.x * t, blOrigin.y + 0.8 + dir.y * t, blOrigin.z + dir.z * t,
								0.0, 0.02, 0.0);
					}
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("blink", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case DOOM_VORTEX -> {
				double dmRadius = Math.max(3.0, dir.x > 0.5 ? dir.x : 6.0);
				double dmIntensity = Math.max(0.25, Math.min(2.0, cfg.spells.doom.vfxIntensity));
				int dmBasePulse = Math.max(24, Math.min(200, cfg.spells.doom.vfxPulseParticles));
				boolean dmInitial = withSound;
				// Gentle pulse wave for the crimson corona (calmed under reduceMotion, never a harsh strobe).
				double dmPulseWave = reduceMotion ? 1.0 : (0.78 + 0.22 * Math.sin(phase * 2.1));

				DustParticleOptions dmObsidian = new DustParticleOptions(0x050208,
						particleScale((2.8 + tier.level() * 0.45) * tier.glowScale()));
				DustParticleOptions dmAbyss = new DustParticleOptions(0x1A0010,
						particleScale((2.2 + tier.level() * 0.35) * tier.glowScale()));
				DustParticleOptions dmCrimson = new DustParticleOptions(0xC80B2C,
						particleScale((1.65 + tier.level() * 0.30) * dmPulseWave * tier.glowScale()));
				DustParticleOptions dmScarlet = new DustParticleOptions(0xFF1E42,
						particleScale((1.25 + tier.level() * 0.25) * dmPulseWave * tier.glowScale()));

				int dmRawReq = dmInitial
						? (int) Math.round((dmBasePulse * 1.45 + tier.level() * 24) * dmIntensity)
						: (int) Math.round((dmBasePulse + tier.level() * 18) * dmIntensity);
				int dmReq = reduceMotion ? Math.max(16, dmRawReq / 3) : dmRawReq;
				int dmMin = dist < 64.0 ? (reduceMotion ? 14 : (dmInitial ? 58 : 42)) : 0;
				int dmAllowed = Math.max(dmMin, reserve(dmReq, tier.particleBudget(), dist, now));
				int dmEmitted = 0;

				// Layer 1: Dense obsidian event-horizon core visible from afar.
				int dmCorePts = Math.max(8, (int) Math.round(dmAllowed * 0.28));
				double dmCoreRadius = 0.95 + tier.level() * 0.22;
				for (double[] dmOff : FxEmitters.sphere(dmCoreRadius, dmCorePts)) {
					ParticleOptions dmCoreP = (dmEmitted % 5 == 0) ? ParticleTypes.LARGE_SMOKE
							: (dmEmitted % 3 == 0 ? dmAbyss : dmObsidian);
					level.addAlwaysVisibleParticle(dmCoreP,
							pos.x + dmOff[0], pos.y + dmOff[1], pos.z + dmOff[2],
							-dmOff[0] * 0.04, -dmOff[1] * 0.04, -dmOff[2] * 0.04);
					dmEmitted++;
				}

				// Layer 2: Inner crimson corona ring (pulses smoothly around the dark singularity).
				int dmCoronaPts = Math.max(6, (int) Math.round(dmAllowed * 0.20));
				double dmCoronaR = dmCoreRadius + 0.55 + (dmInitial ? 0.35 : 0.0);
				for (double[] dmCOff : FxEmitters.ring(dmCoronaR, dmCoronaPts, 0.0, 1.0, 0.0, phase * 1.9)) {
					ParticleOptions dmCorP = (dmEmitted % 3 == 0) ? dmScarlet : dmCrimson;
					level.addAlwaysVisibleParticle(dmCorP,
							pos.x + dmCOff[0], pos.y + dmCOff[1], pos.z + dmCOff[2],
							-dmCOff[0] * 0.06, jitter(level, 0.015), -dmCOff[2] * 0.06);
					dmEmitted++;
				}

				// Layer 3: Counter-rotating tilted dark lensing shells (spatial-distortion illusion, no shaders).
				if (!reduceMotion && dmEmitted < dmAllowed) {
					int dmShellTotal = Math.max(8, (int) Math.round(dmAllowed * 0.22));
					int dmShellHalf = Math.max(4, dmShellTotal / 2);
					double dmShellR = dmRadius * 0.48;
					for (double[] dmS1 : FxEmitters.ring(dmShellR, dmShellHalf, 0.45, 0.85, 0.25, phase * 1.6)) {
						level.addAlwaysVisibleParticle((dmEmitted % 2 == 0) ? dmAbyss : dmCrimson,
								pos.x + dmS1[0], pos.y + dmS1[1], pos.z + dmS1[2],
								-dmS1[0] * 0.07, -dmS1[1] * 0.07, -dmS1[2] * 0.07);
						dmEmitted++;
					}
					for (double[] dmS2 : FxEmitters.ring(dmShellR * 1.24, dmShellHalf, -0.45, 0.85, -0.25, -phase * 2.1)) {
						level.addAlwaysVisibleParticle((dmEmitted % 3 == 0) ? ParticleTypes.WITCH : dmObsidian,
								pos.x + dmS2[0], pos.y + dmS2[1], pos.z + dmS2[2],
								-dmS2[0] * 0.08, -dmS2[1] * 0.08, -dmS2[2] * 0.08);
						dmEmitted++;
					}
				}

				// Layer 4: Three curved inward-spiraling accretion arms with tangential swirl + inward pull.
				int dmArmPts = Math.max(6, dmAllowed - dmEmitted);
				int dmArms = reduceMotion ? 2 : 3;
				for (int dmI = 0; dmI < dmArmPts; dmI++) {
					int dmArm = dmI % dmArms;
					double dmFrac = (double) (dmI / dmArms) / Math.max(1.0, (double) dmArmPts / dmArms);
					double dmR = dmRadius * (0.28 + 0.82 * dmFrac);
					double dmAngle = (2.0 * Math.PI * dmArm / dmArms) + dmFrac * 2.6 + phase * 1.45;
					double dmOx = Math.cos(dmAngle) * dmR;
					double dmOz = Math.sin(dmAngle) * dmR;
					double dmOy = Math.sin(dmAngle * 2.0 + phase) * (0.35 + 0.55 * dmFrac);
					ParticleOptions dmArmP = switch (dmI % 5) {
						case 0 -> dmScarlet;
						case 1 -> dmCrimson;
						case 2 -> ParticleTypes.PORTAL;
						case 3 -> ParticleTypes.ASH;
						default -> dmObsidian;
					};
					// Combine inward pull with tangential orbital swirl so matter visibly spirals in.
					double dmVx = -dmOx * 0.11 - dmOz * 0.045;
					double dmVz = -dmOz * 0.11 + dmOx * 0.045;
					level.addAlwaysVisibleParticle(dmArmP,
							pos.x + dmOx, pos.y + dmOy, pos.z + dmOz,
							dmVx, -dmOy * 0.08, dmVz);
					dmEmitted++;
				}

				// Layer 5: Activation shockwave ring & smoke plume when DOOM first opens.
				if (dmInitial && !reduceMotion) {
					int dmBurstPts = dist < 64.0 ? Math.max(12, 16 + tier.level() * 6) : 0;
					for (double[] dmBOff : FxEmitters.ring(dmRadius * 0.95, dmBurstPts, 0.0, 1.0, 0.0, phase)) {
						level.addAlwaysVisibleParticle((dmEmitted % 2 == 0) ? dmScarlet : ParticleTypes.SMOKE,
								pos.x + dmBOff[0], pos.y + dmBOff[1] - 0.15, pos.z + dmBOff[2],
								dmBOff[0] * 0.05, 0.05, dmBOff[2] * 0.05);
						dmEmitted++;
					}
					level.addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE,
							pos.x, pos.y + 0.25, pos.z, 0.0, 0.08, 0.0);
					dmEmitted++;
				}

				doomVortexRenderCount++;
				lastDoomParticleCount = dmEmitted;

				if (withShake && !reduceMotion) {
					ScreenShakeService.triggerCustom(viewer, 1.0 + tier.level() * 0.40, 0.42, pos.x, pos.y, pos.z, 32.0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("doom", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case DOOM_PULL_TRAIL -> {
				double dmPullLen = dir.length();
				if (dmPullLen > 0.25) {
					int dmPullReq = reduceMotion ? 2 : 6;
					int dmPullMin = dist < 64.0 ? (reduceMotion ? 2 : 4) : 0;
					int dmPullAllowed = Math.max(dmPullMin, reserve(dmPullReq, tier.particleBudget(), dist, now));
					DustParticleOptions dmPullCrimson = new DustParticleOptions(0xC80B2C,
							particleScale(1.15 * tier.glowScale()));
					DustParticleOptions dmPullDark = new DustParticleOptions(0x14000C,
							particleScale(1.30 * tier.glowScale()));
					double dmPullInv = 1.0 / dmPullLen;
					for (int dmP = 0; dmP < dmPullAllowed; dmP++) {
						double dmT = (double) dmP / Math.max(1, dmPullAllowed);
						double dmPx = pos.x + dir.x * dmT * 0.85 + jitter(level, 0.14);
						double dmPy = pos.y + dir.y * dmT * 0.85 + jitter(level, 0.14);
						double dmPz = pos.z + dir.z * dmT * 0.85 + jitter(level, 0.14);
						ParticleOptions dmPullP = (dmP % 3 == 0) ? dmPullCrimson
								: (dmP % 2 == 0 ? ParticleTypes.ASH : dmPullDark);
						level.addAlwaysVisibleParticle(dmPullP, dmPx, dmPy, dmPz,
								dir.x * dmPullInv * 0.22, dir.y * dmPullInv * 0.22, dir.z * dmPullInv * 0.22);
					}
				}
			}
			case DOOM_END -> {
				double dmEndR = Math.max(3.0, dir.x > 0.5 ? dir.x : 6.0);
				DustParticleOptions dmEndVoid = new DustParticleOptions(0x050208,
						particleScale((2.8 + tier.level() * 0.4) * tier.glowScale()));
				DustParticleOptions dmEndCrimson = new DustParticleOptions(0xFF1E42,
						particleScale((1.8 + tier.level() * 0.3) * tier.glowScale()));
				int dmEndReq = reduceMotion ? 16 : 64 + tier.level() * 20;
				int dmEndMin = dist < 64.0 ? (reduceMotion ? 10 : 36) : 0;
				int dmEndAllowed = Math.max(dmEndMin, reserve(dmEndReq, tier.particleBudget(), dist, now));
				int dmEndSpherePts = Math.max(8, dmEndAllowed / 2);
				for (double[] dmEOff : FxEmitters.sphere(1.25 + tier.level() * 0.25, dmEndSpherePts)) {
					level.addAlwaysVisibleParticle(dmEndVoid,
							pos.x + dmEOff[0], pos.y + dmEOff[1], pos.z + dmEOff[2],
							-dmEOff[0] * 0.24, -dmEOff[1] * 0.24, -dmEOff[2] * 0.24);
				}
				int dmEndRingPts = Math.max(8, dmEndAllowed - dmEndSpherePts);
				for (double[] dmERing : FxEmitters.ring(dmEndR * 0.78, dmEndRingPts, 0.0, 1.0, 0.0, phase)) {
					level.addAlwaysVisibleParticle((dmERing[0] > 0.0) ? dmEndCrimson : ParticleTypes.LARGE_SMOKE,
							pos.x + dmERing[0], pos.y + dmERing[1], pos.z + dmERing[2],
							dmERing[0] * 0.09, 0.06, dmERing[2] * 0.09);
				}
				if (!reduceMotion && withShake) {
					ScreenShakeService.triggerCustom(viewer, 0.85 + tier.level() * 0.30, 0.32, pos.x, pos.y, pos.z, 28.0);
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("doom", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case BUBBLE_SPHERE -> {
				DustParticleOptions bbCyan = new DustParticleOptions(0x7CE8FF, particleScale(0.72 * tier.glowScale()));
				DustParticleOptions bbPearl = new DustParticleOptions(0xE8FAFF, particleScale(0.58 * tier.glowScale()));
				DustParticleOptions bbViolet = new DustParticleOptions(0xC4ACFF, particleScale(0.64 * tier.glowScale()));
				int bbReq = reduceMotion ? 10 : 28 + tier.level() * 8;
				int bbMin = dist < 64.0 ? (reduceMotion ? 8 : 16) : 0;
				int bbAllowed = Math.max(bbMin, reserve(bbReq, tier.particleBudget(), dist, now));
				double bbR = 1.45 + tier.level() * 0.12;
				int bbSpherePts = Math.max(6, reduceMotion ? bbAllowed : (bbAllowed * 5) / 8);
				int bbIdx = 0;
				for (double[] off : FxEmitters.sphere(bbR, bbSpherePts)) {
					ParticleOptions sp;
					if (!reduceMotion && bbIdx % 7 == 0) {
						sp = ParticleTypes.END_ROD;
					} else if (Math.abs(off[1]) > 0.72) {
						sp = bbPearl;
					} else if (bbIdx % 3 == 0) {
						sp = bbViolet;
					} else {
						sp = bbCyan;
					}
					level.addAlwaysVisibleParticle(sp,
							pos.x + off[0], pos.y + off[1], pos.z + off[2],
							0.0, 0.015, 0.0);
					bbIdx++;
				}
				if (!reduceMotion) {
					int bbRingPts = Math.max(6, bbAllowed - bbSpherePts);
					int rIdx = 0;
					for (double[] ro : FxEmitters.ring(bbR * 1.04, bbRingPts, 0.28, 1.0, 0.18, phase * 1.4)) {
						ParticleOptions rp = (rIdx % 4 == 0) ? ParticleTypes.END_ROD : (rIdx % 2 == 0 ? bbPearl : bbCyan);
						level.addAlwaysVisibleParticle(rp,
								pos.x + ro[0], pos.y + ro[1], pos.z + ro[2],
								0.0, 0.01, 0.0);
						rIdx++;
					}
					if (tier.level() >= 3) {
						int haloPts = Math.max(6, bbRingPts / 2 + 2);
						int hIdx = 0;
						for (double[] ho : FxEmitters.ring(bbR * 1.12, haloPts, -0.35, 0.9, 0.25, -phase * 1.8)) {
							ParticleOptions hp = (hIdx % 3 == 0) ? ParticleTypes.END_ROD : bbViolet;
							level.addAlwaysVisibleParticle(hp,
									pos.x + ho[0], pos.y + ho[1], pos.z + ho[2],
									0.0, 0.012, 0.0);
							hIdx++;
						}
					}
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("bubble", FxSoundSpec.Phase.CAST, spellLevel));
				}
			}
			case BUBBLE_ABSORB -> {
				DustParticleOptions bbHit = new DustParticleOptions(0xA6F4FF, particleScale(1.15 * tier.glowScale()));
				DustParticleOptions bbOuter = new DustParticleOptions(0xE8FAFF, particleScale(0.85 * tier.glowScale()));
				int bbAbsReq = reduceMotion ? 8 : 24;
				int bbAbsAllowed = Math.max(dist < 64.0 ? 6 : 0, reserve(bbAbsReq, tier.particleBudget(), dist, now));
				int innerPts = reduceMotion ? bbAbsAllowed : Math.max(6, (bbAbsAllowed * 2) / 3);
				int aIdx = 0;
				for (double[] off : FxEmitters.ring(1.55, innerPts, 0.0, 1.0, 0.0, phase)) {
					ParticleOptions ap = (!reduceMotion && aIdx % 3 == 0) ? ParticleTypes.END_ROD : bbHit;
					level.addAlwaysVisibleParticle(ap, pos.x + off[0], pos.y + off[1], pos.z + off[2],
							off[0] * 0.09, 0.03, off[2] * 0.09);
					aIdx++;
				}
				if (!reduceMotion) {
					int outerPts = Math.max(4, bbAbsAllowed - innerPts);
					for (double[] off : FxEmitters.ring(1.85, outerPts, 0.0, 1.0, 0.0, -phase * 0.8)) {
						level.addAlwaysVisibleParticle(bbOuter, pos.x + off[0], pos.y + off[1], pos.z + off[2],
								off[0] * 0.12, 0.02, off[2] * 0.12);
					}
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("bubble", FxSoundSpec.Phase.TRAVEL, spellLevel));
				}
			}
			case BUBBLE_REFLECT -> {
				DustParticleOptions bbRefViolet = new DustParticleOptions(0xC4ACFF, particleScale(1.25 * tier.glowScale()));
				DustParticleOptions bbRefWhite = new DustParticleOptions(0xFFFFFF, particleScale(1.2 * tier.glowScale()));
				int bbRefReq = reduceMotion ? 8 : 28;
				int bbRefAllowed = Math.max(dist < 64.0 ? 8 : 0, reserve(bbRefReq, tier.particleBudget(), dist, now));
				int ringPts = reduceMotion ? bbRefAllowed : Math.max(8, bbRefAllowed / 2);
				int rIdx = 0;
				for (double[] off : FxEmitters.ring(1.65, ringPts, 0.25, 0.92, -0.25, phase * 2.0)) {
					ParticleOptions rp = (rIdx % 3 == 0) ? ParticleTypes.ELECTRIC_SPARK
							: (rIdx % 2 == 0 ? bbRefViolet : ParticleTypes.END_ROD);
					level.addAlwaysVisibleParticle(rp, pos.x + off[0], pos.y + off[1], pos.z + off[2],
							off[0] * 0.12, off[1] * 0.06, off[2] * 0.12);
					rIdx++;
				}
				int burstPts = Math.max(0, bbRefAllowed - ringPts);
				for (int i = 0; i < burstPts; i++) {
					ParticleOptions bp = (i % 2 == 0) ? ParticleTypes.ELECTRIC_SPARK : bbRefWhite;
					level.addAlwaysVisibleParticle(bp,
							pos.x + jitter(level, 0.45), pos.y + jitter(level, 0.45), pos.z + jitter(level, 0.45),
							jitter(level, 0.18), jitter(level, 0.18), jitter(level, 0.18));
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("bubble", FxSoundSpec.Phase.TRAVEL, spellLevel));
				}
			}
			case BUBBLE_POP -> {
				DustParticleOptions bbPopCyan = new DustParticleOptions(0x7CE8FF, particleScale(1.05 * tier.glowScale()));
				DustParticleOptions bbPopPearl = new DustParticleOptions(0xE8FAFF, particleScale(0.9 * tier.glowScale()));
				DustParticleOptions bbPopViolet = new DustParticleOptions(0xC4ACFF, particleScale(0.95 * tier.glowScale()));
				int bbPopReq = reduceMotion ? 10 : 38;
				int bbPopAllowed = Math.max(dist < 64.0 ? 8 : 0, reserve(bbPopReq, tier.particleBudget(), dist, now));
				int pIdx = 0;
				for (double[] off : FxEmitters.sphere(1.55, bbPopAllowed)) {
					ParticleOptions pp;
					if (pIdx % 5 == 0) {
						pp = ParticleTypes.END_ROD;
					} else if (Math.abs(off[0]) > 0.95 && pIdx % 2 == 0) {
						pp = ParticleTypes.POOF;
					} else if (pIdx % 3 == 0) {
						pp = bbPopViolet;
					} else if (pIdx % 2 == 0) {
						pp = bbPopPearl;
					} else {
						pp = bbPopCyan;
					}
					level.addAlwaysVisibleParticle(pp,
							pos.x + off[0], pos.y + off[1], pos.z + off[2],
							off[0] * 0.16, off[1] * 0.14 + 0.05, off[2] * 0.16);
					pIdx++;
				}
				if (withSound) {
					playLayers(level, pos, FxSoundSpec.layersFor("bubble", FxSoundSpec.Phase.IMPACT, spellLevel));
				}
			}
			case FUSION_LOCK -> {
				Vec3 sep = dir.lengthSqr() > 1.0e-6 ? dir : new Vec3(1.0, 0.0, 0.0);
				Vec3 centerA = pos.subtract(sep.scale(0.38));
				Vec3 centerB = pos.add(sep.scale(0.38));
				int extraRings = com.magearena.spell.fusion.FusionMath.extraRingsAboveLevel3(spellLevel);
				int reqPerRing = reduceMotion ? 8 : 16 + Math.min(3, extraRings) * 3;
				double ringRadius = 0.85 + 0.08 * Math.min(3, extraRings);
				int ptsA = reserve(reqPerRing, tier.particleBudget(), dist, now);
				if (ptsA > 0) {
					for (double[] off : FxEmitters.ring(ringRadius, ptsA, 0.35, 0.90, 0.25, phase)) {
						level.addParticle(primary, centerA.x + off[0], centerA.y + off[1], centerA.z + off[2],
								0.0, 0.018, 0.0);
					}
				}
				int ptsB = reserve(reqPerRing, tier.particleBudget(), dist, now);
				if (ptsB > 0) {
					for (double[] off : FxEmitters.ring(ringRadius, ptsB, -0.35, 0.90, -0.25, -phase)) {
						level.addParticle(secondary, centerB.x + off[0], centerB.y + off[1], centerB.z + off[2],
								0.0, 0.018, 0.0);
					}
				}
				// Spec 07: one extra interlocking ring per effective level above III (IV=1, V=2, VI=3).
				for (int r = 0; r < extraRings; r++) {
					int extraPts = reserve(reduceMotion ? 6 : 14 + r * 3, tier.particleBudget(), dist, now);
					if (extraPts <= 0) {
						break;
					}
					double extraR = 1.25 + r * 0.42;
					double tilt = (r % 2 == 0) ? 0.55 : -0.55;
					DustParticleOptions ringOpt = (r % 2 == 0) ? coreWhite : (r == 1 ? primary : secondary);
					int idx = 0;
					for (double[] off : FxEmitters.ring(extraR, extraPts, tilt, 1.0, 0.0, phase * (1.2 + r * 0.25))) {
						ParticleOptions p = (!reduceMotion && idx % 4 == 0) ? ParticleTypes.END_ROD : ringOpt;
						level.addParticle(p, pos.x + off[0], pos.y + off[1], pos.z + off[2],
								off[0] * 0.04, 0.025, off[2] * 0.04);
						idx++;
					}
				}
				if (withSound) {
					level.playLocalSound(pos.x, pos.y, pos.z, unwrap(SoundEvents.AMETHYST_BLOCK_RESONATE),
							SoundSource.PLAYERS, 0.95F, 0.9F + 0.08F * Math.min(3, extraRings), false);
					level.playLocalSound(pos.x, pos.y, pos.z, unwrap(SoundEvents.BEACON_ACTIVATE),
							SoundSource.PLAYERS, 0.55F, 1.25F, false);
				}
			}
			case FUSION_ORBIT -> {
				int plusIdx = spellId != null ? spellId.indexOf('+') : -1;
				String spellA = plusIdx > 0 ? spellId.substring(0, plusIdx) : spellId;
				String spellB = (plusIdx > 0 && plusIdx + 1 < spellId.length()) ? spellId.substring(plusIdx + 1) : spellId;
				SpellBookPalette.Entry palA = SpellBookPalette.forSpell(spellA);
				SpellBookPalette.Entry palB = SpellBookPalette.forSpell(spellB);
				DustParticleOptions dustA = new DustParticleOptions(palA.primaryRgb(), particleScale(0.46));
				DustParticleOptions dustB = new DustParticleOptions(palB.primaryRgb(), particleScale(0.46));
				double orbitPhase = casterEntityId >= 0 ? (casterEntityId / 1000.0) : phase;
				int steps = reduceMotion ? 1 : 3;
				int allowed = reserve(steps * 2, tier.particleBudget(), dist, now);
				int pairs = allowed / 2;
				for (int i = 0; i < pairs; i++) {
					double angle = orbitPhase + i * 0.65;
					double baseR = Math.max(0.1, cfg.fusion.orbitHelixRadius);
					double radius = reduceMotion ? baseR * 0.9 : baseR;
					double[] offA = com.magearena.spell.fusion.FusionMath.orbitHelixOffset(
							dir.x, dir.y, dir.z, radius, angle);
					double[] offB = com.magearena.spell.fusion.FusionMath.orbitHelixOffset(
							dir.x, dir.y, dir.z, radius, angle + Math.PI);
					level.addParticle(dustA, pos.x + offA[0], pos.y + offA[1], pos.z + offA[2], 0.0, 0.008, 0.0);
					level.addParticle(dustB, pos.x + offB[0], pos.y + offB[1], pos.z + offB[2], 0.0, 0.008, 0.0);
				}
				if (withSound) {
					level.playLocalSound(pos.x, pos.y, pos.z, unwrap(SoundEvents.AMETHYST_BLOCK_CHIME),
							SoundSource.PLAYERS, 0.75F, 1.35F, false);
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
		SpellBookVfxSpec.Entry spec = SpellBookVfxSpec.forSpell(spellId);
		ParticleOptions accentA = resolveAccent(spec.primaryAccent());
		ParticleOptions accentB = resolveAccent(spec.secondaryAccent());
		int count = reserve(6 + tier.level() * 4, tier.particleBudget(), dist, now);
		for (int i = 0; i < count; i++) {
			ParticleOptions p = (i % 2 == 0) ? accentA : accentB;
			level.addParticle(p, pos.x + jitter(level, 0.35), pos.y + jitter(level, 0.25),
					pos.z + jitter(level, 0.35), jitter(level, 0.03), spec.riseSpeed(), jitter(level, 0.03));
		}
	}

	private static ParticleOptions resolveAccent(SpellBookVfxSpec.Accent accent) {
		return switch (accent) {
			case FLAME -> ParticleTypes.FLAME;
			case SOUL_FIRE_FLAME -> ParticleTypes.SOUL_FIRE_FLAME;
			case SNOWFLAKE -> ParticleTypes.SNOWFLAKE;
			case PORTAL -> ParticleTypes.PORTAL;
			case ELECTRIC_SPARK -> ParticleTypes.ELECTRIC_SPARK;
			case HAPPY_VILLAGER -> ParticleTypes.HAPPY_VILLAGER;
			case END_ROD -> ParticleTypes.END_ROD;
			case ENCHANT -> ParticleTypes.ENCHANT;
			case WITCH -> ParticleTypes.WITCH;
			case SMOKE -> ParticleTypes.SMOKE;
			case ASH -> ParticleTypes.ASH;
			case POOF -> ParticleTypes.POOF;
		};
	}

	/** Scales a dust particle size by the global tunable {@code fx.particleSize} (default 0.5). */
	public static float particleScale(double baseSize) {
		double mul = ConfigManager.get().fx.particleSize;
		return (float) Math.max(0.05, Math.min(4.0, baseSize * mul));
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
			case "generic_explode" -> unwrap(SoundEvents.GENERIC_EXPLODE);
			case "fire_ambient" -> unwrap(SoundEvents.FIRE_AMBIENT);
			case "glass_break" -> optionalSound("block.glass.break", unwrap(SoundEvents.AMETHYST_BLOCK_CHIME));
			case "portal_ambient" -> optionalSound("block.portal.ambient", unwrap(SoundEvents.AMETHYST_BLOCK_RESONATE));
			case "enderman_teleport" -> optionalSound("entity.enderman.teleport", unwrap(SoundEvents.WIND_CHARGE_BURST));
			case "slime_attack" -> optionalSound("entity.slime.attack", unwrap(SoundEvents.CANDLE_EXTINGUISH));
			case "bobber_throw" -> optionalSound("entity.fishing_bobber.throw", unwrap(SoundEvents.WIND_CHARGE_BURST));
			case "dragon_breath" -> optionalSound("entity.ender_dragon.growl", unwrap(SoundEvents.BLAZE_SHOOT));
			case "sheep_ambient" -> optionalSound("entity.sheep.ambient", unwrap(SoundEvents.AMETHYST_BLOCK_CHIME));
			case "lightning_thunder" -> unwrap(SoundEvents.LIGHTNING_BOLT_THUNDER);
			case "warden_heartbeat" -> unwrap(SoundEvents.WARDEN_HEARTBEAT);
			case "beacon_activate" -> unwrap(SoundEvents.BEACON_ACTIVATE);
			case "stone_break" -> optionalSound("block.stone.break", unwrap(SoundEvents.GENERIC_EXPLODE));
			default -> null;
		};
	}

	private static SoundEvent optionalSound(String vanillaPath, SoundEvent fallback) {
		return BuiltInRegistries.SOUND_EVENT
				.getOptional(Identifier.fromNamespaceAndPath("minecraft", vanillaPath))
				.orElse(fallback);
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
		return holder.value();
	}
}
