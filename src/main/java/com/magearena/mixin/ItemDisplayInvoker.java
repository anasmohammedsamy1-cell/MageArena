package com.magearena.mixin;

import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes {@link Display.ItemDisplay} setters so server-spawned Fire Ball 3D visuals can assign
 * their custom sculpted orb/ring item models cleanly.
 */
@Mixin(Display.ItemDisplay.class)
public interface ItemDisplayInvoker {
	@Invoker("setItemStack")
	void magearena$setItemStack(ItemStack stack);

	@Invoker("setItemTransform")
	void magearena$setItemTransform(ItemDisplayContext context);
}
