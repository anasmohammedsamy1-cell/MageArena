package com.magearena.mixin;

import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes vanilla {@link Display} data setters so server-spawned Fire Ball 3D visuals can set
 * fullbright illumination, fixed orientation, and smooth 1-tick client interpolation without NBT.
 */
@Mixin(Display.class)
public interface DisplayInvoker {
	@Invoker("setTransformation")
	void magearena$setTransformation(Transformation transformation);

	@Invoker("setTransformationInterpolationDuration")
	void magearena$setTransformationInterpolationDuration(int duration);

	@Invoker("setTransformationInterpolationDelay")
	void magearena$setTransformationInterpolationDelay(int delay);

	@Invoker("setPosRotInterpolationDuration")
	void magearena$setPosRotInterpolationDuration(int duration);

	@Invoker("setBillboardConstraints")
	void magearena$setBillboardConstraints(Display.BillboardConstraints constraints);

	@Invoker("setBrightnessOverride")
	void magearena$setBrightnessOverride(Brightness brightness);
}
