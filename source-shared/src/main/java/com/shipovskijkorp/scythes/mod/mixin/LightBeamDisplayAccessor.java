package com.shipovskijkorp.scythes.mod.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.entity.decoration.Brightness;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.class)
public interface LightBeamDisplayAccessor {
    @Invoker("setTransformation") void scythes$beamTransform(AffineTransformation transformation);
    @Invoker("setInterpolationDuration") void scythes$beamInterpolation(int ticks);
    @Invoker("setStartInterpolation") void scythes$beamInterpolationStart(int ticks);
    @Invoker("setBrightness") void scythes$beamBrightness(Brightness brightness);
}
