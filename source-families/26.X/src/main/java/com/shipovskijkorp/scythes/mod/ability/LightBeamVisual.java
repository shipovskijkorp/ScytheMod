package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.mixin.LightBeamDisplayAccessor;
import com.shipovskijkorp.scythes.mod.util.LightBeamMarker;
import com.shipovskijkorp.scythes.mod.mixin.LightBeamBlockAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A single transient, tracked display supplies the exact ray transform.
 * Its marker makes the modded client use the normal animated beacon renderer.
 * The display has no collision, light placement or persistent world state.
 */
final class LightBeamVisual {
    private Part part;

    void update(ServerLevel world,Vec3 start,Vec3 direction,double rayLength,int ticks) {
        double near=Math.min(.55,rayLength*.4), length=Math.max(0,rayLength-near);
        if(length<.015){close();return;}
        boolean newPart=part==null||part.isRemoved();
        if(newPart){
            part=new Part(world);
            part.setCustomName(Component.literal(LightBeamMarker.NAME));
            part.setCustomNameVisible(false);
            // The vanilla display render state must retain a non-empty model.
            ((LightBeamBlockAccessor)(Object)part).scythes$beamBlock(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_concrete")).defaultBlockState());
            LightBeamDisplayAccessor access=(LightBeamDisplayAccessor)(Object)part;
            access.scythes$beamBrightness(new Brightness(15,15));
            access.scythes$beamInterpolation(1);
        }
        Vec3 origin=start.add(direction.scale(near));
        part.setPos(origin.x,origin.y,origin.z);
        Quaternionf aim=new Quaternionf().rotationTo(0f,1f,0f,(float)direction.x,(float)direction.y,(float)direction.z);
        LightBeamDisplayAccessor access=(LightBeamDisplayAccessor)(Object)part;
        access.scythes$beamInterpolationStart(0);
        access.scythes$beamTransform(new Transformation(new Vector3f(),aim,new Vector3f(1,(float)length,1),new Quaternionf()));
        part.refreshed=world.getGameTime();
        if(newPart&&!world.addFreshEntity(part)){part.discard();part=null;}
    }

    void close() {
        if(part!=null)part.discard();
        part=null;
    }

    private static final class Part extends Display.BlockDisplay {
        private final ServerLevel world;
        private long refreshed;
        Part(ServerLevel world){super(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("block_display")),world);this.world=world;setNoGravity(true);}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public void tick(){super.tick();if(world.getGameTime()-refreshed>4)discard();}
    }
}
