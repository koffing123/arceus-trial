package dev.empyrean.trial.client.fx;

import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.Trials;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector3d;
import org.joml.Vector3f;

public final class RoarWave {
    private RoarWave(){}
    private static final class Cry {
        final double at;
        final String clip;
        int emitted;
        Cry(double at,String clip){this.at=at;this.clip=clip;}
    }
    private record Front(Vector3d origin,Vector3d forward,int colour,double start,int order){}
    private static final Map<Integer,Cry> calls=new HashMap<>();
    private static final List<Front> fronts=new ArrayList<>();
    private static ClientWorld world;

    public static void register(){
        WorldRenderEvents.START.register(ctx->{
            if(world!=ctx.world()){
                calls.clear();
                fronts.clear();
                world=ctx.world();
            }
            if(!calls.isEmpty())calls.values().removeIf(c->world.getTime()-c.at>48);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(RoarWave::draw);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->client.execute(()->{
            world=null;
            calls.clear();
            fronts.clear();
        }));
    }

    public static void start(PokemonEntity mon){
        if(world!=null)calls.put(mon.getId(),new Cry(world.getTime(),"final"));
    }

    private static BedrockActiveAnimation cry(Object animation){
        if(!(animation instanceof BedrockActiveAnimation a))return null;
        String name=a.getAnimation().getName();
        return (name.endsWith(".cry") || name.endsWith(".ledge_cry")) &&
            (name.contains("arena_") || name.contains("arceus") || name.contains("empyrean"))?a:null;
    }

    private static Cry detect(PokemonEntity mon,double now){
        if(!(mon.getDelegate() instanceof PokemonClientDelegate state))return null;
        var primary=state.getPrimaryAnimation();
        var a=primary==null?null:cry(primary.getAnimation());
        if(a==null)for(var clip:state.getActiveAnimations())if((a=cry(clip))!=null)break;
        if(a==null)return null;
        double elapsed=state.getAnimationSeconds()-a.getStartedSeconds();
        if(elapsed>1.4)return null;
        var call=new Cry(now-Math.max(0,elapsed*20),a.getAnimation().getName());
        calls.put(mon.getId(),call);
        return call;
    }

    public static void capture(RenderContext context,PosableModel model,MatrixStack stack){
        if(world==null || context==null || !(context.getEntity() instanceof PokemonEntity mon)
                || !Trials.isTrialWorld(world.getRegistryKey()))return;
        var client=MinecraftClient.getInstance();
        double now=world.getTime()+client.getRenderTickCounter().getTickDelta(false);
        Cry c=calls.get(mon.getId());
        if(c==null)c=detect(mon,now);
        if(c==null || c.emitted>=3)return;
        double due=c.at+(c.clip.contains("gospel")?4:c.clip.contains("tide")?10:7)+c.emitted*4;
        if(now<due)return;
        Object part=model.getRootPart();
        if(!(part instanceof ModelPart root))return;
        var camera=client.gameRenderer.getCamera().getPos();

        Vector3f head=new Vector3f(), dir=new Vector3f();
        float[] volume={0};
        root.forEachCuboid(stack,(entry,path,index,box)->{
            if(!path.endsWith("/head") && !path.endsWith("/graft_head"))return;
            var m=entry.getPositionMatrix();
            float v=Math.abs(m.determinant3x3()*(box.maxX-box.minX)*(box.maxY-box.minY)*(box.maxZ-box.minZ));
            if(v<=volume[0])return;
            volume[0]=v;
            m.transformPosition((box.minX+box.maxX)/32f,(box.minY+box.maxY)/32f,(box.minZ+box.maxZ)/32f,head);
            m.transformDirection(0,0,-1,dir);
        });
        if(volume[0]==0 || dir.lengthSquared()<1e-9)return;
        var origin=new Vector3d(head).add(camera.x,camera.y,camera.z);
        var normal=new Vector3d(dir).normalize();
        int colour=c.clip.contains("flame")?0xffac71:c.clip.contains("tide")?0x82eaff:
            c.clip.contains("grass")?0xa5ffc5:c.clip.contains("gospel")?0xd7b3ff:0xffdd8c;
        fronts.add(new Front(origin,normal,colour,now,c.emitted++));
    }

    private static void draw(WorldRenderContext ctx){
        if(fronts.isEmpty() || ctx.matrixStack()==null || ctx.consumers()==null)return;
        double now=ctx.world().getTime()+ctx.tickCounter().getTickDelta(false);
        fronts.removeIf(f->now-f.start>18);
        var p=ctx.camera().getPos();
        var camera=new Vector3d(p.x,p.y,p.z);
        var m=ctx.matrixStack().peek().getPositionMatrix();
        for(var f:fronts){
            double t=Math.clamp((now-f.start)/18,0d,1d);
            double alpha=Math.min(1,t*12)*(1-t*t);
            var z=f.forward;
            var x=new Vector3d(0,1,0);
            if(Math.abs(z.y)>.98)x.set(1,0,0);
            x.cross(z).normalize();
            var y=new Vector3d(z).cross(x);
            var centre=new Vector3d(f.origin).fma(1+8*t,z);
            double r=(.52+6*t*(1.4-.4*t))*(1-.13*f.order);
            var radial=new Vector3d();
            var tangent=new Vector3d();
            var at=new Vector3d();

            for(int k=0;k<48;k++){
                double a=k*Math.PI/24+f.order*.72+t*.38;
                double crest=.52+.48*Math.sin(a*3+f.order*2);
                if(crest<.09+.24*t)continue;
                radial.set(x).mul(Math.cos(a)).fma(Math.sin(a),y);
                tangent.set(z).cross(radial);
                double thickness=(.045+.15*crest)*(1-.5*t);
                at.set(centre).fma(r,radial);
                BlockBox.draw(ctx.consumers(),m,camera,BlockPortals.TILE,at,radial,tangent,z,
                    thickness,.136*r,.12,f.colour,.82*alpha);
                if(crest>.44){
                    at.fma(thickness*.64,radial);
                    BlockBox.draw(ctx.consumers(),m,camera,BlockPortals.TILE,at,radial,tangent,z,
                        thickness*.39,.136*r,.09,0xfffbed,alpha);
                }
            }
        }
    }
}
