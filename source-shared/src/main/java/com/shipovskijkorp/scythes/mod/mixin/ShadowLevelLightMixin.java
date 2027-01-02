package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import org.spongepowered.asm.mixin.Mixin;

// These methods override inherited default light accessors, without mutating chunks.
@Mixin(World.class)
public abstract class ShadowLevelLightMixin {
    public int getBaseLightLevel(BlockPos pos,int ambientDarkness){
        World world=(World)(Object)this;
        return ShadowAbilities.modifyLight(world,pos,world.getLightingProvider().getLight(pos,ambientDarkness));
    }
    public int getLightLevel(LightType type,BlockPos pos){
        World world=(World)(Object)this;
        int value=world.getLightingProvider().get(type).getLightLevel(pos);
        return type==LightType.BLOCK?ShadowAbilities.modifyLight(world,pos,value):value;
    }
}
