package com.magearena.client.book;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.fx.CastSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Minimal client-side FX hook for the S03b cast and fizzle sequence (spec 04).
 * Uses only vanilla particles and sounds; the full reusable FX framework and /mage fx arrive in S03c.
 */
public final class SpellBookFx {
	private SpellBookFx() {
	}

	public static void onEnterPhase(int entityId, CastSequence.Phase phase, String spellId, int spellLevel) {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		if (level == null) {
			return;
		}
		Entity entity = level.getEntity(entityId);
		if (!(entity instanceof Player player)) {
			return;
		}
		Vec3 bookPos = bookWorldPos(player);
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;

		switch (phase) {
			case FLASH -> {
				int count = reduceMotion ? 2 : 4 + spellLevel;
				spawnBurst(level, bookPos, ParticleTypes.END_ROD, count, 0.08, 0.03);
			}
			case PAGE_FLIP -> {
				// Rapid page flip: paper flutter sound + small white/page motes.
				level.playLocalSound(bookPos.x, bookPos.y, bookPos.z, SoundEvents.BOOK_PAGE_TURN.value(),
						SoundSource.PLAYERS, 0.85F, 1.15F + 0.1F * spellLevel, false);
				spawnBurst(level, bookPos, ParticleTypes.ENCHANT, 6 + spellLevel * 2, 0.14, 0.06);
				spawnBurst(level, bookPos, ParticleTypes.POOF, 4, 0.09, 0.015);
			}
			case CHARGE -> {
				int count = reduceMotion ? 3 : 6 + spellLevel * 3;
				spawnBurst(level, bookPos, ParticleTypes.END_ROD, count, 0.12, 0.02);
				spawnBurst(level, bookPos, ParticleTypes.ENCHANT, count, 0.16, 0.05);
			}
			case RELEASE -> {
				int count = reduceMotion ? 3 : 8 + spellLevel * 3;
				spawnBurst(level, bookPos, ParticleTypes.END_ROD, count, 0.16, 0.08);
			}
			case FIZZLE -> {
				// Burnt-edge fizzle puff (spec 04) + dull extinguish sound.
				spawnBurst(level, bookPos, ParticleTypes.SMOKE, 10, 0.12, 0.02);
				spawnBurst(level, bookPos, ParticleTypes.ASH, 6, 0.14, 0.01);
				level.playLocalSound(bookPos.x, bookPos.y, bookPos.z, SoundEvents.FIRE_EXTINGUISH,
						SoundSource.PLAYERS, 0.45F, 0.65F, false);
			}
			default -> {
			}
		}
	}

	private static Vec3 bookWorldPos(Player player) {
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		double[] off = BookMath.bookWorldOffset(player.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		return player.getEyePosition().add(off[0], off[1], off[2]);
	}

	private static void spawnBurst(Level level, Vec3 pos, net.minecraft.core.particles.SimpleParticleType type,
			int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			double ox = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double oy = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double oz = (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
			double vx = (level.getRandom().nextDouble() - 0.5) * speed;
			double vy = level.getRandom().nextDouble() * speed;
			double vz = (level.getRandom().nextDouble() - 0.5) * speed;
			level.addParticle(type, pos.x + ox, pos.y + oy, pos.z + oz, vx, vy, vz);
		}
	}
}
