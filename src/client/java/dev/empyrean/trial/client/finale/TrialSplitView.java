package dev.empyrean.trial.client.finale;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.finale.FlightPath.Shot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class TrialSplitView {
    private static TrialCameraClient.Split current;
    private static Shot camera;
    private static SimpleFramebuffer composite;
    private static boolean secondPass;

    private TrialSplitView(){}

    public static Shot shot(){return camera;}

    public static void begin(RenderTickCounter counter){
        if(secondPass)return;
        current=TrialCameraClient.split(counter.getTickDelta(false));
        camera=current==null?null:current.left();
    }

    public static void finish(GameRenderer renderer,RenderTickCounter counter){
        if(secondPass || current==null)return;
        var main=MinecraftClient.getInstance().getFramebuffer();
        int width=main.textureWidth,height=main.textureHeight;
        var right=current.right();
        current=null;
        camera=null;
        if(width<2 || height<1)return;

        boolean scissor=GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if(scissor)RenderSystem.disableScissor();
        try{
            if(composite==null)composite=new SimpleFramebuffer(width,height,false,MinecraftClient.IS_SYSTEM_MAC);
            else if(composite.textureWidth!=width || composite.textureHeight!=height)
                composite.resize(width,height,MinecraftClient.IS_SYSTEM_MAC);
            int half=width/2;
            copyCenter(main,composite,0,half,height);
            RenderSystem.depthMask(true);
            main.clear(MinecraftClient.IS_SYSTEM_MAC);
            main.beginWrite(true);
            secondPass=true;
            camera=right;
            renderer.renderWorld(counter);
            RenderSystem.disableScissor();
            copyCenter(main,composite,half,width-half,height);
            bind(composite,main);
            GlStateManager._glBlitFrameBuffer(0,0,width,height,0,0,width,height,
                GL11.GL_COLOR_BUFFER_BIT,GL11.GL_NEAREST);
        }finally{
            camera=null;
            secondPass=false;
            main.beginWrite(true);
            if(scissor)GlStateManager._enableScissorTest();
        }
    }

    private static void copyCenter(Framebuffer main,Framebuffer out,int x,int width,int height){
        int source=(main.textureWidth-width)/2;
        bind(main,out);
        GlStateManager._glBlitFrameBuffer(source,0,source+width,height,x,0,x+width,height,
            GL11.GL_COLOR_BUFFER_BIT,GL11.GL_NEAREST);
    }

    private static void bind(Framebuffer from,Framebuffer to){
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,from.fbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,to.fbo);
    }

    static void dispose(){
        current=null;
        camera=null;
        if(composite!=null){
            composite.delete();
            composite=null;
        }
    }
}
