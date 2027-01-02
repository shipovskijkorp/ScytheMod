package com.shipovskijkorp.scythes.mod.mixin;

import net.minecraft.world.entity.Display;
import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface LightBeamDisplayAccessor {
    @Invoker("setTransformation") void scythes$beamTransform(Transformation transformation);
    @Invoker("setTransformationInterpolationDuration") void scythes$beamInterpolation(int ticks);
    @Invoker("setTransformationInterpolationDelay") void scythes$beamInterpolationStart(int ticks);
    @Invoker("setBrightnessOverride") void scythes$beamBrightness(Brightness brightness);
}
