package com.shipovskijkorp.scythes.mod.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.block.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.BlockDisplayEntity.class)
public interface LightBeamBlockAccessor {
    @Invoker("setBlockState") void scythes$beamBlock(BlockState state);
}
