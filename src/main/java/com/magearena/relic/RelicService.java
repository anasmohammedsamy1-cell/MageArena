package com.magearena.relic;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.net.RelicNetworking;
import com.magearena.spell.SpellRules;
import com.magearena.world.flag.FlagProgress;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative runtime service for Spell Book Relic Sockets and all 8 Relics (S12, spec 08).
 *
 * <ul>
 *   <li>2 sockets in {@link PlayerMageData#relicSockets()}; Socket 0 unlocked by default, Socket 1 unlocked after Flag 3.</li>
 *   <li>Clean transient modifier/effect removal on unequip, death, dimension change, disconnect, and server stop.</li>
 *   <li>All 8 relics implemented strictly to spec 08 with tunable values and global caps enforced.</li>
 * </ul>
 */
public final class RelicService {
	public static final Identifier TONGUE_STONE_SWIM_MODIFIER =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "tongue_stone_swim_speed");
	private static final int SLOW_FALL_REFRESH_TICKS = 45;

	private static final Map<UUID, Long> EMBER_HEART_READY_AT = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> PHYLACTERY_READY_AT = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> SPORECAP_READY_AT = new ConcurrentHashMap<>();
	private static final Set<UUID> STORM_FEATHER_USERS = ConcurrentHashMap.newKeySet();

	private RelicService() {
	}

	/** Whether Socket 1 (second slot) is unlocked for {@code player} (requires Flag 3). */
	public static boolean isFlag3Unlocked(ServerPlayer player) {
		return player != null && FlagProgress.hasFlag(player, RelicRules.SECOND_SOCKET_REQUIRED_FLAG);
	}

	public static int unlockedSockets(ServerPlayer player) {
		return RelicRules.unlockedSocketCount(isFlag3Unlocked(player));
	}

	/** Returns the normalized list of equipped relic IDs (at most 2 entries). */
	public static List<String> sockets(ServerPlayer player) {
		if (player == null) {
			return List.of();
		}
		return RelicRules.normalizeSockets(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).relicSockets());
	}

	public static String relicInSlot(ServerPlayer player, int slot) {
		return RelicRules.relicInSlot(sockets(player), slot);
	}

	/** Returns all active relics in unlocked sockets. */
	public static List<RelicType> activeRelics(ServerPlayer player) {
		if (player == null) {
			return List.of();
		}
		List<String> list = sockets(player);
		int unlocked = unlockedSockets(player);
		List<RelicType> out = new ArrayList<>(unlocked);
		for (int i = 0; i < Math.min(unlocked, list.size()); i++) {
			RelicType.byId(list.get(i)).ifPresent(out::add);
		}
		return Collections.unmodifiableList(out);
	}

	public static boolean hasRelic(ServerPlayer player, RelicType type) {
		if (player == null || type == null) {
			return false;
		}
		return RelicRules.hasActiveRelic(
				player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).relicSockets(),
				isFlag3Unlocked(player),
				type);
	}

	/**
	 * Attempts to equip {@code relicId} into {@code slot} (0 or 1).
	 * When {@code consumeFromInventory} is true, requires and consumes 1 matching relic item from inventory
	 * (survival mode is always enforced for player UI requests), and refunds any replaced relic item.
	 */
	public static RelicRules.SocketResult equip(ServerPlayer player, int slot, String relicId, boolean consumeFromInventory) {
		if (player == null) {
			return RelicRules.SocketResult.INVALID_RELIC;
		}
		boolean flag3 = isFlag3Unlocked(player);
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		List<String> current = RelicRules.normalizeSockets(data.relicSockets());
		RelicRules.SocketResult validation = RelicRules.validateEquip(current, slot, relicId, flag3);
		if (validation != RelicRules.SocketResult.SUCCESS) {
			sendSocketRejection(player, validation);
			return validation;
		}
		RelicType type = RelicType.byId(relicId).orElse(null);
		if (type == null) {
			return RelicRules.SocketResult.INVALID_RELIC;
		}
		String previousId = RelicRules.relicInSlot(current, slot);
		if (relicId.equals(previousId)) {
			return RelicRules.SocketResult.SUCCESS;
		}
		if (consumeFromInventory && !player.isCreative()) {
			Item item = RelicItems.itemFor(type);
			if (item == null || !consumeOneItem(player, item)) {
				player.sendSystemMessage(Component.translatable("mage_arena.relic.missing_item",
						Component.translatable(type.translationKey())));
				return RelicRules.SocketResult.INVALID_RELIC;
			}
		}
		List<String> updated = RelicRules.withSocket(current, slot, relicId);
		player.setAttached(MageAttachments.PLAYER_DATA, data.withRelicSockets(updated));
		if (consumeFromInventory && !previousId.isEmpty()) {
			RelicType.byId(previousId).ifPresent(prev -> giveOrDrop(player, RelicItems.itemFor(prev)));
		}
		applyPersistentModifiers(player);
		if (player.level() instanceof ServerLevel sl) {
			sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
					SoundSource.PLAYERS, 0.9F, 1.15F);
		}
		player.sendSystemMessage(Component.translatable("mage_arena.relic.equipped",
				Component.translatable(type.translationKey()), slot + 1));
		RelicNetworking.sync(player, false);
		return RelicRules.SocketResult.SUCCESS;
	}

	/** Unequips the relic in {@code slot} (0 or 1), returns the item if present, and strips effects cleanly. */
	public static boolean unequip(ServerPlayer player, int slot, boolean refundItem) {
		if (player == null || slot < 0 || slot >= RelicRules.MAX_SOCKETS) {
			return false;
		}
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		List<String> current = RelicRules.normalizeSockets(data.relicSockets());
		String previousId = RelicRules.relicInSlot(current, slot);
		if (previousId.isEmpty()) {
			return false;
		}
		List<String> updated = RelicRules.withSocket(current, slot, "");
		player.setAttached(MageAttachments.PLAYER_DATA, data.withRelicSockets(updated));
		if (refundItem && !player.isCreative()) {
			RelicType.byId(previousId).ifPresent(prev -> giveOrDrop(player, RelicItems.itemFor(prev)));
		}
		applyPersistentModifiers(player);
		RelicType.byId(previousId).ifPresent(prev ->
				player.sendSystemMessage(Component.translatable("mage_arena.relic.unequipped",
						Component.translatable(prev.translationKey()), slot + 1)));
		RelicNetworking.sync(player, false);
		return true;
	}

	/** Clears all equipped relics (used by dev commands and tests). */
	public static void clearEquipped(ServerPlayer player, boolean refundItems) {
		if (player == null) {
			return;
		}
		for (int i = 0; i < RelicRules.MAX_SOCKETS; i++) {
			unequip(player, i, refundItems);
		}
		applyPersistentModifiers(player);
	}

	/** Equips whichever relic the player is currently holding (main hand preferred, else offhand). */
	public static RelicRules.SocketResult equipHeld(ServerPlayer player, int slot) {
		if (player == null) {
			return RelicRules.SocketResult.INVALID_RELIC;
		}
		RelicType held = RelicItems.typeOf(player.getMainHandItem().getItem())
				.or(() -> RelicItems.typeOf(player.getOffhandItem().getItem()))
				.orElse(null);
		if (held == null) {
			player.sendSystemMessage(Component.translatable("mage_arena.relic.hold_relic_hint"));
			return RelicRules.SocketResult.INVALID_RELIC;
		}
		return equip(player, slot, held.id(), true);
	}

	// ---- Relic 1: Heartwood Acorn (+25% mana regen) ----

	public static int adjustManaRegen(ServerPlayer player, int baseRegenPerSecond) {
		if (player == null) {
			return baseRegenPerSecond;
		}
		boolean active = hasRelic(player, RelicType.HEARTWOOD_ACORN);
		return RelicRules.applyHeartwoodRegen(baseRegenPerSecond, active,
				ConfigManager.get().relics.heartwoodRegenBonus);
	}

	// ---- Relic 2 & 7: Cooldown reductions (Toad King's Tongue-Stone / Storm Feather) ----

	public static long adjustCooldownTicks(ServerPlayer player, String spellId, double baseSeconds, long currentTicks) {
		if (player == null || spellId == null || currentTicks <= 0L) {
			return currentTicks;
		}
		MageArenaConfig root = ConfigManager.get();
		double globalFloor = Math.max(0.5, root.combat.cooldownMultiplierFloor);
		if ("sticky_tongue".equals(spellId) && hasRelic(player, RelicType.TOAD_KINGS_TONGUE_STONE)) {
			return RelicRules.applyCooldownTicks(currentTicks, baseSeconds,
					root.relics.tongueStoneCooldownReduction, globalFloor);
		}
		if ("blink".equals(spellId) && hasRelic(player, RelicType.STORM_FEATHER)) {
			return RelicRules.applyCooldownTicks(currentTicks, baseSeconds,
					root.relics.stormFeatherBlinkCooldownReduction, globalFloor);
		}
		return currentTicks;
	}

	// ---- Relic 3: Prism Core (1 ricochet for Magic Missile & Dark Blast) ----

	/** Finds the nearest valid living target within {@code range} excluding caster and {@code excluded}. */
	public static LivingEntity findRicochetTarget(ServerLevel level, ServerPlayer caster, Vec3 origin,
			Set<UUID> excluded, double range) {
		if (level == null || origin == null || range <= 0.5) {
			return null;
		}
		double r = Math.max(1.0, Math.min(32.0, range));
		AABB box = AABB.ofSize(origin, r * 2.0, r * 2.0, r * 2.0);
		LivingEntity best = null;
		double bestDistSq = Double.MAX_VALUE;
		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box)) {
			if (!candidate.isAlive() || candidate.isRemoved() || candidate.isSpectator()) {
				continue;
			}
			if (caster != null && candidate.getUUID().equals(caster.getUUID())) {
				continue;
			}
			if (excluded != null && excluded.contains(candidate.getUUID())) {
				continue;
			}
			if (!SpellRules.mayDamage(level, candidate)) {
				continue;
			}
			double dSq = candidate.position().distanceToSqr(origin);
			if (dSq <= r * r && dSq < bestDistSq) {
				bestDistSq = dSq;
				best = candidate;
			}
		}
		return best;
	}

	// ---- Relic 4: Ember Heart (Fire Ball +15% dmg; fire/lava immunity 8 s, CD 90 s) ----

	public static double adjustFireBallDamageMultiplier(ServerPlayer caster, double baseMultiplier) {
		if (caster == null) {
			return baseMultiplier;
		}
		MageArenaConfig root = ConfigManager.get();
		return RelicRules.applyEmberHeartDamageMultiplier(
				baseMultiplier,
				hasRelic(caster, RelicType.EMBER_HEART),
				root.relics.emberHeartFireBallBonus,
				root.combat.damageMultiplierCap);
	}

	// ---- Relic 4 & 5: ALLOW_DAMAGE (Ember Heart fire immunity, Lich's Phylactery lethal save) ----

	public static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player) || source == null || !(player.level() instanceof ServerLevel sl)) {
			return true;
		}
		long now = sl.getServer().getTickCount();
		MageArenaConfig.Relics cfg = ConfigManager.get().relics;

		// Ember Heart: negate fire/lava hit and grant 8 s Fire Resistance (CD 90 s).
		if (source.is(DamageTypeTags.IS_FIRE) && hasRelic(player, RelicType.EMBER_HEART)) {
			long readyAt = EMBER_HEART_READY_AT.getOrDefault(player.getUUID(), 0L);
			if (RelicRules.isCooldownReady(now, readyAt)) {
				int immunityTicks = (int) Math.max(20L, RelicRules.secondsToTicks(cfg.emberHeartImmunitySeconds));
				player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, immunityTicks, 0, true, true, true));
				player.clearFire();
				EMBER_HEART_READY_AT.put(player.getUUID(), now + RelicRules.secondsToTicks(cfg.emberHeartCooldownSeconds));
				sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
						SoundSource.PLAYERS, 0.85F, 1.2F);
				sl.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(),
						14, 0.4, 0.6, 0.4, 0.04);
				player.sendSystemMessage(Component.translatable("mage_arena.relic.ember_heart.triggered",
						(int) Math.round(cfg.emberHeartImmunitySeconds)));
				return false;
			}
		}

		// Lich's Phylactery: once per 20 min survive a lethal hit at half a heart and refill mana.
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& amount >= player.getHealth()
				&& player.getHealth() > 0.0F
				&& hasRelic(player, RelicType.LICHS_PHYLACTERY)) {
			long readyAt = PHYLACTERY_READY_AT.getOrDefault(player.getUUID(), 0L);
			if (RelicRules.isCooldownReady(now, readyAt)) {
				PHYLACTERY_READY_AT.put(player.getUUID(), now + RelicRules.secondsToTicks(cfg.phylacteryCooldownSeconds));
				player.setHealth(1.0F);
				PlayerMana.setMana(player, PlayerMana.maxMana(player));
				sl.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE,
						SoundSource.PLAYERS, 1.0F, 1.0F);
				sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(),
						28, 0.45, 0.7, 0.45, 0.12);
				player.sendSystemMessage(Component.translatable("mage_arena.relic.lichs_phylactery.triggered"));
				return false;
			}
		}
		return true;
	}

	// ---- Relic 6: Sporecap Pendant (first hit per 60 s releases blinding spores, 3 s Blindness) ----

	public static void onAfterDamage(LivingEntity entity, DamageSource source, float baseDamageTaken,
			float damageTaken, boolean blocked) {
		if (blocked || damageTaken <= 0.0F || !(entity instanceof ServerPlayer player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel sl)) {
			return;
		}
		if (!hasRelic(player, RelicType.SPORECAP_PENDANT)) {
			return;
		}
		long now = sl.getServer().getTickCount();
		long readyAt = SPORECAP_READY_AT.getOrDefault(player.getUUID(), 0L);
		if (!RelicRules.isCooldownReady(now, readyAt)) {
			return;
		}
		MageArenaConfig.Relics cfg = ConfigManager.get().relics;
		SPORECAP_READY_AT.put(player.getUUID(), now + RelicRules.secondsToTicks(cfg.sporecapCooldownSeconds));
		int blindTicks = (int) Math.max(20L, RelicRules.secondsToTicks(cfg.sporecapBlindSeconds));
		double radius = Math.max(1.5, Math.min(12.0, cfg.sporecapRadius));

		Entity attacker = source != null ? source.getEntity() : null;
		if (attacker instanceof LivingEntity livingAttacker && livingAttacker != player && livingAttacker.isAlive()) {
			if (SpellRules.mayDamage(sl, livingAttacker)) {
				livingAttacker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindTicks, 0));
			}
		}
		AABB box = AABB.ofSize(player.position(), radius * 2.0, radius * 2.0, radius * 2.0);
		for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box)) {
			if (target == player || !target.isAlive() || target.isSpectator()) {
				continue;
			}
			if (target instanceof Enemy && target.distanceToSqr(player) <= radius * radius) {
				target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindTicks, 0));
			}
		}
		sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, player.getX(), player.getY() + 1.0, player.getZ(),
				24, radius * 0.45, 0.7, radius * 0.45, 0.04);
		player.sendSystemMessage(Component.translatable("mage_arena.relic.sporecap_pendant.triggered"));
	}

	// ---- Periodic tick & lifecycle cleanup ----

	public static void tick(MinecraftServer server) {
		if (server == null || server.getTickCount() % 20 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			applyPersistentModifiers(player);
		}
	}

	public static void applyPersistentModifiers(ServerPlayer player) {
		if (player == null) {
			return;
		}
		MageArenaConfig.Relics cfg = ConfigManager.get().relics;

		// Toad King's Tongue-Stone: WATER_MOVEMENT_EFFICIENCY (+0.20)
		AttributeInstance swim = player.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
		if (swim != null) {
			swim.removeModifier(TONGUE_STONE_SWIM_MODIFIER);
			if (hasRelic(player, RelicType.TOAD_KINGS_TONGUE_STONE) && cfg.tongueStoneSwimSpeedBonus > 0.0) {
				swim.addTransientModifier(new AttributeModifier(
						TONGUE_STONE_SWIM_MODIFIER, cfg.tongueStoneSwimSpeedBonus, AttributeModifier.Operation.ADD_VALUE));
			}
		}

		// Storm Feather: permanent Slow Falling while equipped, removed cleanly on unequip
		UUID id = player.getUUID();
		if (hasRelic(player, RelicType.STORM_FEATHER)) {
			STORM_FEATHER_USERS.add(id);
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_REFRESH_TICKS, 0, true, false, true));
		} else if (STORM_FEATHER_USERS.remove(id)) {
			player.removeEffect(MobEffects.SLOW_FALLING);
		}
	}

	public static void clearPlayerState(ServerPlayer player, boolean forgetCooldowns) {
		if (player == null) {
			return;
		}
		AttributeInstance swim = player.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
		if (swim != null) {
			swim.removeModifier(TONGUE_STONE_SWIM_MODIFIER);
		}
		UUID id = player.getUUID();
		if (STORM_FEATHER_USERS.remove(id)) {
			player.removeEffect(MobEffects.SLOW_FALLING);
		}
		if (forgetCooldowns) {
			EMBER_HEART_READY_AT.remove(id);
			PHYLACTERY_READY_AT.remove(id);
			SPORECAP_READY_AT.remove(id);
		}
	}

	public static void clearAll() {
		EMBER_HEART_READY_AT.clear();
		PHYLACTERY_READY_AT.clear();
		SPORECAP_READY_AT.clear();
		STORM_FEATHER_USERS.clear();
	}

	/** Cooldown remaining in ticks for tests/status reporting (0 = ready). */
	public static long remainingCooldownTicks(ServerPlayer player, RelicType type) {
		if (player == null || type == null || !(player.level() instanceof ServerLevel sl)) {
			return 0L;
		}
		long now = sl.getServer().getTickCount();
		long readyAt = switch (type) {
			case EMBER_HEART -> EMBER_HEART_READY_AT.getOrDefault(player.getUUID(), 0L);
			case LICHS_PHYLACTERY -> PHYLACTERY_READY_AT.getOrDefault(player.getUUID(), 0L);
			case SPORECAP_PENDANT -> SPORECAP_READY_AT.getOrDefault(player.getUUID(), 0L);
			default -> 0L;
		};
		return Math.max(0L, readyAt - now);
	}

	/** Resets per-player relic cooldowns (used by GameTests). */
	public static void resetCooldowns(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		EMBER_HEART_READY_AT.remove(id);
		PHYLACTERY_READY_AT.remove(id);
		SPORECAP_READY_AT.remove(id);
	}

	private static boolean consumeOneItem(ServerPlayer player, Item item) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				stack.shrink(1);
				return true;
			}
		}
		return false;
	}

	private static void giveOrDrop(ServerPlayer player, Item item) {
		if (item == null || !(player.level() instanceof ServerLevel sl)) {
			return;
		}
		ItemStack stack = new ItemStack(item, 1);
		if (!player.getInventory().add(stack)) {
			sl.addFreshEntity(new ItemEntity(sl, player.getX(), player.getY() + 0.5, player.getZ(), stack));
		}
	}

	private static void sendSocketRejection(ServerPlayer player, RelicRules.SocketResult result) {
		String key = switch (result) {
			case SOCKET_LOCKED -> "mage_arena.relic.socket_locked";
			case DUPLICATE_RELIC -> "mage_arena.relic.duplicate";
			case INVALID_SLOT -> "mage_arena.relic.invalid_slot";
			default -> "mage_arena.relic.invalid";
		};
		player.sendSystemMessage(Component.translatable(key));
	}
}
