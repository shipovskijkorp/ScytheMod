package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.client.GuardianLightSources;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public abstract class GuardianClientLightMixin {
    @Unique private int scythes$guardianLightTick;

    @Inject(method = "tickEntities", at = @At("TAIL"))
    private void scythes$moveGuardianLights(CallbackInfo ci) {
        // Update at 10 Hz. Refresh periodically because a server light packet can replace client light data.
        int tick = ++scythes$guardianLightTick;
        if ((tick & 1) != 0) return;
        ClientWorld world = (ClientWorld)(Object)this;
        if (!(world.getLightingProvider().get(LightType.BLOCK) instanceof GuardianLightSources sources)) return;
        Set<Long> positions = new HashSet<>();
        for (Entity entity : world.getEntities()) {
            if (entity instanceof ShadowEntity guardian && guardian.isLight() && guardian.isAlive() && !guardian.isRemoved()) {
                positions.add(BlockPos.ofFloored(guardian.getX(), guardian.getY() + .95, guardian.getZ()).asLong());
            }
        }
        sources.scythes$updateGuardianLights(positions, tick % 10 == 0);
    }
}
