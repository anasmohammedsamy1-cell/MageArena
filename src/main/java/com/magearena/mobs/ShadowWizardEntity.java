package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Shadow Wizard (52 HP, armor 4, spec 10): casts Fire Ball, Magic Missile, Freeze and Blinks away. Drops Mana Dust. */
public class ShadowWizardEntity extends AbstractWizardMob {
	public ShadowWizardEntity(EntityType<? extends ShadowWizardEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		var cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.shadowWizardHp)
				.add(Attributes.ARMOR, cfg.shadowWizardArmor)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.15)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ATTACK_DAMAGE, 3.0);
	}
}
