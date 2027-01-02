package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.mixin.LightBeamDisplayAccessor;
import com.shipovskijkorp.scythes.mod.mixin.LightBeamBlockAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Tracked, full-bright vanilla display geometry. The server ray defines its exact segment.
 * Both perspective modes and remote players use the normal display-entity renderer.
 * These are transient non-saving entities; they never participate in hit detection.
 */
final class LightBeamVisual {
    private final Part[] parts=new Part[6];

    void update(ServerLevel world,Vec3 start,Vec3 direction,double rayLength,int ticks) {
        // Leave the near clip plane clear in first person while retaining the actual ray axis.
        double near=Math.min(.55,rayLength*.4), length=Math.max(0,rayLength-near);
        if(length<.015){close();return;}
        Quaternionf aim=new Quaternionf().rotationTo(0f,0f,1f,(float)direction.x,(float)direction.y,(float)direction.z);
        float phase=ticks*.55f;
        float core=.065f+(float)Math.sin(phase)*.012f;
        float fin=.18f+(float)Math.sin(phase)*.025f;
        // White core; two narrow golden fins rotate continuously about its axis.
        put(0,world,start,direction,aim,near,length,core,core,0,false);
        put(1,world,start,direction,aim,near,length,fin,.025f,phase*.24f,true);
        put(2,world,start,direction,aim,near,length,fin,.025f,phase*.24f+(float)Math.PI*.5f,true);
        // Gold packets travel toward the impact point and shrink at the block boundary.
        for(int i=0;i<3;i++){
            double travel=((ticks*.075+i/3.0)%1.0)*length;
            double size=Math.min(.75,length-travel);
            float width=(.15f+(float)Math.sin(phase+i)*.025f)*(float)Math.min(1,.6+travel);
            put(i+3,world,start,direction,aim,near+travel,size,width,width,phase+i,true);
        }
    }

    private void put(int slot,ServerLevel world,Vec3 start,Vec3 direction,Quaternionf aim,
                     double offset,double length,float width,float height,float spin,boolean gold) {
        if(length<.015){if(parts[slot]!=null)parts[slot].discard();parts[slot]=null;return;}
        Part part=parts[slot];
        boolean newPart=part==null||part.isRemoved();
        if(newPart){
            part=new Part(world);
            ((LightBeamBlockAccessor)(Object)part).scythes$beamBlock((gold?Blocks.GOLD_BLOCK:BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_concrete"))).defaultBlockState());
            LightBeamDisplayAccessor access=(LightBeamDisplayAccessor)(Object)part;
            access.scythes$beamBrightness(new Brightness(15,15));
            access.scythes$beamInterpolation(1);
        }
        Vec3 origin=start.add(direction.scale(offset));
        part.setPos(origin.x,origin.y,origin.z);
        Quaternionf rotation=new Quaternionf(aim).rotateZ(spin);
        Vector3f translation=rotation.transform(new Vector3f(-width*.5f,-height*.5f,0));
        LightBeamDisplayAccessor access=(LightBeamDisplayAccessor)(Object)part;
        access.scythes$beamInterpolationStart(0);
        access.scythes$beamTransform(new Transformation(translation,rotation,new Vector3f(width,height,(float)length),new Quaternionf()));
        part.refreshed=world.getGameTime();
        if(newPart){
            if(!world.addFreshEntity(part)){part.discard();return;}
            parts[slot]=part;
        }
    }

    void close() {
        for(int i=0;i<parts.length;i++){if(parts[i]!=null)parts[i].discard();parts[i]=null;}
    }

    private static final class Part extends Display.BlockDisplay {
        private final ServerLevel world;
        private long refreshed;
        Part(ServerLevel world){super(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("block_display")),world);this.world=world;setNoGravity(true);}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public void tick(){super.tick();if(world.getGameTime()-refreshed>4)discard();}
    }
}
