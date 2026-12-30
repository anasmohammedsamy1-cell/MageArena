package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerSoupData;
import com.magearena.net.FxEventPayload;
import com.magearena.net.FxSync;
import com.magearena.net.SoupVisualPayload;
import com.magearena.spell.SpellRules;
import com.magearena.spell.tongue.StickyTongueMath;
import com.magearena.spell.tongue.StickyTongueSpell;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative soup buff manager (S11, spec 08).
 *
 * <ul>
 *   <li>Persists stacks (max 3) and remaining ticks in {@link MageAttachments#SOUP_DATA}.</li>
 *   <li>Log Soup: +2 hearts (+4 HP) per stack via transient {@code Attributes.MAX_HEALTH} modifier.</li>
 *   <li>Rock Soup: +10% Fire Ball and Dark Blast damage per stack (capped by global damageMultiplierCap).</li>
 *   <li>Crystal Soup: Speed I + +20% mana regeneration per stack.</li>
 *   <li>Mushroom Soup: Jump Boost + scoped fall-damage immunity.</li>
 *   <li>Frog Soup: empty-hand tongue strike (pull/disarm, 8 blocks, 15 s CD, PvP/boss-safe).</li>
 * </ul>
 */
public final class SoupService {
	public static final Identifier LOG_SOUP_HP_MODIFIER = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "log_soup_max_health");
	private static final int EFFECT_REFRESH_TICKS = 45;

	private static final Map<UUID, Long> FROG_SOUP_COOLDOWN_UNTIL_TICK = new ConcurrentHashMap<>();

	private SoupService() {
	}

	public static boolean drink(ServerLevel level, ServerPlayer player, SoupRules.SoupType type) {
		if (level == null || player == null || type == null) {
			return false;
		}
		MageArenaConfig.Soups cfg = ConfigManager.get().items.soups;
		PlayerSoupData data = player.getAttachedOrCreate(MageAttachments.SOUP_DATA);
		PlayerSoupData.Entry existing = data.activeSoups().get(type.id());
		SoupRules.SoupState next = SoupRules.applyDrink(
				existing == null ? null : existing.toState(),
				SoupRules.durationTicks(cfg.durationSeconds),
				cfg.maxStacks);
		player.setAttached(MageAttachments.SOUP_DATA, data.withSoup(type.id(), next.stacks(), next.remainingTicks()));
		applyImmediateModifiers(player, player.getAttachedOrCreate(MageAttachments.SOUP_DATA));
		// Visual-state broadcast (stacks changed): clients render the matching aura tier.
		FxSync.sendSoupVisual(level, player, kindOf(type), next.stacks());
		level.playSound(null, player.blockPosition(), unwrap(SoundEvents.GENERIC_DRINK), SoundSource.PLAYERS, 0.9F, 1.0F);
		Component soupName = Component.translatable("item.mage_arena." + type.id());
		int minutes = Math.max(1, cfg.durationSeconds / 60);
		player.sendSystemMessage(Component.translatable("mage_arena.soup.drank", soupName, next.stacks(), minutes));
		return true;
	}

	public static void giveEmptyBowl(ServerLevel level, ServerPlayer player) {
		ItemStack bowl = new ItemStack(S11Items.EMPTY_SOUP_BOWL, 1);
		if (!player.getInventory().add(bowl)) {
			level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), bowl));
		}
	}

	public static int stacks(ServerPlayer player, String soupId) {
		if (player == null || soupId == null) {
			return 0;
		}
		return player.getAttachedOrCreate(MageAttachments.SOUP_DATA).stacks(soupId);
	}

	/** Rock Soup damage multiplier hook for Fire Ball and Dark Blast (capped inside global 4.0 ceiling). */
	public static double adjustFireOrDarkMultiplier(ServerPlayer caster, double baseMultiplier) {
		if (caster == null) {
			return baseMultiplier;
		}
		int rockStacks = stacks(caster, SoupRules.ROCK_SOUP);
		if (rockStacks <= 0) {
			return baseMultiplier;
		}
		MageArenaConfig root = ConfigManager.get();
		return SoupRules.applyRockSoupMultiplier(
				baseMultiplier,
				rockStacks,
				root.items.soups.rockSoupDamageBonusPerStack,
				root.items.soups.maxStacks,
				root.combat.damageMultiplierCap);
	}

	/** Crystal Soup mana regeneration hook called once per second in {@code MageArena.onServerTick}. */
	public static int adjustManaRegen(ServerPlayer player, int baseRegenPerSecond) {
		if (player == null) {
			return baseRegenPerSecond;
		}
		int crystalStacks = stacks(player, SoupRules.CRYSTAL_SOUP);
		if (crystalStacks <= 0) {
			return baseRegenPerSecond;
		}
		MageArenaConfig.Soups cfg = ConfigManager.get().items.soups;
		return SoupRules.applyCrystalSoupRegen(
				baseRegenPerSecond,
				crystalStacks,
				cfg.crystalSoupRegenBonusPerStack,
				cfg.maxStacks,
				false);
	}

	/** Scoped Mushroom Soup fall-damage immunity hooked into {@code ServerLivingEntityEvents.ALLOW_DAMAGE}. */
	public static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (entity instanceof ServerPlayer sp && source != null && source.is(DamageTypeTags.IS_FALL)) {
			if (stacks(sp, SoupRules.MUSHROOM_SOUP) > 0) {
				sp.resetFallDistance();
				return false;
			}
		}
		return true;
	}

	/** Frog Soup empty-hand tongue strike: pull/disarm within 8 blocks, 15 s CD, PvP/boss-safe. */
	public static boolean tryFrogSoupTongueStrike(ServerLevel level, ServerPlayer player, InteractionHand hand) {
		if (level == null || player == null || hand != InteractionHand.MAIN_HAND) {
			return false;
		}
		if (!player.getMainHandItem().isEmpty()) {
			return false;
		}
		if (stacks(player, SoupRules.FROG_SOUP) <= 0) {
			return false;
		}
		long now = level.getServer().getTickCount();
		long readyAt = FROG_SOUP_COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), 0L);
		if (now < readyAt) {
			long secs = Math.max(1L, (readyAt - now + 19L) / 20L);
			player.sendSystemMessage(Component.translatable("mage_arena.soup.frog_cooldown", secs));
			return false;
		}
		MageArenaConfig.Soups cfg = ConfigManager.get().items.soups;
		double range = Math.max(2.0, Math.min(16.0, cfg.frogSoupRange));
		LivingEntity target = findNearestEntityAlongLook(level, player, range);
		if (target == null) {
			return false;
		}
		if (SpellRules.isBoss(target)) {
			player.sendSystemMessage(Component.translatable("mage_arena.spell.sticky_tongue.boss_immune", target.getDisplayName()));
			return false;
		}
		if (!SpellRules.mayDamage(level, target)) {
			return false;
		}
		MageArenaConfig.StickyTongue tongueCfg = ConfigManager.get().spells.stickyTongue;
		boolean pulled = StickyTongueSpell.pullLivingTarget(level, player, target, 1);
		if (pulled && target instanceof Mob mob) {
			StickyTongueSpell.disarmMobMainHand(level, player, mob, tongueCfg.pullSpeed, tongueCfg.pullLift);
		}
		if (pulled) {
			long cdTicks = SoupRules.cooldownTicks(cfg.frogSoupCooldownSeconds);
			FROG_SOUP_COOLDOWN_UNTIL_TICK.put(player.getUUID(), now + cdTicks);
			Vec3 bookPos = player.getEyePosition();
			Vec3 hitPos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
			FxSync.sendTongueBeam(level, 1, bookPos, hitPos, true, FxEventPayload.FLAG_FROG_SOUP);
			level.playSound(null, player.blockPosition(), unwrap(SoundEvents.FROG_TONGUE), SoundSource.PLAYERS, 0.85F, 1.0F);
		}
		return pulled;
	}

	/** Called once per second (20 ticks) from {@code MageArena.onServerTick}. */
	public static void tickOneSecond(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			PlayerSoupData data = player.getAttachedOrCreate(MageAttachments.SOUP_DATA);
			if (data.activeSoups().isEmpty()) {
				removeLogHealthModifier(player);
				continue;
			}
			PlayerSoupData updated = data;
			for (var entry : List.copyOf(data.activeSoups().entrySet())) {
				var nextOpt = SoupRules.tickDown(entry.getValue().toState(), 20);
				if (nextOpt.isEmpty()) {
					updated = updated.withoutSoup(entry.getKey());
					Component soupName = Component.translatable("item.mage_arena." + entry.getKey());
					player.sendSystemMessage(Component.translatable("mage_arena.soup.expired", soupName));
					// Visual-state broadcast: aura removed on expiry.
					if (player.level() instanceof ServerLevel sl) {
						FxSync.sendSoupVisual(sl, player, kindOfId(entry.getKey()), 0);
					}
				} else {
					var ns = nextOpt.get();
					updated = updated.withSoup(entry.getKey(), ns.stacks(), ns.remainingTicks());
				}
			}
			if (updated != data) {
				player.setAttached(MageAttachments.SOUP_DATA, updated);
			}
			applyImmediateModifiers(player, updated);
		}
	}

	public static void syncPlayerOnJoinOrDimension(ServerPlayer player) {
		if (player != null) {
			PlayerSoupData data = player.getAttachedOrCreate(MageAttachments.SOUP_DATA);
			applyImmediateModifiers(player, data);
			// Visual resync: tell the player (1P aura) and nearby observers (3P aura) the
			// authoritative stacks after (re)joining a dimension.
			if (player.level() instanceof ServerLevel sl) {
				for (var entry : data.activeSoups().entrySet()) {
					FxSync.sendSoupVisual(sl, player, kindOfId(entry.getKey()), entry.getValue().stacks());
				}
			}
		}
	}

	/** Wire kind id for {@link SoupVisualPayload} (mirrors {@code SoupRules.SoupType} order). */
	public static int kindOf(SoupRules.SoupType type) {
		if (type == null) {
			return SoupVisualPayload.KIND_LOG;
		}
		return switch (type) {
			case LOG -> SoupVisualPayload.KIND_LOG;
			case ROCK -> SoupVisualPayload.KIND_ROCK;
			case CRYSTAL -> SoupVisualPayload.KIND_CRYSTAL;
			case MUSHROOM -> SoupVisualPayload.KIND_MUSHROOM;
			case FROG -> SoupVisualPayload.KIND_FROG;
		};
	}

	private static int kindOfId(String soupId) {
		if (SoupRules.ROCK_SOUP.equals(soupId)) {
			return SoupVisualPayload.KIND_ROCK;
		}
		if (SoupRules.CRYSTAL_SOUP.equals(soupId)) {
			return SoupVisualPayload.KIND_CRYSTAL;
		}
		if (SoupRules.MUSHROOM_SOUP.equals(soupId)) {
			return SoupVisualPayload.KIND_MUSHROOM;
		}
		if (SoupRules.FROG_SOUP.equals(soupId)) {
			return SoupVisualPayload.KIND_FROG;
		}
		return SoupVisualPayload.KIND_LOG;
	}

	public static void clearPlayerState(ServerPlayer player, boolean forgetCooldown) {
		if (player != null) {
			removeLogHealthModifier(player);
			if (forgetCooldown) {
				FROG_SOUP_COOLDOWN_UNTIL_TICK.remove(player.getUUID());
			}
			// Visual cleanup: clear every aura on observers (death/respawn/disconnect paths).
			if (player.level() instanceof ServerLevel sl) {
				for (int kind = 0; kind <= 4; kind++) {
					FxSync.sendSoupVisual(sl, player, kind, 0);
				}
			}
		}
	}

	public static void clearAll() {
		FROG_SOUP_COOLDOWN_UNTIL_TICK.clear();
	}

	private static void applyImmediateModifiers(ServerPlayer player, PlayerSoupData data) {
		MageArenaConfig.Soups cfg = ConfigManager.get().items.soups;

		// Log Soup: max health modifier updated cleanly without compounding or duplication.
		int logStacks = data.stacks(SoupRules.LOG_SOUP);
		AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHp != null) {
			maxHp.removeModifier(LOG_SOUP_HP_MODIFIER);
			if (logStacks > 0) {
				double bonus = SoupRules.logSoupHealthBonus(logStacks, cfg.logSoupHealthPerStack, cfg.maxStacks);
				if (bonus > 0.0) {
					maxHp.addTransientModifier(new AttributeModifier(
							LOG_SOUP_HP_MODIFIER, bonus, AttributeModifier.Operation.ADD_VALUE));
				}
			}
			if (player.getHealth() > player.getMaxHealth()) {
				player.setHealth(player.getMaxHealth());
			}
		}

		// Crystal Soup: Speed I (refresh short ambient effect).
		if (data.stacks(SoupRules.CRYSTAL_SOUP) > 0) {
			player.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_REFRESH_TICKS,
					Math.max(0, cfg.crystalSoupSpeedAmplifier), true, false, true));
		}

		// Mushroom Soup: Jump Boost (fall immunity handled via ALLOW_DAMAGE).
		if (data.stacks(SoupRules.MUSHROOM_SOUP) > 0) {
			player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, EFFECT_REFRESH_TICKS,
					Math.max(0, cfg.mushroomSoupJumpAmplifier), true, false, true));
		}
	}

	private static void removeLogHealthModifier(ServerPlayer player) {
		AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHp != null) {
			maxHp.removeModifier(LOG_SOUP_HP_MODIFIER);
			if (player.getHealth() > player.getMaxHealth()) {
				player.setHealth(player.getMaxHealth());
			}
		}
	}

	private static LivingEntity findNearestEntityAlongLook(ServerLevel level, ServerPlayer player, double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle().normalize();
		Vec3 end = eye.add(look.scale(range));
		AABB box = new AABB(eye, end).inflate(1.25);
		LivingEntity best = null;
		double bestDistSq = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
			if (e == player || !e.isAlive() || e.isSpectator()) {
				continue;
			}
			if (e.getBoundingBox().inflate(0.6).clip(eye, end).isEmpty()) {
				continue;
			}
			double dSq = e.distanceToSqr(eye);
			if (dSq < bestDistSq) {
				bestDistSq = dSq;
				best = e;
			}
		}
		return best;
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
