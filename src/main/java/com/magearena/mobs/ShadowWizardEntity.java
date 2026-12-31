package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Shadow Wizard (40 HP, spec 10): casts Fire Ball, Magic Missile, Freeze and Blinks away. Drops Mana Dust. */
public class ShadowWizardEntity extends AbstractWizardMob {
	public ShadowWizardEntity(EntityType<? extends ShadowWizardEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, ConfigManager.get().mobs.shadowWizardHp)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ATTACK_DAMAGE, 3.0);
	}
}
