//? if <1.21.11 {
package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The old client applies a 0.2 input multiplier and forbids sprinting during item use.
 * Ignore that restriction only while the synced shadow transformation is active.
 * Keep actual item-use state unchanged for the server hold/release logic.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ShadowStepMovementMixin {
    @Redirect(method = {"tickMovement", "canStartSprinting"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"),
        require = 2)
    private boolean scythes$slowOnlyOutsideShadowStep(ClientPlayerEntity player) {
        return player.isUsingItem() && !((ShadowFlags) player).scythes$shadowStep();
    }
}
//? }
