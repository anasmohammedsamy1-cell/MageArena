package com.magearena.spell;

import com.magearena.config.ConfigManager;
import com.magearena.core.DevBuildFlags;
import com.magearena.core.LocalizedMessages;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.config.MageArenaConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * The single entry point for casting (spec 03: voice, and the dev chat command in dev builds).
 *
 * <p>Validation order follows spec 01 (learned, mana, cooldown). A fizzle consumes no cooldown.
 * The book-active check is not implemented yet because there is no book item in S01; see CONTEXT.md.
 * Only SUCCESS consumes mana and starts the cooldown.
 */
public final class CastService {
	private static final CooldownTracker COOLDOWNS = new CooldownTracker();

	private CastService() {
	}

	/** Forget runtime cooldowns for a player (on disconnect). */
	public static void forget(ServerPlayer player) {
		COOLDOWNS.forget(player.getUUID());
	}

	/** Ticks left on a spell's cooldown for this player, for tests and debug output. */
	public static long remainingCooldownTicks(ServerPlayer player, String spellId) {
		return COOLDOWNS.remainingTicks(player.getUUID(), spellId, now(player));
	}

	/**
	 * The one cast path. {@code source} says where the cast came from. DEV_CHAT is refused in builds without
	 * {@code DevBuildFlags.CHAT_CAST}, so release builds never run it. VOICE (S02) goes through the same checks.
	 */
	public static CastResult tryCast(ServerPlayer player, String spellId, CastSource source) {
		if (source == CastSource.DEV_CHAT && !DevBuildFlags.CHAT_CAST) {
			return CastResult.SOURCE_DISABLED;
		}
		Optional<Spell> found = SpellRegistry.get(spellId);
		if (found.isEmpty()) {
			return CastResult.UNKNOWN_SPELL;
		}
		Spell spell = found.get();
		Component name = spellName(spell);

		// 1. Learned
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		Integer learned = data.learnedSpells().get(spellId);
		SpellLevel level = learned == null ? null : SpellLevel.ofNumber(learned);
		if (level == null) {
			feedback(player, spellId, "mage_arena.spell.not_learned", name);
			return CastResult.NOT_LEARNED;
		}

		MageArenaConfig cfg = ConfigManager.get();
		LevelMultipliers mult = LevelMultipliers.forLevel(level, cfg.spells.levels);

		// 2. Mana (fizzle: no cooldown consumed)
		int cost = ManaMath.manaCost(spell.baseManaCost(), mult.mana());
		int mana = PlayerMana.mana(player);
		if (!ManaMath.canAfford(mana, cost)) {
			fizzle(player, spell, name, mana, cost);
			return CastResult.FIZZLE_NOT_ENOUGH_MANA;
		}

		// 3. Cooldown
		long nowTick = now(player);
		long remaining = COOLDOWNS.remainingTicks(player.getUUID(), spellId, nowTick);
		if (remaining > 0) {
			feedback(player, spellId, "mage_arena.spell.cooldown", name, CooldownMath.secondsOneDecimal(remaining));
			return CastResult.ON_COOLDOWN;
		}

		// Commit: spend mana, start cooldown, run the effect
		PlayerMana.setMana(player, mana - cost);
		long cooldownTicks = CooldownMath.cooldownTicks(spell.baseCooldownSeconds(), mult.cooldown(),
				cfg.combat.cooldownMultiplierFloor);
		COOLDOWNS.start(player.getUUID(), spellId, nowTick, cooldownTicks);
		com.magearena.net.BookCastSync.sendCast(player, spellId, level.number(), (int) Math.min(Integer.MAX_VALUE, cooldownTicks));
		spell.cast(player, level);
		feedback(player, spellId, "mage_arena.spell.cast", name, levelName(level));
		com.magearena.MageArena.LOGGER.debug("Cast {} level {} from {}", spellId, level, source);
		return CastResult.SUCCESS;
	}

	private static void fizzle(ServerPlayer player, Spell spell, Component name, int mana, int cost) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		double[] off = com.magearena.fx.BookMath.bookWorldOffset(player.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 pos = eye.add(off[0], off[1], off[2]);
		level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 10, 0.12, 0.12, 0.12, 0.02);
		level.sendParticles(ParticleTypes.ASH, pos.x, pos.y, pos.z, 6, 0.14, 0.10, 0.14, 0.01);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 0.6f);
		com.magearena.net.BookCastSync.sendFizzle(player, spell.id(), 1);
		feedback(player, spell.id(), "mage_arena.spell.fizzle", name, mana, cost);
	}

	/** Chat feedback, throttled to one message per second per spell (spec 03.1). */
	private static void feedback(ServerPlayer player, String spellId, String key, Object... args) {
		LocalizedMessages.sendThrottled(player, "spell:" + spellId, key, args);
	}

	private static Component spellName(Spell spell) {
		return Component.translatable("mage_arena.spell." + spell.id() + ".name");
	}

	private static Component levelName(SpellLevel level) {
		return Component.translatable("mage_arena.spell.level." + level.number());
	}

	private static long now(ServerPlayer player) {
		return ((ServerLevel) player.level()).getServer().getTickCount();
	}
}
