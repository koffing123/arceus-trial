package dev.empyrean.trial.client;

import dev.empyrean.trial.GospelBalmGeometry;
import dev.empyrean.trial.TrialMod;

import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import dev.empyrean.trial.client.ascension.PrismEffects;
import dev.empyrean.trial.client.fx.BlockPortals;
import org.joml.Vector3d;
import dev.empyrean.trial.GospelBalmPackets.Box;
import dev.empyrean.trial.GospelBalmPackets.Frame;
import dev.empyrean.trial.GospelBalmPackets.Input;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static dev.empyrean.trial.GospelBalmPackets.*;

public final class GospelBalmClient {
    private static final int LIGHT=0xf000f0;
    private static final int NO_OVERLAY=655360;
    private static final Identifier MODEL=TrialMod.id("textures/effect/balm_casts.png");
    private static final Identifier ICON=TrialMod.id("textures/effect/mysterious_balm.png");
    private static final Identifier PORTAL=TrialMod.id("textures/effect/balm_beam_portal.png");
    private static final int[][] PORTAL_NET={
        {0,4,4,32},{4,4,32,32},{36,4,4,32},{40,4,32,32},{4,0,32,4},{36,0,32,4}
    };

    private static Frame current;
    private static final Int2ObjectOpenHashMap<Box> previous=new Int2ObjectOpenHashMap<>(MAX_BOXES);
    private static Int2DoubleOpenHashMap beamTimes=new Int2DoubleOpenHashMap(MAX_BOXES);
    private static Int2DoubleOpenHashMap nextTimes=new Int2DoubleOpenHashMap(MAX_BOXES);
    private static final Box[] beams=new Box[MAX_BOXES];
    private static boolean charging;
    private static int charged,fling;
    private static final int STOPPER=7;

    private record Face(int[] corners,float nx,float ny,float nz) {}
    private static final Face[] FACES={
        new Face(new int[]{2,0,4,6},-1,0,0),
        new Face(new int[]{3,1,0,2},0,0,-1),
        new Face(new int[]{7,5,1,3},1,0,0),
        new Face(new int[]{6,4,5,7},0,0,1),
        new Face(new int[]{2,6,7,3},0,1,0),
        new Face(new int[]{4,0,1,5},0,-1,0)
    };

    private static final int[][] NET={
        {0,4,4,8},{4,4,8,8},{12,4,4,8},{16,4,8,8},{4,0,8,4},{12,0,8,4}
    };

    private GospelBalmClient() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Frame.ID,
            (packet,context)->context.client().execute(()->accept(packet)));
        WorldRenderEvents.AFTER_ENTITIES.register(GospelBalmClient::render);
        HudRenderCallback.EVENT.register((ctx,tick)->hud(ctx));
    }

    private static void accept(Frame next) {
        if(!TrialClient.balmActive())return;
        var world=MinecraftClient.getInstance().world;
        if(world==null)return;
        previous.clear();
        if(current!=null && next.run()==current.run()) {
            for(var box:current.boxes())previous.put(box.id(),box);
        } else {
            charged=0;
            charging=false;
        }
        nextTimes.clear();
        double now=world.getTime();
        for(var box:next.boxes()) {
            if(!isBeam(box.material()))continue;
            var former=previous.get(box.id());
            boolean same=former!=null && firing(former.material())==firing(box.material());
            nextTimes.put(box.id(),same?beamTimes.getOrDefault(box.id(),now):now);
        }
        var old=beamTimes;
        beamTimes=nextTimes;
        nextTimes=old;
        current=next;
    }

    static void clear() {
        current=null;
        previous.clear();
        beamTimes.clear();
        nextTimes.clear();
        java.util.Arrays.fill(beams,null);
        charging=false;
        charged=0;
        fling=0;
    }

    static void tick(MinecraftClient client) {
        if(fling>0)fling--;
        var frame=current;
        if(!TrialClient.balmActive() || frame==null || !frame.enabled()) {
            charging=false;
            charged=0;
            return;
        }
        if(client.currentScreen!=null || client.player==null || !client.player.isAlive()) {
            if(charging)send(frame,CANCEL);
            charging=false;
            charged=0;
            return;
        }
        boolean down=client.options.useKey.isPressed();
        if(down && !charging) {
            send(frame,PRESS);
            charged=0;
        } else if(!down && charging) {
            send(frame,RELEASE);
            fling=6;
            charged=0;
        }
        charging=down;
        if(charging)charged=Math.min(GospelBalmGeometry.CHARGE_TICKS,charged+1);
    }

    public static void usePressed() {
        var client=MinecraftClient.getInstance();
        var frame=current;
        if(charging || frame==null || !frame.enabled() || client.currentScreen!=null ||
                client.player==null || !client.player.isAlive())return;
        send(frame,PRESS);
        charging=client.options.useKey.isPressed();
        charged=0;
        if(!charging) {
            send(frame,RELEASE);
            fling=6;
        }
    }

    private static void send(Frame frame,int mode) {
        if(ClientPlayNetworking.canSend(Input.ID))ClientPlayNetworking.send(new Input(frame.run(),mode));
    }

    private static void hud(DrawContext ctx) {
        var frame=current;
        if(!TrialClient.balmActive()||frame==null)return;
        var client=MinecraftClient.getInstance();
        int width=ctx.getScaledWindowWidth(),height=ctx.getScaledWindowHeight();
        int x=width/2-PANEL_W/2,y=height-85;
        var font=client.textRenderer;
        if(frame.flash()>0) {
            int edge=Math.min(6,2+frame.flash()/6);
            int opacity=frame.flash()*4;
            ctx.fill(0,0,edge,height,(opacity<<24)|0xa83245);
            ctx.fill(width-edge,0,width,height,(opacity<<24)|0xa83245);
        }
        HudSprites.begin();
        try {
            if(!frame.enabled()) {
                if(frame.state()!=Frame.COMPLETE)return;
                var ready=Text.translatable("hud.empyrean_trial.balm_ready");
                int w=font.getWidth(ready)+20;
                HudSprites.note(ctx,width/2-w/2,y+2,w,19,ACCENT);
                ctx.drawTextWithShadow(font,ready,width/2-w/2+13,y+8,HudSprites.TEXT);
                return;
            }

            HudSprites.note(ctx,x,y,PANEL_W,38,ACCENT);
            ctx.drawGuiTexture(WELL,x+6,y+8,24,24);
            ctx.drawTexture(ICON,x+10,y+12,16,16,0f,0f,16,16,16,16);
            ctx.drawTextWithShadow(font,Text.translatable("hud.empyrean_trial.balm_title"),x+35,y+6,HudSprites.TEXT);
            float charge=GospelBalmGeometry.charge(charged);
            HudSprites.bar(ctx,x+35,y+17,PANEL_W-42,charge,charge>=1?0xffe3a2:0xba88e5);
            for(int i=0;i<GospelBalmGeometry.WARDS;i++) {
                boolean lit=i<frame.ward();
                int hx=x+35+i*11,hy=y+26;
                int color=lit?0xffff637a:0xff4b4b4b;
                ctx.fill(hx+1,hy,hx+4,hy+1,color);
                ctx.fill(hx+5,hy,hx+8,hy+1,color);
                ctx.fill(hx,hy+1,hx+9,hy+4,color);
                for(int j=1;j<=4;j++)ctx.fill(hx+j,hy+3+j,hx+9-j,hy+4+j,color);
                if(lit)ctx.fill(hx+1,hy+1,hx+3,hy+2,0xffffddd7);
            }
            if((frame.gifts()&4)!=0){
                var label=Text.translatable("hud.empyrean_trial.tide_shield");
                var matrices=ctx.getMatrices();
                matrices.push();matrices.translate(x+69,y+26,0);
                float scale=Math.min(.83f,32f/Math.max(1,font.getWidth(label)));
                matrices.scale(scale,scale,1);
                ctx.drawTextWithShadow(font,label,0,0,0xffa3e7ff);
                matrices.pop();
            }
            if((frame.gifts()&2)!=0)ctx.drawGuiTexture(HudTips.icon("flame"),x+102,y+23,12,12);
            if((frame.gifts()&4)!=0)ctx.drawGuiTexture(HudTips.icon("hightide"),x+118,y+23,12,12);
            if((frame.gifts()&8)!=0)ctx.drawGuiTexture(HudTips.icon("sprout"),x+134,y+23,12,12);

            var key=client.options.useKey.getBoundKeyLocalizedText();
            int kw=HudSprites.key(ctx,font,x+2,y-17,key,charging?charge:0);
            if(!charging)ctx.drawTextWithShadow(font,Text.translatable("hud.empyrean_trial.balm_hint"),x+kw+6,y-14,HudSprites.TEXT);
        } finally {
            HudSprites.end();
        }
    }

    private static final int PANEL_W=160, ACCENT=0xb98be3;
    private static final Identifier WELL=TrialMod.id("tip/inset");

    private static void render(WorldRenderContext ctx) {
        var frame=current;
        if(!TrialClient.balmActive() || frame==null || ctx.matrixStack()==null || ctx.consumers()==null)return;
        var camera=ctx.camera().getPos();
        var matrices=ctx.matrixStack();
        var sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(MODEL));
        float delta=ctx.tickCounter().getTickDelta(false);
        double now=ctx.world().getTime()+delta;
        float age=(float)(now%480);
        int count=0;
        for(var sample:frame.boxes()) {
            var box=interpolate(sample,delta);
            if(isBeam(box.material()))beams[count++]=box;
            int material=box.material();
            if(firing(material) || material==INSCRIPTION || material==RETURN_LIGHT)continue;
            if(material==BEAM_WARNING || material==SKY_WARNING)material=WARNING;
            matrices.push();
            try {
                matrices.translate(box.x()-camera.x,box.y()-camera.y,box.z()-camera.z);
                var spin=new Quaternionf();
                if(box.material()==BALM || box.material()==HIT) {
                    float spinAge=(float)((ctx.world().getTime()+delta)%240)*.22f;
                    spin.rotateY(spinAge+box.id()).rotateZ(spinAge*.73f);
                    matrices.multiply(spin);
                }
                var matrix=matrices.peek().getPositionMatrix();
                if(box.material()==BALM)balm(sink,matrix,spin,.77f);
                else emit(sink,matrix,spin,material,box.hx(),box.hy(),box.hz(),box.alpha());
            } finally {
                matrices.pop();
            }
        }

        for(var box:frame.boxes()){
            if(box.material()!=INSCRIPTION && box.material()!=RETURN_LIGHT)continue;
            var b=interpolate(box,delta);
            var p=new org.joml.Vector3d(b.x(),b.y(),b.z());
            var model=dev.empyrean.trial.client.fx.ChunkFx.world(ctx,0);
            if(box.material()==INSCRIPTION)dev.empyrean.trial.client.fx.PlateRelics.lure(model,p,
                Math.signum(b.x()-dev.empyrean.trial.ArenaLayout.laneCenter(b.x())),now,b.alpha()>.9);
            else dev.empyrean.trial.client.fx.PlateRelics.answer(model,p,now);
        }
        if(count==0)return;

        for(int i=0;i<count;i++)renderPortal(ctx,matrices,camera,beams[i],age);
        for(int i=0;i<count;i++) {
            var box=beams[i];
            double elapsed=Math.max(0,now-beamTimes.getOrDefault(box.id(),now));
            renderBeam(ctx,camera,box,elapsed);
        }

    }

    private static boolean isSky(int material) {
        return material==SKY || material==SKY_WARNING || material==LOCK;
    }

    private static Box interpolate(Box box,float delta) {
        var from=previous.get(box.id());
        if(from==null || from.material()!=box.material() && !(isSky(from.material()) && isSky(box.material())
                && from.material()!=SKY && box.material()!=SKY))return box;
        if(from.x()==box.x() && from.y()==box.y() && from.z()==box.z()
                && from.hx()==box.hx() && from.hz()==box.hz())return box;
        return new Box(box.id(),box.material(),
            from.x()+(box.x()-from.x())*delta,from.y()+(box.y()-from.y())*delta,from.z()+(box.z()-from.z())*delta,
            from.hx()+(box.hx()-from.hx())*delta,box.hy(),from.hz()+(box.hz()-from.hz())*delta,box.alpha());
    }

    private enum BeamAxis { X,Y,Z }

    private static BeamAxis beamAxis(Box box) {
        if(isSky(box.material()))return BeamAxis.Y;
        return box.hx()>box.hz()?BeamAxis.X:BeamAxis.Z;
    }

    private static float beamSide(Box box,BeamAxis axis) {
        return axis==BeamAxis.X && (box.id()/4 & 1)==0?-1:1;
    }

    private static boolean firing(int material) {
        return material==BEAM || material==SKY;
    }

    private static boolean isBeam(int material) {
        return firing(material) || material==BEAM_WARNING || material==SKY_WARNING || material==LOCK;
    }

    private static void renderBeam(WorldRenderContext ctx,Vec3d camera,Box box,double elapsed) {
        var axis=beamAxis(box);
        boolean vertical=axis==BeamAxis.Y;
        double direction=beamSide(box,axis);
        double dx=axis==BeamAxis.X?box.hx()*direction:0;
        double dz=axis==BeamAxis.Z?box.hz():0;
        double floor=GospelBalmGeometry.FLOOR;
        double startY=vertical?floor+2*SKY_HALF_HEIGHT:floor+1.15;
        var start=new Vec3d(box.x()+dx,startY,box.z()+dz);
        var end=new Vec3d(box.x()-dx,vertical?floor:startY,box.z()-dz);
        boolean live=firing(box.material());
        double age=live?elapsed:-Math.max(.17,10-elapsed*.57);
        PrismEffects.bossBeam(ctx,camera,start,end,vertical?2.02:1.49,age,vertical?10:7,10,
            live?box.alpha():.83);
    }

    private static void renderPortal(WorldRenderContext ctx,MatrixStack matrices,Vec3d camera,Box box,float age) {
        var axis=beamAxis(box);
        boolean firing=box.material()==BEAM || box.material()==SKY;
        boolean vertical=axis==BeamAxis.Y;
        float roll=age*(float)(Math.TAU*6/480)+box.id()*.23f;
        float pulse=firing?1.0f:.84f+.13f*box.alpha();
        double x=box.x(),y=GospelBalmGeometry.FLOOR+1.15,z=box.z();
        var turn=switch(axis) {
            case X -> new Quaternionf().rotateY((float)Math.PI/2);
            case Y -> new Quaternionf().rotateX((float)Math.PI/2);
            case Z -> new Quaternionf();
        };
        var rotation=new Quaternionf(turn).rotateZ(roll);
        switch(axis) {
            case X -> x+=(box.hx()+.08)*beamSide(box,axis);
            case Y -> y=GospelBalmGeometry.FLOOR+2*SKY_HALF_HEIGHT;
            case Z -> z+=box.hz()+.08;
        }
        double rx=(vertical?2.48:1.82)*pulse,ry=(vertical?2.48:.92)*pulse;

        var sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(PORTAL));
        matrices.push();
        try {
            matrices.translate(x-camera.x,y-camera.y,z-camera.z);
            matrices.multiply(turn);
            matrices.scale((float)rx,(float)ry,1);
            matrices.multiply(new Quaternionf().rotateZ(roll));
            emitNet(sink,matrices.peek().getPositionMatrix(),rotation,PORTAL_NET,0,0,.87f,.87f,.062f,
                firing?1f:.55f+box.alpha()*.28f,1,1);
        } finally {
            matrices.pop();
        }
        var right=axis==BeamAxis.X?new Vector3d(0,0,-1):new Vector3d(1,0,0);
        var up=vertical?new Vector3d(0,0,1):new Vector3d(0,1,0);
        BlockPortals.frame(ctx,matrices.peek().getPositionMatrix(),new Vector3d(camera.x,camera.y,camera.z),
            new Vector3d(x,y,z),new Vector3d(right).cross(up),right,up,rx,ry,-roll*.5,
            firing?1:.72+.28*box.alpha(),BlockPortals.GATE);
    }

    public static void renderHeld(MatrixStack matrices,VertexConsumerProvider consumers,boolean right,float delta) {
        var state=current;
        if(state==null || !state.enabled())return;
        float side=right?1:-1;
        float charge=GospelBalmGeometry.charge(charged);
        float release=fling==0?0:Math.max(0,fling-delta)/6f;
        float shiver=charging?.005f*(float)Math.sin(charged*.88):0;
        var tilt=new Quaternionf().rotateXYZ(.20f+release*.32f,-side*.48f,side*.18f);
        matrices.push();
        try {
            matrices.translate(side*(.47-.10*charge),-.44+.13*charge+shiver-.22*release,-.81+.13*charge);
            matrices.multiply(tilt);
            balm(consumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(MODEL)),
                matrices.peek().getPositionMatrix(),tilt,1f);
        } finally {
            matrices.pop();
        }
    }

    private static void balm(VertexConsumer out,Matrix4f matrix,Quaternionf orientation,float size) {
        emit(out,matrix,orientation,BALM,.105f*size,.118f*size,.085f*size,1);
        emit(out,new Matrix4f(matrix).translate(0,.122f*size,0),orientation,STOPPER,.066f*size,.036f*size,.062f*size,1);
        emit(out,new Matrix4f(matrix).translate(0,.163f*size,0),orientation,STOPPER,.077f*size,.022f*size,.072f*size,1);
    }

    static void emit(VertexConsumer out,Matrix4f matrix,Quaternionf spin,int material,
            float hx,float hy,float hz,float alpha) {
        int nx=Math.max(1,(int)Math.ceil(2*hx/5.9));
        int nz=Math.max(1,(int)Math.ceil(2*hz/5.9));
        emitNet(out,matrix,spin,NET,material%4*32,material/4*24,hx,hy,hz,alpha,nx,nz);
    }

    private static void emitNet(VertexConsumer out,Matrix4f matrix,Quaternionf spin,int[][] net,int u0,int v0,
                                float hx,float hy,float hz,float alpha,int nx,int nz) {
        float tx=hx/nx,tz=hz/nz;
        var normal=new Vector3f();
        for(int x=0;x<nx;x++)for(int z=0;z<nz;z++) {
            float dx=-hx+(x*2+1)*tx,dz=-hz+(z*2+1)*tz;
            for(int f=0;f<FACES.length;f++) {
                var face=FACES[f];
                if(f==0&&x>0 || f==2&&x<nx-1 || f==1&&z>0 || f==3&&z<nz-1)continue;
                spin.transform(normal.set(face.nx,face.ny,face.nz));
                int[] uv=net[f];
                for(int i=0;i<4;i++) {
                    int bit=face.corners[i];
                    float u=(u0+uv[0]+(i>=2?uv[2]-.04f:.04f))/128f;
                    float v=(v0+uv[1]+(i==1||i==2?uv[3]-.04f:.04f))/64f;
                    out.vertex(matrix,dx+((bit&1)==0?-tx:tx),(bit&2)==0?-hy:hy,dz+((bit&4)==0?-tz:tz))
                        .color(255,255,255,(int)(alpha*255)).texture(u,v)
                        .overlay(NO_OVERLAY).light(LIGHT).normal(normal.x,normal.y,normal.z);
                }
            }
        }
    }
}
