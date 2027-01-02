//? if >=1.21.11 {
package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.LightBeamMarker;
import net.minecraft.client.render.entity.state.BlockDisplayEntityRenderState;
import org.spongepowered.asm.mixin.*;
@Mixin(BlockDisplayEntityRenderState.class)
public abstract class LightBeamRenderStateMixin implements LightBeamMarker {
    @Unique private boolean scythes$lightBeam;
    public boolean scythes$isLightBeam(){return scythes$lightBeam;}
    public void scythes$setLightBeam(boolean beam){scythes$lightBeam=beam;}
}
//? }
