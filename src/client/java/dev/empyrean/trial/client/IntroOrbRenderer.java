package dev.empyrean.trial.client;

import dev.empyrean.trial.IntroChamber;
import dev.empyrean.trial.TrialMod;

import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class IntroOrbRenderer {
    private static final int FULL_LIGHT=0xf000f0;
    private static final int NO_OVERLAY=655360;
    private static final float BACKDROP_DISTANCE=56f;
    private static final int ATLAS_WIDTH=128, ATLAS_HEIGHT=64;

    private record Face(int[] corners,float nx,float ny,float nz) {}
    private static final Face[] FACES={
        new Face(new int[]{2,0,4,6},-1,0,0),
        new Face(new int[]{3,1,0,2},0,0,-1),
        new Face(new int[]{7,5,1,3},1,0,0),
        new Face(new int[]{6,4,5,7},0,0,1),
        new Face(new int[]{2,6,7,3},0,1,0),
        new Face(new int[]{4,0,1,5},0,-1,0)
    };

    private record BoxUV(int u,int v,int width,int height,int depth) {
        int[][] faces() {
            return new int[][]{
                {u,v+depth,depth,height},
                {u+depth,v+depth,width,height},
                {u+depth+width,v+depth,depth,height},
                {u+depth+width+depth,v+depth,width,height},
                {u+depth,v,width,depth},
                {u+depth+width,v,width,depth}
            };
        }
    }

    private static final int[][] CORE=new BoxUV(0,0,16,16,16).faces();
    private static final int[][] AURA=new BoxUV(64,0,16,16,16).faces();
    private static final int[][] BEAM=new BoxUV(0,36,16,2,2).faces();
    private static final int[][] SPARK=new BoxUV(48,36,3,3,3).faces();

    private IntroOrbRenderer() {}

    static void render(WorldRenderContext context) {
        if(!TrialClient.introActive() || context.matrixStack()==null || context.consumers()==null)return;
        var player=MinecraftClient.getInstance().player;
        if(player==null)return;
        double lane=IntroChamber.laneFor(player.getX());
        if(!IntroChamber.contains(player,lane))return;

        var stack=context.matrixStack();
        stack.push();
        try {
            stack.multiply(context.camera().getRotation());
            var cutout=context.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(TrialMod.id("textures/effect/intro_light.png")));
            drawBackdrop(cutout,stack.peek().getPositionMatrix(),context.projectionMatrix());
        } finally {
            stack.pop();
        }

        var material=TrialMod.id("textures/effect/intro_cube.png");
        var camera=context.camera().getPos();
        double time=(context.world().getTime()+context.tickCounter().getTickDelta(false))/20d;
        double height=IntroChamber.ORB_Y+.13*Math.sin(time*1.45);
        stack.push();
        try {
            stack.translate(IntroChamber.centerX(lane)-camera.x,height-camera.y,
                IntroChamber.ORB_Z-camera.z);
            var matrix=stack.peek().getPositionMatrix();
            var solid=context.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(material));
            drawScene(solid,()->context.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(material)),matrix,time);

        } finally {
            stack.pop();
        }
    }

    private static void drawBackdrop(VertexConsumer out,Matrix4f matrix,Matrix4f projection) {

        float width=1.42f*BACKDROP_DISTANCE/Math.max(.1f,Math.abs(projection.m00()));
        float height=1.42f*BACKDROP_DISTANCE/Math.max(.1f,Math.abs(projection.m11()));
        for(int i=0;i<4;i++) {
            float x=i<2?-width:width, y=i==0||i==3?height:-height;
            vertex(out,matrix,x,y,-BACKDROP_DISTANCE,.5f,.5f,0,255,0,0,1);
        }
    }

    static void drawScene(VertexConsumer solid,Supplier<VertexConsumer> glowBuffer,Matrix4f matrix,double time) {
        var spin=new Quaternionf().rotateY((float)(time*.77)).rotateX(.42f).rotateZ(.24f+(float)(time*.39));
        float size=.74f+.032f*(float)Math.sin(time*2.2);
        box(solid,new Matrix4f(matrix).rotate(spin),spin,size,size,size,CORE,0xffffff,255);

        var glow=glowBuffer.get();
        float aura=size*1.19f;
        box(glow,new Matrix4f(matrix).rotate(spin),spin,aura,aura,aura,AURA,0xffffff,162);
        var close=new Quaternionf().rotateY(.38f).rotateX(.22f).rotateZ((float)(time*.57));
        var outer=new Quaternionf().rotateY(-.42f).rotateX(-.48f).rotateZ((float)(-.42*time+.69));
        squareFrame(glow,matrix,close,1.39f,.067f,0xfff4bb,250);
        squareFrame(glow,matrix,outer,1.78f,.052f,0xffcf83,212);
        drawSparks(glow,matrix,close,outer,time);
    }

    private static void squareFrame(VertexConsumer out,Matrix4f matrix,Quaternionf rotation,
            float radius,float thickness,int tint,int alpha) {
        var base=new Matrix4f(matrix).rotate(rotation);
        for(int edge=0;edge<4;edge++) {
            float angle=(float)(edge*Math.PI/2);
            var orientation=new Quaternionf(rotation).rotateZ(angle);
            var arm=new Matrix4f(base).rotateZ(angle).translate(0,radius,0);
            float length=radius+(edge%2==0?thickness:-thickness);
            box(out,arm,orientation,length,thickness,thickness*.68f,BEAM,tint,alpha);
        }
    }

    private static void drawSparks(VertexConsumer out,Matrix4f matrix,Quaternionf close,Quaternionf outer,double time) {
        for(int i=0;i<14;i++) {
            double p=(i*.71+time*(i%2==0?.53:.35))%4;
            int edge=(int)p;
            float radius=(i%2==0?1.49f:1.99f)+.09f*(float)Math.sin(i*2.5+time*1.6);
            var position=new Vector3f((float)(2*(p-edge)-1)*radius,radius,
                .18f*(float)Math.sin(i*1.82+time*1.4)).rotateZ((float)(edge*Math.PI/2));
            (i%2==0?close:outer).transform(position);
            float flicker=(float)(.5+.5*Math.sin(i*2.42+time*2.3));
            float size=.026f+.034f*flicker;
            var spin=new Quaternionf().rotateXYZ(.69f+i*.37f,(float)(time*.58+i),i*.48f);
            box(out,new Matrix4f(matrix).translate(position).rotate(spin),spin,size,size,size,SPARK,0xffecae,
                117+(int)(120*flicker));
        }
    }

    private static void box(VertexConsumer out,Matrix4f matrix,Quaternionf rotation,
            float hx,float hy,float hz,int[][] uv,int tint,int alpha) {
        var normal=new Vector3f();
        for(int i=0;i<FACES.length;i++) {
            var face=FACES[i];
            rotation.transform(normal.set(face.nx,face.ny,face.nz));
            var region=uv[i];
            for(int k=0;k<4;k++) {
                int corner=face.corners[k];
                float u=(region[0]+(k>=2?region[2]-.02f:.02f))/ATLAS_WIDTH;
                float v=(region[1]+(k==1||k==2?region[3]-.02f:.02f))/ATLAS_HEIGHT;
                vertex(out,matrix,(corner&1)==0?-hx:hx,(corner&2)==0?-hy:hy,(corner&4)==0?-hz:hz,
                    u,v,tint,alpha,normal.x,normal.y,normal.z);
            }
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f matrix,float x,float y,float z,float u,float v,
            int rgb,int alpha,float nx,float ny,float nz) {
        out.vertex(matrix,x,y,z).color(rgb>>16&255,rgb>>8&255,rgb&255,alpha)
            .texture(u,v).overlay(NO_OVERLAY).light(FULL_LIGHT).normal(nx,ny,nz);
    }
}
