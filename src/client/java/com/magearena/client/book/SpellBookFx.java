package com.magearena.client.book;

import com.magearena.client.fx.ClientFxEngine;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.fx.CastSequence;
import com.magearena.fx.FxKind;
import com.magearena.fx.SpellBookPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side FX hook for the Spell Book cast sequence, page-flip parchment flecks, fizzle puff,
 * and gentle ambient floating motes (spec 04). Every cast phase dispatches through {@link ClientFxEngine}
 * so all 16 spells produce distinct particles and respect budget, distance LOD, and {@code reduceMotion}.
 */
public final class SpellBookFx {
	/** Interval between ambient book motes when idle and held (~7 motes/sec max per player). */
	private static final long AMBIENT_INTERVAL_NANOS = 140_000_000L;
	/** Interval between sprint-wind parchment flecks while running with an open book. */
	private static final long SPRINT_WIND_INTERVAL_NANOS = 115_000_000L;
	/** Cream parchment colour matching spell_book_3d.png pages for paper-flip particles. */
	private static final int PARCHMENT_RGB = 0xEFE2C2;
	/** Soft pale wind-wisp colour for sprint page-tickle flecks. */
	private static final int WIND_RGB = 0xE6F2FF;

	private SpellBookFx() {
	}

	/** Gently emits faint enchant / end-rod / spell-page-coloured motes around a held floating book. */
	public static void tickAmbient(int entityId, Vec3 bookPos, String spellId, long nowNanos, boolean reduceMotion) {
		if (!BookCastState.claimAmbientTick(entityId, nowNanos, reduceMotion ? AMBIENT_INTERVAL_NANOS * 2 : AMBIENT_INTERVAL_NANOS)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return;
		}
		ClientFxEngine.spawnAmbientMotes(mc.level, mc.player, spellId, bookPos, reduceMotion);
	}

	/** Emits tiny cream parchment and air-wisp flecks drifting backward as wind tickles the open pages while sprinting. */
	public static void tickSprintWind(int entityId, Vec3 bookPos, Vec3 lookDir, long nowNanos, boolean reduceMotion) {
		if (reduceMotion) {
			return;
		}
		if (!BookCastState.claimSprintWindTick(entityId, nowNanos, SPRINT_WIND_INTERVAL_NANOS)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		if (level == null) {
			return;
		}
		Vec3 back = lookDir.lengthSqr() > 1e-6 ? lookDir.normalize().scale(-0.08) : new Vec3(0, 0, -0.05);
		DustParticleOptions parchment = new DustParticleOptions(PARCHMENT_RGB, ClientFxEngine.particleScale(0.24));
		DustParticleOptions wind = new DustParticleOptions(WIND_RGB, ClientFxEngine.particleScale(0.20));
		double ox = (level.getRandom().nextDouble() - 0.5) * 0.26;
		double oy = (level.getRandom().nextDouble() - 0.5) * 0.10 + 0.04;
		double oz = (level.getRandom().nextDouble() - 0.5) * 0.26;
		level.addParticle(parchment, bookPos.x + ox, bookPos.y + oy, bookPos.z + oz,
				back.x, 0.025, back.z);
		if (level.getRandom().nextBoolean()) {
			level.addParticle(wind, bookPos.x - ox * 0.7, bookPos.y + oy + 0.02, bookPos.z - oz * 0.7,
					back.x * 1.25, 0.015, back.z * 1.25);
		}
	}

	public static void onEnterPhase(int entityId, CastSequence.Phase phase, String spellId, int spellLevel) {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		if (level == null || mc.player == null) {
			return;
		}
		Entity entity = level.getEntity(entityId);
		if (!(entity instanceof Player player)) {
			return;
		}
		Vec3 bookPos = bookWorldPos(player);
		Vec3 dir = player.getLookAngle().normalize();
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		SpellBookPalette.Entry palette = SpellBookPalette.forSpell(spellId);

		switch (phase) {
			case FLASH -> {
				// Recognition flash in the target spell's colour + brief chime sparkle.
				int count = reduceMotion ? 2 : 5 + spellLevel;
				DustParticleOptions flashDust = new DustParticleOptions(palette.secondaryRgb(), ClientFxEngine.particleScale(0.36));
				spawnBurst(level, bookPos, flashDust, count, 0.13, 0.025);
				spawnBurst(level, bookPos, ParticleTypes.END_ROD, Math.max(1, count / 2), 0.09, 0.025);
			}
			case PAGE_FLIP -> {
				// Rapid page flip: paper flutter sound + tiny fluttering parchment flecks + arcane ink motes.
				level.playLocalSound(bookPos.x, bookPos.y, bookPos.z, SoundEvents.BOOK_PAGE_TURN.value(),
						SoundSource.PLAYERS, 0.85F, 1.15F + 0.1F * spellLevel, false);
				DustParticleOptions parchment = new DustParticleOptions(PARCHMENT_RGB, ClientFxEngine.particleScale(0.28));
				DustParticleOptions inkDust = new DustParticleOptions(palette.primaryRgb(), ClientFxEngine.particleScale(0.26));
				spawnBurst(level, bookPos, parchment, reduceMotion ? 3 : 6 + spellLevel * 2, 0.16, 0.03);
				spawnBurst(level, bookPos, inkDust, reduceMotion ? 2 : 4 + spellLevel, 0.12, 0.022);
				spawnBurst(level, bookPos, ParticleTypes.ENCHANT, 4 + spellLevel * 2, 0.14, 0.04);
			}
			case CHARGE -> ClientFxEngine.spawnBookPattern(level, mc.player, spellId, spellLevel, bookPos, dir, false);
			case RELEASE -> ClientFxEngine.spawnBookPattern(level, mc.player, spellId, spellLevel, bookPos, dir, true);
			case FIZZLE -> ClientFxEngine.play(level, mc.player,
					FxKind.FIZZLE, spellId, 1, bookPos, Vec3.ZERO, false, false, false);
			default -> {
			}
		}
	}

	public static Vec3 bookWorldPos(Player player) {
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		double[] off = BookMath.bookWorldOffset(player.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		return player.getEyePosition().add(off[0], off[1], off[2]);
	}

	private static void spawnBurst(Level level, Vec3 pos, ParticleOptions type,
			int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			double ox = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double oy = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double oz = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double vx = (level.getRandom().nextDouble() - 0.5) * speed;
			double vy = (level.getRandom().nextDouble() * speed);
			double vz = (level.getRandom().nextDouble() - 0.5) * speed;
			level.addParticle(type, pos.x + ox, pos.y + oy, pos.z + oz, vx, vy, vz);
		}
	}
}
