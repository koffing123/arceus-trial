package dev.empyrean.trial.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import dev.empyrean.trial.TrialMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class FlutePerformance {
    private static final int LIGHT=LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final int OVERLAY=OverlayTexture.DEFAULT_UV;
    private final ItemStack flute=new ItemStack(TrialMod.fluteItem());
    private static final Vector3f KEY_LIGHT=new Vector3f(-.38f,.74f,.59f).normalize();
    private static final Vector3f FILL_LIGHT=new Vector3f(.75f,.31f,-.58f).normalize();
    private final long started=Util.getMeasuringTimeMs();
    private PlayerEntityModel<AbstractClientPlayerEntity> model;
    private boolean slim;
    private long played=-10000;
    private int octave;

    void sound(int note,long now){
        played=now;
        octave=1-note/8;
    }

    void draw(DrawContext d,int width,int height){
        var client=MinecraftClient.getInstance();
        var player=client.player;
        if(player==null)return;
        var skin=player.getSkinTextures();
        boolean narrow=skin.model()==SkinTextures.Model.SLIM;
        if(model==null || narrow!=slim){
            slim=narrow;
            model=new PlayerEntityModel<>(client.getEntityModelLoader().getModelPart(
                slim?EntityModelLayers.PLAYER_SLIM:EntityModelLayers.PLAYER),slim);
            for(var arm:new ModelPart[]{model.leftArm,model.rightArm,model.leftSleeve,model.rightSleeve})
                arm.setPivot(0,0,0);
        }

        long now=Util.getMeasuringTimeMs();
        float time=(now-started)*.001f;
        float breath=(float)Math.sin(time*2.4);
        float age=(now-played)*.001f;
        float accent=age>=.52f?0:(float)(Math.sin(age*6.04)*Math.exp(-age*3.1));
        float raise=Math.clamp(time/.48f,0,1);
        float rest=1-raise*raise*(3-2*raise);
        float sway=(float)Math.sin(time*1.4f);
        var mouth=new Vector3f(1.45f+sway*.045f,4.47f+rest*5f+breath*.05f,-7.3f);
        var angle=new Quaternionf().rotationYXZ(.61f+sway*.009f,-2.19f+breath*.008f
            -accent*(.048f+.016f*octave)+rest*.42f,0);

        d.draw();
        var previousProjection=new Matrix4f(RenderSystem.getProjectionMatrix());
        var previousSorter=RenderSystem.getVertexSorting();
        var view=RenderSystem.getModelViewStack();
        float aspect=width/(float)height;
        float fit=Math.min(1f,aspect*9f/16f);
        var projection=new Matrix4f().translation(-.34f,.02f,-.045f)
            .scale(fit,fit,.03f).perspective((float)Math.toRadians(60),aspect,1,48);
        var m=d.getMatrices();
        m.push();
        view.pushMatrix();
        try{
            view.identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection,VertexSorter.BY_DISTANCE);
            RenderSystem.setShaderLights(KEY_LIGHT,FILL_LIGHT);
            m.scale(16,-16,16);
            var vc=d.getVertexConsumers().getBuffer(RenderLayer.getEntityCutoutNoCull(skin.texture()));
            arm(m,vc,player,-1,mouth,angle,9.1f-accent*.14f);
            arm(m,vc,player,1,mouth,angle,6.25f+accent*.16f);
            m.translate(mouth.x/16,mouth.y/16,mouth.z/16);
            m.multiply(angle);
            m.multiply(new Quaternionf().rotationY(breath*.024f-accent*.045f));
            m.scale(.76f,-.76f,.76f);
            m.translate((8f-7.43f)/16,(8f-21.02f)/16,0);
            client.getItemRenderer().renderItem(flute,ModelTransformationMode.NONE,LIGHT,OVERLAY,
                m,d.getVertexConsumers(),client.world,0);
            d.draw();
        }finally{
            m.pop();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(previousProjection,previousSorter);
            DiffuseLighting.enableGuiDepthLighting();
        }
    }

    private void arm(MatrixStack m,VertexConsumer vc,AbstractClientPlayerEntity player,int side,
                     Vector3f mouth,Quaternionf angle,float grip){
        var shoulder=new Vector3f(side*7,8,-3);
        float offset=side*(slim?1.7f:2.15f);
        var delta=new Vector3f(offset,grip,side>0?2.18f:2.04f).rotate(angle).add(mouth).sub(shoulder);
        float yaw=(float)Math.atan2(-delta.x,-delta.z);
        float pitch=(float)-Math.atan2(Math.hypot(delta.x,delta.z),delta.y);
        m.push();
        m.translate(shoulder.x/16,shoulder.y/16,shoulder.z/16);
        m.multiply(new Quaternionf().rotationYXZ(yaw,pitch,0));
        m.scale(1,delta.length()/(slim?9.5f:10f),1);
        m.translate(side*(slim?.5f:1f)/16,0,0);
        (side<0?model.leftArm:model.rightArm).render(m,vc,LIGHT,OVERLAY);
        if(player.isPartVisible(side<0?PlayerModelPart.LEFT_SLEEVE:PlayerModelPart.RIGHT_SLEEVE))
            (side<0?model.leftSleeve:model.rightSleeve).render(m,vc,LIGHT,OVERLAY);
        m.pop();
    }
}
