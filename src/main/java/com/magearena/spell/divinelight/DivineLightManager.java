package com.magearena.spell.divinelight;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative Divine Light logic (S09, spec 05.2 / 06).
 *
 * <p>A pillar of golden light descends onto the target area. Every non-undead living entity inside
 * (including enemies — intentional) heals by the configured amount. Undead entities take
 * {@code mage_arena:magic_light} damage instead (respecting PvP rules). The caster is blinded
 * briefly by the brilliance. Each entity is processed at most once per cast.
 */
public final class DivineLightManager {
	private DivineLightManager() {
	}

	public static Vec3 resolveCenter(ServerPlayer caster, MageArenaConfig.DivineLight cfg) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double range = Math.max(1.0, cfg.targetRange);
		Vec3 end = eye.add(look.scale(range));
		BlockHitResult hit = ((ServerLevel) caster.level()).clip(
				new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return hit.getLocation();
		}
		return caster.position();
	}

	public static int cast(ServerPlayer caster, SpellLevel level) {
		return castAt((ServerLevel) caster.level(), caster, resolveCenter(caster, ConfigManager.get().spells.divineLight), level);
	}

	public static int castAt(ServerLevel world, ServerPlayer caster, Vec3 center, SpellLevel level) {
		MageArenaConfig config = ConfigManager.get();
		MageArenaConfig.DivineLight cfg = config.spells.divineLight;
		double radius = DivineLightMath.radius(level, cfg);
		double skyHeight = Math.max(4.0, cfg.skyBeamHeight);
		float heal = (float) DivineLightMath.healAmount(cfg);
		float undeadDmg = (float) DivineLightMath.undeadDamage(cfg, level, config.spells.levels,
				config.combat.damageMultiplierCap);

		AABB column = new AABB(
				center.x - radius, center.y - 2.0, center.z - radius,
				center.x + radius, center.y + skyHeight, center.z + radius);
		List<LivingEntity> candidates = world.getEntitiesOfClass(LivingEntity.class, column,
				e -> e.isAlive() && !e.isSpectator());

		Set<UUID> processed = new HashSet<>();
		DamageSource lightDamage = SpellDamage.source(world, SpellDamage.MAGIC_LIGHT, caster);
		int affected = 0;

		for (LivingEntity entity : candidates) {
			if (!processed.add(entity.getUUID())) {
				continue;
			}
			double dx = entity.getX() - center.x;
			double dz = entity.getZ() - center.z;
			double dy = entity.getY() - center.y;
			if (!DivineLightMath.isInsideColumn(dx, dz, dy, radius, skyHeight)) {
				continue;
			}
			if (SpellRules.isUndead(entity)) {
				if (SpellRules.mayDamage(world, entity) && undeadDmg > 0.0F) {
					entity.hurtServer(world, lightDamage, undeadDmg);
					affected++;
				}
			} else if (heal > 0.0F) {
				entity.heal(heal);
				affected++;
			}
		}

		// Blind the caster for the configured duration (spec 05.2: 2 s).
		int blindTicks = DivineLightMath.blindTicks(cfg);
		if (caster != null && caster.isAlive() && blindTicks > 0) {
			caster.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindTicks, 0));
		}

		FxSync.sendDivineLightBeam(world, level.number(), center, radius, skyHeight);
		return affected;
	}
}
