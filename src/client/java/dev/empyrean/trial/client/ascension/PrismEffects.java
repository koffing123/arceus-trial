package dev.empyrean.trial.client.ascension;

import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import dev.empyrean.trial.client.ascension.AscensionClient.V;
import dev.empyrean.trial.TrialMod;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static dev.empyrean.trial.client.ascension.AscensionClient.V;

public final class PrismEffects {
    private enum Shape { BEAM, COLUMN, SLASH, SHARDS, METEORS }
    private record Style(Shape shape,Identifier texture,double width,double length,int ticks) {}
    private record Event(Style style,ClientWorld world,long start,Entity source,Entity target,
                         List<String> sourceAnchors,List<String> targetAnchors,int warmup) {}

    static final Identifier GOSPEL=material("gospel_prism");
    static final Identifier ORIGIN=material("origin_prism");
    static final Identifier TIDE=material("tide_prism");
    static final Identifier GRASS=material("verdant_prism");
    static final Identifier FIRE=material("fire_prism");
    static final Identifier ROCK=material("ember_crust");
    private static final ArrayList<Event> ACTIVE=new ArrayList<>(24);

    private record BeamMaterial(Identifier core,Identifier edge,Identifier shell,
                                Identifier corona,Identifier ring,Identifier echo) {}
    private static final Map<Identifier,BeamMaterial> COLORS=Map.of(
        GOSPEL,beamMaterial("gospel"),ORIGIN,beamMaterial("origin"),
        TIDE,beamMaterial("tide"),GRASS,beamMaterial("verdant"));

    private static BeamMaterial beamMaterial(String name) {
        return new BeamMaterial(material(name+"_core"),material(name+"_edge"),material(name+"_sheath"),
            material(name+"_corona"),material(name+"_shock"),material(name+"_echo"));
    }

    private static final Map<String,Style> STYLES=Map.ofEntries(
        Map.entry("gospel_arceus:legendarium_ray",new Style(Shape.BEAM,GOSPEL,.89,0,21)),
        Map.entry("gospel_arceus:rite_drain_ray",new Style(Shape.BEAM,GRASS,.34,0,13)),
        Map.entry("gospel_arceus:rite_moon_ray",new Style(Shape.BEAM,GOSPEL,.57,0,14)),
        Map.entry("gospel_arceus:verdict_column",new Style(Shape.COLUMN,GOSPEL,1.65,6.3,20)),
        Map.entry("gospel_arceus:rite_solar",new Style(Shape.COLUMN,ORIGIN,1.4,3.65,15)),
        Map.entry("origin_arceus:judgment_descent",new Style(Shape.COLUMN,ORIGIN,1.23,5.4,14)),
        Map.entry("gospel_arceus:edict_cut",new Style(Shape.SLASH,GOSPEL,.40,3.4,12)),
        Map.entry("origin_arceus:sever_edge",new Style(Shape.SLASH,ORIGIN,.34,3.1,14)),
        Map.entry("origin_arceus:sever_echo",new Style(Shape.SLASH,ORIGIN,.20,2.45,10)),
        Map.entry("gospel_arceus:rite_rift",new Style(Shape.SLASH,GOSPEL,.43,3.7,14)),
        Map.entry("gospel_arceus:rite_tide",new Style(Shape.SLASH,TIDE,.42,2.75,12)),
        Map.entry("gospel_arceus:rite_quiver",new Style(Shape.SHARDS,GRASS,.19,.90,15)),
        Map.entry("origin_arceus:firmament_meteors",new Style(Shape.METEORS,FIRE,.30,9.5,18))
    );

    private PrismEffects() {}

    static Identifier material(String name) {
        return TrialMod.id("textures/effect/volumes/"+name+".png");
    }

    public static boolean replace(SpawnSnowstormEntityParticlePacket packet,MinecraftClient client) {
        String effect=packet.getEffectId().toString();
        int warmup=0;
        if(effect.startsWith("empyrean_trial:windup_")) {
            var parts=effect.substring("empyrean_trial:windup_".length()).split("_",3);
            if(parts.length!=3 || parts[0].length()>2 || !parts[0].chars().allMatch(Character::isDigit))return false;
            warmup=Integer.parseInt(parts[0]);
            effect=parts[1]+"_arceus:"+parts[2];
        }
        if(effect.equals("gospel_arceus:legendarium_portal")) {

            client.execute(()->{
                var world=client.world;
                var source=world==null?null:world.getEntityById(packet.getSourceEntityId());
                if(source==null)return;
                var at=anchor(source,packet.getSourceLocators());
                dev.empyrean.trial.client.fx.BlockPortals.legendarium(new Vec3d(at.x(),at.y(),at.z()),source.getRotationVector());
            });
            return true;
        }
        var style=STYLES.get(effect);
        if(style==null)return false;
        int lead=warmup;
        client.execute(()->{
            var world=client.world;
            if(world==null)return;
            var source=world.getEntityById(packet.getSourceEntityId());
            if(source==null)return;
            var id=packet.getTargetedEntityId();
            var target=id==null?null:world.getEntityById(id);
            if(ACTIVE.size()>=56)ACTIVE.removeFirst();
            ACTIVE.add(new Event(style,world,world.getTime(),source,target,
                packet.getSourceLocators(),packet.getTargetLocators(),lead));
        });
        return true;
    }

    static void tick(MinecraftClient client) {
        ACTIVE.removeIf(event->event.world!=client.world || event.world.getTime()-event.start>=event.style.ticks+event.warmup+1 || event.source.isRemoved());
    }

    static void render(WorldRenderContext ctx,V camera,float delta) {
        for(var event:ACTIVE) {
            if(event.world!=ctx.world())continue;
            var style=event.style;
            double age=event.world.getTime()+delta-event.start;
            double progress=(age-event.warmup)/style.ticks;
            if(age<0 || progress>1 || event.source.isRemoved())continue;
            var anchor=anchor(event.source,event.sourceAnchors);
            if(style.shape==Shape.BEAM || style.shape==Shape.COLUMN) {
                boolean column=style.shape==Shape.COLUMN;
                V target=column
                    ? new V(anchor.x(),event.source.getY()+.08,anchor.z())
                    : event.target==null ? move(anchor,event.source.getRotationVec(delta),6.2)
                        : anchor(event.target,event.targetAnchors);
                V muzzle=column?target.plus(0,style.length,0):anchor;
                shoot(ctx,camera,muzzle,target,COLORS.get(style.texture),style.width,age-event.warmup,
                    style.ticks,event.warmup,column?.93:1,Double.POSITIVE_INFINITY);
                continue;
            }
            double open=ease(progress*5.5),alpha=open*(1-ease((progress-.50)*2));
            if(alpha<.015)continue;
            switch(style.shape) {
                case SLASH -> {
                    crescent(ctx,camera,anchor,Math.toRadians(event.source.getYaw())+.22,
                        style.texture,style.width,style.length,progress);
                }
                case SHARDS -> {
                    for(int i=-1;i<=1;i++) {
                        double y=.30+progress*.75;
                        V start=anchor.plus(i*.36,y,progress*.5);
                        bar(ctx,camera,start,start.plus(i*.11,style.length,-.48),style.texture,
                            style.width,progress*6+i,alpha);
                    }
                }
                case METEORS -> {
                    for(int i=0;i<4;i++) {
                        double phase=Math.clamp(progress*(1.24+.11*i)-i*.095,0,1);
                        if(phase<=0 || phase>=1)continue;
                        double yaw=event.start*.038+i*2.39996;
                        double offset=1.3+i*.54;
                        V start=anchor.plus(Math.cos(yaw)*offset,0,Math.sin(yaw)*offset);
                        V front=start.plus((1-phase)*1.9,.42+style.length*(1-phase*phase),-(1-phase)*1.3);
                        V tail=front.plus(.78,2.7,-.53);
                        var roll=new Quaternionf().rotateXYZ((float)yaw,(float)(phase*4),(float)(phase*5));
                        bar(ctx,camera,front,tail,FIRE,style.width*.73,.19,alpha*.80);
                        AscensionClient.box(ctx,camera,front,ROCK,style.width,style.width*1.24,style.width,roll,alpha);
                    }
                }
            }
        }
    }

    static void crescent(WorldRenderContext ctx,V camera,V center,double yaw,Identifier colour,
                         double width,double length,double progress) {
        var light=COLORS.get(colour);
        double head=ease(progress*3.7),tail=ease((progress-.38)/.62);
        double fade=1-ease((progress-.52)/.48);
        double cs=Math.cos(yaw),sn=Math.sin(yaw);
        for(int layer=0;layer<2;layer++) {
            double end=head-(layer==0?0:.09),begin=tail+(layer==0?0:.045);
            if(end<=begin)continue;
            V last=null;
            for(int i=0;i<=20;i++) {
                double u=begin+(end-begin)*i/20d;
                double bend=4*u*(1-u)*(.205-layer*.082);
                double along=length*(u-.5+.46*bend);
                var edge=center.plus(along*cs,length*(.26-.52*u+.89*bend),along*sn);
                if(last!=null) {
                    double k=(i-.5)/20;
                    double w=width*(.06+.45*Math.pow(Math.sin(Math.PI*k),1.45))*Math.sqrt(end-begin);

                    V a=between(last,edge,-.055),b=between(last,edge,1.055);
                    if(layer==0)bar(ctx,camera,a,b,light.core,w,.3,fade);
                    else bar(ctx,camera,a,b,light.edge,w*.52,.3,fade*.85);
                }
                last=edge;
            }
        }
    }

    public static void bossBeam(WorldRenderContext ctx,Vec3d camera,Vec3d start,Vec3d end,
                                double width,double age,double length,double windup,double alpha) {

        double verticalRoom=Math.abs(start.y-end.y)<.01?.98:Double.POSITIVE_INFINITY;
        shoot(ctx,V.of(camera),V.of(start),V.of(end),COLORS.get(GOSPEL),width,age,length,windup,alpha,verticalRoom);
    }

    static double shotReach(double age,double length) {
        if(age<0 || age>=length)return 0;
        return .21+.79*ease((age+.19)/1.45);
    }

    private static void shoot(WorldRenderContext ctx,V camera,V start,V end,BeamMaterial material,
                              double width,double age,double duration,double windup,double opacity,double verticalRoom) {
        double x=end.x()-start.x(),y=end.y()-start.y(),z=end.z()-start.z();
        double length=Math.sqrt(x*x+y*y+z*z);
        if(length<.025 || age< -windup || age>=duration)return;
        var spin=new Quaternionf().rotationTo(0,0,1,(float)(x/length),(float)(y/length),(float)(z/length));
        if(age<0) {
            double build=ease(Math.clamp(1+age/windup,0,1));
            double pulse=.88+.12*Math.sin(age*.96);
            double size=width*(.10+.37*build)*pulse;
            var focus=new Quaternionf(spin).rotateZ((float)(age*.57)).rotateY(.64f);
            AscensionClient.box(ctx,camera,start,material.edge,size*1.4,size*.62,size*1.4,focus,opacity*build*.85);
            AscensionClient.box(ctx,camera,start,material.core,size*.72,size*.72,size*.72,
                new Quaternionf(spin).rotateZ((float)(-age*.68+.79)).rotateY(.35f),opacity*Math.sqrt(build));
            for(int sparkle=0;sparkle<4;sparkle++) {
                double a=age*.34+sparkle*Math.TAU*.25;
                var p=spin.transform(new Vector3f((float)(Math.cos(a)*size*1.05),(float)(Math.sin(a)*size*1.05),0));
                AscensionClient.box(ctx,camera,start.plus(p.x,p.y,p.z),material.edge,size*.21,size*.21,size*.21,
                    focus,opacity*build);
            }
            return;
        }

        double reach=shotReach(age,duration),growth=.67+.33*ease((age+.7)/2);
        double fade=1-ease((age/duration-.52)/.48);
        V head=between(start,end,reach);
        V middle=between(start,head,.50);
        double roll=age*.25;
        double bodyWidth=width*growth;
        double shownLength=length*reach;
        var jacket=new Quaternionf(spin).rotateZ((float)-roll);
        var filament=new Quaternionf(spin).rotateZ((float)(roll*1.8+.28));
        var charge=new Quaternionf(spin).rotateZ((float)(roll*1.14));
        AscensionClient.box(ctx,camera,middle,material.shell,bodyWidth*.77,bodyWidth*.77,shownLength,
            jacket,fade*opacity*.78);
        AscensionClient.box(ctx,camera,middle,material.core,bodyWidth*.43,bodyWidth*.43,shownLength,
            charge,fade*opacity);
        double flutter=.94+.085*Math.sin(age*1.9);
        AscensionClient.box(ctx,camera,middle,material.corona,bodyWidth*flutter,bodyWidth*flutter,shownLength*.94,
            filament,fade*opacity*.95);

        for(int wave=0;wave<2;wave++) {
            double phase=(age-wave*1.65)/Math.min(6.1,duration*.82);
            if(phase<0 || phase>=1)continue;
            double pulse=ease(phase);
            double radius=width*(.59+(wave==0?1.17:.94)*pulse);
            double travel=Math.min(reach*.83,.032+phase*.135);
            V center=between(start,end,travel);
            double rim=width*(.125-.050*phase);
            double depth=width*(.090-.063*phase);
            double lengthOfFacet=2*radius*Math.tan(Math.PI/16)+rim*.65;
            double ringAlpha=(1-pulse)*opacity*(wave==0?1:.76);
            var texture=wave==0?material.ring:material.echo;
            double yScale=Math.min(1,(verticalRoom-rim*.70)/radius);

            var orientation=new Quaternionf();
            var offset=new Vector3f();
            var tangent=new Vector3f();
            var outward=new Vector3f();
            var forward=yScale<1?spin.transform(new Vector3f(0,0,1)):null;
            var basis=yScale<1?new Matrix3f():null;
            for(int segment=0;segment<16;segment++) {
                double angle=segment*Math.TAU/16+age*.11+wave*.20;
                if(yScale<1){
                    ringPoint(offset,spin,radius,yScale,angle-Math.PI/16);
                    ringPoint(tangent,spin,radius,yScale,angle+Math.PI/16);
                    outward.set(offset);
                    offset.lerp(tangent,.5f);
                    tangent.sub(outward);
                    float facetSpan=tangent.length();
                    tangent.div(facetSpan);
                    outward.set(tangent).cross(forward).normalize();
                    orientation.setFromNormalized(basis
                        .setColumn(0,outward).setColumn(1,tangent).setColumn(2,forward));
                    AscensionClient.box(ctx,camera,center.plus(offset.x,offset.y,offset.z),texture,
                        rim,facetSpan+rim*.42,depth,orientation,ringAlpha);
                }else{
                    float a=(float)angle;
                    ringPoint(offset,spin,radius,1,a);
                    AscensionClient.box(ctx,camera,center.plus(offset.x,offset.y,offset.z),texture,
                        rim,lengthOfFacet,depth,orientation.set(spin).rotateZ(a),ringAlpha);
                }
            }
        }
    }

    private static void ringPoint(Vector3f offset,Quaternionf spin,double radius,double yScale,double angle){
        spin.transform(offset.set((float)(radius*Math.cos(angle)),(float)(radius*Math.sin(angle)),0));
        offset.y*=(float)yScale;
    }

    private static V anchor(Entity entity,List<String> locators) {
        V fallback=new V(entity.getX(),entity.getY()+entity.getHeight()*.54,entity.getZ());
        if(locators==null || !(entity instanceof PokemonEntity pokemon)
            || !(pokemon.getDelegate() instanceof PokemonClientDelegate delegate))
            return fallback;
        var states=delegate.getLocatorStates();
        var center=new Vec3d(fallback.x(),fallback.y(),fallback.z());
        double limit=Math.max(4,entity.getHeight()*2);
        for(String locator:locators) {
            for(String match:delegate.getMatchingLocators(locator)) {
                var transform=states.get(match);
                if(transform==null)continue;
                var position=transform.getOrigin();
                if(Double.isFinite(position.x) && Double.isFinite(position.y)
                    && Double.isFinite(position.z) && position.squaredDistanceTo(center)<=limit*limit)
                    return V.of(position);
            }
        }
        return fallback;
    }

    static void bar(WorldRenderContext ctx,V camera,V start,V end,Identifier material,double width,double roll,double alpha) {
        double x=end.x()-start.x(),y=end.y()-start.y(),z=end.z()-start.z();
        double length=Math.sqrt(x*x+y*y+z*z);
        if(length<.025)return;
        var direction=new Vector3f((float)(x/length),(float)(y/length),(float)(z/length));
        var turn=new Quaternionf().rotationTo(0,0,1,direction.x,direction.y,direction.z).rotateZ((float)roll);
        AscensionClient.box(ctx,camera,between(start,end,.5),material,width,width,length,turn,alpha);
    }

    private static V move(V start,Vec3d direction,double amount) {
        return start.plus(direction.x*amount,direction.y*amount,direction.z*amount);
    }

    private static V between(V a,V b,double t) {
        return new V(a.x()+(b.x()-a.x())*t,a.y()+(b.y()-a.y())*t,a.z()+(b.z()-a.z())*t);
    }

    private static double ease(double x) {
        double t=Math.clamp(x,0,1);
        return t*t*(3-2*t);
    }
}
