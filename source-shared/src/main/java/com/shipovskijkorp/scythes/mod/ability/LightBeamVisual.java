package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.mixin.LightBeamDisplayAccessor;
import com.shipovskijkorp.scythes.mod.util.LightBeamMarker;
import com.shipovskijkorp.scythes.mod.mixin.LightBeamBlockAccessor;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.EntityType;
import net.minecraft.text.Text;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A single transient, tracked display supplies the exact ray transform.
 * Its marker makes the modded client use the normal animated beacon renderer.
 * The display has no collision, light placement or persistent world state.
 */
final class LightBeamVisual {
    private Part part;

    void update(ServerWorld world,Vec3d start,Vec3d direction,double rayLength,int ticks) {
        double near=Math.min(.55,rayLength*.4), length=Math.max(0,rayLength-near);
        if(length<.015){close();return;}
        boolean newPart=part==null||part.isRemoved();
        if(newPart){
            part=new Part(world);
            part.setCustomName(Text.literal(LightBeamMarker.NAME));
            part.setCustomNameVisible(false);
            // The vanilla display render state must retain a non-empty model.
            ((LightBeamBlockAccessor)(Object)part).scythes$beamBlock(Blocks.WHITE_CONCRETE.getDefaultState());
            LightBeamDisplayAccessor access=(LightBeamDisplayAccessor)(Object)part;
            access.scythes$beamBrightness(new Brightness(15,15));
            access.scythes$beamInterpolation(1);
        }
        Vec3d origin=start.add(direction.multiply(near));
        part.setPosition(origin.x,origin.y,origin.z);
        Quaternionf aim=new Quaternionf().rotationTo(0f,1f,0f,(float)direction.x,(float)direction.y,(float)direction.z);
        LightBeamDisplayAccessor access=(LightBeamDisplayAccessor)(Object)part;
        access.scythes$beamInterpolationStart(0);
        access.scythes$beamTransform(new AffineTransformation(new Vector3f(),aim,new Vector3f(1,(float)length,1),new Quaternionf()));
        part.refreshed=world.getTime();
        if(newPart&&!world.spawnEntity(part)){part.discard();part=null;}
    }

    void close() {
        if(part!=null)part.discard();
        part=null;
    }

    private static final class Part extends DisplayEntity.BlockDisplayEntity {
        private final ServerWorld world;
        private long refreshed;
        Part(ServerWorld world){super(EntityType.BLOCK_DISPLAY,world);this.world=world;setInvulnerable(true);setNoGravity(true);}
        @Override public boolean shouldSave(){return false;}
        @Override public void tick(){super.tick();if(world.getTime()-refreshed>4)discard();}
    }
}
