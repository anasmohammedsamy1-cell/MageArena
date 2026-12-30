package com.magearena.armor;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.net.ManaSync;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Server-authoritative Arcane Rank computation, cache sync, stat bonus hooks, and rank-tiered glow aura (S12, spec 08).
 */
public final class ArcaneRankService {
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private static final DustParticleOptions AURA_DUST_T2 = new DustParticleOptions(0x38D9FF, 0.9F);
	private static final DustParticleOptions AURA_DUST_T3 = new DustParticleOptions(0xB46BFF, 1.0F);
	private static final DustParticleOptions AURA_DUST_T4 = new DustParticleOptions(0xFFD84D, 1.1F);

	private ArcaneRankService() {
	}

	/** Live Arcane Rank computed directly from the 4 equipped armor slots (0..20). */
	public static int rank(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		int head = ArcaneArmorData.tierOf(player.getItemBySlot(EquipmentSlot.HEAD));
		int chest = ArcaneArmorData.tierOf(player.getItemBySlot(EquipmentSlot.CHEST));
		int legs = ArcaneArmorData.tierOf(player.getItemBySlot(EquipmentSlot.LEGS));
		int feet = ArcaneArmorData.tierOf(player.getItemBySlot(EquipmentSlot.FEET));
		return ArcaneArmorRules.arcaneRank(head, chest, legs, feet);
	}

	/** Returns the tier of a specific equipped armor slot (0..5). */
	public static int equippedTier(ServerPlayer player, EquipmentSlot slot) {
		if (player == null || slot == null) {
			return 0;
		}
		return ArcaneArmorData.tierOf(player.getItemBySlot(slot));
	}

	/** Updates {@link PlayerMageData#armorRankCache()} and syncs mana if the player's rank changed. */
	public static int refresh(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		int current = rank(player);
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		if (data.armorRankCache() != current) {
			player.setAttached(MageAttachments.PLAYER_DATA, data.withArmorRankCache(current));
			ManaSync.send(player);
		}
		return current;
	}

	/** Max mana bonus from live Arcane Rank (+5/pt, capped at {@code armor.maxManaBonus}). */
	public static int manaBonus(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		MageArenaConfig.Armor cfg = ConfigManager.get().armor;
		return ArcaneArmorRules.manaBonus(rank(player), cfg.manaPerRank, cfg.maxManaBonus);
	}

	/** Applies live Arcane Rank spell damage bonus (+3%/pt, max +60%) inside the global x4 cap. */
	public static double applyDamageMultiplier(ServerPlayer caster, double baseMultiplier) {
		if (caster == null) {
			return baseMultiplier;
		}
		MageArenaConfig root = ConfigManager.get();
		return ArcaneArmorRules.applyDamageMultiplier(
				baseMultiplier,
				rank(caster),
				root.armor.damageBonusPerRank,
				root.armor.maxDamageBonus,
				root.combat.damageMultiplierCap);
	}

	/** Applies live Arcane Rank spell area bonus (+2%/pt, max +40%). */
	public static double applyAreaMultiplier(ServerPlayer caster, double baseMultiplier) {
		if (caster == null) {
			return baseMultiplier;
		}
		MageArenaConfig.Armor cfg = ConfigManager.get().armor;
		return ArcaneArmorRules.applyAreaMultiplier(
				baseMultiplier,
				rank(caster),
				cfg.areaBonusPerRank,
				cfg.maxAreaBonus);
	}

	/** Current aura tier (0..4, stepping every 5 rank points). */
	public static int auraTier(ServerPlayer player) {
		return ArcaneArmorRules.auraTier(rank(player));
	}

	/** Periodic tick hook: refreshes cached rank and emits subtle rank-tiered armor aura particles. */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		MageArenaConfig root = ConfigManager.get();
		int tickCount = server.getTickCount();
		int auraInterval = Math.max(4, root.armor.auraIntervalTicks);
		boolean refreshNow = tickCount % 20 == 0;
		boolean emitAura = !root.accessibility.reduceMotion && (tickCount % auraInterval == 0);
		if (!refreshNow && !emitAura) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			int current = refreshNow ? refresh(player) : rank(player);
			if (!emitAura || current < ArcaneArmorRules.AURA_RANK_STEP) {
				continue;
			}
			if (player.level() instanceof ServerLevel sl && !player.isSpectator()) {
				emitAuraParticles(sl, player, ArcaneArmorRules.auraTier(current));
			}
		}
	}

	private static void emitAuraParticles(ServerLevel level, ServerPlayer player, int auraTier) {
		double x = player.getX();
		double y = player.getY() + player.getBbHeight() * 0.55;
		double z = player.getZ();
		switch (auraTier) {
			case 1 -> level.sendParticles(ParticleTypes.ENCHANT, x, y, z, 3, 0.35, 0.45, 0.35, 0.02);
			case 2 -> {
				level.sendParticles(AURA_DUST_T2, x, y, z, 4, 0.40, 0.50, 0.40, 0.01);
				level.sendParticles(ParticleTypes.ENCHANT, x, y, z, 2, 0.35, 0.45, 0.35, 0.02);
			}
			case 3 -> {
				level.sendParticles(AURA_DUST_T3, x, y, z, 5, 0.45, 0.55, 0.45, 0.01);
				level.sendParticles(ParticleTypes.END_ROD, x, y, z, 2, 0.35, 0.50, 0.35, 0.01);
			}
			default -> {
				level.sendParticles(AURA_DUST_T4, x, y, z, 6, 0.48, 0.60, 0.48, 0.02);
				level.sendParticles(ParticleTypes.END_ROD, x, y, z, 3, 0.40, 0.55, 0.40, 0.02);
			}
		}
	}

	public static EquipmentSlot[] armorSlots() {
		return ARMOR_SLOTS;
	}
}
