//? if >=1.21.11 {
package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.*;
@Mixin(LivingEntityRenderState.class)
public class ShadowRenderStateMixin implements ShadowFlags {
    @Unique private int scythes$shadow;
    public int scythes$shadowFlags(){return scythes$shadow;}
    public void scythes$setShadowFlags(int flags){scythes$shadow=flags;}
}
//? }
