package com.shipovskijkorp.scythes.mod.client;
import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
//? if >=1.21.11 {
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
public final class ShadowRenderer extends BipedEntityRenderer<ShadowEntity,BipedEntityRenderState,BipedEntityModel<BipedEntityRenderState>> {
    private final boolean light;
    public ShadowRenderer(EntityRendererFactory.Context context){this(context,false);}
    public ShadowRenderer(EntityRendererFactory.Context context,boolean light){super(context,new BipedEntityModel<>(context.getPart(EntityModelLayers.PLAYER)),.4f);this.light=light;}
    @Override public BipedEntityRenderState createRenderState(){return new BipedEntityRenderState();}
    @Override public Identifier getTexture(BipedEntityRenderState state){return ScytheMod.id(light?"textures/entity/light_guardian.png":"textures/entity/shadow.png");}
//? } else {
public final class ShadowRenderer extends BipedEntityRenderer<ShadowEntity,BipedEntityModel<ShadowEntity>> {
    private final boolean light;
    public ShadowRenderer(EntityRendererFactory.Context context){this(context,false);}
    public ShadowRenderer(EntityRendererFactory.Context context,boolean light){super(context,new BipedEntityModel<>(context.getPart(EntityModelLayers.PLAYER)),.4f);this.light=light;}
    @Override public Identifier getTexture(ShadowEntity entity){
//? if >=1.21.1 {
        return ScytheMod.id(light?"textures/entity/light_guardian.png":"textures/entity/shadow.png");
//? } else {
        return new Identifier(ScytheMod.MOD_ID,light?"textures/entity/light_guardian.png":"textures/entity/shadow.png");
//? }
    }
//? }
    @Override protected int getBlockLight(ShadowEntity entity,BlockPos pos){return light?Math.max(GuardianLightSources.LIGHT_LEVEL,super.getBlockLight(entity,pos)):super.getBlockLight(entity,pos);}
}
