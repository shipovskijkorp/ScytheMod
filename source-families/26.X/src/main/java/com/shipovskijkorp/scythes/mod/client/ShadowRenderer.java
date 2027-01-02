package com.shipovskijkorp.scythes.mod.client;
import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public final class ShadowRenderer extends HumanoidMobRenderer<ShadowEntity,HumanoidRenderState,HumanoidModel<HumanoidRenderState>> {
    private final boolean light;
    public ShadowRenderer(EntityRendererProvider.Context context){this(context,false);}
    public ShadowRenderer(EntityRendererProvider.Context context,boolean light){super(context,new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)),.4f);this.light=light;}
    @Override protected int getBlockLightLevel(ShadowEntity entity,net.minecraft.core.BlockPos pos){return light?Math.max(GuardianLightSources.LIGHT_LEVEL,super.getBlockLightLevel(entity,pos)):super.getBlockLightLevel(entity,pos);}
    @Override public HumanoidRenderState createRenderState(){return new HumanoidRenderState();}
    @Override public Identifier getTextureLocation(HumanoidRenderState state){return ScytheMod.id(light?"textures/entity/light_guardian.png":"textures/entity/shadow.png");}
}
