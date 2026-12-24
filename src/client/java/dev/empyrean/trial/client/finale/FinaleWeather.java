package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.Finale;
import dev.empyrean.trial.finale.FlightPath;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import dev.empyrean.trial.finale.FlightPath.Point;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryStack;

public final class FinaleWeather {
    private static final Identifier STORM=Finale.id("textures/sky/overcast.png");
    private static final Identifier CLOUD_SEA=Finale.id("textures/sky/cloud_sea.png");
    private static final Identifier SOLAR_SKY=Finale.id("textures/sky/solar_orbit.png");
    private static final int COLUMNS=64, ROWS=32;
    private static final float RADIUS=18;
    private static final Matrix4f VIEW=new Matrix4f(), PROJECTION=new Matrix4f();
    private static VertexBuffer dome;
    private static boolean pending,flying,origin;

    private static float fade=1;
    private static Point camera;
    private static double second,launchX,launchY,launchZ;

    static void stage(WorldRenderContext ctx,boolean inFlight,double t,int center,double x,double y,double z) {
        VIEW.set(ctx.positionMatrix());
        PROJECTION.set(ctx.projectionMatrix());
        var eye=ctx.camera().getPos();
        camera=new Point(eye.x-center,eye.y,eye.z);
        second=t;
        flying=inFlight;
        launchX=x;
        launchY=y;
        launchZ=z;
        origin=false;
        fade=1;
        pending=true;
    }

    static void stageOrigin(WorldRenderContext ctx) {
        var player=MinecraftClient.getInstance().player;
        if(player==null)return;
        int center=(int)Math.floor((player.getX()+96)/192)*192;
        double time=(player.getWorld().getTime()+ctx.tickCounter().getTickDelta(false))/20d;
        stage(ctx,false,time,center,0,0,0);
        camera=camera.add(0,FlightPath.FLOOR-225,-23);
        origin=true;
        fade=dev.empyrean.trial.client.OriginCosmos.strength(ctx.tickCounter().getTickDelta(false));
    }

    public static void draw(){
        if(!pending)return;
        pending=false;
        if(!FinaleClient.customWeather() && !(origin && fade>.003f))return;
        if(dome==null)dome=buildDome();
        var main=MinecraftClient.getInstance().getFramebuffer();
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean mask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean red,green,blue,alpha;
        try(var state=MemoryStack.stackPush()){
            var writeMask=state.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK,writeMask);
            red=writeMask.get(0)!=0;
            green=writeMask.get(1)!=0;
            blue=writeMask.get(2)!=0;
            alpha=writeMask.get(3)!=0;
        }
        int compare=GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        int texture=RenderSystem.getShaderTexture(0);
        float[] color=RenderSystem.getShaderColor().clone();

        main.beginWrite(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_EQUAL);
        GL11.glDepthRange(1,1);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        float lightning=FinaleStorm.flash(flying,origin?second%43:second);
        RenderSystem.setShaderColor(1+lightning*.62f,1+lightning*.68f,1+lightning*.78f,fade);
        if(fade<1){
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.colorMask(red,green,blue,false);
        }
        boolean above=flying&&second>=FlightPath.CLOUDS;
        double flightTime=origin?FlightPath.CATCH+.6:flying?second:-1;
        boolean orbit=FinaleClient.solarOrbit();
        RenderSystem.setShaderTexture(0,orbit?SOLAR_SKY:above?CLOUD_SEA:STORM);
        try {
            dome.bind();
            dome.draw(VIEW,PROJECTION,GameRenderer.getPositionTexProgram());
            GL11.glDepthRange(0,1);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            if(orbit){
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                FinaleClient.drawSolarAfterSky(VIEW,PROJECTION,camera);
                return;
            }
            RenderSystem.enableCull();

            RenderSystem.colorMask(false,false,false,false);
            RenderSystem.depthMask(true);
            FinaleClouds.banks(VIEW,PROJECTION,camera,flightTime,above);
            RenderSystem.colorMask(red,green,blue,alpha);
            RenderSystem.depthFunc(GL11.GL_EQUAL);
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            FinaleClouds.banks(VIEW,PROJECTION,camera,flightTime,above);

            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableCull();
            if(!origin){
                FinaleClouds.wisps(VIEW,PROJECTION,camera,flightTime,launchX,launchY,launchZ);
                FinaleStorm.rain(VIEW,PROJECTION,camera,second,FinaleStorm.rainStrength(flying,second));
            }else{
                FinaleStorm.rain(VIEW,PROJECTION,camera,second,.76f*fade);
            }
            FinaleClient.drawSolarAfterSky(VIEW,PROJECTION,camera);
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderTexture(0,texture);
            RenderSystem.setShaderColor(color[0],color[1],color[2],color[3]);
            GL11.glDepthRange(0,1);
            RenderSystem.depthFunc(compare);
            RenderSystem.depthMask(mask);
            RenderSystem.colorMask(red,green,blue,alpha);
            if(!depth)RenderSystem.disableDepthTest();
            if(blend)RenderSystem.enableBlend();else RenderSystem.disableBlend();
            if(cull)RenderSystem.enableCull();else RenderSystem.disableCull();
        }
    }

    private static VertexBuffer buildDome(){
        var vertices=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        for(int j=0;j<ROWS;j++) for(int i=0;i<COLUMNS;i++) {
            vertex(vertices,i,j);
            vertex(vertices,i,j+1);
            vertex(vertices,i+1,j+1);
            vertex(vertices,i+1,j);
        }
        var buffer=new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(vertices.end());
        VertexBuffer.unbind();
        return buffer;
    }

    private static void vertex(BufferBuilder out,int i,int j){
        float u=i/(float)COLUMNS,v=j/(float)ROWS;
        double latitude=(.5-v)*Math.PI, longitude=u*Math.PI*2;
        float x=(float)(Math.cos(latitude)*Math.cos(longitude))*RADIUS;
        float y=(float)Math.sin(latitude)*RADIUS;
        float z=(float)(Math.cos(latitude)*Math.sin(longitude))*RADIUS;
        out.vertex(x,y,z).texture(u,v);
    }

    private FinaleWeather(){}
}
