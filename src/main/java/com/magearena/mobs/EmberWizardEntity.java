package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * Ember Wizard (72 HP, armor 6, spec 06 & 10): Nether Lava Castle spellcaster variant.
 * Fire-resistant by its own definition (NOT added to #mage_arena:nether_mobs).
 */
public class EmberWizardEntity extends AbstractWizardMob {
	public EmberWizardEntity(EntityType<? extends EmberWizardEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		var cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.emberWizardHp)
				.add(Attributes.ARMOR, cfg.emberWizardArmor)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.FOLLOW_RANGE, 26.0)
				.add(Attributes.ATTACK_DAMAGE, 4.0);
	}

	@Override
	protected int spellCastLevel() {
		return 2;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FIRE)) {
			this.clearFire();
			level.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.45F, 1.3F);
			return false;
		}
		return super.hurtServer(level, source, amount);
	}
}
