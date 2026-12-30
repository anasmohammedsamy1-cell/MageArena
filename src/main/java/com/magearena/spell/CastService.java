package com.magearena.spell;

import com.magearena.config.ConfigManager;
import com.magearena.core.DevBuildFlags;
import com.magearena.core.LocalizedMessages;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.config.MageArenaConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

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

	/** Forget runtime cooldowns and pending co-op fusion casts for a player (on disconnect). */
	public static void forget(ServerPlayer player) {
		COOLDOWNS.forget(player.getUUID());
		com.magearena.spell.fusion.CoopFusionManager.forgetPlayer(player.getUUID());
	}

	/** Ticks left on a spell's cooldown for this player, for tests and debug output. */
	public static long remainingCooldownTicks(ServerPlayer player, String spellId) {
		return COOLDOWNS.remainingTicks(player.getUUID(), spellId, now(player));
	}

	/** Starts a spell cooldown explicitly (used by spells like Worm Hole whose cooldown starts after expiry). */
	public static void startCooldown(UUID playerId, String spellId, long nowTick, long cooldownTicks) {
		if (cooldownTicks > 0) {
			COOLDOWNS.start(playerId, spellId, nowTick, cooldownTicks);
		}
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

		// 1. Learned (or single-use Torn Page scroll for unlearned page spells)
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		Integer learned = data.learnedSpells().get(spellId);
		SpellLevel level = learned == null ? null : SpellLevel.ofNumber(learned);
		if (level == null) {
			if (com.magearena.items.ScrollSlotService.hasScrollAvailable(player, spellId)) {
				return tryCastScroll(player, spell, source);
			}
			feedback(player, spellId, "mage_arena.spell.not_learned", name);
			return CastResult.NOT_LEARNED;
		}

		MageArenaConfig cfg = ConfigManager.get();

		// 2. Mana (fizzle: no cooldown consumed)
		int cost = SpellBalance.manaCost(spellId, spell.baseManaCost(), level, cfg);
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

		// 4. Optional spell-specific pre-cast validation (e.g. forbidden structure check)
		if (!spell.canCast(player, level)) {
			return CastResult.CONDITION_FAILED;
		}

		// Commit: spend mana, start cooldown (unless spell manages its own expiry cooldown), run or pair the cast.
		PlayerMana.setMana(player, mana - cost);
		long cooldownTicks = SpellBalance.cooldownTicks(spellId, spell.baseCooldownSeconds(), level, cfg);
		cooldownTicks = com.magearena.relic.RelicService.adjustCooldownTicks(player, spellId, spell.baseCooldownSeconds(), cooldownTicks);
		if (!spell.managesOwnCooldown()) {
			COOLDOWNS.start(player.getUUID(), spellId, nowTick, cooldownTicks);
		}
		com.magearena.net.BookCastSync.sendCast(player, spellId, level.number(),
				spell.managesOwnCooldown() ? 0 : (int) Math.min(Integer.MAX_VALUE, cooldownTicks));
		com.magearena.spell.fusion.CoopFusionManager.Outcome outcome =
				com.magearena.spell.fusion.CoopFusionManager.submitCast(player, spell, level);
		if (outcome == com.magearena.spell.fusion.CoopFusionManager.Outcome.RUN_SOLO_NOW) {
			spell.cast(player, level);
			feedback(player, spellId, "mage_arena.spell.cast", name, levelName(level));
		} else if (outcome == com.magearena.spell.fusion.CoopFusionManager.Outcome.HELD_PENDING) {
			feedback(player, spellId, "mage_arena.spell.cast", name, levelName(level));
		}
		com.magearena.MageArena.LOGGER.debug("Cast {} level {} from {} ({})", spellId, level, source, outcome);
		return CastResult.SUCCESS;
	}

	/**
	 * Single-use scroll cast path for unlearned page spells (S08, spec 02.4).
	 *
	 * <p>Scroll casts are always Level I, cost 0 mana, and start no spell cooldown.
	 * The Torn Page is validated with {@link Spell#canCast} first and consumed atomically only
	 * when the cast is guaranteed to succeed.
	 */
	public static CastResult tryCastScroll(ServerPlayer player, Spell spell, CastSource source) {
		if (source == CastSource.DEV_CHAT && !DevBuildFlags.CHAT_CAST) {
			return CastResult.SOURCE_DISABLED;
		}
		if (player == null || spell == null) {
			return CastResult.UNKNOWN_SPELL;
		}
		String spellId = spell.id();
		if (!com.magearena.items.TornPages.isPageSpell(spellId)
				|| !com.magearena.items.ScrollSlotService.hasScrollAvailable(player, spellId)) {
			feedback(player, spellId, "mage_arena.spell.not_learned", spellName(spell));
			return CastResult.NOT_LEARNED;
		}

		// Validate pre-cast rules (roof check, mobGriefing, forbidden structure, etc.) BEFORE consuming the page.
		if (!spell.canCast(player, SpellLevel.I)) {
			return CastResult.CONDITION_FAILED;
		}

		// Atomically consume exactly 1 page so concurrent duplicate triggers can never double-cast or double-consume.
		if (!com.magearena.items.ScrollSlotService.consumeScroll(player, spellId)) {
			return CastResult.CONDITION_FAILED;
		}

		com.magearena.net.BookCastSync.sendCast(player, spellId, SpellLevel.I.number(), 0);
		spell.cast(player, SpellLevel.I);
		feedback(player, spellId, "mage_arena.scroll.cast", spellName(spell));
		com.magearena.MageArena.LOGGER.debug("Scroll-cast {} level I from {}", spellId, source);
		return CastResult.SUCCESS;
	}

	private static void fizzle(ServerPlayer player, Spell spell, Component name, int mana, int cost) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		MageArenaConfig.Book book = ConfigManager.get().fx.book;
		double[] off = com.magearena.fx.BookMath.bookWorldOffset(player.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 pos = eye.add(off[0], off[1], off[2]);
		com.magearena.net.FxSync.sendFizzle(player, spell.id(), pos);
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
