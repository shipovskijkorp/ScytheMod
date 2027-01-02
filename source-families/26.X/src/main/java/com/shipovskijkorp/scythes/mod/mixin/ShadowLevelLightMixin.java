package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.ShadowRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Level.class)
public abstract class ShadowLevelLightMixin {
    // Override the inherited interface default without changing saved light arrays.
    public int getRawBrightness(BlockPos pos,int ambientDarkness){
        Level world=(Level)(Object)this;
        return ShadowAbilities.modifyLight(world,pos,world.getLightEngine().getRawBrightness(pos,ambientDarkness));
    }
    public int getBrightness(LightLayer layer,BlockPos pos){
        Level world=(Level)(Object)this;
        int value=world.getLightEngine().getLayerListener(layer).getLightValue(pos);
        return layer==LightLayer.BLOCK?ShadowAbilities.modifyLight(world,pos,value):value;
    }
}
