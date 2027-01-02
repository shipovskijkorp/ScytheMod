package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.client.GuardianLightSources;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockLightEngine.class)
public abstract class GuardianBlockLightMixin implements GuardianLightSources {
    @Unique private Set<Long> scythes$guardianSources = Set.of();

    @Inject(method = "getEmission", at = @At("RETURN"), cancellable = true)
    private void scythes$guardianEmission(long position, BlockState state, CallbackInfoReturnable<Integer> cir) {
        if (scythes$guardianSources.contains(position)) {
            cir.setReturnValue(Math.max(cir.getReturnValue(), LIGHT_LEVEL));
        }
    }

    @Override public void scythes$updateGuardianLights(Set<Long> positions, boolean refresh) {
        if (!refresh && positions.equals(scythes$guardianSources)) return;
        Set<Long> changed = new HashSet<>(scythes$guardianSources);
        changed.removeAll(positions);
        for (long position : positions) {
            if (refresh || !scythes$guardianSources.contains(position)) changed.add(position);
        }
        // Publish the new emitters before queuing vanilla light propagation and removal.
        scythes$guardianSources = Set.copyOf(positions);
        BlockLightEngine provider = (BlockLightEngine)(Object)this;
        for (long position : changed) provider.checkBlock(BlockPos.of(position));
    }
}
